# -*- coding: utf-8 -*-
"""按用户在《校对稿/01-职业.md》里定下的空行样式，统一 info.screen.roleid.* 的空行。

规则（从用户 2026/10/2 的 VSC 改动里反推，见 check 模式的自校验）：
  值开头/结尾不留空行。
  删空行：
    ① 技能/物品标题行 → 它自己下面的正文（标题与自己的说明之间不留）
    ② 要点行 → 要点行
    ③ 正文行 → 正文行（同一块内的段落）
    ④ 标签行（`胜利条件：`／`主动技能【X】：`）→ 要点行
    ⑤ `——` 之后（`——` 与 `职业设计：`／`相关配置：` 连排）
    ⑥ 标题行里带 `·` 的"同一技能的不同状态"（如【显形·恐惧】）之前
  留空行：
    · `阵营` 行之后（完整介绍）；简介（.simple）整段不留空行
    · 正文/要点 → 其它机制块的标题之前
    · 要点/正文 → `——` 之前
    · `相关配置：` 段内各行之间

用法：
  python -X utf8 tools/norm_roleid_blanks.py check   # 只用用户改过的 18 条自校验，不写盘
  python -X utf8 tools/norm_roleid_blanks.py apply   # 写回 zh_cn.json（跳过用户改过的那些键）
"""
import io
import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ZH = ROOT / 'src/main/resources/assets/mozzarella/lang/zh_cn.json'
SHEET = '校对稿/01-职业.md'

CODE = re.compile(r'\u00a7.')
BULLET = re.compile(r'^(?:\u00b7|\u30fb|\*|-|\d+[.\u3001])\s*')
# 标题行：「X」／【X】／〈X〉／主动技能【X】，后面可以跟一个（花费/冷却）与一个冒号；
# 允许里面再套一层「」（如【反应「妖怪测谎机」】），但带句号的整句不算标题。
HEAD = re.compile(r'^(?:(?:\u4e3b\u52a8\u6280\u80fd|\u88ab\u52a8\u6280\u80fd|\u7ec8\u6781\u6280\u80fd))?'
                  r'[\u3010\u300c\u300a<].*[\u3011\u300d\u300b>](\uff08[^\uff09]*\uff09)?$')
RULE = '\u2014\u2014'


def plain(line):
    return CODE.sub('', line).strip()


def kind(line):
    s = plain(line)
    if s == '':
        return 'blank'
    if s.startswith(RULE):
        return 'rule'
    if s.startswith('\u804c\u4e1a\u8bbe\u8ba1') or s.startswith('\u76ae\u80a4\u7ed8\u5236'):
        return 'sign'
    if s.endswith('\u9635\u8425') and len(s) <= 8:
        return 'camp'
    if BULLET.match(s):
        return 'bullet'
    if '\u3002' not in s and HEAD.match(s.rstrip('\uff1a')):
        return 'header'
    if s.endswith('\uff1a'):
        return 'label'
    return 'text'


def is_variant(line):
    """同一技能的不同状态：【显形·恐惧】／「伪造玩家·状态」。"""
    s = plain(line).rstrip('\uff1a')
    return '\u00b7' in s and bool(HEAD.match(s))


TAIL_MARK = ('\u76f8\u5173\u914d\u7f6e',)


def normalize(value, simple):
    lines = value.split('\n')
    flags = [kind(l) for l in lines]
    n = len(lines)

    def drop(i):
        """i 是空行下标；决定删不删。"""
        p, q = i - 1, i + 1
        while p >= 0 and flags[p] == 'blank':
            p -= 1
        while q < n and flags[q] == 'blank':
            q += 1
        if p < 0 or q >= n:
            return True                                   # 首尾不留空行
        if simple:
            return True
        kp, kq = flags[p], flags[q]
        in_tail = any(TAIL_MARK[0] in plain(l) for l in lines[:i])
        if kp == 'rule':
            return True
        if kp == 'header' and kq in ('bullet', 'text', 'label'):
            return True
        if kp == 'bullet' and kq == 'bullet':
            return True
        if kp == 'label' and kq == 'bullet':
            return True
        if in_tail:
            return False                                  # 相关配置段：每条一段，留着
        if kp == 'text' and kq == 'text':
            return True
        if kq == 'header' and is_variant(lines[q]) and kp in ('bullet', 'text', 'header'):
            return True
        return False

    out = []
    for i, line in enumerate(lines):
        if flags[i] == 'blank' and drop(i):
            continue
        out.append(line)
    while out and out[0].strip() == '':
        out.pop(0)
    while out and out[-1].strip() == '':
        out.pop()
    return '\n'.join(out)


