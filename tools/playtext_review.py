# -*- coding: utf-8 -*-
"""导出"校对稿"：把玩家可见文本按类分成几份 .md，方便通读。

与 `zh_cn-游玩文本稿.md` 的区别（用户 2026/10/2 的要求）：
  · `＄{配置项名}` → 换成它的**默认值**（`100`、`开`、`5` …），读起来才顺；
  · `＄{key:xxx}` → 换成**按键名**（右键 / G / Shift / 空格 …）；
  · `＄{snip:…}` → 换成该片段在当前档位下的正文；
  · `§` 色码去掉（颜色没变，只是这份给人读的稿子不显示）；
  · `%s`／`%1＄s` 这种运行时参数**原样保留**（用户说它短、不影响阅读）。
格式仍是 `### 键名 ｜ 用途` + 正文，所以真要改文字也能照着改，我再把占位符与色码补回去。

用法：python -X utf8 tools/playtext_review.py
"""
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from draftguard import allow_write                     # 防"覆盖用户手改的稿子"护栏（见 draftguard.py）

ROOT = Path(__file__).resolve().parent.parent
ZH = ROOT / 'src/main/resources/assets/mozzarella/lang/zh_cn.json'
CFG = ROOT / 'src/main/java/com/mozzarella/config/MozzarellaConfig.java'
OUT = ROOT / '校对稿'

KEY_DISPLAY = {
    'use': '右键', 'attack': '左键', 'sneak': 'Shift', 'sprint': '疾跑键', 'jump': '空格',
    'drop': '丢弃键', 'inventory': '背包键', 'pick': '选取键', 'forward': 'W', 'back': 'S',
    'left': 'A', 'right': 'D', 'ability': 'G', 'switch': 'Y', 'reload': 'R',
}
CODE = re.compile('\u00a7.')
TOKEN = re.compile(r'\$\{([^}]*)\}')
FILES = [
    ('01-职业.md', ('announcement.star.', 'announcement.mozzarella.', 'info.screen.', 'star.story.')),
    ('02-技能与物品.md', ('skill.mozzarella.', 'item.mozzarella.', 'itemGroup.mozzarella.',
                      'tooltip.mozzarella.')),
    ('03-游戏内提示.md', ('message.mozzarella.',)),
    ('04-界面与HUD.md', ('screen.mozzarella.', 'screen.roleintroduce', 'gui.mozzarella.',
                      'hud.mozzarella.', 'hud.sre.', 'widget.mozzarella.', 'toast.mozzarella.',
                      'title.mozzarella.')),
    ('05-其它.md', ('death_reason.mozzarella.', 'subtitles.mozzarella.', 'directive.mozzarella.',
                 'preview.mozzarella.', 'faction.mozzarella.', 'entity.mozzarella.',
                 'block.mozzarella.', 'effect.mozzarella.', 'game.win.', 'task.mozzarella.',
                 'criterion.mozzarella.', 'replay.mozzarella.', 'shop.mozzarella.',
                 'resourcepack.mozzarella.')),
]


def defaults():
    text = open(CFG, encoding='utf-8').read()
    return {m.group(1): m.group(2).strip()
            for m in re.finditer(r'public\s+(?:int|double|boolean|String)\s+(\w+)\s*=\s*([^;]+);', text)}


DEF = defaults()
DATA = json.load(open(ZH, encoding='utf-8'))


def fmt(name):
    raw = DEF.get(name)
    if raw is None:
        return None
    if raw in ('true', 'false'):
        return '开' if raw == 'true' else '关'
    if re.fullmatch(r'-?\d+\.?\d*[dDfF]?', raw):
        return ('%g' % float(raw.rstrip('dDfF')))
    return raw.strip('"')


