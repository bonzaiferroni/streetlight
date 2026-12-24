"""The charts of our voyages: their legs, the items worked in them, and which voyage is underway."""
import realm
from core import bounties, store
from core.log import underway
from core.store import Astray

STATUSES = ("open", "underway", "partial", "done", "dropped")


def current():
    """The id of the voyage underway, which there must be."""
    return underway() or stop("no voyage is underway; name one with -v")


def stop(reason):
    raise Astray(reason)


def items_of(voyage):
    """The items of [voyage], across its legs."""
    return [item for leg in voyage.get("legs", []) for item in leg["items"]]


def find(values, text):
    """Those of [values] named [text], or else those whose name contains it."""
    return [it for it in values if it["name"].lower() == text.lower()] or [it for it in values if text.lower() in it["name"].lower()]


def match(values, text, kind):
    """The one of [values], called a [kind], that [text] names in full or in part."""
    found = find(values, text)
    if len(found) != 1:
        names = ", ".join(it["name"] for it in found or values)
        raise Astray(f"{'several' if found else 'no'} {kind} match '{text}': {names}")
    return found[0]


def set_status(voyage, item, status):
    """Gives [item] its [status]. One item of a voyage is underway at a time, and the one before goes back to open."""
    if status == "underway":
        for other in items_of(voyage):
            if other["status"] == "underway":
                other["status"] = "open"
    item.update(status=status, on=store.today())


def tally(voyage):
    items = items_of(voyage)
    return f"{sum(it['status'] in bounties.SETTLED for it in items)}/{len(items)}"


def show(voyage=None):
    for name in [voyage] if voyage else store.load("fleet")["voyages"]:
        chart = store.load(name)
        print(f"{name}: {chart['name']} [{chart['status']}] {tally(chart)}")
        if voyage or chart["status"] == "underway":
            for leg in chart.get("legs", []):
                print(f"  {leg['name']}")
                for item in leg["items"]:
                    print(f"    {item['status']:9}{item['name']}")


def mark(status, item, note=None, voyage=None):
    """Marks the item that [item] names, whose bounty follows."""
    with store.edit(voyage or current()) as chart:
        found = match(items_of(chart), item, "items")
        set_status(chart, found, status)
        if note:
            found["note"] = note
    print(f"{found['name']}: {status} ({tally(chart)})")
    bounties.follow(found)


def add(leg, item, gist, doc=None, voyage=None):
    with store.edit(voyage or current()) as chart:
        match(chart["legs"], leg, "legs")["items"].append({"name": item, "gist": gist, "status": "open", **({"doc": doc} if doc else {})})


def link(item, name, path, voyage=None):
    """Links an item to a page of the site, in place of a link of the same name."""
    page = pages([(name, path)])
    with store.edit(voyage or current()) as chart:
        found = match(items_of(chart), item, "items")
        found["links"] = [it for it in found.get("links", []) if it["name"] != name] + page


def pages(pairs):
    """Pages of the site as the charts hold them, from pairs of a name and a path."""
    if any(not path.startswith("/") for _, path in pairs):
        raise Astray("a link's path starts at the site's root, as /galaxy-foundry")
    return [{"name": name, "path": path} for name, path in pairs]


def check_routes(routes):
    known = realm.route_ids()
    for route in routes:
        if route not in known:
            raise Astray(f"no trade route '{route}': {', '.join(known)}")


def leg(name, route, voyage=None):
    check_routes([route])
    with store.edit(voyage or current()) as chart:
        chart.setdefault("legs", []).append({"name": name, "route": route, "items": []})


def new(id, name, gist, routes, doc=None):
    if not store.is_free(id):
        raise Astray(f"'{id}' is taken, or is not lowercase letters, digits and dashes")
    check_routes(routes)
    launch({"id": id, "name": name, "status": "planned", "gist": gist, "routes": routes, "legs": [], **({"doc": doc} if doc else {})})


def launch(voyage):
    """Adds the chart of a new [voyage] to the fleet."""
    with store.edit("fleet") as fleet:
        store.save(voyage["id"], voyage)
        fleet["voyages"].append(voyage["id"])


def sail(id):
    """Makes a voyage the one underway. The porthole goes with the ship: what was on deck belonged to the voyage before."""
    with store.held():
        with store.edit(id) as voyage:
            before = [it for it in store.load("fleet")["voyages"] if it != id and store.load(it)["status"] == "underway"]
            voyage["status"] = "underway"
            voyage.setdefault("started", store.today())
        for name in before:
            with store.edit(name) as other:
                other["status"] = "planned"
        with store.edit("focus", {"stack": [], "seq": 0}) as focus:
            if focus.get("voyage") != id:
                focus.update(stack=[], voyage=id, state="waiting", note="")


def finish(id):
    """Marks a voyage complete. One that was sailed in the middle of another hands back to it."""
    with store.edit(id) as voyage:
        voyage.update(status="complete", ended=store.today())
    bounties.follow(voyage)
    if voyage.get("resumes"):
        sail(voyage["resumes"])
        print(f"{voyage['resumes']} is underway again")
