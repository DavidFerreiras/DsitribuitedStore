#!/usr/bin/env python3
"""
Integration tests: break the running system in different ways and check that
stock, payments and the synchronised copy end up correct.

    docker compose up --build -d
    python tests/scenarios.py wait            wait until everything is ready
    python tests/scenarios.py                 run all the scenarios
    python tests/scenarios.py broker-down     run one (see --list)

Needs Python 3.8 or later and docker compose, and nothing else. Settings are read
from .env, or from the file in the ENV_FILE variable.
"""
import contextlib
import json
import os
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.request
import uuid
from concurrent.futures import ThreadPoolExecutor

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ENV_FILE = os.path.abspath(os.environ.get("ENV_FILE", os.path.join(ROOT, ".env")))

CARD = "5115-5134-5964-0280"
# compose service -> (variable prefix, database)
LOCATIONS = {"hq": "HQ", "store1": "STORE1", "store2": "STORE2"}
DATABASES = {"stock": "stock_service", "order": "order_service", "payment": "payment_service", "customer": "customer_service",
             "hq": "store_service", "store1": "store_service", "store2": "store_service"}


def read_env():
    if not os.path.exists(ENV_FILE):
        sys.exit(f"{ENV_FILE} doesn't exist. Create it, or set ENV_FILE")
    with open(ENV_FILE, encoding="utf-8") as f:
        pairs = (line.strip().split("=", 1) for line in f if "=" in line and not line.startswith("#"))
        return {k: v for k, v in pairs}


ENV = read_env()


# --- Helpers ------------------------------------------------------------------

