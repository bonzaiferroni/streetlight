/** What the CBOR in [bytes] holds, as the API answers it: maps, lists, text, numbers and simple values. */
export function decodeCbor(bytes) {
    const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
    const text = new TextDecoder();
    let at = 0;
    const isBreak = () => bytes[at] === 0xff && ++at;

    function argument(info) {
        if (info < 24) return info;
        const size = 1 << (info - 24);
        const value = { 1: () => view.getUint8(at), 2: () => view.getUint16(at), 4: () => view.getUint32(at), 8: () => Number(view.getBigUint64(at)) }[size]();
        at += size;
        return value;
    }

    /** Reads items by [next] until their count, or until the break of a length left open. */
    function each(info, next) {
        const count = info === 31 ? Infinity : argument(info);
        for (let i = 0; i < count && !(info === 31 && isBreak()); i++) next();
    }

    function item() {
        const [major, info] = [bytes[at] >> 5, bytes[at++] & 31];
        if (major === 0) return argument(info);
        if (major === 1) return -1 - argument(info);
        if (major === 2 || major === 3) {
            const size = argument(info);
            const part = bytes.subarray(at, at += size);
            return major === 3 ? text.decode(part) : part;
        }
        if (major === 4) { const list = []; each(info, () => list.push(item())); return list; }
        if (major === 5) { const map = {}; each(info, () => { const key = item(); map[key] = item(); }); return map; }
        if (major === 6) { argument(info); return item(); }
        if (info === 26) { at += 4; return view.getFloat32(at - 4); }
        if (info === 27) { at += 8; return view.getFloat64(at - 8); }
        return { 20: false, 21: true }[info] ?? null;
    }
    return item();
}

/** [text] of at most 255 bytes as CBOR. */
const cborText = text => {
    const bytes = Buffer.from(text);
    return Buffer.concat([Buffer.from(bytes.length < 24 ? [0x60 + bytes.length] : [0x78, bytes.length]), bytes]);
};

/**
 * [bytes], a page's content from the API, with a layout of its own: a header of [headerType] over its events. Throws when
 * the page already has a layout, which it would hide.
 */
export function withHeader(bytes, headerType) {
    const [open, openList, close] = [[0xbf], [0x9f], [0xff]].map(it => Buffer.from(it));
    const block = (name, ...fields) => [openList, cborText(`streetlight.model.data.${name}`), open, ...fields, close, close];
    const empty = Buffer.concat([cborText("layout"), Buffer.from([0xa0])]);
    const at = bytes.indexOf(empty);
    if (at < 0) throw new Error("the page has a layout already");
    return Buffer.concat([
        bytes.subarray(0, at), cborText("layout"),
        open, cborText("blocks"), openList,
        ...block("HeaderBlock", cborText("headerType"), cborText(headerType)), ...block("EventsBlock"),
        close, close,
        bytes.subarray(at + empty.length),
    ]);
}
