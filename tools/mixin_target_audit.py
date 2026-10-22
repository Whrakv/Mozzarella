r"""mixin 注入目标审计：把所有 mixin 的 @Mixin 目标类与 method=/field= 成员拿到宿主 jar 里核对。

为什么需要：`injectors.defaultRequire = 0` 让「目标方法不存在」变成**静默失效**，
编译期也查不出来（编译只对着 libs 里那一版宿主）。宿主升版后目标被改名/删掉时，
功能会悄悄不生效；这个脚本把这类漂移提前列出来。

用法（在仓库根执行）：
    python -X utf8 tools/mixin_target_audit.py [运行期宿主 jar]
不传参数时自动取 发布\ 下版本号最大的 star_rail_express-*.jar。

只审计宿主包（io/wifi、org/agmas、com/exmo、net/exmo）的目标；原版/Fabric 目标跳过。

两类输出：
  * 问题   —— 宿主目标类不存在，或成员在**完全位于 jar 内**的继承链上都找不到（真漂移，退出码 1）。
  * 需确认 —— 成员不在本类里，但继承链出了 jar（例如 `releaseUsing` 继承自原版 `Item`），
             属正常写法，仅列出供人工扫一眼。

注意：注解里写的是**源码名**（如 releaseUsing），产物里会被 Loom 重映射成 method_XXXX，
所以本脚本用「class 文件里出现过这个名字」做启发式判断。参考基线：1.14.0.0-alpha.63 时
131 个 mixin、宿主目标类 45 处、成员 52 处，只有上面那类继承误报。
"""
import glob
import os
import re
import sys
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from host_ref_audit import parse  # noqa: E402  （同一个 tools 目录）

HOST_PREFIX_PATHS = ("io/wifi/", "org/agmas/", "com/exmo/", "net/exmo/")
DEFAULT_HOST_DIR = r"F:\Mozzarella\发布"
MIXIN_GLOBS = (
    "src/main/java/com/mozzarella/mixin/*.java",
    "src/client/java/com/mozzarella/client/mixin/*.java",
)
# @At 里成员名的写法：L<owner>;<name>(  —— 名字以「小写字母开头的标识符 + ( 或 :」为准，
# 这样不会把方法描述符尾巴（如 ...SRERole;ZZZZZ)V）当成成员名。
AT_TARGET = re.compile(r"L([A-Za-z0-9_/$]+);([a-z][A-Za-z0-9_$]*)(?=[(:])")


def pick_host_jar():
    cands = [c for c in glob.glob(os.path.join(DEFAULT_HOST_DIR, "star_rail_express-*.jar")) if ".bak" not in c]
    if not cands:
        sys.exit("找不到运行期宿主 jar，请显式传入参数")
    return max(cands, key=lambda p: [int(x) for x in re.findall(r"\d+", os.path.basename(p))])


def main():
    host_jar = sys.argv[1] if len(sys.argv) > 1 else pick_host_jar()
    zf = zipfile.ZipFile(host_jar)
    names = set(zf.namelist())
    info_cache = {}
    raw_cache = {}

    def info(path):
        """宿主类名 -> (父类, 接口表, 方法集, 字段集)；解析不了给 None。"""
        if path not in info_cache:
            try:
                _n, sup, ifaces, methods, fields = parse(zf.read(path + ".class"))
                info_cache[path] = (sup, ifaces, methods, fields)
            except Exception:
                info_cache[path] = None
        return info_cache[path]

    def raw(path):
        if path not in raw_cache:
            raw_cache[path] = zf.read(path + ".class")
        return raw_cache[path]

    def find_member(owner, name, seen=None):
        """-> 'yes' / 'no'（链全在 jar 内且都没有） / 'unknown'（链出了 jar）。"""
        if seen is None:
            seen = set()
        if owner in seen or owner not in names:
            return "unknown"
        seen.add(owner)
        got = info(owner)
        if got is None:
            return "unknown"
        sup, ifaces, methods, fields = got
        if any(m[0] == name for m in methods) or any(f[0] == name for f in fields):
            return "yes"
        unknown = False
        for o in ([sup] if sup else []) + list(ifaces):
            if not o:
                continue
            if o not in names:
                unknown = True
                continue
            r = find_member(o, name, seen)
            if r == "yes":
                return "yes"
            if r == "unknown":
                unknown = True
        return "unknown" if unknown else "no"

    files = sorted(f for pat in MIXIN_GLOBS for f in glob.glob(pat))
    if not files:
        sys.exit("没找到 mixin 源码，请在仓库根执行")

    problems, notes, host_targets, members = [], [], 0, 0
    for f in files:
        text = open(f, encoding="utf-8").read()
        base = os.path.basename(f)
        imports = {}
        for m in re.finditer(r"^import\s+(?:static\s+)?([A-Za-z0-9_.$]+);", text, re.M):
            fqn = m.group(1)
            imports[fqn.rsplit(".", 1)[-1]] = fqn.replace(".", "/")

        def resolve(simple):
            return simple.replace(".", "/") if "." in simple else imports.get(simple)

        targets = []
        for m in re.finditer(r"@Mixin\s*\(([^)]*)\)", text, re.S):
            arg = m.group(1)
            targets += [resolve(t) for t in re.findall(r"([A-Za-z0-9_.$]+)\.class", arg)]
            for t in re.findall(r"targets\s*=\s*\{([^}]*)\}", arg, re.S):
                targets += [x.replace(".", "/") for x in re.findall(r'"([^"]+)"', t)]
        host = [t for t in targets if t and t.startswith(HOST_PREFIX_PATHS)]

        for t in host:
            if (t + ".class") in names:
                host_targets += 1
            else:
                problems.append("%s: 宿主目标类不存在 %s" % (base, t))

        for t in host:
            if (t + ".class") not in names:
                continue
            for kind, val in re.findall(r'\b(method|field)\s*=\s*"([^"]+)"', text):
                nm = val.split(";")[0].split("(")[0]
                if not nm or nm.startswith("<"):
                    continue
                r = find_member(t, nm)
                if r == "yes" or nm.encode() in raw(t):
                    members += 1
                elif r == "unknown":
                    notes.append("%s: %s（%s=）不在 %s 本类里，但继承链出了 jar——大概率是原版/库的成员"
                                 % (base, nm, kind, t))
                else:
                    problems.append("%s: %s（%s=）在 %s 的整条继承链上都找不到" % (base, nm, kind, t))

        for lit in re.findall(r'"((?:[^"\\]|\\.)*)"', text):
            for owner, mem in AT_TARGET.findall(lit):
                if not owner.startswith(HOST_PREFIX_PATHS):
                    continue
                if (owner + ".class") not in names:
                    problems.append("%s: @At 目标类不存在 %s" % (base, owner))
                elif find_member(owner, mem) == "no":
                    problems.append("%s: @At 成员 %s 在 %s 的继承链上找不到" % (base, mem, owner))

    print("宿主:", host_jar)
    print("mixin 文件：%d 个 | 宿主目标类命中：%d | 成员命中：%d" % (len(files), host_targets, members))
    print("问题：" if problems else "未发现宿主侧漂移")
    for p in sorted(set(problems)):
        print("  " + p)
    if notes:
        print("需人工确认（继承来自 jar 外的类，通常无需处理）：")
        for n in sorted(set(notes)):
            print("  " + n)
    if problems:
        sys.exit(1)


if __name__ == "__main__":
    main()
