#!/usr/bin/env python3
"""The code as a realm: a language is a realm, a module a continent, a package a region, and a file a place.

`realm.json` in each module holds what is fixed: where its regions lie, how large they are, their terrain and lore. All
else, the coasts, the places and the trade routes, follows from it, and what changes daily is read from git."""
import argparse
import collections
import functools
import hashlib
import heapq
import json
import math
import os
import re
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, "../.."))
DATA = os.environ.get("BONVOYA_DATA") or os.path.join(ROOT, "logs/bonvoya")
REALMS = os.path.join(HERE, "realms.json")
KINDS = os.path.join(HERE, "placeKinds.json")
ICONS = os.path.join(ROOT, "www/icon")
REPOS = (".", "server", "kabinet", "klutch", "pondui")
LATELY_DAYS = 14
# the realm is drawn on a plane, measured in leagues, 360 of them to the width of the world
CELL = 0.25
# a cell of the grid the routes are found on, in cells of the coast
STRIDE = 2
MARGIN = 12


# --- the survey: what code there is

@functools.lru_cache(None)
def git_files(repo):
    shown = subprocess.run(["git", "-C", os.path.join(ROOT, repo), "ls-files", "-co", "--exclude-standard"], capture_output=True, text=True)
    prefix = "" if repo == "." else repo + "/"
    return sorted({prefix + it for it in shown.stdout.splitlines() if os.path.isfile(os.path.join(ROOT, prefix + it))})


def repo_of(path):
    head = path.split("/")[0]
    return head if head in REPOS else "."


KOTLIN = re.compile(r"^(.*?/)?src/[^/]+/(?:kotlin|java)/(.*)$")


def region_of(path):
    """The region a file lies in: its package in Kotlin, and its folder elsewhere."""
    if path.endswith(".kt"):
        found = KOTLIN.match(path)
        return (os.path.dirname(found.group(2)).replace("/", ".") or "main") if found else None
    return os.path.dirname(path)


def survey(chart):
    """The files of [chart] by region."""
    regions = collections.defaultdict(list)
    for path in git_files(repo_of(chart["root"] + "/")):
        is_ours = path.startswith(chart["root"] + "/") or any(path.startswith(it + "/") for it in chart.get("also", []))
        if is_ours and path.endswith(chart["suffix"]) and not any(it in path for it in chart.get("without", [])):
            region = region_of(path)
            if region:
                regions[region].append(path)
    return dict(regions)


def load_json(path):
    with open(path, encoding="utf-8") as file:
        return json.load(file)


def charts():
    """Every chart of every realm, with its realm and the file it is kept in."""
    found = []
    for realm in load_json(REALMS)["realms"]:
        for it in realm["charts"]:
            path = os.path.join(ROOT, it["file"])
            kept = load_json(path) if os.path.isfile(path) else {"at": [0, 0], "regions": {}}
            found.append({"suffix": realm["suffix"], **it, "realm": realm["id"], "realmAt": realm["at"], "at": kept["at"], "regions": kept["regions"]})
    return found


# --- charting: a spot for each region that has none, which is then never moved

def links_between(regions):
    """How often each pair of regions imports the other."""
    links = collections.Counter()
    for name, paths in regions.items():
        for path in paths:
            for target in re.findall(r"^import ([\w.]+)", open(os.path.join(ROOT, path), encoding="utf-8", errors="replace").read(), re.M):
                other = target.rpartition(".")[0]
                while other and other not in regions:
                    other = other.rpartition(".")[0]
                if other and other != name:
                    links[frozenset((name, other))] += 1
    return links


def chart_regions(chart):
    """Adds the regions of [chart] that have no spot, each beside those it trades with. Returns their names."""
    found = survey(chart)
    placed = chart["regions"]
    new = sorted((it for it in found if it not in placed), key=lambda it: (-len(found[it]), it))
    if not new:
        return []
    links = links_between(found)
    gap = chart.get("gap", 0)
    for name in new:
        size = round(max(1.3, 0.5 * math.sqrt(len(found[name]))), 1)
        spots = [(0, 0)] if not placed else [
            (it["at"][0] + math.cos(turn * math.pi / 18) * (it["size"] + size + gap), it["at"][1] + math.sin(turn * math.pi / 18) * (it["size"] + size + gap))
            for it in placed.values() for turn in range(36)]
        free = [spot for spot in spots if all(math.dist(spot, it["at"]) >= (it["size"] + size + gap) * 0.97 for it in placed.values())]
        def pull(spot):
            return sum((0.15 + links[frozenset((name, other))] ** 0.5) * math.dist(spot, it["at"]) for other, it in placed.items())
        x, y = min(free, key=pull)
        placed[name] = {"at": [round(x, 1), round(y, 1)], "size": size, "terrain": "plains", "lore": ""}
    return new


