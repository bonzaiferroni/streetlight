// The map of the realm, drawn with MapLibre from logs/bonvoya/realm.js. The page keeps one of it, moves its element
// between the overview and the sidebar, and tells it what to show with `realmMap.show`.
const realmMap = (() => {
    // the map is read anew this often, for the work done since
    const RENEW_MS = 5 * 60 * 1000;
    // the work the map glows with, as realm.py counts it
    const LATELY_DAYS = 14;
    const TIGHTEST = 5.4;
    // from this zoom every place shows its icon, and before it, a dot
    const ICONS_FROM = 5.2;
    const NONE = { type: "FeatureCollection", features: [] };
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
    let hereMarkers = [];
    let renewedAt = 0;
    let dressed = 0;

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
        return Object.fromEntries(["deep", "mid", "shallow", "land", "wood", "rock", "sand", "ink", "ink-soft", "route", "page", "glow", ...Object.keys(realm.families)].map(it => [it, color(`--${it}`)]));
    }

    /** Points of the map in pixels at zoom 0 grow twofold with each zoom, as the land does. */
    const spread = (pixels, most = 24) => ["interpolate", ["exponential", 2], ["zoom"], 0, pixels, most, pixels * 2 ** most];

    function styleOf(tone) {
        const terrain = ["match", ["get", "terrain"], ...Object.entries(TINTS).flatMap(([it, tint]) => [it, tone[tint]]), tone.land];
        const caslon = ["Libre Caslon Text Bold", "Libre Caslon Text", "Georgia"];
        const halo = { "text-color": tone.ink, "text-halo-color": tone.page, "text-halo-width": 1.4 };
        const family = ["match", ["get", "family"], ...Object.keys(realm.families).flatMap(it => [it, tone[it]]), tone.ink];
        const byKind = kind => ["==", ["get", "kind"], kind];
        const source = name => ({ type: "geojson", data: realm.layers[name] ?? NONE });
        return {
            version: 8,
            sources: {
                coasts: source("coasts"), regions: source("regions"), regionNames: source("regionNames"), places: source("places"), tracks: source("tracks"),
                names: { type: "geojson", data: namesOf() }, course: { type: "geojson", data: NONE }, here: { type: "geojson", data: NONE }, picked: { type: "geojson", data: NONE },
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
                    "circle-opacity": ["interpolate", ["linear"], ["get", "recent"], 1, 0.4, 8, 0.85],
                    "circle-radius": ["interpolate", ["exponential", 2], ["zoom"], 0, 2, 2, 5, 6, 30, 8, 44] } },
                { id: "roads", type: "line", source: "tracks", filter: byKind("land"), layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.ink, "line-opacity": 0.35, "line-width": 1.4 } },
                { id: "lanes", type: "line", source: "tracks", filter: byKind("sea"), layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.ink, "line-opacity": 0.45, "line-width": 1.4, "line-dasharray": [0.1, 3] } },
                { id: "roads-lit", type: "line", source: "tracks", filter: ["all", byKind("land"), false], layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.route, "line-width": 2.2 } },
                { id: "lanes-lit", type: "line", source: "tracks", filter: ["all", byKind("sea"), false], layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.route, "line-width": 2.2, "line-dasharray": [0.1, 2.4] } },
                { id: "course-land", type: "line", source: "course", filter: byKind("land"), layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.route, "line-width": 3.5 } },
                { id: "course-sea", type: "line", source: "course", filter: byKind("sea"), layout: { "line-join": "round", "line-cap": "round" }, paint: { "line-color": tone.route, "line-width": 3.5, "line-dasharray": [0.1, 2] } },
                { id: "places", type: "circle", source: "places", minzoom: 3.6, maxzoom: ICONS_FROM, paint: {
                    "circle-color": family,
                    "circle-radius": ["interpolate", ["linear"], ["zoom"], 3.6, 1.2, ICONS_FROM, 3],
                    "circle-stroke-color": tone.page, "circle-stroke-width": ["interpolate", ["linear"], ["zoom"], 4.6, 0, ICONS_FROM, 1] } },
                // what is picked: a region lit within a strong border, and a place ringed
                { id: "picked-region", type: "fill", source: "picked", filter: ["!=", ["geometry-type"], "Point"], paint: { "fill-color": tone.page, "fill-opacity": 0.35 } },
                { id: "picked-border", type: "line", source: "picked", filter: ["!=", ["geometry-type"], "Point"], layout: { "line-join": "round" }, paint: { "line-color": tone.ink, "line-width": 3.5 } },
                { id: "picked-place", type: "circle", source: "picked", filter: ["==", ["geometry-type"], "Point"], paint: { "circle-color": tone.page, "circle-opacity": 0.6, "circle-stroke-color": tone.ink, "circle-stroke-width": 3, "circle-radius": 18 } },
                { id: "here", type: "circle", source: "here", paint: { "circle-color": tone.page, "circle-stroke-color": tone.route, "circle-stroke-width": 3, "circle-radius": 13 } },
                { id: "place-names", type: "symbol", source: "places", minzoom: ICONS_FROM, layout: { "icon-allow-overlap": true, "icon-image": ["concat", "kind-", ["get", "kind"]], "icon-size": ["interpolate", ["linear"], ["zoom"], ICONS_FROM, 0.7, 7.5, 1.15], "icon-padding": 1, "text-optional": true, "text-field": ["get", "name"], "text-font": ["Fira Sans Medium", "Fira Sans"], "text-size": 11.5, "text-variable-anchor": ["top", "bottom", "left", "right"], "text-radial-offset": 1.2, "text-padding": 4, "symbol-sort-key": ["-", 0, ["get", "bulk"]] }, paint: halo },
                { id: "marks", type: "symbol", source: "regionNames", minzoom: 2, maxzoom: 7, layout: { "icon-image": ["get", "terrain"], "icon-size": ["interpolate", ["linear"], ["zoom"], 2, 0.45, 5, 1], "text-field": ["get", "short"], "text-font": caslon, "text-size": ["interpolate", ["linear"], ["zoom"], 2, 11, 5, 17], "text-anchor": "top", "text-offset": [0, 0.7], "text-optional": false, "icon-padding": 0, "text-padding": 2, "symbol-sort-key": ["-", 0, ["get", "size"]] }, paint: halo },
                { id: "charts", type: "symbol", source: "names", maxzoom: 3, filter: ["==", ["get", "kind"], "chart"], layout: { "text-field": ["get", "name"], "text-font": caslon, "text-size": ["interpolate", ["linear"], ["zoom"], 0, 11, 2.5, 22], "symbol-sort-key": ["-", 0, ["get", "size"]], "text-padding": 1 }, paint: { ...halo, "text-opacity": ["interpolate", ["linear"], ["zoom"], 2, 1, 2.9, 0] } },
                { id: "realms", type: "symbol", source: "names", maxzoom: 2.6, filter: ["==", ["get", "kind"], "realm"], layout: { "text-field": ["get", "name"], "text-font": ["Libre Caslon Text", "Georgia"], "text-size": ["interpolate", ["linear"], ["zoom"], 0, 13, 2, 24], "text-letter-spacing": 0.12, "text-padding": 1 }, paint: { ...halo, "text-color": tone["ink-soft"] } },
                // the last layer is the first to place its names: what is on deck
                { id: "here-names", type: "symbol", source: "here", layout: { "text-field": ["get", "name"], "text-font": ["Fira Sans SemiBold", "Fira Sans"], "text-size": 13, "text-variable-anchor": ["top", "bottom", "left", "right"], "text-radial-offset": 1.4, "text-padding": 4 }, paint: { ...halo, "text-color": tone.route } },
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

    /** An icon in [ink], edged in [ground] to stand clear of the land. One with no filled cut is an outline with a tint inside. */
    async function pictureOf({ drawing, isFilled }, ink, ground) {
        const size = 48;
        const canvas = el("canvas", { width: size, height: size });
        const pen = canvas.getContext("2d");
        for (const [color, attributes] of [[ground, `fill="${ground}" stroke="${ground}" stroke-width="4.5"`],
            [ink, isFilled ? `fill="${ink}"` : `fill="${ink}" fill-opacity="0.25" stroke="${ink}" stroke-width="2.2"`]]) {
            const picture = new Image();
            picture.src = `data:image/svg+xml,${encodeURIComponent(`<svg xmlns="${SVG}" width="96" height="96" viewBox="-2 -2 28 28" ${attributes} stroke-linecap="round" stroke-linejoin="round">${drawing.replaceAll("currentColor", color)}</svg>`)}`;
            await picture.decode();
            pen.drawImage(picture, 0, 0, size, size);
        }
        return pen.getImageData(0, 0, size, size);
    }

    /** The marks of the terrains, in ink, and of the kinds of place, in the color of their family. */
    const marksIn = tone => Promise.all([
        ...Object.entries(realm.terrains).map(async ([name, it]) => [name, await pictureOf(it, tone.ink, tone.page)]),
        ...Object.entries(realm.kinds).map(async ([name, it]) => [`kind-${name}`, await pictureOf(it, tone[it.family], tone.page)]),
    ]);

    async function dress() {
        const turn = ++dressed;
        const tone = palette();
        const marks = await marksIn(tone);
        // the light changed again while these were drawn
        if (turn !== dressed) return;
        isReady = false;
        map.setStyle(styleOf(tone), { diff: false });
        map.once("style.load", () => {
            for (const [name, picture] of marks) map.addImage(name, picture, { pixelRatio: 2 });
            isReady = true;
            light();
        });
    }

    /** Lights what is shown: the trade routes, the course of the work, and its places. */
    function light() {
        if (!isReady) return;
        markPicked();
        const isLit = ["in", ["get", "route"], ["literal", shown.routes]];
        for (const [layer, kind] of [["roads-lit", "land"], ["lanes-lit", "sea"]]) map.setFilter(layer, ["all", ["==", ["get", "kind"], kind], isLit]);
        map.getSource("course").setData(collection(shown.track));
        // a place on deck has its own ring and name
        map.setFilter("place-names", ["!", ["in", ["get", "id"], ["literal", shown.where]]]);
        const here = shown.where.map(placeOf).filter(Boolean);
        map.getSource("here").setData(collection(here));
        hereMarkers.forEach(it => it.remove());
        hereMarkers = here.map(it => new maplibregl.Marker({ element: liveIcon(it.properties.kind) }).setLngLat(it.geometry.coordinates).addTo(map));
        const berth = here[0] ?? placeOf(realm.routes.find(it => it.id === shown.routes[0])?.stops[0]);
        shipMarker ??= new maplibregl.Marker({ element: shipOf(), anchor: "bottom", offset: [0, -16] });
        if (berth) shipMarker.setLngLat(berth.geometry.coordinates).addTo(map);
        else shipMarker.remove();
    }

    /** The icon of a terrain or kind as an element, sized by the text around it. */
    function iconOf({ drawing, isFilled, family }, attributes = {}) {
        const icon = svg("svg", { class: `realm-icon${isFilled ? " filled" : ""}`, style: family ? `color: var(--${family})` : "", viewBox: "0 0 24 24", "aria-hidden": "true", ...attributes });
        icon.innerHTML = drawing;
        return icon;
    }

    const isCalm = matchMedia("(prefers-reduced-motion: reduce)");

    /** The icon of a kind on deck, which takes its animated drawing when the site's icons are at hand. */
    function liveIcon(kind) {
        const icon = iconOf(realm.kinds[kind]);
        icon.classList.add("live");
        if (isServed && !isCalm.matches) fetch(`/www/icon/${realm.kinds[kind].icon}-animated.svg`).then(async it => {
            if (!it.ok) return;
            const drawn = new DOMParser().parseFromString(await it.text(), "image/svg+xml").documentElement;
            if (drawn.localName !== "svg") return;
            // the animated cut is an outline
            icon.classList.remove("filled");
            icon.replaceChildren(...drawn.children);
        }).catch(() => {});
        return icon;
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
        choose(isPlace ? { path: properties.id } : { region: properties.id });
    }

    /** Picks a region or a place, or nothing with `null`, marks it on the map and writes of it below. */
    function choose(choice) {
        picked = choice;
        markPicked();
        describe();
    }

    function markPicked() {
        if (!isReady) return;
        const it = picked && (picked.path ? placeOf(picked.path) : regionOf(picked.region));
        map.getSource("picked").setData(collection(it ? [it] : []));
    }

    /** Writes under the map what was picked on it, or a word on how to read it. */
    function describe() {
        if (!realm) return;
        const region = picked && regionOf(picked.region ?? placeOf(picked.path)?.properties.region)?.properties;
        if (!region) {
            caption.replaceChildren(
                el("p", {}, `A glow is work of the last ${LATELY_DAYS} days. Fog lies where no README does.`),
                el("ul", { class: "families" }, ...Object.entries(realm.families).map(([it, name]) => el("li", { style: `--family: var(--${it})` }, name))));
            return;
        }
        const facts = [plural(region.files, "file"), region.recent ? `${plural(region.recent, "change")} of late` : "quiet of late"].join(" · ");
        const place = picked.path && placeOf(picked.path)?.properties;
        const kind = place && realm.kinds[place.kind];
        const quiet = { class: "quiet" };
        caption.replaceChildren(...[
            crumbsOf(region.id, place ? [place] : []),
            kind ? el("p", { class: "kind-of" }, iconOf(kind), kind.name) : null,
            el("p", { class: "lore" }, kind ? kind.lore : region.lore),
            el("p", {}, facts, region.readme ? [" · ", el("a", { href: hrefOf(region.readme), target: "_blank" }, "README")] : " · no README",
                place ? [" · ", el("a", { href: hrefOf(place.id), target: "_blank" }, "The code")] : null),
            button("The whole map", () => { choose(null); sail(); }, quiet),
        ].filter(Boolean));
    }

    /** A crumb, led by the icon of its place when it has one. */
    function crumb(label, mark, onPress) {
        const element = button(label, onPress, { class: "crumb" });
        if (mark) element.prepend(iconOf(mark));
        return element;
    }

    /** The place of a region and its files, from the realm down: each crumb sails the map to it. */
    function crumbsOf(id, places) {
        const region = regionOf(id).properties;
        const home = realmOf(region.chart);
        const go = (label, features, maxZoom, choice, mark) => crumb(label, mark, () => {
            choose(choice);
            map?.fitBounds(cornersOf(features), { padding: 40, maxZoom, duration: 1400 });
        });
        const coasts = realm.layers.coasts.features;
        return el("ol", { class: "crumbs where" },
            el("li", {}, go(home.name, coasts.filter(it => it.properties.realm === home.id), 3, null)),
            home.charts.length > 1 ? el("li", {}, go(region.chart, coasts.filter(it => it.properties.id === region.chart), 4, null)) : null,
            el("li", {}, go(region.name, [regionOf(id)], 6, { region: id }, realm.terrains[region.terrain])),
            places.length ? el("li", {}, ...places.flatMap((it, i) => [i ? ", " : null, go(it.name, [placeOf(it.id)], 7.5, { path: it.id }, realm.kinds[it.kind])])) : null);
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
                choose(null);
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
            const place = map.getZoom() >= 4.4 ? map.queryRenderedFeatures(near, { layers: ["here", "places", "place-names"] })[0] : null;
            const region = map.queryRenderedFeatures(event.point, { layers: ["terrain"] })[0];
            if (place) pick(place.properties, true);
            else if (region) pick(region.properties, false);
            else choose(null);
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
        if (!had && charts.fleet) draw();
    }

    return { element, show, where, renew };
})();
