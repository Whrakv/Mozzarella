# -*- coding: utf-8 -*-
"""把用户在《校对稿/01-职业.md》里改过的段落同步回 zh_cn.json。

校对稿是"给人读"的版本（`＄{配置项}` 换成了默认值、`＄{key:…}` 换成了按键名、`§` 色码去掉了），
所以回写时要反过来做三件事：
  ① 默认值 → 占位符（按原值里出现过的占位符 + 它的默认值配对，前后文打分，再用"展开校验"兜底）；
  ② 按键名 → `[＄{key:…}]`；`{}` 里的算式保持原样（它本来就是给玩家看的写法）；
  ③ 补回 `§` 色码：阵营行→阵营色加粗、主动技能→金(`§6`)、被动/机制→黄(`§e`)、
     物品与状态→青(`§b`)、技能头后面的（花费/冷却）→深青(`§3`)、相关配置段→灰(`§7`)。

用法：python -X utf8 tools/sync_review.py <校对稿文件> [apply]
不写 apply 就只打报告，不写盘。
"""
import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ZH = ROOT / 'src/main/resources/assets/mozzarella/lang/zh_cn.json'
CFG = ROOT / 'src/main/java/com/mozzarella/config/MozzarellaConfig.java'

FACTION_COLOR = {'平民阵营': 'a', '警长阵营': '9', '杀手阵营': 'c',
                 '中立阵营': 'e', '独立中立阵营': 'e'}
PLACEHOLDER = re.compile(r'\$\{([^}]*)\}')
TOKEN = re.compile(r'\d+(?:\.\d+)?')
FULLWIDTH_DOLLAR = '\uFF04'
KEY_WORDS = [('[右键]', 'use'), ('[左键]', 'attack'), ('[G]', 'ability'), ('[Y]', 'switch'),
             ('[Shift]', 'sneak'), ('[R]', 'reload'), ('[空格]', 'jump'),
             ('[W]', 'forward'), ('[S]', 'back'), ('[A]', 'left'), ('[D]', 'right')]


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


def defaults():
    text = open(CFG, encoding='utf-8').read()
    out = {}
    for m in re.finditer(r'public\s+(?:int|double|boolean|String)\s+(\w+)\s*=\s*([^;]+);', text):
        raw = m.group(2).strip()
        out[m.group(1)] = '开' if raw == 'true' else '关' if raw == 'false' else raw.strip('"')
    return out


DEF = defaults()


def ctx(text, start, end, back=6, fwd=8):
    return text[max(0, start - back):start], text[end:end + fwd]


def restore(text, old):
    """默认值 / 按键名 → 占位符（只看 old 里真正出现过的占位符）。"""
    for word, key in KEY_WORDS:
        if ('${key:%s}' % key) in old and word in text:
            text = text.replace(word, '[${key:%s}]' % key)

    todo = []
    tail_at = old.rfind('\n\u2014\u2014')
    body = old if tail_at < 0 else old[:tail_at]
    for m in re.finditer(r'\$\{([^}:/]+)\}', body):
        name = m.group(1)
        if name in DEF and name not in [t[0] for t in todo]:
            todo.append((name, DEF[name], ctx(body, m.start(), m.end())))
    for m in re.finditer(r'\$\{([^}:/]+)\}', old):          # 相关配置段里的也认
        name = m.group(1)
        if name in DEF and name not in [t[0] for t in todo]:
            todo.append((name, DEF[name], ctx(old, m.start(), m.end())))
    todo.sort(key=lambda t: (-len(t[1]), t[0]))

    spans = [(m.start(), m.end()) for m in PLACEHOLDER.finditer(text)]
    cands = [(m.start(), m.end(), m.group(0), ctx(text, m.start(), m.end()))
             for m in TOKEN.finditer(text)
             if not any(s <= m.start() < e for s, e in spans)]
    pairs = []
    for name, default, c in todo:
        for i, (s, e, tok, cc) in enumerate(cands):
            if tok == default:
                pairs.append((len(set(c[0]) & set(cc[0])) + len(set(c[1]) & set(cc[1])), name, i))
    pairs.sort(key=lambda p: (-p[0], p[1]))
    chosen, used = {}, set()
    for sc, name, i in pairs:
        if name in used or i in chosen:
            continue
        chosen[i], _ = name, used.add(name)
    pieces, last = [], 0
    for i, (s, e, tok, _) in enumerate(cands):
        if i in chosen:
            pieces.append(text[last:s])
            pieces.append('${%s}' % chosen[i])
            last = e
    pieces.append(text[last:])
    return ''.join(pieces)