def write_chart(chart):
    """Keeps a chart with a line to each region, so a change reads as one."""
    rows = [f"    {json.dumps(name)}: {json.dumps(it, ensure_ascii=False)}" for name, it in sorted(chart["regions"].items())]
    with open(os.path.join(ROOT, chart["file"]), "w", encoding="utf-8") as file:
        file.write('{\n  "at": ' + json.dumps(chart["at"]) + ',\n  "regions": {\n' + ",\n".join(rows) + "\n  }\n}\n")


# --- the lay of the land

def seeded(*parts):
    """A number from 0 to 1 that is always the same for [parts]."""
    return int.from_bytes(hashlib.blake2b("/".join(map(str, parts)).encode(), digest_size=6).digest(), "big") / 2 ** 48


@functools.lru_cache(None)
def knot(x, y, salt):
    return seeded("noise", x, y, salt)


def noise(x, y, salt):
    """Smooth noise from -1 to 1, which gives a coast its bays."""
    x0, y0 = math.floor(x), math.floor(y)
    u, v = x - x0, y - y0
    u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v)
    top = knot(x0, y0, salt) * (1 - u) + knot(x0 + 1, y0, salt) * u
    foot = knot(x0, y0 + 1, salt) * (1 - u) + knot(x0 + 1, y0 + 1, salt) * u
    return (top * (1 - v) + foot * v) * 2 - 1


def center(chart, region):
    return (chart["realmAt"][0] + chart["at"][0] + region["at"][0], chart["realmAt"][1] + chart["at"][1] + region["at"][1])


def land_of(chart, number):
    """The cells of [chart], each with the region that holds it as (chart number, region name)."""
    nearest = {}
    for name, region in chart["regions"].items():
        cx, cy = center(chart, region)
        reach = region["size"] * 1.5
        for i in range(math.floor((cx - reach) / CELL), math.ceil((cx + reach) / CELL)):
            for j in range(math.floor((cy - reach) / CELL), math.ceil((cy + reach) / CELL)):
                x, y = (i + 0.5) * CELL, (j + 0.5) * CELL
                # the borders wander as the coast does
                wander = noise(x * 0.9, y * 0.9, 3) * 0.12
                near = math.hypot(x - cx, y - cy) / region["size"] + wander
                if near < 1.2 + noise(x * 0.45, y * 0.45, 1) * 0.2 and near < nearest.get((i, j), (9,))[0]:
                    nearest[i, j] = (near, name)
    land = {cell: (number, name) for cell, (_, name) in nearest.items()}
    fill_lakes(land)
    return land


def fill_lakes(land):
    """Gives water shut in by the land to a neighbor."""
    if not land:
        return
    xs, ys = [it[0] for it in land], [it[1] for it in land]
    box = (min(xs) - 1, max(xs) + 1, min(ys) - 1, max(ys) + 1)
    sea, edge = {(box[0], box[2])}, [(box[0], box[2])]
    while edge:
        i, j = edge.pop()
        for cell in ((i + 1, j), (i - 1, j), (i, j + 1), (i, j - 1)):
            if box[0] <= cell[0] <= box[1] and box[2] <= cell[1] <= box[3] and cell not in sea and cell not in land:
                sea.add(cell)
                edge.append(cell)
    for j in range(box[2], box[3] + 1):
        for i in range(box[0], box[1] + 1):
            if (i, j) not in land and (i, j) not in sea:
                land[i, j] = land[i - 1, j]


def corners_of(land):
    """The points where three or more of the regions and the sea meet, which smoothing leaves, so that no gap opens."""
    around = collections.defaultdict(set)
    for (i, j), owner in land.items():
        for corner in ((i, j), (i + 1, j), (i, j + 1), (i + 1, j + 1)):
            around[corner].add(owner)
    return {(x, y) for (x, y), owners in around.items()
            if len(owners) + any((x - dx, y - dy) not in land for dx in (0, 1) for dy in (0, 1)) > 2}


