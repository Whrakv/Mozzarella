# -*- coding: utf-8 -*-
"""把游玩文本稿写回 zh_cn.json，并把"默认数字/按键"还原成占位符。

为什么要单独一个脚本：用户在稿子里写的是**纯文本 + 默认值**（`100 金币`、`[G]`、`150%`），
而 json 里应当是占位符（`＄{cocoPhotoPrice}`、`＄{key:ability}`、`＄{tonoHannaDrainPctNoBroom}%`），
这样配置一改文本自动跟着变。还原靠"默认值 + 后文上下文"配对，并且**每一步都做展开校验**：
把还原后的文本按 ConfigText 的规则展开回纯文本，必须和用户写的那份**逐字相同**，否则这个键拒绝写入并报警。

用法（仓库根）：
    python -X utf8 tools/playtext_apply.py check   # 只报"改了哪些键、占位符怎么配的"，不写盘
    python -X utf8 tools/playtext_apply.py apply   # 写回 zh_cn.json（保留 CRLF / 缩进 / 键序）
"""

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ZH = ROOT / 'src/main/resources/assets/mozzarella/lang/zh_cn.json'
CFG = ROOT / 'src/main/java/com/mozzarella/config/MozzarellaConfig.java'
SHEETS = [
    ROOT / 'zh_cn-游玩文本稿.md',
    ROOT / 'zh_cn-物品文本稿.md',
    ROOT / 'zh_cn-提示与HUD稿.md',
]

FULLWIDTH_DOLLAR = '\uFF04'
# 稿子里的按键 → 占位符；第三个值是它在游戏里的默认显示名（用来做展开校验）
KEY_WORDS = [
    ('[右键]', 'use', '右键'),
    ('[左键]', 'attack', '左键'),
    ('[G]', 'ability', 'G'),
    ('[Y]', 'switch', 'Y'),
    ('[Shift]', 'sneak', 'Shift'),
    ('[R]', 'reload', 'R'),
    ('[空格]', 'jump', '空格'),
    ('[W]', 'forward', 'W'),
    ('[S]', 'back', 'S'),
    ('[A]', 'left', 'A'),
    ('[D]', 'right', 'D'),
]
PLACEHOLDER = re.compile(r'\$\{([^}]*)\}')
TOKEN = re.compile(r'\d+(?:\.\d+)?')


def load_json():
    with open(ZH, encoding='utf-8') as f:
        return json.load(f)


def config_defaults():
    text = open(CFG, encoding='utf-8').read()
    out = {}
    for m in re.finditer(r'public\s+(?:int|double|boolean|String)\s+(\w+)\s*=\s*([^;]+);', text):
        out[m.group(1)] = m.group(2).strip()
    return out


def parse_sheet(path):
    out, cur, buf = {}, None, []
    for raw in path.read_text(encoding='utf-8').split('\n'):
        line = raw.rstrip('\r')
        if line.startswith('### '):
            if cur is not None:
                out[cur] = '\n'.join(buf).strip('\n')
            cur = line[4:].strip().split(' ')[0].strip()
            buf = []
            continue
        if cur is not None:
            buf.append(line)
    if cur is not None:
        out[cur] = '\n'.join(buf).strip('\n')
    return out


def fmt(value):
    if isinstance(value, bool):
        return '开' if value else '关'
    if isinstance(value, float):
        return ('%f' % value).rstrip('0').rstrip('.')
    return str(value)


def expand(text, defs):
    """按 ConfigText.fill 的口径把占位符展开成纯文本（认不出来的原样留着）。"""

    def sub(m):
        body = m.group(1)
        if body.startswith('key:'):
            name = body[4:]
            for _, key, disp in KEY_WORDS:
                if key == name:
                    return disp
            return m.group(0)
        if body.startswith('snip:') or body.startswith('sum:'):
            return m.group(0)
        if '/' in body:
            name, _, div = body.partition('/')
            if name in defs:
                try:
                    return fmt(float(defs[name]) / float(div))
                except ValueError:
                    return m.group(0)
            return m.group(0)
        return fmt(defs[body]) if body in defs else m.group(0)

    return PLACEHOLDER.sub(sub, text)


def context(text, start, end, back=6, fwd=8):
    """取值前后的上下文（前后都要，光看后面分不清"花费 100"和"售价 100"）。"""
    return text[max(0, start - back):start], text[end:end + fwd]


def score_of(ctx, cand):
    return len(set(ctx[0]) & set(cand[0])) + len(set(ctx[1]) & set(cand[1]))


