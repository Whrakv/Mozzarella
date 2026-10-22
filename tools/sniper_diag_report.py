#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""把狙击枪诊断的日志拼成人话（配合配置项 `sniperDiagnostics`）。

用法：
    python -X utf8 tools\\sniper_diag_report.py                      # 默认读 latest.log
    python -X utf8 tools\\sniper_diag_report.py <日志路径> [--full]
    python -X utf8 tools\\sniper_diag_report.py <latest.log.gz> --full

认的行（本模组自己写的，前缀统一 `[SniperDiag]`）：

    客户端  CLICK #3 slot=2 t=1234 hand=... cooldownTicks=0 ammo=2 sneak=false verdict=TRY_FIRE
    客户端  SENT #3 action=SHOOT target=-1 block=class_2338{x=185, y=85, z=120}
    客户端  RESULT #3 FIRED t=1234        /  RESULT #3 DROPPED t=1234 reason=...
    客户端  SLOT 2 -> 1 t=1230            /  KEY slot=2 t=1230 (was 1)
    服务端  SRV recv action=SHOOT slot=2 mainHand=... spectator=false ammo=1
    服务端  SRV shoot dropped: ...       /  SRV shoot fired: ammoType=... 击杀数=0

判定口径（每次 `CLICK` 算一次尝试）：

  * `verdict=TRY_FIRE` + 有 `SENT action=SHOOT` + 服务端 `SRV recv` 且 `mainHand` 是狙击枪
    → **这一枪打出去了、服务端也收下了**（正常）。
  * `verdict=` 别的东西（手上不是狙击枪 / 冷却 / 没弹 / 旁观者 / 按着 Shift）→ **操作或冷却**，不是 bug；
    脚本会顺便列出"点击前最近一次换栏是几刻之前"，用来看是不是点早了。
  * `verdict=TRY_FIRE` 却没有 SENT → **真异常**（客户端放行了却没发包）。
  * 有 `SENT` 但服务端没有对应的 `SRV recv`（1 秒内）→ **真异常**（包没到服务端）。
  * `SRV recv` 里 `mainHand` 不是狙击枪 → **真异常**（服务端槽位没跟上，beta.5 修的就是这一类）。
  * `SENT action=RELOAD/INSTALL_SCOPE/UNINSTALL_SCOPE` → 这一次点成了装弹/装卸倍镜，不算异常。
