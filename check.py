"""Run against a fresh database with port 8080 free."""
import json
import subprocess
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from threading import Barrier
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen

URL = "http://localhost:8080/bookings"


def request(path="", body=None, expected=200, problem=None):
    data = None if body is None else json.dumps(body).encode()
    req = Request(URL + path, data=data, headers={"Content-Type": "application/json"})
    try:
        response = urlopen(req, timeout=5)
    except HTTPError as error:
        response = error
    with response:
        result = json.load(response)
        assert response.status == expected, (response.status, result)
        if expected == 201:
            assert response.headers["Location"] == f"/bookings/{result['id']}"
        if problem:
            assert response.headers.get_content_type() == "application/problem+json"
            assert result["type"] == "/problems/" + problem
            assert result["status"] == expected and result["title"] and result["detail"]
            assert result["instance"] == "/bookings" + path.split("?")[0]
        return result


def start():
    jar, = Path("build/libs").glob("*-SNAPSHOT.jar")
    process = subprocess.Popen(["java", "-jar", str(jar)])
    for _ in range(90):
        if process.poll() is not None:
            raise RuntimeError("Application exited")
        try:
            with urlopen(URL, timeout=2):
                return process
        except URLError:
            time.sleep(1)
    stop(process)
    raise RuntimeError("Application did not start")


def stop(process):
    process.terminate()
    process.wait(timeout=30)


def reserve(slot, name):
    return request(body={"slotId": slot, "name": name}, expected=201)


app = start()
try:
    subprocess.run(["curl", "-i", "--fail", URL], check=True)
    request(body={}, expected=400, problem="invalid-request")
    request("?size=0", expected=400, problem="invalid-request")
    request("/999", expected=404, problem="booking-not-found")
    request("", {"slotId": 999, "name": "Ada"}, 404, "slot-not-found")
    first = reserve(1, "Ada")
    path = f"/{first['id']}"
    assert request(path) == first
    request("", {"slotId": 1, "name": "Ada"}, 409, "slot-busy")
    cancelled = request(path + "/cancellations", {})
    assert cancelled["status"] == "CANCELLED"
    request(path + "/cancellations", {}, 409, "already-cancelled")
    reserve(1, "Olga")
    assert request(path) == cancelled
    print("Create, cancel and reuse OK")
    second = reserve(2, "Bob")
finally:
    stop(app)

app = start()
try:
    assert request(f"/{second['id']}") == second
    print("Restart OK")
    barrier = Barrier(2)

    def compete(name):
        barrier.wait(timeout=5)
        req = Request(URL, json.dumps({"slotId": 3, "name": name}).encode(),
                      {"Content-Type": "application/json"})
        try:
            with urlopen(req, timeout=10) as response:
                assert response.status == 201
                return json.load(response)
        except HTTPError as error:
            assert error.code == 409 and json.load(error)["type"] == "/problems/slot-busy"
            return None

    with ThreadPoolExecutor(2) as pool:
        results = list(pool.map(compete, ["Eve", "Dan"]))
    winner, = [item for item in results if item is not None]
    active = request("?status=ACTIVE")["items"]
    assert [row for row in active if row["slotId"] == 3] == [winner]
    assert request("?status=ACTIVE&size=2&page=0") == {"items": active[:2], "hasNext": True}
    assert request("?status=ACTIVE&size=2&page=1") == {"items": active[2:], "hasNext": False}
    print("Race OK, winning id:", winner["id"])
finally:
    stop(app)
