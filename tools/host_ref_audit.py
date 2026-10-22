r"""跨版本宿主成员引用审计（编译期 jar 与运行期 jar 不是同一版时用）。

背景：本仓库一直「编译对 libs/star_rail_express-<sre_version>.jar、运行对 发布\star_rail_express-<较新>.jar」。
编译过不代表运行期能过——宿主删/改了方法或字段时，只有进游戏才炸 NoSuchMethodError / NoClassDefFoundError。
本脚本把构建产物里对宿主包的每一条成员引用解出来，连父类链一起拿到运行期 jar 的字节码里核对。

用法（在仓库根执行）：
    python -X utf8 tools/host_ref_audit.py build/libs/mozzarella-<版本>.jar [运行期宿主 jar]
只给第一个参数时，运行期宿主 jar 自动取 发布\ 下版本号最大的 star_rail_express-*.jar。

输出：核对条数 + 缺失列表（缺失时退出码 1）。
说明：宿主包前缀在 HOST_PREFIX 里（io/wifi = 现行包名，org/agmas = noellesroles，net/exmo + com/exmo = 旧包名）。
1.14.0.0-alpha.63（里恩合入）时的基线：1653 条引用、0 缺失。
"""
import glob
import os
import re
import sys
import zipfile

HOST_PREFIX = ("io/wifi/", "org/agmas/", "com/exmo/", "net/exmo/")
DEFAULT_HOST_DIR = r"F:\Mozzarella\发布"


def pick_host_jar():
    cands = glob.glob(os.path.join(DEFAULT_HOST_DIR, "star_rail_express-*.jar"))
    cands = [c for c in cands if ".bak" not in c]
    if not cands:
        sys.exit("找不到运行期宿主 jar，请显式传入第二个参数")

    def ver(p):
        return [int(x) if x.isdigit() else 0 for x in re.findall(r"\d+", os.path.basename(p))]

    return max(cands, key=ver)


def parse(data):
    """解析 class 文件，返回 (本类名, 父类名, 接口名表, 方法(name,desc)集, 字段(name,desc)集)。"""
    assert data[:4] == b"\xca\xfe\xba\xbe"
    n = int.from_bytes(data[8:10], "big")
    i, cp, k = 10, {}, 1
    while k < n:
        tag = data[i]; i += 1
        if tag == 1:
            ln = int.from_bytes(data[i:i + 2], "big"); i += 2
            cp[k] = data[i:i + ln].decode("utf-8", "replace"); i += ln
        elif tag in (3, 4):
            cp[k] = data[i:i + 4]; i += 4
        elif tag in (5, 6):            # long / double 占两个槽
            cp[k] = data[i:i + 8]; i += 8; k += 1
        elif tag in (7, 8, 16, 19, 20):
            cp[k] = int.from_bytes(data[i:i + 2], "big"); i += 2
        elif tag in (9, 10, 11, 12, 17, 18):
            cp[k] = (int.from_bytes(data[i:i + 2], "big"), int.from_bytes(data[i + 2:i + 4], "big")); i += 4
        elif tag == 15:
            cp[k] = (data[i], int.from_bytes(data[i + 1:i + 3], "big")); i += 3
        else:
            raise ValueError("未知常量池 tag %d" % tag)
        k += 1

    def u2(p):
        return int.from_bytes(data[p:p + 2], "big")

    def cls_name(idx):
        v = cp[idx]
        return cp[v] if isinstance(v, int) else v      # Class 项 -> Utf8 项

    i += 2                                             # access_flags
    this_i = u2(i); i += 2
    super_i = u2(i); i += 2
    nif = u2(i); i += 2
    ifaces = [cls_name(u2(i + 2 * x)) for x in range(nif)]
    i += 2 * nif

    def skip_attrs(p):
        cnt = u2(p); p += 2
        for _ in range(cnt):
            p += 2
            ln = int.from_bytes(data[p:p + 4], "big"); p += 4 + ln
        return p

    methods, fields = set(), set()
    for target in (fields, methods):
        cnt = u2(i); i += 2
        for _ in range(cnt):
            i += 2
            nm = cp[u2(i)]; i += 2
            ds = cp[u2(i)]; i += 2
            target.add((nm, ds))
            i = skip_attrs(i)
    return cls_name(this_i), (cls_name(super_i) if super_i else ""), ifaces, methods, fields


