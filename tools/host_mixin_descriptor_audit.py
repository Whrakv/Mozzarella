#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""宿主 mixin 的「显式描述符」审计（换宿主大版本后必跑）。

背景（2026/10/16 踩到的真实崩服）：宿主 4.5 的源码里，`CommandBlockRolePoolMixin` 把
`@Inject(method = "getAllRoles(IIIILorg/...;)Ljava/util/List;")` 写在**四个** int 上，
而同一个源码里的 `SREMurderGameMode#getAllRoles` 开头是**五个** int —— 描述符对不上，
Mixin 在 APPLY 阶段直接抛 `InvalidInjectionException: could not find any targets matching …`，
`SREMurderGameMode` 一被加载（进游戏第一屏）就崩。这类"宿主自己写错描述符"的问题：

* 编译期查不出来（注解字符串只是字符串）；
* 我们自己的三个审计工具都不看宿主源码里的 mixin；
* 症状是"进游戏就崩"，且崩溃栈指向宿主，很容易误判成我们的锅。

所以这个脚本把宿主源码里所有 mixin 的 `method = "名字(描述符)返回值"` 与
`@At(target = "L包名/类;名字(描述符)返回值")` 抽出来，逐条到**运行期宿主 jar** 里核对。

只做"能被静态核对"的部分：
* 目标类解析得出来（`.class` / `"包.类"` / 靠 import 或同包解析）；
* 描述符里**不含 `net/minecraft/`**（含的话是 MC 的 mojmap 名字，jar 里是 intermediary，
  要映射才能核，直接跳过并计数——MC 目标由 Loom 在 remapJar 阶段统一改，不归这个脚本管）。

用法：
    python -X utf8 tools\\host_mixin_descriptor_audit.py [宿主源码根] [宿主 jar]
