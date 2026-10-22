# -*- coding: utf-8 -*-
"""稿子生成前的护栏：磁盘上那份被人手改过、又不是这次要写的内容时，拒绝覆盖。

这些 .md 是**用户手改的工作副本**，而生成器是整份重写——只要在用户改稿期间跑一次，
他的改动就被无声盖掉了。2026/10/2 踩过两次（17:56 与 18:15 各盖掉一次《校对稿/01-职业.md》，
靠 VS Code 本地历史 `%APPDATA%\\Code\\User\\History\\<hash>\\` 才捞回来）。

用法（生成器里）：
    from draftguard import allow_write
    if not allow_write(ROOT, '校对稿/01-职业.md', text, force=force):
        print('跳过 …（这份稿子被改过，先确认再重生成）')
        continue

判定：磁盘内容 == 这次要写的 → 直接写（无变化）；
      磁盘内容 == 上次我们生成时写下的（`tools/.draftguard.json`）→ 可以写（只是 json 变了）；
      否则 = 有人在手改 → **不写**，除非显式 force。
"""
import hashlib
import io
import json
from pathlib import Path

BOOK = Path(__file__).resolve().parent / '.draftguard.json'


def _sha(data):
    if isinstance(data, str):
        data = data.encode('utf-8')
    return hashlib.sha256(data).hexdigest()


def _norm(text):
    """行尾统一成 \\n 再比——稿子在磁盘上是 CRLF，读进来不带 newline='' 会被翻译掉。"""
    return text.replace('\r\n', '\n').replace('\r', '\n')


def _load():
    if BOOK.exists():
        try:
            return json.loads(io.open(BOOK, encoding='utf-8').read())
        except ValueError:
            return {}
    return {}


def allow_write(root, name, text, force=False):
    """→ True 可写（并记下这次写的哈希）；False 表示这份稿子被人改过，别动。"""
    root = Path(root)
    target = root / name
    book = _load()
    new = _sha(_norm(text))
    disk = _sha(_norm(io.open(target, encoding='utf-8', newline='').read())) if target.exists() else ''
    if disk and disk != new and disk != book.get(name) and not force:
        return False
    book[name] = new
    io.open(BOOK, 'w', encoding='utf-8').write(
        json.dumps(book, ensure_ascii=False, indent=2, sort_keys=True) + '\n')
    return True


def recorded(name):
    return _load().get(name)