def member_refs(data):
    """取出常量池里的成员引用 (owner, name, desc)。"""
    n = int.from_bytes(data[8:10], "big")
    i, cp, k = 10, {}, 1
    while k < n:
        tag = data[i]; i += 1
        if tag == 1:
            ln = int.from_bytes(data[i:i + 2], "big"); i += 2
            cp[k] = ("utf", data[i:i + ln].decode("utf-8", "replace")); i += ln
        elif tag in (3, 4):
            cp[k] = ("num",); i += 4
        elif tag in (5, 6):
            cp[k] = ("num",); i += 8; k += 1
        elif tag in (7, 8, 16, 19, 20):
            cp[k] = ("one", int.from_bytes(data[i:i + 2], "big")); i += 2
        elif tag in (9, 10, 11):                       # Fieldref / Methodref / InterfaceMethodref
            cp[k] = ("ref", int.from_bytes(data[i:i + 2], "big"), int.from_bytes(data[i + 2:i + 4], "big")); i += 4
        elif tag in (12, 17, 18):                      # NameAndType / Dynamic / InvokeDynamic
            cp[k] = ("two", int.from_bytes(data[i:i + 2], "big"), int.from_bytes(data[i + 2:i + 4], "big")); i += 4
        elif tag == 15:
            cp[k] = ("num",); i += 3
        else:
            raise ValueError("未知常量池 tag %d" % tag)
        k += 1
    out = []
    for v in cp.values():
        if v[0] != "ref":
            continue
        a, b = v[1], v[2]
        if a not in cp or cp[a][0] != "one" or b not in cp or cp[b][0] != "two":
            continue
        cls_i = cp[a][1]
        nt_a, nt_b = cp[b][1], cp[b][2]
        if cls_i not in cp or cp[cls_i][0] != "utf":
            continue
        if nt_a not in cp or cp[nt_a][0] != "utf" or nt_b not in cp or cp[nt_b][0] != "utf":
            continue
        out.append((cp[cls_i][1], cp[nt_a][1], cp[nt_b][1]))
    return out


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    jar = sys.argv[1]
    host_jar = sys.argv[2] if len(sys.argv) > 2 else pick_host_jar()
    print("产物:", jar)
    print("运行期宿主:", host_jar)

    host = zipfile.ZipFile(host_jar)
    host_index = {}
    for nm in host.namelist():
        if nm.endswith(".class"):
            try:
                host_index[nm[:-6]] = parse(host.read(nm))
            except Exception:
                continue

    def find_member(owner, name, desc, seen=None):
        """True=找到；False=确定没有；None=父类链出了 jar、无法判定。"""
        if seen is None:
            seen = set()
        if owner in seen:
            return None
        seen.add(owner)
        if owner not in host_index:
            return None
        _cname, sup, ifaces, methods, fields = host_index[owner]
        if (name, desc) in methods or (name, desc) in fields:
            return True
        soft = False
        for o in ([sup] if sup else []) + list(ifaces):
            r = find_member(o, name, desc, seen)
            if r is True:
                return True
            if r is None:
                soft = True
        return None if soft else False

    mine = zipfile.ZipFile(jar)
    missing, unknown_owners, checked = [], set(), 0
    for nm in mine.namelist():
        if not nm.endswith(".class"):
            continue
        try:
            for owner, name, desc in member_refs(mine.read(nm)):
                if not owner.startswith(HOST_PREFIX):
                    continue
                checked += 1
                r = find_member(owner, name, desc)
                if r is False:
                    missing.append((nm, owner, name, desc))
                elif r is None and owner not in host_index:
                    unknown_owners.add(owner)
        except Exception as e:
            print("跳过（解析失败）", nm, e)

    print("宿主引用核对：%d 条 | 缺失：%d" % (checked, len(missing)))
    for m in sorted(set(missing)):
        print("  缺失 %s -> %s.%s%s" % m)
    if unknown_owners:
        print("运行期 jar 里不存在的宿主类（%d 个）：" % len(unknown_owners))
        for o in sorted(unknown_owners):
            print("   ", o)
    if missing or unknown_owners:
        sys.exit(1)


if __name__ == "__main__":
    main()
