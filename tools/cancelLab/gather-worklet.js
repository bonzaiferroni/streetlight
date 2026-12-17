/**
 * Plays a program while recording the mic, and gives back both as they were on the same frames. A layer is mic input
 * heard from its start until its end, less the latency, added to the program from its "to" on, as MixPedal does. At the
 * probe frame it hands over what it has so far, and a latency found from that replaces the one it began with.
 */
class GatherProcessor extends AudioWorkletProcessor {
    constructor() {
        super();
        this.run = null;
        this.port.onmessage = ({ data }) => {
            if (data?.latency !== undefined && !data.program) {
                if (this.run) this.run.latency = data.latency;
                return;
            }
            this.run = data && { ...data, at: 0, nextFrame: null, gaps: 0, mic: new Float32Array(data.program.length), blocks: 0 };
        };
    }

    process(inputs, outputs) {
        const run = this.run;
        if (!run) return true;
        const { program, layer, latency, mic, probe } = run;
        const output = outputs[0];
        const input = inputs[0][0];
        const size = output[0].length;
        if (!input || (run.nextFrame !== null && run.nextFrame !== currentFrame)) run.gaps++;
        run.nextFrame = currentFrame + size;

        for (let i = 0; i < size && run.at < program.length; i++, run.at++) {
            const at = run.at;
            const heard = input ? input[i] : 0;
            mic[at] = heard;
            const made = at - latency;
            if (layer && made >= layer.start && made < layer.end) {
                const edge = Math.min(1, (made - layer.start) / layer.fade, (layer.end - made) / layer.fade);
                const to = layer.to + made - layer.start;
                if (to > at && to < program.length) program[to] += heard * layer.gain * edge;
            }
            // the program keeps exactly what is played
            program[at] = Math.max(-1, Math.min(1, program[at]));
            for (const channel of output) channel[i] = program[at];
        }

        if (probe && run.at >= probe) {
            run.probe = null;
            this.port.postMessage({ probe: { output: program.slice(0, run.at), mic: mic.slice(0, run.at) } });
        }
        if (run.at >= program.length) {
            this.run = null;
            this.port.postMessage({ mic, output: program, gaps: run.gaps }, [mic.buffer, program.buffer]);
        } else if (run.blocks++ % 8 === 0) {
            this.port.postMessage({ at: run.at });
        }
        return true;
    }
}

registerProcessor("gather", GatherProcessor);