def outlines(cells, corners):
    """The loops around a set of cells, as lists of points smoothed between [corners], the land on the left."""
    ahead = collections.defaultdict(list)
    for i, j in cells:
        for beside, start, end in (((i, j - 1), (i, j), (i + 1, j)), ((i + 1, j), (i + 1, j), (i + 1, j + 1)),
                                   ((i, j + 1), (i + 1, j + 1), (i, j + 1)), ((i - 1, j), (i, j + 1), (i, j))):
            if beside not in cells:
                ahead[start].append(end)
    loops = []
    while ahead:
        start = next(iter(ahead))
        loop, at, came = [], start, None
        while True:
            ends = ahead[at]
            # where two cells touch at a corner, the turn to the left keeps to the one cell
            to = ends[0] if len(ends) == 1 or came is None else max(ends, key=lambda it: came[0] * (it[1] - at[1]) - came[1] * (it[0] - at[0]))
            ends.remove(to)
            if not ends:
                del ahead[at]
            loop.append(at)
            came, at = (to[0] - at[0], to[1] - at[1]), to
            if at == start:
                break
        loops.append(smooth([(x * CELL, y * CELL) for x, y in loop], 3, True, [it in corners for it in loop]))
    return [it for it in loops if turning(it) > 0.4]


def turning(loop):
    """The area of a loop, below zero for one that runs around water."""
    return sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(loop, loop[1:] + loop[:1])) / 2


def smooth(points, times, is_loop, held=None):
    """Eases each point toward its neighbors, but for those [held] and the ends of a line."""
    for _ in range(times):
        before = points[-1:] + points[:-1]
        after = points[1:] + points[:1]
        eased = [((a[0] + 2 * b[0] + c[0]) / 4, (a[1] + 2 * b[1] + c[1]) / 4) for a, b, c in zip(before, points, after)]
        if held:
            eased = [old if is_held else new for old, new, is_held in zip(points, eased, held)]
        points = eased if is_loop else [points[0], *eased[1:-1], points[-1]]
    return points


def spot_of(path, chart, number, land):
    """Where a file lies in its region. Its name decides, so it stays there whatever comes and goes around it."""
    name = region_of(path)
    region = chart["regions"][name]
    cx, cy = center(chart, region)
    for salt in range(60):
        turn, out = seeded(path, salt, "turn") * math.tau, math.sqrt(seeded(path, salt, "out")) * region["size"] * 0.95
        x, y = cx + math.cos(turn) * out, cy + math.sin(turn) * out
        if land.get((math.floor(x / CELL), math.floor(y / CELL))) == (number, name):
            return x, y
    return cx, cy


# --- the routes, found with A* over land and sea

class Waters:
    """The grid the routes are found on, which knows land from sea."""

    def __init__(self, land):
        self.land = {(i // STRIDE, j // STRIDE) for i, j in land}
        xs, ys = [it[0] for it in self.land], [it[1] for it in self.land]
        pad = int(MARGIN / (CELL * STRIDE))
        self.box = (min(xs) - pad, max(xs) + pad, min(ys) - pad, max(ys) + pad)

    @staticmethod
    def cell(point):
        return math.floor(point[0] / (CELL * STRIDE)), math.floor(point[1] / (CELL * STRIDE))

    def path(self, start, end):
        """The cheapest cells from [start] to [end]. Sea is quicker than land, and boarding costs, so a ship is worth it over a distance."""
        goal = self.cell(end)
        first = self.cell(start)
        costs, came = {first: 0}, {}
        edge = [(0, first)]
        done = set()
        while edge:
            _, at = heapq.heappop(edge)
            if at == goal:
                break
            if at in done:
                continue
            done.add(at)
            is_land = at in self.land
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)):
                to = at[0] + dx, at[1] + dy
                if not (self.box[0] <= to[0] <= self.box[1] and self.box[2] <= to[1] <= self.box[3]):
                    continue
                to_land = to in self.land
                cost = costs[at] + (1.41 if dx and dy else 1) * (1 if to_land else 0.8) + (6 if to_land != is_land else 0)
                if cost < costs.get(to, math.inf):
                    costs[to], came[to] = cost, at
                    wide, tall = abs(to[0] - goal[0]), abs(to[1] - goal[1])
                    heapq.heappush(edge, (cost + 0.8 * (max(wide, tall) + 0.41 * min(wide, tall)), to))
        cells = [goal]
        while cells[-1] in came:
            cells.append(came[cells[-1]])
        return cells[::-1]

    def track(self, stops):
        """The way through [stops], as runs by land and by sea, each a kind and its points."""
        runs = []
        for start, end in zip(stops, stops[1:]):
            cells = self.path(start, end)
            size = CELL * STRIDE
            points = [start, *(((x + 0.5) * size, (y + 0.5) * size) for x, y in cells[1:-1]), end]
            points = smooth(points, 6, False)
            kinds = ["land" if it in self.land else "sea" for it in cells] if len(cells) > 1 else ["land", "land"]
            for i in range(1, len(points)):
                kind = kinds[min(i, len(kinds) - 1)]
                if not runs or runs[-1][0] != kind or runs[-1][1][-1] != points[i - 1]:
                    runs.append((kind, [points[i - 1]]))
                runs[-1][1].append(points[i])
        return runs


