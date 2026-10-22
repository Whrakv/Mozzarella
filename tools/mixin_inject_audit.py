#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""mixin_inject_audit.py —— 注入签名核对（2026/10/3 那次启动即崩之后补的工具）。

背景：`mixin_target_audit.py` 只核"方法/字段**名字**在不在宿主里"，核不出**签名**错。
用户 2026/10/3 的崩溃（beta.5 一启动就 BootstrapMethodError，看着像跟本模组无关）真身是：

    @Mixin(PlayerTeam.class)                                     // 目标类没错
    private static void h(PlayerTeam team, Component name, CallbackInfoReturnable<MutableComponent> cir)
                         ^^^^^^^^^^ 应为 Team（父类）——原版签名是
                                     static MutableComponent formatNameForTeam(Team, Component)

Mixin 对回调签名是**逐字符严格比对**的，于是 APPLY 阶段抛
`InvalidInjectionException: … Expected (class_270, …) but found (class_268, …)`，
**不是"注入失效"而是崩游戏**。这个工具就是把这条核对自动化。

它做四件事（都基于**构建产物**里的注解 + 运行期类路径）：

  1. `@Inject`   ：目标方法解析出来后，按 Mixin 的规则算出**应有的回调签名**
                   （静态目标不带 this；返回非 void 用 CallbackInfoReturnable），与产物里的实际签名比对。
  2. `@Redirect` ：核对被重定向的调用确实存在，且回调参数/返回类型与那条调用对得上。
  3. `@Overwrite`：核对手写方法名+签名在目标类里确实存在。
  4. `@Shadow`   ：核对手影的字段/方法在目标类（含父类/接口链）里确实存在——
                   @Shadow 缺失属于 **APPLY 硬失败**，同样会崩（1.13.2.7 踩过）。

另外对所有注入注解的 `method = "名字(签名)"` 一并核对**带签名的那种写法**是否存在
（旧的核对只看名字，于是 `method = "method_57728(Lnet/minecraft/class_332;F)V"`
这种"名字对、签名过时"的死注入一直没人发现）。

用法：
    python -X utf8 tools/mixin_inject_audit.py [构建产物.jar]

