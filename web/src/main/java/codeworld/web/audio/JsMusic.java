package codeworld.web.audio;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/**
 * Synchronous Web Audio helpers (spec 8A.6). All asynchronous browser work (fetch,
 * decode) runs inside the scripts and lands in a small registry; the engine polls it
 * from {@code update()}, so no Java↔JS callback marshalling is needed. Loop points are
 * stored in samples in the manifest ({@code provenance.json}, {@code music_profiles.json});
 * they become seconds only at the node, with the measured MP3 offset applied.
 */
final class JsMusic {

    private JsMusic() {
    }

    @JSBody(params = {}, script = "return (window.AudioContext || window.webkitAudioContext)"
            + " ? new (window.AudioContext || window.webkitAudioContext)() : null;")
    static native JSObject createContext();

    @JSBody(params = {"ctx"}, script = "return ctx ? ctx.state : 'closed';")
    static native String state(JSObject ctx);

    @JSBody(params = {"ctx"}, script = "return ctx.currentTime;")
    static native double currentTime(JSObject ctx);

    @JSBody(params = {"ctx"}, script = "ctx.resume();")
    static native void resume(JSObject ctx);

    @JSBody(params = {"ctx"}, script = "ctx.suspend();")
    static native void suspend(JSObject ctx);

    @JSBody(params = {"ctx"}, script = "try { ctx.close(); } catch (e) { }")
    static native void close(JSObject ctx);

    @JSBody(params = {"ctx"}, script = "var g = ctx.createGain(); g.gain.value = 1; return g;")
    static native JSObject createGain(JSObject ctx);

    @JSBody(params = {"node", "target"}, script = "node.connect(target);")
    static native void connect(JSObject node, JSObject target);

    @JSBody(params = {"ctx"}, script = "return ctx.destination;")
    static native JSObject destination(JSObject ctx);

    @JSBody(params = {"node"}, script = "return node.gain;")
    static native JSObject gainOf(JSObject node);

    @JSBody(params = {"ctx", "gain", "buf", "when", "offset", "start", "end"},
            script = "var s = ctx.createBufferSource(); s.buffer = buf; s.loop = true;"
                    + " s.loopStart = start; s.loopEnd = end; s.connect(gain); s.start(when, Math.max(0, offset)); return s;")
    static native JSObject startLoop(JSObject ctx, JSObject gain, JSObject buf, double when, double offset,
            double start, double end);

    @JSBody(params = {"ctx", "gain", "buf", "when"},
            script = "var s = ctx.createBufferSource(); s.buffer = buf; s.connect(gain); s.start(when); return s;")
    static native JSObject startOnce(JSObject ctx, JSObject gain, JSObject buf, double when);

    @JSBody(params = {"src", "when"}, script = "try { src.stop(when); } catch (e) { }")
    static native void stopAt(JSObject src, double when);

    /**
     * The automation calls below clear a colliding curve and retry: browsers reject overlapping
     * value curves, and a lost fade must never stop the game.
     */
    @JSBody(params = {"param", "v", "when"}, script = "try { param.setValueAtTime(v, when); } catch (e) {"
            + " try { param.cancelScheduledValues(0); param.setValueAtTime(v, when); } catch (f) { } }")
    static native void setValue(JSObject param, float v, double when);

    @JSBody(params = {"param", "vals", "when", "dur"},
            script = "var c = (vals instanceof Float32Array) ? vals : Float32Array.from(vals);"
                    + " try { param.setValueCurveAtTime(c, when, dur); } catch (e) {"
                    + " try { param.cancelScheduledValues(0); param.setValueCurveAtTime(c, when, dur); }"
                    + " catch (f) { } }")
    static native void setCurve(JSObject param, float[] vals, double when, double dur);

    @JSBody(params = {"param", "when"}, script = "param.cancelScheduledValues(when);")
    static native void cancelFrom(JSObject param, double when);

    @JSBody(params = {"param", "v", "when"}, script = "try { param.linearRampToValueAtTime(v, when); }"
            + " catch (e) { }")
    static native void rampTo(JSObject param, float v, double when);

    @JSBody(params = {"ctx"},
            script = "var arm = function () { try { ctx.resume(); } catch (e) { } };"
                    + " window.addEventListener('pointerdown', arm, { once: true });"
                    + " window.addEventListener('keydown', arm, { once: true });")
    static native void armUnlock(JSObject ctx);

    @JSBody(params = {"ctx", "key", "url"},
            script = "var R = window.__cwAudio;"
                    + " if (!R || R.ctx !== ctx) { R = { ctx: ctx, bufs: {}, status: {} }; window.__cwAudio = R; }"
                    + " R.status[key] = 0;"
                    + " fetch(url).then(function (r) {"
                    + " if (!r.ok) { throw new Error('http ' + r.status); } return r.arrayBuffer();"
                    + " }).then(function (b) { return ctx.decodeAudioData(b); }).then(function (a) {"
                    + " R.bufs[key] = a; R.status[key] = 1;"
                    + " }, function () { R.status[key] = 2; });")
    static native void fetchDecode(JSObject ctx, String key, String url);

    /** 0 = loading, 1 = ready, 2 = error. */
    @JSBody(params = {"key"},
            script = "var R = window.__cwAudio; if (!R) { return 0; }"
                    + " var s = R.status[key]; return (s === undefined) ? 0 : s;")
    static native int status(String key);

    @JSBody(params = {"key"}, script = "var R = window.__cwAudio; if (R) { delete R.bufs[key]; delete R.status[key]; }")
    static native void forget(String key);

    @JSBody(params = {"key"}, script = "return window.__cwAudio.bufs[key];")
    static native JSObject take(String key);

    /** Index of the loudest sample of channel 0 (the calibration impulse). */
    @JSBody(params = {"buf"},
            script = "var d = buf.getChannelData(0); var best = 0; var top = -1;"
                    + " for (var i = 0; i < d.length; i++) {"
                    + " var a = Math.abs(d[i]); if (a > top) { top = a; best = i; } } return best;")
    static native int peak(JSObject buf);

    /** Economy mode (spec 8A.6): little memory or iOS → the state bed only. */
    @JSBody(params = {},
            script = "try { var m = navigator.deviceMemory; if (m && m < 4) { return true; } } catch (e) { }"
                    + " var ua = navigator.userAgent || '';"
                    + " if (/iPad|iPhone|iPod/.test(ua)) { return true; }"
                    + " try { if (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1) { return true; } }"
                    + " catch (e) { } return false;")
    static native boolean economy();
}