# --- the map the page draws

def on_globe(point):
    """A point of the plane as longitude and latitude, through the projection the map undoes."""
    return [round(point[0], 3), round(math.degrees(math.atan(math.sinh(math.radians(point[1])))), 3)]


def feature(shape, coordinates, **properties):
    return {"type": "Feature", "geometry": {"type": shape, "coordinates": coordinates}, "properties": properties}


def lines_of_track(runs, **properties):
    return [feature("LineString", [on_globe(it) for it in points], kind=kind, **properties) for kind, points in runs]


def resolve(stop, places):
    """The place a stop names, as `web:signInForm`."""
    chart, _, name = stop.partition(":")
    found = [path for path, it in places.items() if it["chart"] == chart and it["name"] == name]
    return found[0] if len(found) == 1 else None


def geography():
    """All that follows from the charts, the routes and the names of the files, kept until one of those changes."""
    listed = charts()
    surveys = [survey(it) for it in listed]
    routes = load_json(REALMS)["routes"]
    key = hashlib.sha256(json.dumps([listed, surveys, routes, open(os.path.abspath(__file__), encoding="utf-8").read()]).encode()).hexdigest()
    kept = os.path.join(DATA, "realm-kept.json")
    if os.path.isfile(kept):
        value = load_json(kept)
        if value["key"] == key:
            return value
    land, regions, coasts, places = {}, [], [], {}
    for number, (chart, found) in enumerate(zip(listed, surveys)):
        own = land_of(chart, number)
        land.update(own)
        corners = corners_of(own)
        by_region = collections.defaultdict(set)
        for cell, (_, name) in own.items():
            by_region[name].add(cell)
        for name, cells in by_region.items():
            shape = [[[on_globe(it) for it in [*loop, loop[0]]]] for loop in outlines(cells, corners)]
            region = chart["regions"][name]
            regions.append({"id": f"{chart['id']}/{name}", "chart": chart["id"], "name": name, "terrain": region["terrain"], "lore": region["lore"],
                            "size": region["size"], "at": on_globe(center(chart, region)), "shape": shape})
        coasts.append({"id": chart["id"], "realm": chart["realm"], "shape": [[[on_globe(it) for it in [*loop, loop[0]]]] for loop in outlines(set(own), corners)]})
        for name, paths in found.items():
            for path in paths if name in chart["regions"] else []:
                places[path] = {"chart": chart["id"], "region": name, "name": os.path.basename(path).rsplit(".", 1)[0], "at": spot_of(path, chart, number, own)}
    waters = Waters(land)
    tracks, lost = [], []
    for route in routes:
        stops = [(it, resolve(it, places)) for it in route["stops"]]
        lost += [f"{route['id']}: {it}" for it, path in stops if not path]
        known = [path for _, path in stops if path]
        tracks.append({"id": route["id"], "name": route["name"], "stops": known, "lines": lines_of_track(waters.track([places[it]["at"] for it in known]), route=route["id"])})
    value = {"key": key, "regions": regions, "coasts": coasts, "places": places, "tracks": tracks, "lost": lost,
             "land": sorted(waters.land), "box": waters.box}
    with open(kept + ".tmp", "w", encoding="utf-8") as file:
        json.dump(value, file)
    os.replace(kept + ".tmp", kept)
    return value