退出码：发现 ERROR 级问题时返回 1。
"""

import glob
import os
import re
import struct
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)

MIXIN_PKG = "org/spongepowered/asm/mixin/"
CALLBACK = {
    "Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;": "void",
    "Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;": "return",
}

INJECTORS_METHOD_ONLY = (
    "ModifyVariable",
    "ModifyArg",
    "ModifyArgs",
    "ModifyConstant",
    "ModifyExpressionValue",
    "ModifyReturnValue",
    "WrapOperation",
    "WrapWithCondition",
)


# --------------------------------------------------------------------------- 类文件解析
class Reader:
    def __init__(self, data):
        self.b = data
        self.i = 0

    def u1(self):
        v = self.b[self.i]
        self.i += 1
        return v

    def u2(self):
        v = struct.unpack_from(">H", self.b, self.i)[0]
        self.i += 2
        return v

    def u4(self):
        v = struct.unpack_from(">I", self.b, self.i)[0]
        self.i += 4
        return v

    def take(self, n):
        v = self.b[self.i:self.i + n]
        self.i += n
        return v


def _parse_cp(r):
    count = r.u2()
    cp = [None] * count
    i = 1
    while i < count:
        tag = r.u1()
        if tag == 1:
            cp[i] = ("Utf8", r.take(r.u2()).decode("utf-8", "replace"))
        elif tag in (3, 4):
            cp[i] = ("Num", r.u4())
        elif tag in (5, 6):
            cp[i] = ("Wide", r.take(8))
            i += 1
        elif tag in (7, 8, 16, 19, 20):
            cp[i] = ("Ref", r.u2())
        elif tag in (9, 10, 11, 12, 17, 18):
            cp[i] = ("Pair", r.u2(), r.u2())
        elif tag == 15:
            cp[i] = ("MH", r.u1(), r.u2())
        else:
            raise ValueError("未知常量池 tag %d" % tag)
        i += 1
    return cp


def _utf8(cp, idx):
    e = cp[idx]
    return e[1] if e and e[0] == "Utf8" else None


def _class_name(cp, idx):
    e = cp[idx]
    if not e or e[0] != "Ref":
        return None
    return _utf8(cp, e[1])


def _element(r, cp):
    tag = chr(r.u1())
    if tag == "s":
        return _utf8(cp, r.u2())
    if tag in "BCDFIJSZ":
        return r.u2()
    if tag == "e":
        return ("enum", _utf8(cp, r.u2()), _utf8(cp, r.u2()))
    if tag == "c":
        return ("class", _utf8(cp, r.u2()))
    if tag == "@":
        return _annotation(r, cp)
    if tag == "[":
        return [_element(r, cp) for _ in range(r.u2())]
    raise ValueError("未知注解元素 tag %r" % tag)


def _annotation(r, cp):
    type_name = _utf8(cp, r.u2())
    values = {}
    for _ in range(r.u2()):
        name = _utf8(cp, r.u2())
        values[name] = _element(r, cp)
    return {"type": type_name, "values": values}


def _annotations(r, cp):
    return [_annotation(r, cp) for _ in range(r.u2())]


# ⚠️ Mixin 的注解是 RetentionPolicy.CLASS（@Mixin / @Inject / @Shadow 全在
# RuntimeInvisibleAnnotations 里），只读 Visible 那份会一个都扫不到——这里两份都读。
ANN_ATTRS = ("RuntimeVisibleAnnotations", "RuntimeInvisibleAnnotations")


def _read_anns(r, cp):
    """把当前 attributes 表读一遍，返回其中的注解（其余属性跳过）。"""
    anns = []
    for _ in range(r.u2()):
        aname = _utf8(cp, r.u2())
        body = r.take(r.u4())
        if aname in ANN_ATTRS:
            anns.extend(_annotations(Reader(body), cp))
    return anns


def _skip_attributes(r, cp):
    for _ in range(r.u2()):
        r.u2()          # name
        r.take(r.u4())  # body


def parse_class(data):
    r = Reader(data)
    if r.u4() != 0xCAFEBABE:
        raise ValueError("不是 class 文件")
    r.u2()
    r.u2()
    cp = _parse_cp(r)
    access = r.u2()
    this = _class_name(cp, r.u2())
    sup = _class_name(cp, r.u2())
    ifaces = [_class_name(cp, r.u2()) for _ in range(r.u2())]

    fields = []
    for _ in range(r.u2()):
        facc = r.u2()
        name = _utf8(cp, r.u2())
        desc = _utf8(cp, r.u2())
        anns = _read_anns(r, cp)
        fields.append({"name": name, "desc": desc, "access": facc, "annotations": anns})

    methods = []
    for _ in range(r.u2()):
        macc = r.u2()
        name = _utf8(cp, r.u2())
        desc = _utf8(cp, r.u2())
        anns = _read_anns(r, cp)
        methods.append({"name": name, "desc": desc, "access": macc, "annotations": anns})

    class_anns = _read_anns(r, cp)

    return {
        "name": this,
        "super": sup,
        "interfaces": ifaces,
        "access": access,
        "fields": fields,
        "methods": methods,
        "annotations": class_anns,
    }


ACC_STATIC = 0x0008


def is_static(access):
    return bool(access & ACC_STATIC)


def simple_name(internal):
    return internal.rsplit("/", 1)[-1]


def parse_desc(desc):
    """'(Lx;I)V' -> (['Lx;','I'], 'V')"""
    i = 1
    params = []
    while desc[i] != ")":
        j = i
        while desc[j] == "[":
            j += 1
        if desc[j] == "L":
            j = desc.index(";", j) + 1
        else:
            j += 1
        params.append(desc[i:j])
        i = j
    return params, desc[i + 1:]


# --------------------------------------------------------------------------- 类路径
class ClassPath:
    def __init__(self, jars):
        self.jars = [(os.path.basename(p), zipfile.ZipFile(p)) for p in jars if os.path.isfile(p)]
        self.cache = {}

    def load(self, internal):
        if internal in self.cache:
            return self.cache[internal]
        cls = None
        for _, z in self.jars:
            try:
                cls = parse_class(z.read(internal + ".class"))
                break
            except KeyError:
                continue
            except Exception:
                continue
        self.cache[internal] = cls
        return cls

    def ancestors(self, internal):
        """自己 + 全部父类/接口（广度优先，去环）。"""
        seen, order, queue = set(), [], [internal]
        while queue:
            cur = queue.pop(0)
            if cur in seen or cur is None:
                continue
            seen.add(cur)
            order.append(cur)
            cls = self.load(cur)
            if not cls:
                continue
            for nxt in [cls["super"]] + list(cls["interfaces"]):
                if nxt and nxt not in seen:
                    queue.append(nxt)
        return order

    def find_method(self, owner, name, desc=None):
        for cls_name in self.ancestors(owner):
            cls = self.load(cls_name)
            if not cls:
                continue
            for m in cls["methods"]:
                if m["name"] == name and (desc is None or m["desc"] == desc):
                    return cls_name, m
        return None, None

    def find_methods(self, owner, name, desc=None):
        """同名方法可能有多个重载：全给出来，让调用方按签名挑对的那个。"""
        out = []
        for cls_name in self.ancestors(owner):
            cls = self.load(cls_name)
            if not cls:
                continue
            for m in cls["methods"]:
                if m["name"] == name and (desc is None or m["desc"] == desc):
                    out.append((cls_name, m))
        return out

    def find_field(self, owner, name, desc=None):
        for cls_name in self.ancestors(owner):
            cls = self.load(cls_name)
            if not cls:
                continue
            for f in cls["fields"]:
                if f["name"] == name and (desc is None or f["desc"] == desc):
                    return cls_name, f
        return None, None

    def is_subtype_of(self, candidate, target):
        """candidate 是不是 target（含自身）。"""
        if candidate is None or target is None:
            return False
        return target in self.ancestors(candidate)


# --------------------------------------------------------------------------- 核对
def split_member_ref(ref):
    """'Lnet/minecraft/class_766;method_3317(Lnet/minecraft/class_332;IIFF)V'
    -> ('net/minecraft/class_766', 'method_3317', '(Lnet/minecraft/class_332;IIFF)V')"""
    if not ref or not ref.startswith("L") or ";" not in ref:
        return None, None, None
    owner, rest = ref[1:].split(";", 1)
    if "(" not in rest:
        return owner, rest, None
    name = rest[:rest.index("(")]
    return owner, name, rest[rest.index("("):]


def injector_name(ann_type):
    if not ann_type or not ann_type.startswith("L"):
        return None
    return ann_type[1:-1].rsplit("/", 1)[-1]


def method_elements(values):
    m = values.get("method")
    if m is None:
        return []
    if isinstance(m, str):
        return [m]
    if isinstance(m, list):
        return [x for x in m if isinstance(x, str)]
    return []


def audit(jar_path, cp_jars):
    cp = ClassPath([jar_path] + cp_jars)
    z = zipfile.ZipFile(jar_path)
    problems = []
    checked = {"inject": 0, "redirect": 0, "overwrite": 0, "shadow": 0, "member": 0}
    skipped = {}

    for entry in sorted(z.namelist()):
        if not entry.endswith(".class") or "$" in entry:
            continue
        try:
            cls = parse_class(z.read(entry))
        except Exception:
            continue
        mixin_ann = None
        for a in cls["annotations"]:
            if a["type"] in ("Lorg/spongepowered/asm/mixin/Mixin;",):
                mixin_ann = a
                break
        if not mixin_ann:
            continue

        targets = []
        vals = mixin_ann["values"]
        for v in (vals.get("value") or []):
            if isinstance(v, tuple) and v[0] == "class":
                targets.append(v[1][1:-1] if v[1].endswith(";") else v[1])
        for v in (vals.get("targets") or []):
            if isinstance(v, str):
                targets.append(v.replace(".", "/"))
        if not targets:
            continue
        target = targets[0]

        where = "%s [%s]" % (simple_name(cls["name"]), simple_name(target))
        # 目标类不在类路径里（EMF / SRE-lib 这类没进 libs 的第三方 mod）——核不了，如实跳过。
        if cp.load(target) is None:
            skipped["目标类不在类路径里：%s" % simple_name(target)] = \
                skipped.get("目标类不在类路径里：%s" % simple_name(target), 0) + 1
            continue

        for m in cls["methods"]:
            for a in m["annotations"]:
                kind = injector_name(a["type"])
                values = a["values"]

                # 1) 所有注入类注解：method="名字(签名)" 的签名也要存在
                for raw in method_elements(values):
                    if "(" in raw:
                        name = raw[:raw.index("(")]
                        desc = raw[raw.index("("):]
                        owner, _ = cp.find_method(target, name, desc)
                        checked["member"] += 1
                        if owner is None:
                            problems.append(("ERROR", where,
                                             "%s 的 method=%s 在目标类（含父类链）里找不到"
                                             "——名字对、签名过时的话注入会静默失效或直接崩"
                                             % (m["name"], raw)))

                if kind == "Inject":
                    checked["inject"] += 1
                    if values.get("locals") is not None:
                        skipped["Inject(captureLocals)"] = skipped.get("Inject(captureLocals)", 0) + 1
                        continue
                    raws = method_elements(values) or [None]
                    if len(raws) != 1:
                        skipped["Inject(多目标)"] = skipped.get("Inject(多目标)", 0) + 1
                        continue
                    raw = raws[0]
                    if raw is None:
                        problems.append(("ERROR", where, "@Inject 没写 method"))
                        continue
                    if "(" in raw:
                        cands = cp.find_methods(target, raw[:raw.index("(")], raw[raw.index("("):])
                    else:
                        cands = cp.find_methods(target, raw)
                    if not cands:
                        problems.append(("ERROR", where, "@Inject 目标方法 %s 找不到" % raw))
                        continue
                    # ⚠️ 规则来自 Mixin 源码 CallbackInjector.Callback#checkDescriptor：
                    #   ① 回调 = 目标参数 + CallbackInfo（返回 void）——逐类型**严格相等**
                    #      （不相等就得在参数上挂 @Coerce，没有"父类也行"这种宽松）；
                    #   ② 或者回调只写一个 CallbackInfo（Mixin 的 "simple callback descriptor"，
                    #      此时 captureArgs=false，回调拿不到目标参数）；
                    #   ③ 目标与回调的 static 与否**不要求一致**（Mixin 两种都支持）。
                    # 2026/10/3 的崩溃正是 ①：写成 PlayerTeam 而目标是 Team，同类名不等 → APPLY 抛异常。
                    got_params, got_ret = parse_desc(m["desc"])
                    ok = False
                    detail = []
                    for _, tgt in cands:
                        params, ret = parse_desc(tgt["desc"])
                        ci = ("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;"
                              if ret != "V"
                              else "Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;")
                        detail.append(params + [ci])
                        if got_ret != "V":
                            continue
                        if got_params == params + [ci] or got_params == [ci]:
                            ok = True
                            break
                    if not ok:
                        problems.append(("ERROR", where,
                                         "%s 的回调签名不对：\n            实际 %s\n            应为 %s\n"
                                         "            （或只写一个 CallbackInfo；参数类型必须逐字相等，"
                                         "除非挂 @Coerce）"
                                         % (m["name"], m["desc"],
                                            " 或 ".join("(%s)V" % "".join(d) for d in detail[:3]))))
                    continue

                if kind == "Redirect":
                    checked["redirect"] += 1
                    at = values.get("at")
                    if not isinstance(at, dict):
                        skipped["Redirect(无 at)"] = skipped.get("Redirect(无 at)", 0) + 1
                        continue
                    at_target = at["values"].get("target")
                    at_value = at["values"].get("value")
                    if isinstance(at_value, tuple) and at_value[0] == "enum":
                        at_value = at_value[2]        # 老写法把 At 写成枚举时也认
                    if not isinstance(at_target, str):
                        skipped["Redirect(at 无 target)"] = skipped.get("Redirect(at 无 target)", 0) + 1
                        continue
                    owner, name, desc = split_member_ref(at_target)
                    if owner is None:
                        skipped["Redirect(at target 形状不认识)"] = \
                            skipped.get("Redirect(at target 形状不认识)", 0) + 1
                        continue
                    if name == "<init>":
                        skipped["Redirect(构造器)"] = skipped.get("Redirect(构造器)", 0) + 1
                        continue
                    got_params, got_ret = parse_desc(m["desc"])
                    if at_value == "FIELD":
                        if cp.load(owner) is None:
                            skipped["Redirect(字段属主不在类路径里)"] = \
                                skipped.get("Redirect(字段属主不在类路径里)", 0) + 1
                            continue
                        found_owner, fld = cp.find_field(owner, name, desc)
                        if fld is None:
                            problems.append(("ERROR", where,
                                             "%s：重定向的字段 %s 找不到" % (m["name"], at_target)))
                            continue
                        if got_ret != fld["desc"]:
                            problems.append(("ERROR", where,
                                             "%s：重定向字段 %s 的回调返回类型应是 %s，实际 %s"
                                             % (m["name"], name, fld["desc"], got_ret)))
                        continue
                    if cp.load(owner) is None:
                        skipped["Redirect(被调用方不在类路径里，例如 Fabric API)"] = \
                            skipped.get("Redirect(被调用方不在类路径里，例如 Fabric API)", 0) + 1
                        continue
                    found_owner, tgt = cp.find_method(owner, name, desc)
                    if tgt is None:
                        problems.append(("ERROR", where,
                                         "%s：@Redirect 的被调用方法 %s 找不到（宿主/原版改签名了？）"
                                         % (m["name"], at_target)))
                        continue
                    cparams, cret = parse_desc(tgt["desc"])
                    head = ([] if is_static(tgt["access"]) else ["L" + owner + ";"]) + cparams
                    if got_ret != cret:
                        problems.append(("ERROR", where,
                                         "%s：重定向 %s 的回调返回类型应是 %s，实际 %s"
                                         % (m["name"], name, cret, got_ret)))
                    elif got_params[:len(head)] != head:
                        problems.append(("ERROR", where,
                                         "%s 的重定向回调参数不对：\n            实际 %s\n            "
                                         "应以 (%s) 开头（其后可再接所在方法的参数）"
                                         % (m["name"], m["desc"], "".join(head))))
                    continue

                if kind == "Overwrite":
                    checked["overwrite"] += 1
                    owner, tgt = cp.find_method(target, m["name"], m["desc"])
                    if tgt is None:
                        problems.append(("ERROR", where,
                                         "%s：@Overwrite 的方法在目标类里没有同签名的原方法" % m["name"]))
                    continue

                if kind in INJECTORS_METHOD_ONLY:
                    skipped[kind] = skipped.get(kind, 0) + 1
                    continue

            if any(injector_name(a["type"]) == "Shadow" for a in m["annotations"]):
                checked["shadow"] += 1
                owner, tgt = cp.find_method(target, m["name"], m["desc"])
                if tgt is None:
                    problems.append(("ERROR", where,
                                     "@Shadow 方法 %s%s 在目标类链里不存在（APPLY 硬失败）" % (m["name"], m["desc"])))

        for f in cls["fields"]:
            if any(injector_name(a["type"]) == "Shadow" for a in f["annotations"]):
                checked["shadow"] += 1
                owner, tgt = cp.find_field(target, f["name"], f["desc"])
                if tgt is None:
                    problems.append(("ERROR", where,
                                     "@Shadow 字段 %s %s 在目标类链里不存在（APPLY 硬失败）" % (f["name"], f["desc"])))

    return problems, checked, skipped


def find_intermediary_jar(mc_version):
    """原版（net/minecraft）在**产物里用的是 intermediary 名**，所以核对得拿 Loom 缓存里
    那份 `minecraft-merged-intermediary-<mc>-*.jar`——它和运行期看到的名字是同一套。"""
    explicit = os.path.join(ROOT, "libs", "minecraft-intermediary.jar")
    if os.path.isfile(explicit):
        return explicit
    import glob
    base = os.path.join(os.path.expanduser("~"), ".gradle", "caches", "fabric-loom",
                        "minecraftMaven", "net", "minecraft", "minecraft-merged-intermediary")
    pats = [os.path.join(base, "%s-*" % mc_version, "minecraft-merged-intermediary-*.jar"),
            os.path.join(base, "*%s*" % mc_version, "minecraft-merged-intermediary-*.jar")]
    for pat in pats:
        hits = sorted(glob.glob(pat))
        if hits:
            return hits[-1]
    return None


def gradle_property(name, default=""):
    path = os.path.join(ROOT, "gradle.properties")
    if not os.path.isfile(path):
        return default
    with open(path, "r", encoding="utf-8") as fh:
        for line in fh:
            line = line.strip()
            if line.startswith(name + "="):
                return line.split("=", 1)[1].strip()
    return default


def main():
    jar = sys.argv[1] if len(sys.argv) > 1 else None
    if jar is None:
        libs = os.path.join(ROOT, "build", "libs")
        cands = [f for f in os.listdir(libs)
                 if f.endswith(".jar") and not f.endswith("-sources.jar")] if os.path.isdir(libs) else []
        if not cands:
            print("找不到构建产物，请显式给一个 jar 路径。")
            return 2
        jar = os.path.join(libs, sorted(cands)[-1])
    jar = os.path.abspath(jar)

    # 宿主 jar：与 host_ref_audit / mixin_target_audit 同一口径 —— 取 发布\ 下版本号最大的那个，
    # 不再写死版本号（换宿主时这条写死过，会拿旧宿主核对、漏掉真实漂移）。
    host_dir = os.path.join(ROOT, "发布")
    host_cands = [f for f in glob.glob(os.path.join(host_dir, "star_rail_express-*.jar"))
                  if ".bak" not in f]
    if not host_cands:
        host_cands = [f for f in glob.glob(os.path.join(ROOT, "libs", "star_rail_express-*.jar"))
                      if ".bak" not in f]
    if not host_cands:
        print("找不到宿主 jar（发布\\star_rail_express-*.jar）。")
        return 2
    host = max(host_cands, key=lambda p: [int(x) if x.isdigit() else x
                                          for x in re.split(r"[.\-]", os.path.basename(p))])
    mc = find_intermediary_jar(gradle_property("minecraft_version", "1.21.1"))

    cp_jars = [host]
    if mc:
        cp_jars.append(mc)
        print("原版核对用: %s" % mc)
    else:
        print("⚠️ 没找到 Loom 缓存里的 intermediary 原版 jar —— 原版（net/minecraft）目标这次不核对。")
    print("宿主核对用: %s" % host)
    print("产物: %s" % jar)

    problems, checked, skipped = audit(jar, cp_jars)

    print("核对数：@Inject %d / @Redirect %d / @Overwrite %d / @Shadow %d / method= 带签名 %d"
          % (checked["inject"], checked["redirect"], checked["overwrite"],
             checked["shadow"], checked["member"]))
    if skipped:
        print("未做签名核对（需要更深的字节码分析）：" +
              "、".join("%s %d 处" % (k, v) for k, v in sorted(skipped.items())))

    errors = [p for p in problems if p[0] == "ERROR"]
    if not problems:
        print("未发现注入签名问题。")
        return 0
    print("")
    for level, where, msg in problems:
        print("%s %s\n    %s" % (level, where, msg))
    print("")
    print("共 %d 处问题。" % len(errors))
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