def fix_tail(text, old):
    """相关配置段：**按标签逐行**拿回原来那条（里面带着正确的占位符）。

    不能按"默认值字面量"替换——那一堆开关的默认值全都是"开/关"，一换就全变成同一个占位符。
    """
    mark = old.rfind('\u00a77\u76f8\u5173\u914d\u7f6e')
    if mark < 0 or '\u00a77\u76f8\u5173\u914d\u7f6e' not in text:
        return text
    head, tail = text.split('\u00a77\u76f8\u5173\u914d\u7f6e', 1)
    by_label = {}
    for line in old[mark:].split('\n'):
        s = line.strip()
        if '\uFF1A' in s:
            by_label[s.split('\uFF1A')[0]] = line
    out = []
    for line in tail.rstrip().split('\n'):
        s = line.strip()
        lab = s.split('\uFF1A')[0] if '\uFF1A' in s else None
        if lab and lab in by_label:
            out.append(by_label[lab])
        else:
            out.append(line)
    return head + '\u00a77\u76f8\u5173\u914d\u7f6e' + '\n'.join(out)


CODE = re.compile('\u00a7.')
HAN = re.compile('[\u4e00-\u9fff]')


def scan_actives(data):
    """全库扫一遍主动技能名：【】该橙（主动技能）还是该黄（其它）靠这两个集合判断。

    → (主动技能名, 主动技能的"·状态"名)。例：`主动技能【显形】` → 名字进第一个集合，
      【显形·恐惧】【显形·散形】 → `恐惧`／`散形` 进第二个集合，
      于是正文里单独出现的【恐惧】也算"代表主动技能"。
    """
    names = set()
    for v in data.values():
        for m in re.finditer('\u4e3b\u52a8\u6280\u80fd\u3010([^\u3011]+)\u3011', CODE.sub('', v)):
            names.add(m.group(1).split('\u00b7')[0])
    tails = set()
    for v in data.values():
        for m in re.finditer('\u3010([^\u3011]+)\u3011', CODE.sub('', v)):
            n = m.group(1)
            if '\u00b7' in n and n.split('\u00b7')[0] in names:
                tails.add(n.split('\u00b7')[1])
    return names, tails


def colorize(text, body_only=True, actives=None, tails=None):
    """给纯文本补 § 色码。规范（用户 2026/10/2 定）：

      阵营行            = 阵营色 + 粗体（平民绿 §a / 警长蓝 §9 / 杀手红 §c / 中立黄 §e）
      主动技能【】      = 橙 §6（"代表主动技能"的【】也一样，如【重抽·目标】【隐匿行踪·急行】）
      其余【】          = 黄 §e
      「」              = 青 §b
      <>                = 粉（light_purple §d）
      标题后的（花费/冷却/售价/持续…）= 深绿 §2（技能与物品标题后面那个"使用条件或限制"）
      「相关配置：」整段 = 浅灰 §7（先上色，末尾补一个 §r 收尾，整段就都是灰的）
    """
    lines = text.split('\n')

    # 这一段里出现过的主动技能名（不给 actives 时按本段自己扫，给了就用全库扫出来的那份）
    active_names = set(actives or ())
    if not actives:
        for line in lines:
            for m in re.finditer('\u4e3b\u52a8\u6280\u80fd\u3010([^\u3011]+)\u3011', line):
                active_names.add(m.group(1).split('\u00b7')[0])
    variant_names = set(tails or ())

    def bracket(name):
        orange = name.split('\u00b7')[0] in active_names or name in variant_names
        return ('\u00a76\u3010%s\u3011\u00a7r' if orange else '\u00a7e\u3010%s\u3011\u00a7r') % name

    def tail_of(paren):
        """标题后面那个（花费／冷却／消耗…）：整段深绿——**括号里深绿最优先**（用户 2026/10/2），
        所以里面的 <机制> / 【技能】 也都跟着深绿，不再单独上粉色。"""
        return ('\u00a72' + paren + '\u00a7r') if paren else ''

    def body_line(s):
        # 先把「主动技能【…】（…）」与「【…】」整段"保护"起来再处理别的记号：
        # 否则 【幻世「The World」】 里那对「」会被后面那条规则单独染成物品色（用户 2026/10/2 的报错）。
        kept = []

        def protect(colored):
            kept.append(colored)
            return '\x00%d\x00' % (len(kept) - 1)

        s = re.sub('\u4e3b\u52a8\u6280\u80fd\u3010([^\u3011\\n]+)\u3011(\uff08[^\uff09\\n]*\uff09)?',
                   lambda x: protect('\u00a76\u4e3b\u52a8\u6280\u80fd\u3010%s\u3011\u00a7r%s'
                                     % (x.group(1), tail_of(x.group(2)))), s)
        s = re.sub('\u3010([^\u3011\\n]+)\u3011', lambda x: protect(bracket(x.group(1))), s)
        s = re.sub('\u300c([^\u300d\\n]+)\u300d',
                   lambda x: ('\u00a7b\u300c%s\u300d\u00a7r' % x.group(1))
                   if HAN.search(x.group(1)) else x.group(0), s)
        s = re.sub('<([^>\\n]+)>', lambda x: '\u00a7d<%s>\u00a7r' % x.group(1), s)
        for i, chunk in enumerate(kept):
            s = s.replace('\x00%d\x00' % i, chunk)
        return s

    out = []
    in_tail = False
    for line in lines:
        raw = line
        s = raw.strip()
        if not s:
            out.append('')
            continue
        indent = raw[:len(raw) - len(raw.lstrip())]
        # 相关配置段：整段保持原样（前面的 §7 会一直染到最后那个 §r）
        if s.startswith('\u76f8\u5173\u914d\u7f6e\uff1a') or s.startswith('\u00a77\u76f8\u5173\u914d\u7f6e'):
            in_tail = True
            out.append('\u00a77\u76f8\u5173\u914d\u7f6e\uff1a')
            continue
        if in_tail:
            out.append(raw)
            continue
        if s in FACTION_COLOR:
            out.append('%s\u00a7%s\u00a7l%s\u00a7r' % (indent, FACTION_COLOR[s], s))
            continue
        m = re.fullmatch('\u4e3b\u52a8\u6280\u80fd\u3010(.+?)\u3011(\uff08.*\uff09)?', s)
        if m:                                                      # 主动技能【X】（…）
            out.append('%s\u00a76\u4e3b\u52a8\u6280\u80fd\u3010%s\u3011\u00a7r%s'
                       % (indent, m.group(1), tail_of(m.group(2))))
            continue
        m = re.fullmatch('\u3010(.+?)\u3011(\uff08.*\uff09)?', s)
        if m:                                                      # 【X】（…）
            out.append('%s%s%s' % (indent, bracket(m.group(1)), tail_of(m.group(2))))
            continue
        m = re.fullmatch('([\u300c\u300a<].+?[\u300d\u300b>])(\uff08.*\uff09)?', s)
        if m:                                                      # 「物品」（…）／<状态>（…）
            head = m.group(1)
            if head.startswith('<'):
                head = '\u00a7d%s\u00a7r' % head
            else:
                head = '\u00a7b%s\u00a7r' % head
            out.append('%s%s%s' % (indent, head, tail_of(m.group(2))))
            continue
        out.append(indent + body_line(s))                          # 正文行
    text = '\n'.join(out)
    if '\u00a77\u76f8\u5173\u914d\u7f6e\uff1a' in text and not text.rstrip().endswith('\u00a7r'):
        text = text.rstrip() + '\u00a7r'
    return text


