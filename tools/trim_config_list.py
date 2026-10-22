# -*- coding: utf-8 -*-
"""职业介绍末尾「§7相关配置」段瘦身：正文里已经写过的配置项，从这份清单里去掉。

规则（用户 2026/10/2）：这段只留**职业介绍正文里没提到**的配置项；
某项的占位符在正文里出现过 → 说明正文已经讲了 → 从清单里删掉。
用法：python -X utf8 tools/trim_config_list.py [apply]
"""
import json
import re
import sys

ZH = r'F:\Mozzarella\Mozzarella\src\main\resources\assets\mozzarella\lang\zh_cn.json'
PH = re.compile(r'\$\{([^}:]+)(?::[^}]*)?\}')
d = json.load(open(ZH, encoding='utf-8'))
apply_it = len(sys.argv) > 1 and sys.argv[1] == 'apply'

changed = []
for key in list(d):
    if not key.startswith('info.screen.roleid.') or key.endswith('.simple'):
        continue
    v = d[key]
    # 这一段现在的结构是「…正文…\n\n——\n\n职业设计：XXX\n\n\n\n§7相关配置：\n…」
    # （中间没有第二个 ——），所以直接按 §7相关配置 这个标记切。
    i = v.rfind('\u00a77\u76f8\u5173\u914d\u7f6e')
    if i < 0:
        continue
    body, tail = v[:i], v[i:]
    body_ph = {m.group(1) for m in PH.finditer(body)}
    lines = tail.split('\n')
    head, items = lines[:1], lines[1:]
    kept, dropped = [], []
    for line in items:
        names = {m.group(1) for m in PH.finditer(line)}
        if names and names <= body_ph:
            dropped.append(line)
        else:
            kept.append(line)
    if not dropped:
        continue
    # 收拾空白：条目之间不再留空行（原本用于分组，删完条目后反而零零散散）
    kept = [line for line in kept if line.strip()]
    new_tail = '\n'.join(head + kept)
    newv = body + new_tail
    changed.append((key, dropped, newv))
    if apply_it:
        d[key] = newv

print('需要瘦身的职业：%d 个' % len(changed))
for key, dropped, newv in changed:
    print('\n== %s（删 %d 条）' % (key.replace('info.screen.roleid.', ''), len(dropped)))
    for line in dropped:
        print('   - %s' % line.strip())
    rest = newv.split('\n\u00a77\u76f8\u5173\u914d\u7f6e\uFF1A')[-1].strip('\n')
    print('   剩余：%s' % (rest.replace('\n', ' ｜ ') if rest else '（整段已清空，已一并去掉）'))

if apply_it:
    for key, _, newv in changed:
        rest = newv.split('\n\u00a77\u76f8\u5173\u914d\u7f6e\uFF1A')
        if len(rest) == 2 and not rest[1].strip():
            d[key] = rest[0].rstrip('\n')
    body = json.dumps(d, ensure_ascii=False, indent=2)
    open(ZH, 'wb').write(('\r\n'.join(body.split('\n')) + '\r\n').encode('utf-8'))
    print('\n已写回；键数', len(json.load(open(ZH, encoding='utf-8'))))
else:
    print('\n（这是 dry-run，没有写盘）')
