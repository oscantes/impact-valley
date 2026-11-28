/**
 * Stereo ring-buffer AudioWorkletProcessor driven by Impact Valley's pure-Java VehicleSoundSynth.
 * Automatically resamples if the host AudioContext runs at a different rate (e.g. 48 kHz vs 22.05/44.1 kHz).
 */
class ImpactValleyAudioProcessor extends AudioWorkletProcessor {
    constructor(options) {
        super();
        const opts = (options && options.processorOptions) || {};
        this.sourceRate = opts.sourceRate || sampleRate;
        this.ratio = this.sourceRate / sampleRate;
        this.capacity = 16384; // stereo frames
        this.mask = this.capacity - 1;
        this.left = new Float32Array(this.capacity);
        this.right = new Float32Array(this.capacity);
        this.readPos = 0;
        this.writePos = 0;
        this.frac = 0;
        this.lastL = 0;
        this.lastR = 0;
        this.reportCounter = 0;

        this.port.onmessage = (e) => {
            const msg = e.data;
            if (!msg) return;
            if (msg.type === 'clear') {
                this.readPos = this.writePos = 0;
                this.frac = 0;
                this.lastL = this.lastR = 0;
                this.port.postMessage({ buffered: 0 });
                return;
            }
            if (msg.type === 'push' && msg.data) {
                const interleaved = msg.data;
                const frames = msg.frames || (interleaved.length >> 1);
                for (let i = 0; i < frames; i++) {
                    const nextWrite = (this.writePos + 1) & this.mask;
                    if (nextWrite === this.readPos) break; // full
                    this.left[this.writePos] = interleaved[i * 2];
                    this.right[this.writePos] = interleaved[i * 2 + 1];
                    this.writePos = nextWrite;
                }
            }
        };
    }

    available() {
        return (this.writePos - this.readPos) & this.mask;
    }

    process(inputs, outputs) {
        const out = outputs[0];
        if (!out || out.length === 0) return true;
        const outL = out[0];
        const outR = out.length > 1 ? out[1] : null;
        const n = outL.length;

        if (Math.abs(this.ratio - 1.0) < 0.001) {
            for (let i = 0; i < n; i++) {
                if (this.readPos !== this.writePos) {
                    const l = this.left[this.readPos];
                    const r = this.right[this.readPos];
                    this.readPos = (this.readPos + 1) & this.mask;
                    this.lastL = l;
                    this.lastR = r;
                    outL[i] = l;
                    if (outR) outR[i] = r;
                } else {
                    this.lastL *= 0.92;
                    this.lastR *= 0.92;
                    outL[i] = this.lastL;
                    if (outR) outR[i] = this.lastR;
                }
            }
        } else {
            for (let i = 0; i < n; i++) {
                const avail = this.available();
                if (avail >= 2) {
                    const i0 = this.readPos;
                    const i1 = (this.readPos + 1) & this.mask;
                    const t = this.frac;
                    const l = this.left[i0] + (this.left[i1] - this.left[i0]) * t;
                    const r = this.right[i0] + (this.right[i1] - this.right[i0]) * t;
                    this.lastL = l;
                    this.lastR = r;
                    outL[i] = l;
                    if (outR) outR[i] = r;
                    this.frac += this.ratio;
                    const adv = this.frac | 0;
                    if (adv > 0) {
                        this.frac -= adv;
                        this.readPos = (this.readPos + Math.min(adv, avail - 1)) & this.mask;
                    }
                } else {
                    this.lastL *= 0.92;
                    this.lastR *= 0.92;
                    outL[i] = this.lastL;
                    if (outR) outR[i] = this.lastR;
                }
            }
        }

        if (++this.reportCounter >= 4) {
            this.reportCounter = 0;
            this.port.postMessage({ buffered: this.available() });
        }
        return true;
    }
}

registerProcessor('impact-valley-audio', ImpactValleyAudioProcessor);
