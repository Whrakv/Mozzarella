# -*- coding: utf-8 -*-
"""把《更新公告 - 完整.md》装进游戏内的 assets/mozzarella/texts/update_logs.md。

用户 2026/10/2："我拆源码发现我原本写的更新公告 - 完整居然那么多空行！？现在我把空行恢复至正常，
并修了一些文本，你以这套排版为基础去做新的公告。"

这一版**只做排版层面的机器转换，一个字不改**（转换后会用"逐行取文字再比对"校验）：
  · 开头的 > 声明块整段挪到文末，做成「## 声明」+ 项目符号（第 272 项那轮就是这个口径）；
  · `____` 这种分隔线丢掉；
  · 独占一行的 `**粗体标题**：` → `#### 标题`（职业名 / 地图名那种）；
  · 独占一行的【技能】/「物品」/<机制>/"主动技能【X】（…）" → `##### 子标题`
    （只认"整行就是这个名字"的，像 `【互换】完成后的 10 秒内…` 那种整句不动）；
  · 连续空行压成一个、首尾空行去掉；**其余空行原样保留**（你这版的空行是有意义的块分隔）。
"""
import io
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT.parent / '发布' / '更新公告 - 完整.md'
DST = ROOT / 'src/main/resources/assets/mozzarella/texts/update_logs.md'

HEADING = re.compile(r'^(?:(?:主动技能|被动技能|终极技能))?[\u3010\u300c<][^\u3011\u300d>]+[\u3011\u300d>]'
                     r'(\uff08[^\uff09]*\uff09)?\uff1a?$')
BOLD = re.compile(r'^\*\*(.+?)\*\*\uff1a?$')

lines = io.open(SRC, encoding='utf-8').read().replace('\r\n', '\n').split('\n')

# ① 找出开头的声明块（> 开头那一片），正文 = 它前面 + 它后面
quote = []
q0 = q1 = None
for i, line in enumerate(lines):
    if line.startswith('>'):
        if q0 is None:
            q0 = i
        quote.append(line.lstrip('>').strip())
        q1 = i + 1
assert quote, '没找到开头的 > 声明块'
body = lines[:q0] + lines[q1:]

# ② 正文：标题化 + 丢分隔线
out = []
for line in body:
    s = line.strip()
    if s in ('____', '___', '---', '***'):
        continue
    m = BOLD.match(s)
    if m:
        out.append('#### ' + m.group(1).strip())
        continue
    if HEADING.match(s):
        out.append('##### ' + s)
        continue
    out.append(line)

# ③ 连续空行压成一个、首尾去掉
clean = []
for line in out:
    if not line.strip() and (not clean or not clean[-1].strip()):
        continue
    clean.append(line)
while clean and not clean[-1].strip():
    clean.pop()

# ④ 声明挪到文末
decl = ['', '## 声明', '']
for line in quote:
    if not line:
        continue
    if line.startswith('**') and line.endswith('**') and len(line) < 12:
        continue                                   # 那个 `**声明**` 小标题本身不要
    decl.append(line if line.startswith('- ') else '- ' + line)

text = '\n'.join([clean[0]] + clean[1:] + decl) + '\n'
io.open(DST, 'wb').write(text.encode('utf-8'))

print('写出 %s：%d 行' % (DST.name, text.count('\n')))
counts = {}
for n in range(1, 6):
    counts[n] = sum(1 for l in text.split('\n')
                    if l.startswith('#' * n) and not l.startswith('#' * (n + 1)))
print('标题：%s（共 %d 个）' % (' / '.join('%s %d' % ('#' * n, counts[n]) for n in range(1, 6)),
                             sum(counts.values())))

# 校验：把两份都"去标记、只留文字"，逐行比对（声明被搬家，所以两边都排序后比）
def words(md):
    out = []
    for line in io.open(md, encoding='utf-8').read().replace('\r\n', '\n').split('\n'):
        s = line.strip()
        s = re.sub(r'^>\s*', '', s)
        s = re.sub(r'^#{1,5}\s*', '', s)
        s = re.sub(r'^[-*]\s*', '', s)
        s = s.replace('*', '').rstrip('\uff1a').strip()
        if s and s != '____':
            out.append(s)
    return out


a = words(SRC)
b = words(DST)
print('源文件文字行 %d / 实装后 %d' % (len(a), len(b)))
missing = [x for x in a if x not in b]
extra = [x for x in b if x not in a]
print('实装后缺的行：%d %s' % (len(missing), missing[:3]))
print('实装后多的行：%d %s' % (len(extra), extra[:3]))