def sync(sheet_path, apply):
    """把稿子里的值写回 json。

    判定"这条要不要动"的口径（2026/10/2 改）：**把 json 当前值渲染成稿子那一版，跟稿子逐字比**——
    一样就跳过（占位符与 § 色码原样保留），不一样才回填。
    旧口径是"跟 HEAD 那份稿子比"，可用户交回的稿子里可能早就改过、而 HEAD 那份正是他改过的版本，
    于是那些改动会被当成"没改"而漏掉（本轮差点漏掉 01 的十几处）。
    """
    from playtext_review import readable                     # 同目录，渲染口径与《校对稿》完全一致
    sheet = parse_sheet(Path(sheet_path))
    data = json.load(open(ZH, encoding='utf-8'))
    changed = []
    for k, v in sheet.items():
        if k not in data:
            continue
        if readable(data[k]).replace('\r\n', '\n') == v.replace('\r\n', '\n'):
            continue                                         # 渲染出来一模一样 → 不用动
        restored = restore(v, data[k])                        # 用当前这份 json 当"占位符来源"
        colored = fix_tail(colorize(restored), data[k])
        changed.append((k, data[k], colored))
    print('读了 %d 条，其中 %d 条与 json 渲染出来的不一样' % (len(sheet), len(changed)))
    if not apply:
        for k, o, n in changed:
            print('\n· %s\n   旧：%s\n   新：%s' % (k, o.replace('\n', '\u23ce')[:150], n.replace('\n', '\u23ce')[:150]))
    if apply:
        for k, _, n in changed:
            data[k] = n
        out = json.dumps(data, ensure_ascii=False, indent=2)
        open(ZH, 'wb').write(('\r\n'.join(out.split('\n')) + '\r\n').encode('utf-8'))
        print('\n已写回 %d 个键；键数 %d' % (len(changed), len(json.load(open(ZH, encoding='utf-8')))))


def parse_text(text):
    out, cur, buf = {}, None, []
    for raw in text.split('\n'):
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


parse_sheet_text = parse_text

if __name__ == '__main__':
    sync(sys.argv[1], len(sys.argv) > 2 and sys.argv[2] == 'apply')
