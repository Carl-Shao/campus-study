#!/usr/bin/env python3
"""校园自习室座位预约系统 · 首次启动冒烟测试（只用标准库，WSL 里直接跑）

用法（后端 compose up 之后）:
    python3 smoke_test.py                  # 默认打 http://localhost:8080 网关
    python3 smoke_test.py http://localhost:8080

依次验证: CORS 预检(5500->8080) / 注册 / 登录拿 token / 我的信息 /
座位总数 1126(图书馆406+教学楼720) / 时段占用 / 预约一个空闲座 / 我的预约 /
取消预约 / 通知列表。每步打印 PASS/FAIL 和后端 errmsg，全部通过退出码 0。
注意: 会真实注册一个 smoke_<时间戳> 测试账号并预约后取消，不影响正式数据。
"""
import json
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timedelta

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080").rstrip("/")
results = []


def call(method, path, body=None, token=None, headers=None):
    req = urllib.request.Request(BASE + path, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    for k, v in (headers or {}).items():
        req.add_header(k, v)
    data = json.dumps(body).encode() if body is not None else None
    try:
        with urllib.request.urlopen(req, data=data, timeout=10) as r:
            raw = r.read().decode("utf-8", "replace")
            return r.status, dict(r.headers), (json.loads(raw) if raw else {})
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            return e.code, dict(e.headers), json.loads(raw)
        except Exception:
            return e.code, dict(e.headers), {"errno": -1, "errmsg": raw[:200]}
    except Exception as e:  # 连接拒绝等: 后端没起来
        return 0, {}, {"errno": -1, "errmsg": f"连不上 {BASE}: {e}"}


def check(name, ok, detail=""):
    results.append(ok)
    print(f"[{'PASS' if ok else 'FAIL'}] {name}" + (f" — {detail}" if detail else ""))
    return ok


def main():
    print(f"目标网关: {BASE}\n")

    # 1. CORS 预检: 前端 5500 跨域调 8080, 带 Authorization
    status, hdrs, _ = call("OPTIONS", "/api/seats", headers={
        "Origin": "http://localhost:5500",
        "Access-Control-Request-Method": "GET",
        "Access-Control-Request-Headers": "authorization,content-type",
    })
    acao = hdrs.get("Access-Control-Allow-Origin") or hdrs.get("access-control-allow-origin")
    check("CORS 预检 (Origin 5500)", bool(acao), f"HTTP {status}, Allow-Origin={acao}")

    # 2. 注册 + 登录
    user = f"smoke_{int(time.time())}"
    _, _, reg = call("POST", "/api/auth/register", {"username": user, "password": "smoke123456"})
    check("注册测试账号", reg.get("errno") == 0, f"{user} errmsg={reg.get('errmsg')!r}")
    _, _, login = call("POST", "/api/auth/login", {"username": user, "password": "smoke123456"})
    token = (login.get("data") or {}).get("token")
    if not check("登录拿 token", bool(token), f"errmsg={login.get('errmsg')!r}"):
        print("\n登录就失败了, 先查 user 服务和网关路由, 后面不用测。")
        return 1

    # 3. 我的信息
    _, _, me = call("GET", "/api/users/me", token=token)
    check("GET /api/users/me", me.get("errno") == 0, f"data={me.get('data')}")

    # 4. 座位总数与分楼
    _, _, seats_resp = call("GET", "/api/seats", token=token)
    seats = seats_resp.get("data") or []
    if isinstance(seats, dict):  # 兼容分页结构
        seats = seats.get("list") or seats.get("records") or []
    by_building = {}
    for s in seats:
        by_building[s.get("building")] = by_building.get(s.get("building"), 0) + 1
    check("座位总数 1126", len(seats) == 1126, f"实际 {len(seats)}, 分楼 {by_building}")
    if sorted(by_building.values()) != [406, 720]:
        print("       ^ 分楼不是 406/720, 查种子数据 building 字段, 前端会黄条警告")

    # 5. 明天 10:00 时段占用 + 预约一个空闲座
    slot_dt = (datetime.now() + timedelta(days=1)).replace(hour=10, minute=0, second=0, microsecond=0)
    slot = int(slot_dt.timestamp())
    _, _, occ = call("GET", f"/api/reservations/occupancy?slot={slot}", token=token)
    occupied = set(occ.get("data") or [])
    check("GET occupancy", occ.get("errno") == 0, f"slot={slot_dt:%Y-%m-%d %H:%M}, 已占 {len(occupied)} 座")

    free = next((s for s in seats
                 if str(s.get("status", "")).upper() == "FREE" and s.get("id") not in occupied), None)
    if not check("找到可约空闲座", free is not None):
        return 1
    _, _, booked = call("POST", "/api/reservations",
                        {"seatId": free["id"], "slot": slot}, token=token)
    ok = check("POST 预约", booked.get("errno") == 0,
               f"seatId={free['id']} seatCode={free.get('seatCode')} errmsg={booked.get('errmsg')!r}")

    # 6. 我的预约里能看到, 然后取消掉 (不留测试数据)
    _, _, mine = call("GET", "/api/reservations?page=1&size=50", token=token)
    rows = mine.get("data") or []
    if isinstance(rows, dict):
        rows = rows.get("list") or rows.get("records") or []
    rid = (booked.get("data") or {}).get("id") if isinstance(booked.get("data"), dict) else None
    if rid is None:
        match = [r for r in rows if r.get("seatId") == free["id"] and r.get("slot") == slot]
        rid = match[0].get("id") if match else None
    check("我的预约列表", mine.get("errno") == 0 and rid is not None,
          f"共 {len(rows)} 条, 本次预约 id={rid}")
    if ok and rid is not None:
        _, _, cancelled = call("POST", f"/api/reservations/{rid}/cancel", {}, token=token)
        check("取消预约 (清理)", cancelled.get("errno") == 0,
              f"errmsg={cancelled.get('errmsg')!r}")

    # 7. 通知列表
    _, _, notes = call("GET", "/api/notifications", token=token)
    check("GET /api/notifications", notes.get("errno") == 0,
          f"errmsg={notes.get('errmsg')!r}")

    print(f"\n结果: {sum(results)}/{len(results)} 通过")
    if all(results):
        print("后端全链路通了, 可以开前端测了: cd frontend && python3 -m http.server 5500")
    else:
        print("有 FAIL: 把上面整段输出发我, 按失败那步定位是哪个服务的问题。")
    return 0 if all(results) else 1


if __name__ == "__main__":
    sys.exit(main())
