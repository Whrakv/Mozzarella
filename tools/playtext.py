# -*- coding: utf-8 -*-
"""游玩文本稿（玩家游玩时看得见的那些键）的生成 / 校验 / 回写。

为什么单独做一份：`zh_cn-编辑稿.md` 是全部 1751 个键，其中 873 个是技术性的
（配置项名与 tooltip `text.autoconfig.*`、指令反馈 `commands.mozzarella.*`、配置界面 `config.mozzarella.*`）。
用户 2026/10/2 开服前只来得及改"玩家看得见"的那部分，所以这里把 878 个键单独切出来。

用法（仓库根执行）：
    python -X utf8 tools/playtext.py gen     # 生成 zh_cn-游玩文本稿.md
    python -X utf8 tools/playtext.py check   # 只校验：解析稿子、报改了哪些键，不写盘
    python -X utf8 tools/playtext.py apply   # 把稿子里的值写回 zh_cn.json

稿子格式（与 `zh_cn-新键稿.md` 同款，只有一处不同）：
    ### 键名 ｜ 用途备注      ← 键名后面的备注只是给人看的，解析时忽略
    ……这个键的值，可以多行……

★ `$` 一律写成全角 `＄`（Markdown 会把半角 `$` 当公式起始符，渲染成怪字体）。
  回写时自动把 `＄` 换回 `$`，所以稿子里看到什么样子都不影响最终 json。
"""

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))
from draftguard import allow_write                     # 防"覆盖用户手改的稿子"护栏（见 draftguard.py）
ZH = ROOT / 'src/main/resources/assets/mozzarella/lang/zh_cn.json'
SHEET = ROOT / 'zh_cn-游玩文本稿.md'
HEADER = ROOT / 'tools/playtext_header.md'

# —— 收进来的组（玩家游玩时看得见）——
INCLUDE = (
    'announcement.star.',
    'announcement.mozzarella.',
    'star.story.',
    'info.screen.',
    'skill.mozzarella.',
    'item.mozzarella.',
    'hud.mozzarella.',
    'hud.sre.',
    'widget.mozzarella.',
    'message.mozzarella.',
    'screen.mozzarella.',
    'screen.roleintroduce',
    'death_reason.mozzarella.',
    'subtitles.mozzarella.',
    'directive.mozzarella.',
    'preview.mozzarella.',
    'faction.mozzarella.',
    'entity.mozzarella.',
    'block.mozzarella.',
    'effect.mozzarella.',
    'title.mozzarella.',
    'gui.mozzarella.',
    'game.win.',
    'toast.mozzarella.',
    'tooltip.mozzarella.',
    'itemGroup.mozzarella.',
    'resourcepack.mozzarella.',
    'task.mozzarella.',
    'criterion.mozzarella.',
    'replay.mozzarella.',
    'shop.mozzarella.',
)

# —— 不收的组（技术性，本轮不动）——
EXCLUDE = (
    'text.autoconfig.',
    'commands.mozzarella.',
    'config.mozzarella.',
)

# 组的先后＝稿子里的先后（把同一类放在一起，读起来才像分类）
GROUP_ORDER = list(INCLUDE)

# 单独抽出来的两类（用户 2026/10/2：物品描述他自己统一改；快捷栏等提示也他自己改）
FILTERS = {
    'items': ('物品', ('item.mozzarella.', 'itemGroup.mozzarella.', 'tooltip.mozzarella.'),
              'zh_cn-物品文本稿.md', 'tools/playtext_items_header.md'),
    'hud': ('提示与 HUD', ('hud.mozzarella.', 'hud.sre.', 'widget.mozzarella.',
                        'toast.mozzarella.', 'title.mozzarella.', 'gui.mozzarella.'),
            'zh_cn-提示与HUD稿.md', 'tools/playtext_hud_header.md'),
}

FULLWIDTH_DOLLAR = '\uFF04'      # ＄


def included(key: str) -> bool:
    if any(key.startswith(p) for p in EXCLUDE):
        return False
    return any(key == p or key.startswith(p) for p in INCLUDE)


def load_json() -> dict:
    with open(ZH, encoding='utf-8') as f:
        return json.load(f)


def role_names(data: dict) -> dict:
    """`announcement.star.role.<id>` → 职业中文名（用来给别的键做备注）。"""
    out = {}
    for k, v in data.items():
        if k.startswith('announcement.star.role.'):
            out[k[len('announcement.star.role.'):]] = v.strip()
    return out


def role_of(key: str, names: dict) -> str:
    """从键名里猜职业 id，再换成中文名（猜不到就返回空）。"""
    tail = key
    for prefix in ('announcement.star.role.', 'announcement.star.goals.',
                   'announcement.star.win.', 'announcement.star.lose.',
                   'info.screen.roleid.', 'star.story.role.',
                   'skill.mozzarella.', 'info.screen.roleid.'):
        if tail.startswith(prefix):
            tail = tail[len(prefix):]
            break
    tail = tail.split('.')[0]
    if tail in names:
        return names[tail]
    for rid, name in names.items():          # 别名（miria / saeki_miria、fog2 / fog_shadow…）
        if tail.startswith(rid) or rid.startswith(tail):
            return name
    return ''


