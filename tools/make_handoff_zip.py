#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""打包项目交接包（把要交接的文件按白名单收进一个 zip）。

用法：
    python -X utf8 tools\\make_handoff_zip.py [输出 zip 路径]
默认输出到工程同级的 `Mozzarella-<版本>-工程包.zip`；已存在的压缩包不会覆盖。

白名单思路：**只收"接手的人需要的东西"**——
* 源码、构建脚本、gradle wrapper、许可证、项目记忆（AGENTS.md）、交接说明；
* `libs/` 只收当前版本需要的 5 个编译期依赖；
* 文档、工具脚本、中文文本工作副本、版本记录、素材源文件；
* `发布/` 只收当前版本的运行 JAR、源码 JAR 与校验信息。

排除：`.git`（历史自己找仓库要）、`.gradle`、`build`、`_archive`（旧产物留档）、旧版发布物、
`logs`，以及用户手上那个 0 字节占位文件 `Rescources/马苏里拉奶酪包.png`。

注意：本仓库有个**未跟踪**的 0 字节文件 `Rescources/马苏里拉奶酪包.png`（用户的编辑器占位），
按项目约定既不删也不提交，这里同样不打进包。
"""

import os
import json
import re
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def project_properties():
    with open(os.path.join(ROOT, "gradle.properties"), encoding="utf-8") as source:
        return dict(re.findall(r"^([a-z_]+)=(.+)$", source.read(), re.MULTILINE))

TOP_FILES = [
    "LICENSE.txt",
    "AGENTS.md",
    ".gitignore",
    "build.gradle",
    "settings.gradle",
    "gradle.properties",
    "gradlew",
    "gradlew.bat",
    "版本调整记录.md",
    "zh_cn-编辑稿.md",
    "zh_cn-新键稿.md",
    "zh_cn-游玩文本稿.md",
    "zh_cn-物品文本稿.md",
    "zh_cn-提示与HUD稿.md",
]

TREES = [
    "src",
    "docs",
    "tools",
    "校对稿",
    "gradle",
    "Rescources",
]

LIBS = [
    "star_rail_express-4.5.0.jar",
    "wathe-1.3.2.jar",
    "ratatouille-1.4.3-1.21.1.jar",
    "exposure-fabric-1.21.1-1.9.15.jar",
    "[简单的语音聊天] voicechat-fabric-1.21.1-2.6.18.jar",
]

# 用户手上的编辑器占位文件：不删、不提交、也不打包。
SKIP_NAMES = {"马苏里拉奶酪包.png"}
SKIP_SUFFIX = (".zip", ".pyc", ".pyo", ".class", ".log")


def collect():
    entries = []

    def required(path, relative):
        if not os.path.isfile(path) or os.path.getsize(path) == 0:
            raise FileNotFoundError("缺少交接必需文件或文件为空：" + relative)
        entries.append((path, relative))

    for name in TOP_FILES:
        path = os.path.join(ROOT, name)
        required(path, name)
    for name in LIBS:
        path = os.path.join(ROOT, "libs", name)
        required(path, "libs/" + name)
    for tree in TREES:
        base = os.path.join(ROOT, tree)
        if not os.path.isdir(base):
            raise FileNotFoundError("缺少交接必需目录：" + tree)
        for current, dirs, files in os.walk(base):
            dirs[:] = sorted(d for d in dirs if d not in {"__pycache__", ".gradle", "build"})
            for name in sorted(files):
                if name in SKIP_NAMES or name.endswith(SKIP_SUFFIX):
                    continue
                path = os.path.join(current, name)
                rel = os.path.relpath(path, ROOT).replace(os.sep, "/")
                entries.append((path, rel))
    # 交接说明额外放一份在包根目录（方便接手的人第一眼看到）
    readme = os.path.join(ROOT, "docs", "接手必读.md")
    required(readme, "接手必读.md")
    properties = project_properties()
    version = properties["mod_version"].strip()
    base_name = properties["archives_base_name"].strip()
    for name in (f"{base_name}-{version}.jar", f"{base_name}-{version}-sources.jar",
                 f"{version}-校验信息.json"):
        required(os.path.join(ROOT, "发布", name), "发布/" + name)
    # 版本不匹配时停止，避免把旧 JAR 配上新源码交接。
    with zipfile.ZipFile(os.path.join(ROOT, "发布", f"{base_name}-{version}.jar")) as release:
        actual = json.loads(release.read("fabric.mod.json"))["version"]
        if actual != version:
            raise ValueError(f"运行 JAR 版本 {actual} 与工程版本 {version} 不一致")
    return sorted(entries, key=lambda entry: entry[1])


def main():
    version = project_properties()["mod_version"].strip()
    default_out = os.path.join(os.path.dirname(ROOT), f"Mozzarella-{version}-工程包.zip")
    out = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else default_out)
    if os.path.exists(out):
        raise FileExistsError("不会覆盖已有压缩包，请指定新文件名：" + out)
    entries = collect()
    total = sum(os.path.getsize(src) for src, _ in entries)
    print("待打包 %d 个文件，原始大小 %.1f MB" % (len(entries), total / 1e6))
    with zipfile.ZipFile(out, "x", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as archive:
        for src, rel in entries:
            archive.write(src, rel)
    size = os.path.getsize(out)
    print("输出：%s（%.1f MB，压缩后约为原始的 %.0f%%）" % (out, size / 1e6, size * 100.0 / max(total, 1)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