默认：源码根 `F:\\Mozzarella\\StarRailExpress-master-NEW`，jar 自动取 `发布\\` 下版本号最大的
`star_rail_express-*.jar`。发现对不上的条目时退出码 1。
"""

import glob
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_SRC = r"F:\Mozzarella\StarRailExpress-master-NEW"
HOST_DIR = os.path.join(os.path.dirname(ROOT), "发布")

HOST_PREFIXES = ("io.wifi", "org.agmas", "net.exmo", "com.exmo")

IMPORT_RE = re.compile(r"^\s*import\s+(?:static\s+)?([\w.$]+)\s*;", re.M)
PACKAGE_RE = re.compile(r"^\s*package\s+([\w.]+)\s*;", re.M)
MIXIN_RE = re.compile(r"@Mixin\s*\(")
CLASS_LITERAL_RE = re.compile(r"([\w.]+)\.class")
STRING_TARGET_RE = re.compile(r'targets\s*=\s*"([\w.$]+)"')
# 名字(描述符)返回值 —— 描述符里不含引号，返回值可能是 V / L…; / […
DESCRIPTOR_RE = re.compile(r'"([A-Za-z_$<>\w$]+)\(([^"()]*)\)([^"\s]+)"')
# @At(target = "L包/类;名字(描述符)返回值")
AT_TARGET_RE = re.compile(r'target\s*=\s*"?(L[\w/$]+);([A-Za-z_$<>\w$]+)\(([^"()]*)\)([^"\s]+)"?')


def javap_descriptors(jar, fqn, cache):
    """{方法名+描述符} —— javap 拿不到（类不存在 / 不是类）时返回 None。"""
    if fqn in cache:
        return cache[fqn]
    java_home = os.environ.get("JAVA_HOME")
    javap = os.path.join(java_home, "bin", "javap.exe") if java_home else "javap"
    try:
        out = subprocess.run([javap, "-p", "-s", "-cp", jar, fqn],
                             capture_output=True, text=True, errors="replace")
    except OSError:
        cache[fqn] = None
        return None
    if out.returncode != 0 or "descriptor:" not in out.stdout:
        cache[fqn] = None
        return None
    members = set()
    lines = out.stdout.splitlines()
    for index, line in enumerate(lines):
        stripped = line.strip()
        if not stripped.startswith("descriptor:"):
            continue
        descriptor = stripped.split("descriptor:", 1)[1].strip()
        # javap 的长声明会折行（折行部分顶格），所以往回找到**缩进两格**那一行作为声明开头，
        # 再把整块拼起来取"紧挨着左括号"的那个名字——按最后一行取名字会把参数类型当名字。
        start = None
        for back in range(index - 1, max(-1, index - 8), -1):
            candidate = lines[back]
            if not candidate.strip() or candidate.strip().startswith("descriptor:"):
                continue
            if re.match(r"^\s{2}\S", candidate):
                start = back
                break
        if start is None:
            continue
        block = " ".join(part.strip() for part in lines[start:index])
        names = re.findall(r"([A-Za-z_$][\w$]*)\s*\(", block)
        if not names:
            continue
        members.add(names[-1] + descriptor)
    cache[fqn] = members
    return members


def resolve(simple, imports, package):
    if "." in simple:
        return simple
    if simple in imports:
        return imports[simple]
    return (package + "." + simple) if package else simple


def scan_file(path, jar, cache, report):
    with open(path, encoding="utf-8", errors="replace") as fh:
        text = fh.read()
    if "@Mixin" not in text:
        return 0, 0
    package_match = PACKAGE_RE.search(text)
    package = package_match.group(1) if package_match else ""
    imports = {}
    for full in IMPORT_RE.findall(text):
        imports[full.split(".")[-1]] = full

    head = text[:MIXIN_RE.search(text).start() + 400] if MIXIN_RE.search(text) else text
    targets = []
    for simple in CLASS_LITERAL_RE.findall(head):
        targets.append(resolve(simple, imports, package))
    for literal in STRING_TARGET_RE.findall(head):
        targets.append(literal.replace("/", "."))
    targets = [t for t in targets if t and not t.startswith("java.")]

    checked = skipped = 0
    entries = []
    for name, args, ret in DESCRIPTOR_RE.findall(text):
        entries.append(("method=", name, args + ")" + ret))
    for owner, name, args, ret in AT_TARGET_RE.findall(text):
        entries.append(("@At target " + owner.replace("/", "."), name, args + ")" + ret))

    for label, name, descriptor in entries:
        full_descriptor = "(" + descriptor
        # 含 MC 自己那两套包名的一律跳过：源码里写的是 mojmap（net/minecraft、com/mojang），
        # jar 里是 intermediary，要映射表才能核；这部分由 Loom 在 remapJar 统一改，不归本脚本管。
        if "net/minecraft/" in descriptor or "com/mojang/" in descriptor:
            skipped += 1
            continue
        candidates = targets if label == "method=" else [label.split(" ")[-1]]
        if not candidates:
            skipped += 1
            continue
        for owner in candidates:
            if not owner.startswith(HOST_PREFIXES):
                skipped += 1
                continue
            members = javap_descriptors(jar, owner, cache)
            if members is None:
                report.append(("类不在 jar 里", path, owner, name, full_descriptor))
                continue
            if name + full_descriptor not in members:
                near = sorted(m for m in members if m.startswith(name + "("))
                report.append(("描述符对不上", path, owner, name, full_descriptor))
                if near:
                    report.append(("    同名的其它重载", path, owner, name, near[0]))
            checked += 1
    return checked, skipped


def main():
    src = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_SRC
    if len(sys.argv) > 2:
        jar = sys.argv[2]
    else:
        candidates = [c for c in glob.glob(os.path.join(HOST_DIR, "star_rail_express-*.jar"))
                      if ".bak" not in c]
        if not candidates:
            print("找不到宿主 jar（发布\\star_rail_express-*.jar）")
            return 2
        jar = max(candidates, key=lambda p: [int(x) for x in re.findall(r"\d+", os.path.basename(p))])

    print("宿主源码:", src)
    print("宿主 jar :", jar)
    java_files = glob.glob(os.path.join(src, "src", "**", "*.java"), recursive=True)
    checked = skipped = 0
    report = []
    cache = {}
    for path in java_files:
        c, s = scan_file(path, jar, cache, report)
        checked += c
        skipped += s

    print("mixin 显式描述符：核对 %d 条 | 跳过 %d 条（MC 类型 / 目标非宿主类 / 无描述符）"
          % (checked, skipped))
    if not report:
        print("未发现描述符对不上的宿主 mixin。")
        return 0
    print("发现 %d 条问题：" % len(report))
    for kind, path, owner, name, descriptor in report:
        rel = os.path.relpath(path, src) if kind != "    同名的其它重载" else path
        print("  [%s] %s" % (kind, rel))
        print("     目标 %s#%s%s" % (owner, name, descriptor))
    return 1


if __name__ == "__main__":
    sys.exit(main())