"""

from __future__ import annotations

import gzip
import io
import os
import re
import sys
from collections import Counter

DEFAULT_LOG = r"F:\Minecraft\.minecraft\versions\残月列车4.3.6-花菜列车1.11.16.0\logs\latest.log"

TS = re.compile(r"^\[(\d{2}:\d{2}:\d{2})\]")
# CLICK 行用"键=值 + 尾部 verdict"的宽容口径解析：beta.9 早期那版没有 t=/sneak= 两个字段，
# 这一版加了；两种都要能读（老日志也要能复算）。
CLICK = re.compile(r"\[SniperDiag\] CLICK #(\d+)\s+(.*?)verdict=(.*)$")
CLICK_KV = re.compile(r"(\w+)=(\S+)")
SENT = re.compile(r"\[SniperDiag\] SENT #(\d+) action=(\S+) target=(-?\d+) block=(.*)$")
RESULT = re.compile(r"\[SniperDiag\] RESULT #(\d+) (FIRED|DROPPED|OTHER)(.*)$")
SLOT = re.compile(r"\[SniperDiag\] SLOT (\d+) -> (\d+)(?: t=(-?\d+))?$")
KEY = re.compile(r"\[SniperDiag\] KEY slot=(\d+)(?: t=(-?\d+))?(?: \(was (\d+)\))?$")
SRV_RECV = re.compile(
    r"\[SniperDiag\] SRV recv action=(\S+) slot=(\d+) mainHand=(\S+) spectator=(\S+) ammo=(-?\d+)$")
SRV_VERDICT = re.compile(r"\[SniperDiag\] SRV shoot (dropped: .*|fired: .*)$")


def read_lines(path: str):
    if path.endswith(".gz"):
        with gzip.open(path, "rt", encoding="utf-8", errors="replace") as fh:
            return fh.readlines()
    if not os.path.isfile(path):
        raise SystemExit("找不到日志：%s" % path)
    with io.open(path, "r", encoding="utf-8", errors="replace") as fh:
        return fh.readlines()


def main() -> int:
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    full = "--full" in sys.argv
    path = args[0] if args else DEFAULT_LOG

    attempts = {}
    order = []
    switches = []          # (行号, "SLOT 2 -> 1" / "KEY slot=2", t)
    srv = []               # (秒, 行号, match)
    srv_verdicts = []      # (秒, 行号, 文本)

    for lineno, raw in enumerate(read_lines(path), 1):
        line = raw.rstrip("\n")
        m = TS.match(line)
        sec = None
        if m:
            h, mi, s = (int(x) for x in m.group(1).split(":"))
            sec = h * 3600 + mi * 60 + s
        if "[SniperDiag]" not in line:
            continue
        body = line.split("]: ", 1)[1] if "]: " in line else line
        if (m := CLICK.search(body)):
            n = int(m.group(1))
            f = dict(CLICK_KV.findall(m.group(2)))
            attempts[n] = {
                "seq": n, "sec": sec,
                "slot": int(f.get("slot", 0)),
                "tick": int(f.get("t", -1)),
                "hand": f.get("hand", "?"),
                "cd": int(f.get("cooldownTicks", 0)),
                "ammo": int(f.get("ammo", 0)),
                "sneak": f.get("sneak", "-"),
                "verdict": m.group(3).strip(),
                "sent": None, "srv": None, "srv_verdict": None, "line": lineno,
            }
            order.append(n)
        elif (m := SENT.search(body)):
            # 一个点击编号可能被多个包复用（点完之后隔几秒按 R 装弹，seq 还是那个数），
            # 所以这里记成列表，判定时按"点击后 1 秒内"挑，并且 SHOOT 优先。
            n = int(m.group(1))
            if n in attempts:
                attempts[n].setdefault("sends", []).append((sec, m.group(2), m.group(3)))
        elif (m := RESULT.search(body)):
            n = int(m.group(1))
            if n in attempts:
                attempts[n]["result"] = m.group(2) + m.group(3)
        elif (m := SLOT.search(body)):
            switches.append((lineno, int(m.group(3)), "槽位 %s→%s" % (m.group(1), m.group(2))))
        elif (m := KEY.search(body)):
            switches.append((lineno, int(m.group(2)), "数字键 → %s 号槽（从 %s）" % (m.group(1), m.group(3))))
        elif (m := SRV_RECV.search(body)):
            srv.append((sec, lineno, m))
        elif (m := SRV_VERDICT.search(body)):
            srv_verdicts.append((sec, lineno, m.group(1)))

    # 服务端行按时间就近配给最近一次"客户端发出去"的尝试（1 秒内）——这一步放在定下
    # 每次点击发出了什么之后（见下面 fire_action 那段），否则还没有 sent 可配。

    def last_switch_before(lineno, tick):
        """点击之前最近一次换栏（按行号找）。"""
        found = None
        for sw_line, sw_tick, text in switches:
            if sw_line < lineno:
                found = (sw_line, sw_tick, text)
            else:
                break
        if found is None:
            return "（本次会话里之前没有换过栏）"
        delta = "差 %d 刻" % (tick - found[1]) if tick >= 0 and found[1] >= 0 else "刻未知"
        return "%s，在本次点击前 %d 行、%s" % (found[2], lineno - found[0], delta)

    def fire_action(a):
        """这次点击之后 1 秒内发出去的包（SHOOT 优先），没有则 None。

        `#-1` 那种（点完之后自己另按的动作）不带编号，压根不会进到某个点击名下。"""
        best = None
        for sec, action, _target in a.get("sends", []):
            if sec is None or a["sec"] is None or not (0 <= sec - a["sec"] <= 1):
                continue
            if action == "SHOOT":
                return ("SHOOT", sec)
            if best is None:
                best = (action, sec)
        return best

    # 先给每次点击定下"它到底发出了什么"（配对服务端行要用）
    for n in order:
        attempts[n]["sent"] = fire_action(attempts[n])

    # 服务端行按时间就近配给最近一次"客户端发出去"的尝试（1 秒内）
    for sec, lineno, m in srv:
        best = None
        for n in order:
            sent = attempts[n]["sent"]
            if sent is None or sec is None:
                continue
            delta = sec - sent[1]
            if 0 <= delta <= 1 and (best is None or delta < best[0]):
                best = (delta, n)
        if best is not None:
            attempts[best[1]]["srv"] = (lineno, m, sec)
    for sec, lineno, text in srv_verdicts:
        best = None
        for n in order:
            rec = attempts[n]["srv"]
            if rec is None or sec is None or rec[2] is None:
                continue
            delta = sec - rec[2]
            if 0 <= delta <= 1 and (best is None or delta < best[0]):
                best = (delta, n)
        if best is not None and attempts[best[1]]["srv_verdict"] is None:
            attempts[best[1]]["srv_verdict"] = (lineno, text)

    counter = Counter()
    problems = []
    for n in order:
        a = attempts[n]
        fired = a["sent"]
        if a["verdict"] != "TRY_FIRE":
            counter["客户端：没轮到开枪（%s）" % a["verdict"].split("（")[0]] += 1
            if fired and fired[0] != "SHOOT":
                counter["  └ 其中点成了 %s" % fired[0]] += 1
            continue
        if fired is None:
            counter["★ 客户端放行了却没发包"] += 1
            problems.append((a, "没有 SENT"))
            continue
        if fired[0] != "SHOOT":
            counter["这一次点成了 %s（不是开火）" % fired[0]] += 1
            continue
        counter["客户端已发包"] += 1
        if a["srv"] is None:
            counter["★ 发了包但服务端没记录到"] += 1
            problems.append((a, "有 SENT 但没有 SRV recv"))
            continue
        if "sniper_rifle" not in a["srv"][1].group(3):
            counter["★ 服务端收到的瞬间手上不是狙击枪"] += 1
            problems.append((a, "SRV recv 里 mainHand=%s" % a["srv"][1].group(3)))
            continue
        if a["srv_verdict"] and a["srv_verdict"][1].startswith("dropped"):
            counter["服务端拒收"] += 1
            problems.append((a, a["srv_verdict"][1]))
        else:
            counter["服务端收下并结算"] += 1

    print("日志：%s" % path)
    print("诊断尝试总数：%d（诊断开着时，每次左键算一次；含平时拿别的东西挥空的点击）" % len(order))
    if not order:
        print("没有 [SniperDiag] 行——要么诊断没开，要么这份日志里没人开过枪。")
        return 0
    print("")
    print("=== 汇总 ===")
    for k, v in counter.most_common():
        print("  %-42s %d" % (k, v))

    print("")
    print("=== 真异常（需要看/需要发给作者） ===")
    if not problems:
        print("  没有。每一次「客户端放行」都在服务端结算了。")
    for a, why in problems:
        print("  #%d 第 %d 行：%s（slot=%d hand=%s cd=%d ammo=%d）" % (
            a["seq"], a["line"], why, a["slot"], a["hand"], a["cd"], a["ammo"]))

    missed = [attempts[n] for n in order if attempts[n]["verdict"] != "TRY_FIRE"]
    if missed:
        print("")
        print("=== 没轮到开枪的那些，各自的原因（以及点击前最近一次换栏） ===")
        seen = Counter()
        for a in missed:
            key = a["verdict"].split("（")[0]
            seen[key] += 1
            if seen[key] <= 3:
                print("  #%d 第 %d 行 t=%d：%s" % (a["seq"], a["line"], a["tick"], a["verdict"]))
                print("        %s" % last_switch_before(a["line"], a["tick"]))
        for key, cnt in seen.items():
            if cnt > 3:
                print("  （「%s」这一类共 %d 次，上面只列了前 3 次）" % (key, cnt))

    if full:
        print("")
        print("=== 逐次 ===")
        for n in order:
            a = attempts[n]
            print("  #%-4d t=%-6d slot=%d hand=%-34s cd=%-4d ammo=%d sneak=%s" % (
                a["seq"], a["tick"], a["slot"], a["hand"].replace("trainmurdermystery:", ""),
                a["cd"], a["ammo"], a["sneak"]))
            print("        判定   : %s" % a["verdict"])
            print("        发出   : %s" % (a["sent"][0] if a["sent"] else "否"))
            if a["srv"]:
                print("        服务端 : slot=%s hand=%s ammo=%s" % (
                    a["srv"][1].group(2),
                    a["srv"][1].group(3).replace("trainmurdermystery:", ""),
                    a["srv"][1].group(5)))
            if a["srv_verdict"]:
                print("        结算   : %s" % a["srv_verdict"][1])
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