def resolve(body, depth=0):
    """把 ${…} 换成读得懂的东西；认不出来就原样留着。"""
    if body.startswith('key:'):
        return KEY_DISPLAY.get(body[4:], body)
    if body.startswith('snip:'):
        inner = DATA.get('info.screen.mozzarella.' + body[5:].replace('nikaido_hiro_deja_vu',
                                                                      'nikaido_hiro.deja_vu.1'))
        if depth < 2 and inner:
            return CODE.sub('', TOKEN.sub(lambda m: resolve(m.group(1), depth + 1), inner))
        return body
    if body.startswith('sum:'):
        parts = body[4:].split('+')
        vals = [fmt(p.strip()) for p in parts]
        try:
            return '%g' % sum(float(v) for v in vals)
        except (TypeError, ValueError):
            return body
    if '/' in body:
        name, _, div = body.partition('/')
        v = fmt(name)
        try:
            return '%g' % (float(v) / float(div))
        except (TypeError, ValueError):
            return body
    return fmt(body) if fmt(body) is not None else body


def readable(value):
    text = value.replace('\uFF04', '$')
    text = CODE.sub('', text)
    text = TOKEN.sub(lambda m: resolve(m.group(1)), text)
    return text


def role_of(key):
    for pre in ('announcement.star.role.', 'announcement.star.goals.', 'announcement.star.win.',
                'announcement.star.lose.', 'info.screen.roleid.', 'info.screen.mozzarella.',
                'star.story.role.', 'announcement.mozzarella.', 'announcement.star.'):
        if key.startswith(pre):
            return key[len(pre):].split('.')[0]
    return ''


def order(key):
    """职业类：同一个职业聚在一起（职业名→目标→播报→完整→被引用的说明段→简介）。"""
    sub = 0
    for i, pre in enumerate(('announcement.star.role.', 'announcement.star.goals.',
                             'announcement.star.win.', 'announcement.star.lose.',
                             'announcement.star.', 'announcement.mozzarella.')):
        if key.startswith(pre):
            sub = i
            break
    if key.startswith('info.screen.roleid.'):
        sub = 7 if key.endswith('.simple') else 5
    elif key.startswith('info.screen.mozzarella.'):
        sub = 6                     # 用户 2026/10/2：被 ${snip:…} 引用的说明段紧跟完整介绍，别丢到文件最底下
    elif key.startswith('info.screen.'):
        sub = 8
    elif key.startswith('star.story.'):
        sub = 9
    role = role_of(key)
    return (roles.index(role) if role in roles else 999, sub, key)


roles = sorted({role_of(k) for k in DATA
                if k.startswith(('announcement.star.role.', 'info.screen.roleid.')) and role_of(k)})

HEAD = ('# 校对稿 · {title}\n\n'
        '> 给人通读的版本：`＄{{配置项}}` 已换成**默认值**、`＄{{key:…}}` 已换成**按键名**、`§` 色码已去掉，\n'
        '> 所以读起来就是游戏里的样子；`%s`／`%1＄s` 这类运行时参数保留。\n'
        '> **颜色与配置联动没有变**——只是这份稿子不显示它们。要在稿子上改文字就照常改，\n'
        '> 我负责把占位符与 `§` 色码按原样补回去（改「配置相关段落」时保留 `＄{{…}}` 更省事）。\n\n'
        '> 本文件 {n} 条。\n\n---\n')

def main():
    OUT.mkdir(exist_ok=True)
    used = set()
    total = 0
    for name, prefixes in FILES:
        keys = [k for k in DATA if any(k.startswith(p) for p in prefixes) and k not in used]
        used.update(keys)
        keys.sort(key=order if name.startswith('01') else (lambda k: k))
        title = name[:-3]
        body = [HEAD.format(title=title, n=len(keys))]
        for k in keys:
            body.append('### ' + k)
            body.append('')                 # 键名下面空一行（用户 2026/10/2 的排版习惯）
            body.append(readable(DATA[k]))
            body.append('')
        text = '\n'.join(body).rstrip('\n') + '\n'
        rel = (OUT.relative_to(ROOT) / name).as_posix()
        if not allow_write(ROOT, rel, text, force='--force' in sys.argv):
            print('跳过 校对稿/%s：这份稿子被手改过（可能与 json 不一致），确认后加 --force 再重生成' % name)
            continue
        (OUT / name).write_text(text, encoding='utf-8')
        total += len(keys)
        print('导出 校对稿/%s：%d 条' % (name, len(keys)))
    left = [k for k in DATA if k not in used]
    print('合计 %d 条；未收入（配置项/指令反馈/配置界面等）：%d 条' % (total, len(left)))


if __name__ == '__main__':
    main()