def note_for(key: str, names: dict) -> str:
    """给键名配一句"这是干嘛的"，让用户不用猜。"""
    role = role_of(key, names)
    r = f'（{role}）' if role else ''

    if key.startswith('announcement.star.role.'):
        return '职业公布 · 职业名'
    if key.startswith('announcement.star.goals.'):
        return f'职业公布 · 职业目标{r}'
    if key.startswith('announcement.star.win.'):
        return f'职业公布 · 胜利播报{r}'
    if key.startswith('announcement.star.lose.'):
        return f'职业公布 · 失败播报{r}'
    if key.startswith('announcement.star.'):
        return '职业公布 · 其它播报'
    if key.startswith('announcement.mozzarella.'):
        return '本模组播报'
    if key.startswith('star.story.'):
        return f'剧情文本{r}'
    if key.startswith('info.screen.roleid.') and key.endswith('.simple'):
        return f'职业描述（简介，一两句）{r}'
    if key.startswith('info.screen.roleid.'):
        return f'职业描述（完整，含末尾「相关配置」段）{r}'
    if key.startswith('info.screen.modifier.'):
        return '修饰符介绍'
    if key.startswith('info.screen.'):
        return '别处引用的说明段'
    if key.startswith('skill.mozzarella.'):
        return f'技能名{r}'
    if key.startswith('item.mozzarella.') and key.endswith('.desc'):
        return '物品提示（背包里光标悬停）'
    if key.startswith('item.mozzarella.') and key.endswith('.@Tooltip'):
        return '物品提示（详细说明）'
    if key.startswith('item.mozzarella.'):
        return '物品名'
    if key.startswith('hud.mozzarella.') or key.startswith('hud.sre.'):
        return 'HUD / 快捷栏文字'
    if key.startswith('widget.mozzarella.'):
        return '交互提示（列表/头像上的按钮文字）'
    if key.startswith('message.mozzarella.'):
        return '游戏内提示（聊天栏 / 动作栏）'
    if key.startswith('screen.mozzarella.poll.'):
        return '界面文字 · 职业投稿投票'
    if key.startswith('screen.mozzarella.'):
        return '界面文字'
    if key.startswith('screen.roleintroduce'):
        return '界面标题 · 职业介绍'
    if key.startswith('death_reason.mozzarella.'):
        return '死因（死亡提示）'
    if key.startswith('subtitles.mozzarella.'):
        return '音效字幕'
    if key.startswith('directive.mozzarella.'):
        return '指令文本（里恩）'
    if key.startswith('preview.mozzarella.'):
        return '预览文字'
    if key.startswith('faction.mozzarella.'):
        return '阵营名'
    if key.startswith('entity.mozzarella.'):
        return '实体名'
    if key.startswith('block.mozzarella.'):
        return '方块名'
    if key.startswith('effect.mozzarella.'):
        return '状态效果名'
    if key.startswith('title.mozzarella.'):
        return '标题文字'
    if key.startswith('gui.mozzarella.'):
        return '界面文字（原版界面）'
    if key.startswith('game.win.'):
        return '结算文字'
    if key.startswith('toast.mozzarella.'):
        return '弹窗提示'
    if key.startswith('tooltip.mozzarella.'):
        return '通用 tooltip'
    if key.startswith('itemGroup.mozzarella.'):
        return '创造模式物品栏分类名'
    if key.startswith('resourcepack.mozzarella.'):
        return '资源包名'
    if key.startswith('task.mozzarella.'):
        return '任务文本'
    if key.startswith('criterion.mozzarella.'):
        return '成就条件文本'
    if key.startswith('replay.mozzarella.'):
        return '对局回放文本'
    if key.startswith('shop.mozzarella.'):
        return '商店文本'
    return ''


def esc(value: str) -> str:
    return value.replace('$', FULLWIDTH_DOLLAR)


def unesc(value: str) -> str:
    return value.replace(FULLWIDTH_DOLLAR, '$')


def sort_key(key: str):
    sub = 0
    if key.startswith('announcement.star.'):
        # 同一个组里按"职业名 → 职业目标 → 胜负 → 其它"排，读起来才顺
        for i, p in enumerate(('announcement.star.role.', 'announcement.star.goals.',
                               'announcement.star.win.', 'announcement.star.lose.')):
            if key.startswith(p):
                sub = i
                break
        else:
            sub = 9
    for i, p in enumerate(GROUP_ORDER):
        if key == p or key.startswith(p):
            return (i, sub, key)
    return (len(GROUP_ORDER), sub, key)