def load_head_json():
    raw = subprocess.run(['git', 'show', 'HEAD:src/main/resources/assets/mozzarella/lang/zh_cn.json'],
                         cwd=ROOT, capture_output=True).stdout.decode('utf-8')
    return json.loads(raw)


def parse_sheet(text):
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


# 2026/10/2：用户在 VS Code 里亲手调过空行的 18 条（去掉首尾空行、技能头与自己正文之间不留空行、
# 要点行之间不留空行、简介整段不留空行）。这些键一律以用户那份为准，脚本不碰。
USER_EDITED = {
    'info.screen.roleid.bad_soyokokoda', 'info.screen.roleid.bad_soyokokoda.simple',
    'info.screen.roleid.cluster', 'info.screen.roleid.cluster.simple',
    'info.screen.roleid.coco', 'info.screen.roleid.coco.simple',
    'info.screen.roleid.faker', 'info.screen.roleid.faker.simple',
    'info.screen.roleid.fanny', 'info.screen.roleid.fanny.simple',
    'info.screen.roleid.fog_shadow', 'info.screen.roleid.fog_shadow.simple',
    'info.screen.roleid.fog_shadow_afterimage', 'info.screen.roleid.fog_shadow_afterimage.simple',
    'info.screen.roleid.fog_shadow_v2', 'info.screen.roleid.fog_shadow_v2.simple',
    'info.screen.roleid.haiqing', 'info.screen.roleid.haiqing.simple',
}

# 2026/10/2 追加：这几段要改回公告原文、由用户亲自修/逐字确认，自动排版别再动它们。
HANDS_OFF = {'info.screen.roleid.nikaido_hiro', 'info.screen.roleid.oil_can_apples',
             'info.screen.roleid.rien'}


def edited_keys():
    return set(USER_EDITED) | set(HANDS_OFF)


def blank_flags(text):
    return [1 if l.strip() == '' else 0 for l in text.split('\n')]


def anchors(text):
    return [plain(l) for l in text.split('\n') if l.strip() != '']


def check():
    head = load_head_json()
    sheet = parse_sheet(io.open(ROOT / SHEET, encoding='utf-8').read())
    keys = sorted(edited_keys())
    bad = 0
    for k in keys:
        simple = k.endswith('.simple')
        got = normalize(head[k], simple)
        mine, theirs = blank_flags(got), blank_flags(sheet[k])
        if len(anchors(got)) != len(anchors(sheet[k])):
            print('%s  行内容不同，跳过' % k)
            continue
        if mine == theirs:
            print('%s  OK（%d 个空行）' % (k, sum(mine)))
            continue
        bad += 1
        na, nb = anchors(got), anchors(sheet[k])
        print('%s  不一致：' % k)
        # 逐锚点比较：锚点前的空行数
        for label, fl in (('我的', mine), ('你的', theirs)):
            pass
        ca, cb, ia, ib = 0, 0, [], []
        for f in mine:
            if f:
                ca += 1
            else:
                ia.append(ca)
                ca = 0
        for f in theirs:
            if f:
                cb += 1
            else:
                ib.append(cb)
                cb = 0
        for i in range(min(len(ia), len(ib))):
            if ia[i] != ib[i]:
                print('    我的 %r ⟶ %r' % (na[i - 1][:26] if i else 'START', na[i][:26]))
                print('    你的 %d 个空行，我的 %d 个' % (ib[i], ia[i]))
    print('\n自校验：%d 条里 %d 条与你的版本不完全一致' % (len(keys), bad))


def apply():
    data = json.load(io.open(ZH, encoding='utf-8'))
    head = load_head_json()
    skip = edited_keys()
    n = 0
    for k in list(data):
        if not k.startswith('info.screen.roleid.') or '\n' not in data[k] or k in skip:
            continue
        base = head.get(k, data[k])                          # 从 HEAD 那份重排：现在这份可能被上一轮删过头
        new = normalize(base, k.endswith('.simple'))
        if new != data[k]:
            data[k] = new
            n += 1
    out = json.dumps(data, ensure_ascii=False, indent=2)
    io.open(ZH, 'wb').write(('\r\n'.join(out.split('\n')) + '\r\n').encode('utf-8'))
    print('整理了 %d 个键（%d 个你亲手调过的键没动）' % (n, len(skip)))


if __name__ == '__main__':
    mode = sys.argv[1] if len(sys.argv) > 1 else 'check'
    if mode == 'check':
        check()
    else:
        apply()