def compose(*args, **extra_env):
    command = ["docker", "compose", "--env-file", ENV_FILE, *args]
    result = subprocess.run(command, cwd=ROOT, env={**os.environ, **extra_env}, text=True,
                            stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if result.returncode != 0:
        raise RuntimeError(f"{' '.join(command)}\n{result.stderr}")
    return result.stdout.strip()


def sql(service, query):
    return compose("exec", "-T", f"{service}-db", "psql", "-U", ENV["DB_USER"], "-d", DATABASES[service], "-Atc", query)


def http(method, port, path, body=None, timeout=60, token=None):
    """Returns (status, body). The status is 0 when there is no answer."""
    request = urllib.request.Request(
        f"http://localhost:{ENV[port]}{path}", method=method,
        data=None if body is None else json.dumps(body).encode(),
        headers={"Content-Type": "application/json", "X-API-KEY": ENV["CUSTOMER_API_KEY" if port == "CUSTOMER_PORT" else "STORE_API_KEY"],
                 **({"Authorization": f"Bearer {token}"} if token else {})})
    try:
        with urllib.request.urlopen(request, timeout=timeout) as r:
            status, data = r.status, r.read()
    except urllib.error.HTTPError as e:
        status, data = e.code, e.read()
    except OSError as e:
        return 0, str(e)
    try:
        return status, json.loads(data) if data else None
    except ValueError:
        return status, data.decode(errors="replace")


def sell(location, sku, quantity, sale_id=None):
    return http("POST", f"{LOCATIONS[location]}_PORT", "/store-service/sale",
                {"saleId": sale_id or str(uuid.uuid4()), "items": [{"sku": sku, "quantity": quantity}]})[0]


def reserve(sku, quantity):
    return http("POST", "STOCK_PORT", "/stock-service/reservations",
                {"transactionId": str(uuid.uuid4()), "items": [{"sku": sku, "quantity": quantity}]})


TOKEN = None


def customer_token():
    """Registers the customer that makes the orders of this run."""
    global TOKEN
    if TOKEN is None:
        status, body = http("POST", "CUSTOMER_PORT", "/customer-service/register", {
            "name": "Scenario Tests", "email": f"scenarios-{uuid.uuid4()}@example.com", "password": str(uuid.uuid4())})
        if status != 201:
            raise RuntimeError(f"The customer can't be registered: {status} {body}")
        TOKEN = body["token"]
    return TOKEN


def order(sku, quantity):
    return http("POST", "ORDER_PORT", "/order-service/create",
                {"cardid": CARD, "itemList": [{"sku": sku, "quantity": quantity}]}, token=customer_token())


def stock_of(location, sku):
    """What the location itself has, read from its database."""
    return float(sql(location, "SELECT qty_on_hand FROM retail.inventory JOIN retail.products USING (product_id) "
                               f"WHERE sku = '{sku}'"))


def levels(service, location):
    return sql(service, "SELECT string_agg(sku || '=' || qty_on_hand, ' ' ORDER BY sku) FROM retail.inventory "
                        "JOIN retail.products USING (product_id) JOIN retail.stores USING (store_id) "
                        f"WHERE code = '{ENV[LOCATIONS[location] + '_CODE']}'")


def in_sync():
    return all(levels("stock", location) == levels(location, location) for location in LOCATIONS)


def payments(transaction):
    return [float(a) for a in sql("payment", f"SELECT amount FROM payment WHERE transaction = '{transaction}' ORDER BY id").split()]


def check(condition, message):
    print(f"  {'ok  ' if condition else 'FAIL'} {message}", flush=True)
    if not condition:
        raise AssertionError(message)


def eventually(condition, message, timeout=120):
    """Waits for something that the system does in the background."""
    start = time.time()
    while time.time() - start < timeout:
        with contextlib.suppress(Exception):
            if condition():
                check(True, f"{message} ({time.time() - start:.0f} s)")
                return
        time.sleep(1)
    check(False, f"{message} (not after {timeout} s)")


def healthy(service):
    prefix = LOCATIONS.get(service, service.upper())
    path = "store" if service in LOCATIONS else service
    return http("GET", f"{prefix}_PORT", f"/{path}-service/healthy", timeout=3)[0] == 200


def system_ready():
    """Every service answers, and every location answers through its queue."""
    status, body = http("GET", "STOCK_PORT", "/stock-service/inventory/product/P0001?live=true", timeout=10)
    return (all(healthy(s) for s in DATABASES) and status == 200
            and len(body) == len(LOCATIONS) and all(s["live"] for s in body) and in_sync()
            and len(http("GET", "STOCK_PORT", "/stock-service/catalog", timeout=10)[1]) > 0)


def saga_state(transaction):
    return http("GET", "ORDER_PORT", f"/order-service/{transaction}", token=customer_token())[1]["sagaState"]


def in_background(function, *args):
    result = {}
    thread = threading.Thread(target=lambda: result.update(value=function(*args)))
    thread.start()

    def get():
        thread.join()
        return result["value"]
    return get


def restore():
    """Brings everything back, whatever state a scenario left it in."""
    paused = compose("ps", "--status", "paused", "--services").split()
    if paused:
        compose("unpause", *paused)
    compose("up", "-d", "--no-build")
    eventually(system_ready, "system ready", 180)


# --- Scenarios ----------------------------------------------------------------
# Each one uses its own product, so that they don't affect each other.

def broker_down():
    """RabbitMQ stops: the stores keep selling and synchronise by themselves later"""
    before = stock_of("store1", "P0003")
    compose("stop", "rabbitmq")
    sale = str(uuid.uuid4())
    check(sell("store1", "P0003", 7, sale) == 200, "the store sells")
    check(sell("store1", "P0003", 7, sale) == 200 and stock_of("store1", "P0003") == before - 7,
          "repeating the same sale doesn't sell twice")
    check(order("P0003", 1)[0] == 409, "the online order is refused")
    check(http("GET", "STOCK_PORT", "/stock-service/inventory/product/P0003")[0] == 200, "the last synchronised stock is available")
    check(not in_sync(), "the stock service doesn't know about the sale")
    compose("start", "rabbitmq")
    eventually(in_sync, "synchronised")
    eventually(lambda: order("P0003", 1)[0] == 200, "online orders work again")


def store_alone():
    """A store restarts with nothing but its own database, and sells"""
    compose("stop", "rabbitmq", "stock", "store2")
    compose("start", "store2")
    eventually(lambda: healthy("store2"), "the store starts")
    check(sell("store2", "P0004", 5) == 200, "the store sells")
    compose("start", "rabbitmq", "stock")
    eventually(in_sync, "synchronised")


def headquarters_frozen():
    """Headquarters doesn't answer: the order is served by a store"""
    before = stock_of("hq", "P0006")
    compose("pause", "hq")
    status, body = order("P0006", 2)
    compose("unpause", "hq")
    check(status == 200, "the order is completed")
    check(body["allocations"][0]["storeCode"] != ENV["HQ_CODE"], f"served by {body['allocations'][0]['storeCode']}")
    time.sleep(5)
    check(stock_of("hq", "P0006") == before, "headquarters doesn't execute the old requests when it returns")


def headquarters_only():
    """STOCK_STORE_FALLBACK=false: online sales rely only on headquarters, as in the assignment"""
    compose("up", "-d", "--no-build", "--no-deps", "stock", STOCK_STORE_FALLBACK="false")
    eventually(system_ready, "stock service restarted with the new setting", 180)
    available = int(stock_of("hq", "P0001"))
    check(not reserve("P0001", available + 1)[1]["reserved"], "more than headquarters has is refused, although the stores have it")
    body = reserve("P0001", 1)[1]
    check(body["reserved"] and body["allocations"][0]["storeCode"] == ENV["HQ_CODE"], "headquarters serves what it has")


def payment_timeout():
    """The payment gets no answer and the stock service dies: refund and release happen later"""
    before = stock_of("hq", "P0007")
    compose("pause", "payment")
    answer = in_background(order, "P0007", 3)
    eventually(lambda: stock_of("hq", "P0007") == before - 3, "the stock is reserved", 20)
    compose("kill", "stock")
    status, body = answer()
    check(status == 409 and body["sagaState"] == "PAYMENT_FAIL", "the order fails and waits for its compensation")
    compose("unpause", "payment")
    compose("start", "stock")
    eventually(lambda: saga_state(body["transactionId"]) == "ERROR", "the saga is compensated")
    eventually(lambda: stock_of("hq", "P0007") == before, "the stock is back")
    check(sum(payments(body["transactionId"])) == 0, f"the customer paid nothing: {payments(body['transactionId'])}")


def order_crash():
    """The order service dies during a payment: the saga is undone when it returns"""
    before = stock_of("hq", "P0008")
    compose("pause", "payment")
    answer = in_background(order, "P0008", 3)
    eventually(lambda: stock_of("hq", "P0008") == before - 3, "the stock is reserved", 20)
    transaction = sql("order", "SELECT id FROM sagalog ORDER BY created_at DESC LIMIT 1")
    compose("kill", "order")
    check(answer()[0] == 0, "the client gets no answer")
    compose("unpause", "payment")
    compose("start", "order")
    eventually(lambda: saga_state(transaction) == "ERROR", "the saga is compensated")
    eventually(lambda: stock_of("hq", "P0008") == before, "the stock is back")
    check(sum(payments(transaction)) == 0, f"the customer paid nothing: {payments(transaction)}")


def release_while_offline():
    """A store dies holding a reservation that is released: it gives the stock back when it returns"""
    quantity = int(stock_of("hq", "P0012")) + 1
    before = {s: stock_of(s, "P0012") for s in ("store1", "store2")}
    body = reserve("P0012", quantity)[1]
    check(body["reserved"], "reserved at a store")
    store = next(s for s in before if ENV[LOCATIONS[s] + "_CODE"] == body["allocations"][0]["storeCode"])
    compose("kill", store)
    check(http("DELETE", "STOCK_PORT", f"/stock-service/reservations/{body['transactionId']}")[0] == 202, "the release is accepted")
    check(stock_of(store, "P0012") == before[store] - quantity, "the store still holds the stock")
    compose("start", store)
    eventually(lambda: stock_of(store, "P0012") == before[store], "the store gives the stock back")
    eventually(in_sync, "synchronised")


def customers_offline():
    """A store registers and serves a customer while offline: headquarters knows about them later"""
    compose("stop", "rabbitmq")
    nif = str(uuid.uuid4().int)[:9]
    status, body = http("POST", "STORE1_PORT", "/store-service/customers", {"name": "Offline Customer", "nif": nif})
    check(status == 201, "the store registers the customer")
    status, _ = http("POST", "STORE1_PORT", "/store-service/sale", {
        "saleId": str(uuid.uuid4()), "customerId": body["customerId"], "items": [{"sku": "P0010", "quantity": 1}]})
    check(status == 200, "and sells to them")

    def known():
        return any(c["nif"] == nif for c in http("GET", "CUSTOMER_PORT", "/customer-service/customers")[1])
    check(not known(), "headquarters doesn't know about them yet")
    compose("start", "rabbitmq")
    eventually(known, "headquarters knows the customer")


def accounts_down():
    """The customer service stops: customers that are signed in can still order"""
    token = customer_token()
    compose("stop", "customer")
    check(http("GET", "ORDER_PORT", "/order-service/orders", token=token)[0] == 200, "the orders are available")
    check(order("P0011", 1)[0] == 200, "the order is completed")


def concurrency():
    """120 reservations and 60 local sales compete for the same product"""
    sku = "P0005"
    before = {s: stock_of(s, sku) for s in LOCATIONS}
    with ThreadPoolExecutor(40) as pool:
        reservations = [pool.submit(reserve, sku, 4) for _ in range(120)]
        sales = [pool.submit(sell, "store1", sku, 3) for _ in range(60)]
        reservations = [r.result() for r in reservations]
        sales = [s.result() for s in sales]
    check(all(status == 200 for status, _ in reservations) and set(sales) <= {200, 400}, "every request has a valid answer")
    eventually(in_sync, "synchronised")
    after = {s: stock_of(s, sku) for s in LOCATIONS}
    reserved = 4 * sum(body["reserved"] for _, body in reservations)
    sold = 3 * sales.count(200)
    check(min(after.values()) >= 0, f"no stock is negative: {after}")
    check(sum(before.values()) - sum(after.values()) == reserved + sold,
          f"what left the stock is what was reserved ({reserved}) and sold ({sold})")


SCENARIOS = {f.__name__.replace("_", "-"): f for f in (
    broker_down, store_alone, headquarters_frozen, headquarters_only, payment_timeout, order_crash,
    release_while_offline, customers_offline, accounts_down, concurrency)}


def run(name):
    scenario = SCENARIOS[name]
    print(f"\n{name}: {scenario.__doc__}", flush=True)
    error = None
    try:
        scenario()
    except Exception as e:  # one scenario must not prevent the others from running
        error = e
        if not isinstance(e, AssertionError):
            print(f"  FAIL {type(e).__name__}: {e}", flush=True)
    try:
        restore()
    except Exception as e:
        error = error or e
        print(f"  FAIL the system didn't recover: {e}", flush=True)
    return error


def main(arguments):
    if arguments == ["--list"]:
        for name, scenario in SCENARIOS.items():
            print(f"{name:24}{scenario.__doc__}")
        return 0
    if arguments == ["wait"]:
        eventually(system_ready, "system ready", 300)
        return 0
    unknown = [a for a in arguments if a not in SCENARIOS]
    if unknown:
        sys.exit(f"Unknown scenario {unknown[0]}. Use one of: {', '.join(SCENARIOS)}")

    eventually(system_ready, "system ready", 300)
    results = {name: run(name) for name in arguments or SCENARIOS}
    lines = ["| Scenario | Result |", "|---|---|"]
    lines += [f"| **{n}**: {SCENARIOS[n].__doc__} | {'❌ ' + str(e).splitlines()[0] if e else '✅'} |" for n, e in results.items()]
    if "GITHUB_STEP_SUMMARY" in os.environ:
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as f:
            f.write("\n".join(lines) + "\n")
    failed = [n for n, e in results.items() if e]
    print(f"\n{len(results) - len(failed)} of {len(results)} scenarios passed" + (f". Failed: {', '.join(failed)}" if failed else ""))
    return 1 if failed else 0


if __name__ == "__main__":
    try:
        sys.exit(main(sys.argv[1:]))
    except AssertionError:
        sys.exit(1)