def lately():
    """How many commits of the last [LATELY_DAYS] days touched each file."""
    counts = collections.Counter()
    for repo in REPOS:
        prefix = "" if repo == "." else repo + "/"
        shown = subprocess.run(["git", "-C", os.path.join(ROOT, repo), "log", f"--since={LATELY_DAYS} days ago", "--name-only", "--format="], capture_output=True, text=True)
        counts.update(prefix + it for it in shown.stdout.splitlines() if it)
    return counts


def build():
    """Writes the map to `realm.js`."""
    git_files.cache_clear()
    land = geography()
    recent = lately()
    held = collections.defaultdict(list)
    for path, it in land["places"].items():
        held[f"{it['chart']}/{it['region']}"].append(path)
    features = collections.defaultdict(list)
    for it in land["regions"]:
        paths = held[it["id"]]
        folders = sorted({os.path.dirname(path) for path in paths})
        readme = next((f"{folder}/README.md" for folder in folders if os.path.isfile(os.path.join(ROOT, folder, "README.md"))), None)
        facts = {"id": it["id"], "chart": it["chart"], "name": it["name"], "terrain": it["terrain"], "lore": it["lore"], "files": len(paths),
                 "recent": sum(recent[path] for path in paths), "size": it["size"], "isFogged": readme is None, "readme": readme or ""}
        features["regions"].append(feature("MultiPolygon", it["shape"], **facts))
        features["regionNames"].append(feature("Point", it["at"], **{**facts, "short": it["name"].split("." if "." in it["name"] else "/")[-1]}))
    for it in land["coasts"]:
        features["coasts"].append(feature("MultiPolygon", it["shape"], id=it["id"], realm=it["realm"]))
    kind_of = kind_finder()
    families = {it["id"]: it["family"] for it in load_json(KINDS)["kinds"]}
    for path, it in land["places"].items():
        if not os.path.isfile(os.path.join(ROOT, path)):
            continue
        features["places"].append(feature("Point", on_globe(it["at"]), id=path, name=it["name"], region=f"{it['chart']}/{it['region']}",
                                          kind=(kind := kind_of(path, it["name"])), family=families[kind], recent=recent[path], bulk=os.path.getsize(os.path.join(ROOT, path))))
    for it in land["tracks"]:
        features["tracks"] += it["lines"]
    realms = load_json(REALMS)["realms"]
    marks = load_json(KINDS)
    value = {"kinds": {it["id"]: {**{key: it[key] for key in ("name", "lore", "family")}, **drawing_of(it["icon"])} for it in marks["kinds"]},
             "families": marks["families"],
             "terrains": {name: drawing_of(icon) for name, icon in marks["terrains"].items()},
             "realms": [{"id": it["id"], "name": it["name"], "charts": [chart["id"] for chart in it["charts"]]} for it in realms],
             "routes": [{"id": it["id"], "name": it["name"], "stops": it["stops"]} for it in land["tracks"]],
             "layers": {name: {"type": "FeatureCollection", "features": it} for name, it in features.items()}}
    draft = os.path.join(DATA, f"realm.js.{os.getpid()}.tmp")
    with open(draft, "w", encoding="utf-8") as file:
        file.write("realm(" + json.dumps(value, ensure_ascii=False, separators=(",", ":")) + ");\n")
    os.replace(draft, os.path.join(DATA, "realm.js"))
    return land


# --- the kinds of place

INTERFACE = re.compile(r"@Composable|fun (?:<.*?> )?(?:FlowContent|AppendScope|ViewScope|HTMLTag|[A-Z]+)\.")


def declared(path, name):
    """What a file declares, in the words `placeKinds.json` uses: that of its own name first, and else its functions."""
    if not path.endswith(".kt"):
        return "script"
    text = open(os.path.join(ROOT, path), encoding="utf-8", errors="replace").read()
    own = re.search(rf"^(?:[a-z]+ )*?((?:data |value |enum )?class|interface|object) {re.escape(name)}\b", text, re.M)
    if own:
        word = own.group(1)
        return "data" if word in ("data class", "value class") else word.split()[0]
    if INTERFACE.search(text):
        return "ui"
    return "function"


