"""Run against a fresh local campus-study stack. Uses only the Python standard library."""
import concurrent.futures
import json
import os
import secrets
import time
import urllib.error
import urllib.request

BASE = os.getenv("BASE_URL", "http://127.0.0.1:8080")
PASSWORD = os.environ["ADMIN_PASSWORD"]
SUFFIX = secrets.token_hex(5)


def call(method, path, body=None, token=None, expected=200):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    data = None if body is None else json.dumps(body).encode()
    request = urllib.request.Request(BASE + path, data, headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=10) as response:
            status, raw = response.status, response.read()
    except urllib.error.HTTPError as error:
        status, raw = error.code, error.read()
    assert status == expected, (method, path, status, raw.decode())
    body = json.loads(raw) if raw else None
    if isinstance(body,dict) and body.get("errno") == 0 and "data" in body:
        return body["data"]
    return body


def student(prefix):
    credentials = {"username": prefix + SUFFIX, "password": secrets.token_hex(10)}
    call("POST", "/api/auth/register", credentials)
    return call("POST", "/api/auth/login", credentials)["token"]


def until(check, seconds=35):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        result = check()
        if result:
            return result
        time.sleep(.5)
    raise AssertionError("Timed out waiting for " + check.__name__)

def main():
    admin = call("POST", "/api/auth/login", {"username": "admin", "password": PASSWORD})["token"]
    alice, bob = student("alice"), student("bob")
    uid = call("GET", "/api/users/me", token=alice)["id"]
    seat = next(s["id"] for s in call("GET", "/api/seats", token=alice) if s["status"] != "MAINTENANCE")
    tomorrow = time.localtime(time.time() + 86400 * 3)
    slot = int(time.mktime((tomorrow.tm_year, tomorrow.tm_mon, tomorrow.tm_mday, 10, 0, 0, 0, 0, -1)))
    now = int(time.time()) // 3600 * 3600
    future = {"seatId": seat, "slot": slot}
    call("POST", "/api/reservations", dict(future, seatId=-1), alice, 404)
    invalid = call("POST", "/api/reservations", dict(future, slot=slot + 1), alice, 400)
    assert invalid["errno"] == 41001 and invalid["errmsg"]

    def race(token):
        try:
            return token, call("POST", "/api/reservations", future, token)
        except AssertionError as e:
            assert e.args[0][2] == 409, e
            return token, None

    with concurrent.futures.ThreadPoolExecutor(2) as pool:
        results = list(pool.map(race, [alice, bob]))
    winners = [(token, r) for token, r in results if r]
    assert len(winners) == 1, results
    winner, booking = winners[0]
    other = bob if winner == alice else alice
    path = "/api/reservations/" + str(booking["id"])
    call("POST", path + "/cancel", token=other, expected=404)
    call("POST", path + "/check-in", token=winner, expected=409)
    call("POST", path + "/cancel", token=winner)
    replacement = call("POST", "/api/reservations", future, other)
    assert replacement["state"] == "RESERVED"

    blacklist = f"/api/admin/users/{uid}/blacklist?blocked="
    call("PUT", blacklist + "true", token=admin)
    call("POST", "/api/reservations", {"seatId": seat, "slot": now}, alice, 403)
    until(lambda: any(n["kind"] == "BLACKLIST" for n in call("GET", "/api/notifications", token=alice)))
    call("PUT", blacklist + "false", token=admin)
    current = {"seatId": seat, "slot": now}
    b = call("POST", "/api/reservations", current, alice)
    checked = call("POST", f"/api/reservations/{b['id']}/check-in", token=alice)
    assert checked["state"] == "CHECKED_IN"
    time.sleep(1.1)
    stats = f"/api/admin/statistics?from={now}&to={now+3600}"
    report = call("GET", stats, token=admin)
    cell = next(x for x in report["heatmap"] if x["seat"]["id"] == seat)
    room = next(x for x in report["rooms"] if x["room"]["room"] == SUFFIX)
    assert 0 < cell["rate"] == room["rate"] <= 1
    until(lambda: any(n["kind"] == "RESERVED" for n in call("GET", "/api/notifications", token=alice)))
    if os.getenv("TEST_TIMEOUT") == "1":
        # 通过管理员接口把签到宽限改成 8 秒，再预约另一个空闲座位等待超时。
        call("PUT", "/api/admin/booking-config", {"graceSeconds": 8}, admin)
        second = next(s["id"] for s in call("GET", "/api/seats", token=bob)
                      if s["status"] == "FREE" and s["id"] != seat)
        call("POST", "/api/reservations", dict(current, seatId=second), bob)
        until(lambda: call("GET", "/api/users/me", token=bob)["credit"] == 90)
        until(lambda: any(n["kind"] == "EXPIRED" for n in call("GET", "/api/notifications", token=bob)))
        bob_id = call("GET", "/api/users/me", token=bob)["id"]
        assert any(v["userId"] == bob_id and v["count"] == 1 for v in call("GET", stats, token=admin)["violations"])
        call("POST", "/api/reservations", dict(current, seatId=second), bob)
        call("PUT", "/api/admin/booking-config", {"graceSeconds": 900}, admin)
    print("PASS: gateway, accounts, seat conflict, cancellation, check-in, Feign, statistics, inbox"
          + (", expiry, penalty and release" if os.getenv("TEST_TIMEOUT") == "1" else ""))


if __name__ == "__main__":
    main()