def cmd_gen(only=None):
    data = load_json()
    keys = [k for k in data if included(k)]
    if only:
        keys = [k for k in keys if any(k.startswith(p) for p in FILTERS[only][1])]
    keys.sort(key=sort_key)
    names = role_names(data)
    out_path = SHEET if not only else ROOT / FILTERS[only][2]
    head_path = HEADER if not only else ROOT / FILTERS[only][3]
    head = head_path.read_text(encoding='utf-8') if head_path.exists() else ''
    out = [head.rstrip('\n'), '']
    out.append(f'> 本稿共 **{len(keys)}** 个键（`zh_cn.json` 里一共 {len(data)} 个'
               f'{"" if not only else "，这里是其中一类"}）。')
    out.append('')
    for k in keys:
        note = note_for(k, names)
        out.append(f'### {k}' + (f' ｜ {note}' if note else ''))
        out.append('')                   # 键名下面空一行（用户 2026/10/2 的排版习惯）
        out.append(esc(data[k]))
        out.append('')
    text = '\n'.join(out).rstrip('\n') + '\n'
    if not allow_write(ROOT, out_path.relative_to(ROOT).as_posix(), text,
                       force='--force' in sys.argv):
        print('跳过 %s：这份稿子被手改过（可能与 json 不一致），确认后加 --force 再重生成' % out_path.name)
        return
    out_path.write_text(text, encoding='utf-8')
    chars = sum(len(data[k]) for k in keys)
    print(f'生成 {out_path.name}：{len(keys)} 个键、{chars} 字（原值计）')


def parse_sheet():
    """→ {key: value}；顺带报出解析时发现的问题。"""
    text = SHEET.read_text(encoding='utf-8')
    values = {}
    unknown = []
    current = None
    buf = []
    for raw in text.split('\n'):
        line = raw.rstrip('\r')
        if line.startswith('### '):
            if current is not None:
                values[current] = '\n'.join(buf).strip('\n')
            token = line[4:].strip().split(' ')[0].strip()
            token = token.split('\uFF5C')[0].strip()          # 兼容 ‵｜‵
            current = token
            buf = []
            if token not in DATA:
                unknown.append(token)
            elif not included(token):
                unknown.append(token)
            continue
        if current is not None:
            buf.append(line)
    if current is not None:
        values[current] = '\n'.join(buf).strip('\n')
    return values, unknown


def target_value(old: str, new: str) -> str:
    """稿子里的值首尾空行会被我剥掉（不然没法用空行分隔条目），这里把原值的尾换行还回去。"""
    if old.endswith('\n') and not new.endswith('\n'):
        return new + '\n'
    return new


def cmd_check(apply: bool):
    data = load_json()
    expected = {k for k in data if included(k)}
    values, unknown = parse_sheet()
    parsed = {k: v for k, v in values.items() if k in expected}
    missing = sorted(expected - set(parsed))
    changed = sorted(k for k, v in parsed.items()
                     if target_value(data[k], unesc(v)) != data[k])
    same = len(parsed) - len(changed)

    print(f'稿子里解析到 {len(parsed)} 个可用键；没改的 {same} 个、改了的 {len(changed)} 个')
    if unknown:
        print(f'⚠ 稿子里有 {len(unknown)} 个不认识的键（忽略）：{unknown[:8]}')
    if missing:
        print(f'⚠ 有 {len(missing)} 个键在稿子里找不到（保留 json 原值）：{missing[:8]}')
    for k in changed[:40]:
        old = data[k].replace('\n', '⏎')
        new = unesc(parsed[k]).replace('\n', '⏎')
        print(f'  · {k}\n      旧: {old[:90]}\n      新: {new[:90]}')
    if len(changed) > 40:
        print(f'  …… 另有 {len(changed) - 40} 个改动的键未列出')

    if not apply:
        return 0
    if not changed:
        print('没有改动，未写盘')
        return 0
    for k in changed:
        data[k] = target_value(data[k], unesc(parsed[k]))
    body = json.dumps(data, ensure_ascii=False, indent=2)
    ZH.write_bytes(('\r\n'.join(body.split('\n')) + '\r\n').encode('utf-8'))
    with open(ZH, encoding='utf-8') as f:
        again = json.load(f)
    assert len(again) == len(data), '回写后键数变了！'
    print(f'已写回 {ZH.name}：改了 {len(changed)} 个键，回读校验键数 {len(again)}')
    return 0


if __name__ == '__main__':
    DATA = load_json()
    argv = sys.argv[1:]
    mode = argv[0] if argv else 'gen'
    only = argv[1] if len(argv) > 1 else None
    if mode == 'gen':
        cmd_gen(only)
    elif mode == 'check':
        sys.exit(cmd_check(False))
    elif mode == 'apply':
        sys.exit(cmd_check(True))
    else:
        print(__doc__)
        sys.exit(2)