def restore(value_new, old, defs, log):
    """把 value_new 里的默认值与按键还原成占位符；返回 (文本, 是否可信)。"""
    text = value_new.replace(FULLWIDTH_DOLLAR, '$')

    # 1) 按键（方括号保留——用户要的是"游戏里显示 [G]"，所以占位符包在里面）
    for word, key, _ in KEY_WORDS:
        if ('${key:%s}' % key) in old and word in text:
            text = text.replace(word, '[${key:%s}]' % key)
            log.append('%s → [${key:%s}]' % (word, key))

    # 2) 数字：按"默认值 + 后文上下文"配对
    # 只认**正文**里的占位符：末尾那段「§7相关配置」是原样保留的，
    # 里面的权重/开关默认值常常是 1 / true，拿去配正文里的"1 个任务"就全错了。
    tail_at = old.rfind('\n\u2014\u2014')
    body = old if tail_at < 0 else old[:tail_at]
    todo = []
    for m in re.finditer(r'\$\{([^}:/]+)\}', body):
        name = m.group(1)
        if name in defs and name not in [t[0] for t in todo]:
            todo.append((name, defs[name], context(body, m.start(), m.end())))
    todo.sort(key=lambda t: (-len(t[1]), t[0]))

    # 候选位置只在**未改动**的文本上扫一次（位置才不会错位），最后一次性重建字符串。
    # 已经写成占位符的地方要整段跳过——否则 `${xxx/20}` 里的那个 20 会被当成待替换的数字。
    spans = [(m.start(), m.end()) for m in PLACEHOLDER.finditer(text)]
    cands = [(m.start(), m.end(), m.group(0), context(text, m.start(), m.end()))
             for m in TOKEN.finditer(text)
             if not any(s <= m.start() < e for s, e in spans)]
    chosen = {}
    # 全局按"上下文像不像"从高到低配对（不是按占位符名字顺序抢），否则 `cocoIncomeSeconds`
    # 会先把正文里那个"直播冷却 120 秒"的 120 抢走。
    pairs = []
    for name, default, ctx in todo:
        for i, (start, end, tok, c) in enumerate(cands):
            if tok == default:
                pairs.append((score_of(ctx, c), name, i))
    pairs.sort(key=lambda p: (-p[0], p[1]))
    used = set()
    for sc, name, i in pairs:
        if name in used or i in chosen:
            continue
        chosen[i] = name
        used.add(name)

    # 同一个配置项在正文里出现多次时（例如"相处 60 秒"与"独处 30 秒"各写一遍），
    # 剩下的同值字面量也一并换掉——但**只有这个默认值在整个配置里独一无二**时才敢这么做
    # （30 / 50 / 100 这种到处都有的值不能乱认，宁可留着字面量）。
    global_owner = {}
    for name, default in defs.items():
        global_owner.setdefault(default, []).append(name)
    by_default = {}
    for name, default, ctx in todo:
        by_default.setdefault(default, []).append(name)
    for i, (start, end, tok, c) in enumerate(cands):
        if i in chosen:
            continue
        names = by_default.get(tok, [])
        if len(names) != 1 or len(global_owner.get(tok, [])) != 1:
            continue
        name = names[0]
        same = next(t for t in todo if t[0] == name)
        if score_of(same[2], c) >= 1:
            chosen[i] = name
    for i, name in sorted(chosen.items(), key=lambda kv: cands[kv[0]][0]):
        log.append('%s → ${%s}' % (cands[i][2], name))
    skipped = len(todo) - len(used)
    if chosen:
        pieces, last = [], 0
        for i, (start, end, tok, _) in enumerate(cands):
            if i not in chosen:
                continue
            pieces.append(text[last:start])
            pieces.append('${%s}' % chosen[i])
            last = end
        pieces.append(text[last:])
        text = ''.join(pieces)
    if skipped:
        log.append('（另有 %d 个占位符只在保留的段落里，未动）' % skipped)

    ok = expand(text, defs) == expand(value_new.replace(FULLWIDTH_DOLLAR, '$'), defs)
    return text, ok


def target_value(old, new):
    if old.endswith('\n') and not new.endswith('\n'):
        return new + '\n'
    return new


def main(apply, only=None):
    data = load_json()
    defs = config_defaults()
    changed, bad = [], []
    seen, conflicts = {}, []
    edited_keys = set()

    for sheet in SHEETS:
        if not sheet.exists():
            continue
        if only and only not in sheet.name:
            continue
        for key, raw in parse_sheet(sheet).items():
            if key not in data:
                continue
            old = data[key]
            # 稿子里这个键跟 json 一字不差（含 ＄ 换算）＝用户没动它：跳过。
            # 不然"把正文里写死的数字换成占位符"这步会顺手改掉他没碰的键。
            edited = raw.replace(FULLWIDTH_DOLLAR, '$') != old
            if not edited:
                continue
            log = []
            text, ok = restore(raw, old, defs, log)
            text = target_value(old, text)
            if text == old:
                continue
            if key in edited_keys:
                conflicts.append((sheet.name, key))
            edited_keys.add(key)
            if not ok:
                bad.append((sheet.name, key, log))
                continue
            changed.append((sheet.name, key, old, text, log))

    print('待改 %d 个键；校验失败 %d 个' % (len(changed), len(bad)))
    for sheet, key, old, new, log in changed:
        print('\n· %s' % key)
        print('    %s' % ' ｜ '.join(log) if log else '    （无占位符）')
    for sheet, key, log in bad:
        print('\n!! 校验失败（未写入）：%s（%s）' % (key, sheet))
        for l in log:
            print('     ' + l)
    if conflicts:
        print('\n⚠ 同一个键在不止一份稿子里被改过（以后面的稿为准，先前那份的改动会被覆盖）：')
        for sheet, key in conflicts:
            print('     %s  ← 出现在 %s' % (key, sheet))

    if not apply:
        return 1 if bad else 0
    for _, key, old, new, _ in changed:
        data[key] = new
    body = json.dumps(data, ensure_ascii=False, indent=2)
    ZH.write_bytes(('\r\n'.join(body.split('\n')) + '\r\n').encode('utf-8'))
    with open(ZH, encoding='utf-8') as f:
        again = json.load(f)
    assert len(again) == len(data), '回写后键数变了！'
    print('\n已写回 %s：改了 %d 个键，回读键数 %d' % (ZH.name, len(changed), len(again)))
    return 0


if __name__ == '__main__':
    argv = sys.argv[1:]
    mode = argv[0] if argv else 'check'
    sys.exit(main(mode == 'apply', argv[1] if len(argv) > 1 else None))