def kind_finder():
    """Tells the kind of place a file is: by the word its name opens or ends with, or else by what it declares."""
    kinds = load_json(KINDS)["kinds"]
    by = {part: {word: it["id"] for it in kinds for word in it.get(part, [])} for part in ("endings", "opens", "declares")}

    def kind_of(path, name):
        # a platform's half of a file is of the same kind, as MicScribe.desktop
        name = name.split(".")[0]
        words = [it[0].upper() + it[1:] for it in re.findall(r"[A-Z]?[a-z0-9]+|[A-Z]+(?![a-z])", name)]
        verb = re.match(r"[a-z]*", name).group()
        if len(words) > 1 and verb in by["opens"]:
            return by["opens"][verb]
        ending = by["endings"].get(words[-1]) if words else None
        # a type of one word names a thing, as Event does, though Event may end the name of another
        if ending and (len(words) > 1 or declared(path, name) not in ("data", "enum")):
            return ending
        return by["declares"][declared(path, name)]

    return kind_of


def drawing_of(icon):
    """The shapes of an icon of the site without the frame around them, from its filled cut when it has one."""
    filled = os.path.join(ICONS, f"{icon}-filled.svg")
    is_filled = os.path.isfile(filled)
    text = open(filled if is_filled else os.path.join(ICONS, f"{icon}-small.svg"), encoding="utf-8").read()
    return {"icon": icon, "isFilled": is_filled, "drawing": re.sub(r"\s+", " ", text[text.index(">") + 1:text.rindex("</svg>")]).strip()}


# --- where a piece of work lies

def places_in(text):
    """The files of the realm that [text] names by path."""
    found = re.findall(r"[\w./-]+\.(?:kt|py|js)\b", text)
    known = geography()["places"]
    return [it for it in dict.fromkeys(found) if it in known]


def track_of(paths):
    """The way through the places of [paths], each next the nearest still to visit, as map features."""
    land = geography()
    left = [land["places"][it]["at"] for it in paths if it in land["places"]]
    if len(left) < 2:
        return []
    stops = [left.pop(0)]
    while left:
        stops.append(left.pop(min(range(len(left)), key=lambda it: math.dist(left[it], stops[-1]))))
    waters = Waters.__new__(Waters)
    waters.land, waters.box = {tuple(it) for it in land["land"]}, land["box"]
    return lines_of_track(waters.track(stops))


def route_ids():
    return [it["id"] for it in load_json(REALMS)["routes"]]


def chart_command(args):
    for chart in charts():
        new = chart_regions(chart)
        gone = [it for it in chart["regions"] if it not in survey(chart)]
        if new:
            write_chart(chart)
        print(f"{chart['id']}: {len(chart['regions'])} regions" + (f", new: {', '.join(new)}" if new else "") + (f", no longer in the code: {', '.join(gone)}" if gone else ""))


def check():
    """What is wrong with the charts: land that overlaps, terrain with no mark, a region with no lore, a stop that is lost."""
    listed = charts()
    terrains = load_json(KINDS)["terrains"]
    wrong = []
    for i, a in enumerate(listed):
        for name, it in a["regions"].items():
            if it["terrain"] not in terrains:
                wrong.append(f"{a['id']}/{name}: no terrain '{it['terrain']}'")
            if not it["lore"]:
                wrong.append(f"{a['id']}/{name}: no lore")
            for b in listed[i + 1:]:
                for other, that in b["regions"].items():
                    if math.dist(center(a, it), center(b, that)) < (it["size"] + that["size"]) * 1.4 + 1:
                        wrong.append(f"{a['id']}/{name} runs into {b['id']}/{other}")
    return wrong + [f"a lost stop on {it}" for it in geography()["lost"]]


def build_command(args):
    land = build()
    print(f"{len(land['regions'])} regions, {len(land['places'])} places, {len(land['tracks'])} routes")
    for it in check():
        print(it)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    commands = parser.add_subparsers(required=True)
    commands.add_parser("chart", help="give each uncharted region a spot").set_defaults(run=chart_command)
    commands.add_parser("build", help="write the map, and say what is wrong with the charts").set_defaults(run=build_command)
    chosen = parser.parse_args()
    sys.exit(chosen.run(chosen))
