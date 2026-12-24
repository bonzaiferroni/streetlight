// The map of the realm, drawn with MapLibre from logs/bonvoya/realm.js. The page keeps one of it, moves its element
// between the overview and the sidebar, and tells it what to show with `realmMap.show`.
const realmMap = (() => {
    // the map is read anew this often, for the work done since
    const RENEW_MS = 5 * 60 * 1000;
    const TIGHTEST = 5.4;
    const NONE = { type: "FeatureCollection", features: [] };
    // each terrain's mark, on a square of 24
    const MARKS = {
        plains: "M3 17q4-4 9 0t9 0M6 12q3-3 6 0t6 0",
        forest: "M8 4l5 8h-3l4 6H2l4-6H3zM17 8l4 6h-2l3 4h-6M8 18v3",
        town: "M3 20V12l5-4 5 4v8zM13 20v-6l4-3 4 3v6zM7 20v-4h2v4",
        city: "M2 20V10h5v10M7 20V4h6v16M13 20V8h4v12M17 20v-7h5v7M9 8h2M9 12h2",
        mountain: "M2 20l7-13 4 7 3-4 6 10zM7 11l2 2 2-2",
        harbor: "M12 7v14M8 10h8M4 14q1 7 8 7t8-7M12 7a2 2 0 1 0 0-4 2 2 0 0 0 0 4",
        library: "M12 6q-4-3-9-2v14q5-1 9 2 4-3 9-2V4q-5-1-9 2v14",
        workshop: "M4 20l9-9M11 5l8 8 2-3-7-7q-4-1-6 1z",
        dungeon: "M4 21V10a8 7 0 0 1 16 0v11zM9 21V9M15 21V9M4 15h16",
        tower: "M8 21l1-12h6l1 12zM7 9V4h2v2h2V4h2v2h2V4h2v5zM12 13v3",
        ruins: "M4 21V8h4v13M11 21v-7h4v7M18 21v-10l3 2v8M2 21h20M4 5h4",
    };
    const TINTS = { forest: "wood", mountain: "rock", dungeon: "rock", tower: "rock", ruins: "sand", plains: "sand" };

    const element = el("div", { class: "realm" });
    const frame = el("div", { class: "realm-map", role: "region", "aria-label": "Map of the realm" });
    const caption = el("div", { class: "realm-caption", "aria-live": "polite" });
    element.append(frame, caption);

    let realm = null;
    let map = null;
    let isReady = false;
    let shown = { where: [], track: [], routes: [], isWhole: true };
    let shownKey = null;
    let picked = null;
    let shipMarker = null;
    let renewedAt = 0;

    window.realm = value => { realm = value; };

    const regionOf = id => realm.layers.regions.features.find(it => it.properties.id === id);
    const placeOf = path => realm?.layers.places.features.find(it => it.properties.id === path);
    const realmOf = chart => realm.realms.find(it => it.charts.includes(chart));
    const collection = features => ({ type: "FeatureCollection", features });

    /** A color of the page's palette as the map can read it, for the light or the dark in force. */
    function color(name) {
        const probe = el("span", { style: `color: var(${name})` });
        document.body.append(probe);
        const value = getComputedStyle(probe).color;
        probe.remove();
        return value;
    }

    function palette() {
        return Object.fromEntries(["deep", "mid", "shallow", "land", "wood", "rock", "sand", "ink", "ink-soft", "route", "page", "glow"].map(it => [it, color(`--${it}`)]));
    }

    /** Points of the map in pixels at zoom 0 grow twofold with each zoom, as the land does. */
    const spread = (pixels, most = 24) => ["interpolate", ["exponential", 2], ["zoom"], 0, pixels, most, pixels * 2 ** most];

    function styleOf(tone) {
        const terrain = ["match", ["get", "terrain"], ...Object.entries(TINTS).flatMap(([it, tint]) => [it, tone[tint]]), tone.land];
        const caslon = ["Libre Caslon Text Bold", "Libre Caslon Text", "Georgia"];
        const halo = { "text-color": tone.ink, "text-halo-color": tone.page, "text-halo-width": 1.4 };
        const byKind = kind => ["==", ["get", "kind"], kind];
        const source = name => ({ type: "geojson", data: realm.layers[name] ?? NONE });
        return {
            version: 8,
            sources: {
                coasts: source("coasts"), regions: source("regions"), regionNames: source("regionNames"), places: source("places"), tracks: source("tracks"),
                names: { type: "geojson", data: namesOf() }, course: { type: "geojson", data: NONE }, here: { type: "geojson", data: NONE },
            },
            layers: [
                { id: "deep", type: "background", paint: { "background-color": tone.deep } },
                { id: "shoal-outer", type: "line", source: "coasts", layout: { "line-join": "round" }, paint: { "line-color": tone.mid, "line-width": spread(5) } },
                { id: "shoal-inner", type: "line", source: "coasts", layout: { "line-join": "round" }, paint: { "line-color": tone.shallow, "line-width": spread(2.2) } },
                { id: "land", type: "fill", source: "coasts", paint: { "fill-color": tone.land } },
                { id: "terrain", type: "fill", source: "regions", paint: { "fill-color": terrain, "fill-antialias": false } },
                { id: "borders", type: "line", source: "regions", minzoom: 1.6, paint: { "line-color": tone.ink, "line-opacity": 0.3, "line-width": 1, "line-dasharray": [3, 2] } },
                { id: "fog", type: "fill", source: "regions", filter: ["get", "isFogged"], paint: { "fill-color": tone.page, "fill-opacity": 0.45 } },
                { id: "coast", type: "line", source: "coasts", layout: { "line-join": "round" }, paint: { "line-color": tone.ink, "line-width": 1.3 } },
                { id: "glow", type: "circle", source: "places", filter: [">", ["get", "recent"], 0], paint: {
                    "circle-color": tone.glow, "circle-blur": 1,
                    "circle-opacity": ["interpolate", ["linear"], ["get", "recent"], 1, 0.3, 8, 0.75],
                    "circle-radius": ["interpolate", ["exponential", 2], ["zoom"], 0, 2, 2, 5, 6, 22] } },
                { id: "roads", type: "line", source: "tracks", filter: byKind("land"), layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.ink, "line-opacity": 0.35, "line-width": 1.4 } },
                { id: "lanes", type: "line", source: "tracks", filter: byKind("sea"), layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.ink, "line-opacity": 0.45, "line-width": 1.4, "line-dasharray": [0.1, 3] } },
                { id: "roads-lit", type: "line", source: "tracks", filter: ["all", byKind("land"), false], layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.route, "line-width": 2.2 } },
                { id: "lanes-lit", type: "line", source: "tracks", filter: ["all", byKind("sea"), false], layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.route, "line-width": 2.2, "line-dasharray": [0.1, 2.4] } },
                { id: "course-land", type: "line", source: "course", filter: byKind("land"), layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.route, "line-width": 3.5 } },
                { id: "course-sea", type: "line", source: "course", filter: byKind("sea"), layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.route, "line-width": 3.5, "line-dasharray": [0.1, 2] } },
                { id: "places", type: "circle", source: "places", minzoom: 3.6, paint: {
                    "circle-color": ["case", [">", ["get", "recent"], 0], tone.route, tone.ink],
                    "circle-radius": ["interpolate", ["linear"], ["zoom"], 3.6, 1, 6, 3, 9, 5],
                    "circle-stroke-color": tone.page, "circle-stroke-width": ["interpolate", ["linear"], ["zoom"], 5, 0, 7, 1.5] } },
                { id: "here", type: "circle", source: "here", paint: { "circle-color": tone.page, "circle-stroke-color": tone.route, "circle-stroke-width": 3, "circle-radius": 5 } },
                // what is on deck is named first, then the largest
                { id: "here-names", type: "symbol", source: "here", layout: { "text-field": ["get", "name"], "text-font": ["Fira Sans SemiBold", "Fira Sans"], "text-size": 13, "text-variable-anchor": ["top", "bottom", "left", "right"], "text-radial-offset": 0.8, "text-padding": 4 }, paint: { ...halo, "text-color": tone.route } },
                { id: "place-names", type: "symbol", source: "places", minzoom: 4.8, layout: { "text-field": ["get", "name"], "text-font": ["Fira Sans Medium", "Fira Sans"], "text-size": 11.5, "text-variable-anchor": ["top", "bottom", "left", "right"], "text-radial-offset": 0.6, "text-padding": 6, "symbol-sort-key": ["-", 0, ["get", "bulk"]] }, paint: halo },
                { id: "marks", type: "symbol", source: "regionNames", minzoom: 2, maxzoom: 7, layout: { "icon-image": ["get", "terrain"], "icon-size": ["interpolate", ["linear"], ["zoom"], 2, 0.45, 5, 1], "text-field": ["get", "short"], "text-font": caslon, "text-size": ["interpolate", ["linear"], ["zoom"], 2, 11, 5, 17], "text-anchor": "top", "text-offset": [0, 0.7], "text-optional": false, "icon-padding": 0, "text-padding": 2, "symbol-sort-key": ["-", 0, ["get", "size"]] }, paint: halo },
                { id: "charts", type: "symbol", source: "names", maxzoom: 3, filter: ["==", ["get", "kind"], "chart"], layout: { "text-field": ["get", "name"], "text-font": caslon, "text-size": ["interpolate", ["linear"], ["zoom"], 0, 11, 2.5, 22], "symbol-sort-key": ["-", 0, ["get", "size"]], "text-padding": 1 }, paint: { ...halo, "text-opacity": ["interpolate", ["linear"], ["zoom"], 2, 1, 2.9, 0] } },
                { id: "realms", type: "symbol", source: "names", maxzoom: 2.6, filter: ["==", ["get", "kind"], "realm"], layout: { "text-field": ["get", "name"], "text-font": ["Libre Caslon Text", "Georgia"], "text-size": ["interpolate", ["linear"], ["zoom"], 0, 13, 2, 24], "text-letter-spacing": 0.12, "text-padding": 1 }, paint: { ...halo, "text-color": tone["ink-soft"] } },
            ],
        };
    }

    const cornersOf = features => {
        const bounds = new maplibregl.LngLatBounds();
        const walk = it => typeof it[0] === "number" ? bounds.extend(it) : it.forEach(walk);
        features.forEach(it => walk(it.geometry.coordinates));
        return bounds;
    };

    /** The names of the continents at their middle, and of the realms above their land. */
    function namesOf() {
        const point = (at, properties) => ({ type: "Feature", geometry: { type: "Point", coordinates: at }, properties });
        const coasts = realm.layers.coasts.features;
        const charts = coasts.filter(it => realmOf(it.properties.id).charts.length > 1).map(it => {
            const bounds = cornersOf([it]);
            return point(bounds.getCenter().toArray(), { kind: "chart", name: it.properties.id, size: bounds.getEast() - bounds.getWest() });
        });
        const realms = realm.realms.map(it => {
            const bounds = cornersOf(coasts.filter(coast => coast.properties.realm === it.id));
            return point([bounds.getCenter().lng, Math.min(bounds.getNorth() + 5, 80)], { kind: "realm", name: it.name });
        });
        return collection([...charts, ...realms]);
    }

    /** Gives the map the marks of the terrains, in the ink in force. */
    function addMarks(tone) {
        for (const [name, d] of Object.entries(MARKS)) {
            const canvas = el("canvas", { width: 48, height: 48 });
            const pen = canvas.getContext("2d");
            pen.scale(2, 2);
            pen.lineJoin = pen.lineCap = "round";
            for (const [width, stroke] of [[4.5, tone.page], [1.7, tone.ink]]) {
                pen.lineWidth = width;
                pen.strokeStyle = stroke;
                pen.stroke(new Path2D(d));
            }
            if (map.hasImage(name)) map.removeImage(name);
            map.addImage(name, pen.getImageData(0, 0, 48, 48), { pixelRatio: 2 });
        }
    }

    function dress() {
        const tone = palette();
        isReady = false;
        map.setStyle(styleOf(tone), { diff: false });
        map.once("style.load", () => {
            addMarks(tone);
            isReady = true;
            light();
        });
    }

    /** Lights what is shown: the trade routes, the course of the work, and its places. */
    function light() {
        if (!isReady) return;
        const isLit = ["in", ["get", "route"], ["literal", shown.routes]];
        for (const [layer, kind] of [["roads-lit", "land"], ["lanes-lit", "sea"]]) map.setFilter(layer, ["all", ["==", ["get", "kind"], kind], isLit]);
        map.getSource("course").setData(collection(shown.track));
        const here = shown.where.map(placeOf).filter(Boolean);
        map.getSource("here").setData(collection(here));
        const berth = here[0] ?? placeOf(realm.routes.find(it => it.id === shown.routes[0])?.stops[0]);
        shipMarker ??= new maplibregl.Marker({ element: shipOf(), anchor: "bottom", offset: [0, -4] });
        if (berth) shipMarker.setLngLat(berth.geometry.coordinates).addTo(map);
        else shipMarker.remove();
    }

    function shipOf() {
        const ship = svg("svg", { class: "ship", viewBox: "-26 -38 52 50", width: 30, height: 29, "aria-hidden": "true" });
        ship.append(svg("path", { d: "M-2-34V-8H-18ZM3-28L18-8H3ZM-22-4H22L14 8H-14Z" }));
        return ship;
    }

    /** Sails the view to what is shown, no closer than its names can be read. */
    function sail(isAtOnce) {
        if (!map) return;
        const here = shown.where.map(placeOf).filter(Boolean);
        const lit = realm.layers.tracks.features.filter(it => shown.routes.includes(it.properties.route));
        const features = here.length ? here : lit.length && !shown.isWhole ? lit : realm.layers.coasts.features;
        map.fitBounds(cornersOf(features), { padding: here.length ? 60 : 24, maxZoom: here.length > 1 ? TIGHTEST : 4.6, duration: isAtOnce ? 0 : 1600 });
    }

    function pick(properties, isPlace) {
        picked = isPlace ? { path: properties.id } : { region: properties.id };
        describe();
    }

    /** Writes under the map what was picked on it, or a word on how to read it. */
    function describe() {
        if (!realm) return;
        const region = picked && regionOf(picked.region ?? placeOf(picked.path)?.properties.region)?.properties;
        if (!region) {
            caption.replaceChildren(el("p", {}, `A glow is work of the last ${LATELY_DAYS} days. Fog lies where no README does.`));
            return;
        }
        const facts = [plural(region.files, "file"), region.recent ? `${plural(region.recent, "change")} of late` : "quiet of late"].join(" · ");
        const place = picked.path && placeOf(picked.path)?.properties;
        const quiet = { class: "quiet" };
        caption.replaceChildren(
            crumbsOf(region.id, place ? [place] : []),
            el("p", { class: "lore" }, region.lore),
            el("p", {}, facts, region.readme ? [" · ", el("a", { href: hrefOf(region.readme), target: "_blank" }, "README")] : " · no README",
                place ? [" · ", el("a", { href: hrefOf(place.id), target: "_blank" }, "The code")] : null),
            button("The whole map", () => { picked = null; describe(); sail(); }, quiet));
    }

    /** The place of a region and its files, from the realm down: each crumb sails the map to it. */
    function crumbsOf(id, places) {
        const region = regionOf(id).properties;
        const home = realmOf(region.chart);
        const go = (label, features, maxZoom, choice) => button(label, () => {
            picked = choice;
            describe();
            map?.fitBounds(cornersOf(features), { padding: 40, maxZoom, duration: 1400 });
        }, { class: "crumb" });
        const coasts = realm.layers.coasts.features;
        return el("ol", { class: "crumbs where" },
            el("li", {}, go(home.name, coasts.filter(it => it.properties.realm === home.id), 3, null)),
            home.charts.length > 1 ? el("li", {}, go(region.chart, coasts.filter(it => it.properties.id === region.chart), 4, null)) : null,
            el("li", {}, go(region.name, [regionOf(id)], 6, { region: id })),
            places.length ? el("li", {}, ...places.flatMap((it, i) => [i ? ", " : null, go(it.name, [placeOf(it.id)], 7.5, { path: it.id })])) : null);
    }

    /** The crumbs of each region that [paths] lie in, or `null` when they are on no map. */
    function where(paths) {
        const regions = new Map();
        for (const place of realm ? (paths ?? []).map(placeOf).filter(Boolean) : []) {
            const { region } = place.properties;
            regions.set(region, [...(regions.get(region) ?? []), place.properties]);
        }
        if (!regions.size) return null;
        return el("nav", { class: "where-list", "aria-label": "Where it lies" }, ...[...regions].map(([id, places]) => crumbsOf(id, places)));
    }

    /** Shows the [where] and [track] of the work on deck, and the trade [routes] of a voyage. */
    function show(value) {
        shown = { where: [], track: [], routes: [], isWhole: false, ...value };
        const key = JSON.stringify([shown.where, shown.routes, shown.isWhole]);
        const isNew = key !== shownKey;
        const isFirst = shownKey === null;
        shownKey = key;
        if (!map) return;
        light();
        // moved to another part of the page, the map takes its new size first
        requestAnimationFrame(() => {
            map.resize();
            if (isNew) {
                picked = null;
                describe();
                sail(isFirst);
            }
        });
    }

    function open() {
        map = new maplibregl.Map({
            container: frame, style: { version: 8, sources: {}, layers: [] }, center: [20, 0], zoom: 0.5, minZoom: -1, maxZoom: 10,
            renderWorldCopies: false, dragRotate: false, pitchWithRotate: false, touchPitch: false, attributionControl: false,
        });
        map.touchZoomRotate.disableRotation();
        map.addControl(new maplibregl.NavigationControl({ showCompass: false }), "top-right");
        map.on("click", event => {
            if (!isReady) return;
            const near = [[event.point.x - 6, event.point.y - 6], [event.point.x + 6, event.point.y + 6]];
            const place = map.getZoom() >= 4.4 ? map.queryRenderedFeatures(near, { layers: ["here", "places"] })[0] : null;
            const region = map.queryRenderedFeatures(event.point, { layers: ["terrain"] })[0];
            if (place) pick(place.properties, true);
            else if (region) pick(region.properties, false);
            else { picked = null; describe(); }
        });
        matchMedia("(prefers-color-scheme: dark)").addEventListener("change", dress);
        new MutationObserver(dress).observe(document.documentElement, { attributes: true, attributeFilter: ["class"] });
        dress();
        sail(true);
        describe();
    }

    /** Reads the map when it is new or old, then draws the page again so its crumbs are found. */
    async function renew() {
        if (Date.now() - renewedAt < RENEW_MS) return;
        renewedAt = Date.now();
        const had = Boolean(realm);
        await load("realm");
        if (!realm) {
            caption.replaceChildren(el("p", {}, "No map yet. Draw it with tools/bonvoya/realm.py build."));
            return;
        }
        // the map's labels are drawn with the page's fonts, which must be here first
        await Promise.allSettled(["700 16px 'Libre Caslon Text'", "400 16px 'Libre Caslon Text'", "500 12px 'Fira Sans'", "600 12px 'Fira Sans'"].map(it => document.fonts.load(it)));
        if (map) dress();
        else {
            try {
                open();
            } catch (error) {
                map = null;
                console.error(error);
                frame.replaceChildren(el("p", { class: "gist" }, "The map needs WebGL and MapLibre, and one of them is missing."));
            }
        }
        if (!had && fleetNow) draw();
    }

    return { element, show, where, renew };
})();
