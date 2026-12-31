package uhrwerk.core;

/**
 * Tiny software synthesizer: sound effects and an original kalimba-style tune, all generated at runtime.
 * play() may be called from the game thread, render() from the audio thread.
 */
public final class Synth {
    public static final int JUMP = 0, LAND = 1, GEM = 2, POWER = 3, HIT = 4, CLEAR = 5, CLICK = 6, SLOW_ON = 7,
            SLOW_OFF = 8, CHECK = 9, OVER = 10, BREAK = 11, BELL = 12, NEAR = 13, STEAM = 14, BOING = 15, GRAB = 16,
            STOMP = 17, SPLASH = 18;
    private static final int SINE = 0, SQUARE = 1, TRI = 2, SAW = 3, NOISE = 4;
    private static final int NV = 32;

    public final int rate;
    private final int[] vType = new int[NV];
    private final float[] vFreq = new float[NV], vSlide = new float[NV], vAmp = new float[NV], vPhase = new float[NV],
            vDur = new float[NV], vAtk = new float[NV];
    private final int[] vPos = new int[NV];
    private final boolean[] vOn = new boolean[NV];
    private final int[] queue = new int[64];
    private int qHead, qTail;
    private int seed = 12345;
    private float lp;

    private volatile boolean enabled = true;
    private volatile boolean musicOn;
    private volatile int musicLevel;
    private volatile float tempo = 1f;
    private float tempoNow = 1f;
    private float stepPos;
    private int stepIdx;

    // Original tune: eight bars of eighth notes, semitones above A4 (-1 = rest), plus one bass root per bar.
    private static final int[] LEAD = {
        0, -1, 7, -1, 3, 5, -1, 7,
        12, -1, 10, 7, -1, 5, 3, -1,
        5, -1, 8, -1, 12, -1, 8, 5,
        7, -1, 10, -1, 14, -1, 10, 7,
        0, 3, 7, -1, 12, -1, 7, 3,
        15, -1, 12, -1, 10, 7, -1, -1,
        5, -1, 9, -1, 14, 12, 9, -1,
        4, -1, 8, -1, 11, -1, 16, -1};
    private static final int[] BASS = {0, 0, -4, -2, 0, 0, 5, 7};
    private static final int[] TRANSPOSE = {0, 2, -2, 3, 5, 0};

    public Synth(int sampleRate) {
        rate = sampleRate;
    }

    public void setEnabled(boolean on) { enabled = on; }
    public boolean isEnabled() { return enabled; }
    public void music(boolean on, int level) { musicLevel = level; musicOn = on; }
    public void setTempo(float t) { tempo = t; }

    public void play(int id) {
        if (!enabled) return;
        synchronized (queue) {
            int next = (qTail + 1) & 63;
            if (next != qHead) { queue[qTail] = id; qTail = next; }
        }
    }

    private void note(int type, float freq, float dur, float amp, float slideTo, float delay) {
        int slot = -1;
        for (int i = 0; i < NV; i++) if (!vOn[i]) { slot = i; break; }
        if (slot < 0) {
            float best = -1;
            for (int i = 0; i < NV; i++) {
                float done = vPos[i] / (vDur[i] * rate);
                if (done > best) { best = done; slot = i; }
            }
        }
        vOn[slot] = true;
        vType[slot] = type;
        vFreq[slot] = freq;
        vSlide[slot] = slideTo > 0 ? (slideTo - freq) / (dur * rate) : 0;
        vAmp[slot] = amp;
        vPhase[slot] = 0;
        vDur[slot] = dur;
        vAtk[slot] = 0.004f;
        vPos[slot] = -(int) (delay * rate);
    }

    private void trigger(int id) {
        switch (id) {
            case JUMP: note(SQUARE, 290, 0.13f, 0.11f, 640, 0); break;
            case LAND: note(SINE, 120, 0.08f, 0.22f, 55, 0); break;
            case GEM: note(TRI, 1320, 0.09f, 0.20f, 0, 0); note(TRI, 1760, 0.2f, 0.18f, 0, 0.07f); break;
            case POWER:
                for (int i = 0; i < 5; i++) note(TRI, 440f * (float) Math.pow(2, (i * 4) / 12.0), 0.22f, 0.16f, 0, i * 0.07f);
                break;
            case HIT: note(SAW, 240, 0.4f, 0.2f, 45, 0); note(NOISE, 0, 0.25f, 0.22f, 0, 0); break;
            case CLEAR: {
                int[] n = {0, 4, 7, 12, 7, 12, 16};
                for (int i = 0; i < n.length; i++) note(TRI, 523.25f * (float) Math.pow(2, n[i] / 12.0), 0.3f, 0.18f, 0, i * 0.11f);
                break;
            }
            case CLICK: note(SQUARE, 880, 0.035f, 0.08f, 0, 0); break;
            case SLOW_ON: note(SINE, 880, 0.55f, 0.2f, 200, 0); note(TRI, 440, 0.55f, 0.08f, 100, 0); break;
            case SLOW_OFF: note(SINE, 220, 0.3f, 0.16f, 700, 0); break;
            case CHECK: note(SINE, 660, 0.16f, 0.18f, 0, 0); note(SINE, 990, 0.3f, 0.18f, 0, 0.12f); break;
            case OVER: {
                int[] n = {7, 3, 0, -5};
                for (int i = 0; i < n.length; i++) note(TRI, 392f * (float) Math.pow(2, n[i] / 12.0), 0.45f, 0.2f, 0, i * 0.22f);
                break;
            }
            case BREAK: note(NOISE, 0, 0.12f, 0.16f, 0, 0); note(TRI, 190, 0.14f, 0.16f, 80, 0); break;
            case BELL:
                note(SINE, 196, 2.6f, 0.26f, 0, 0); note(SINE, 392, 2.2f, 0.16f, 0, 0);
                note(SINE, 587.3f, 1.6f, 0.10f, 0, 0); note(SINE, 989, 0.9f, 0.05f, 0, 0);
                break;
            case NEAR: note(TRI, 990, 0.07f, 0.14f, 1400, 0); break;
            case STEAM: note(NOISE, 0, 0.5f, 0.05f, 0, 0); break;
            case BOING: note(SINE, 180, 0.35f, 0.24f, 760, 0); note(TRI, 360, 0.3f, 0.08f, 1500, 0); break;
            case GRAB: note(TRI, 520, 0.07f, 0.14f, 380, 0); note(NOISE, 0, 0.05f, 0.05f, 0, 0); break;
            case STOMP: note(SQUARE, 330, 0.1f, 0.12f, 120, 0); note(SINE, 660, 0.18f, 0.16f, 990, 0.06f); break;
            case SPLASH: note(NOISE, 0, 0.3f, 0.12f, 0, 0); note(SINE, 300, 0.2f, 0.08f, 90, 0); break;
            default: break;
        }
    }

    private void musicStep() {
        int level = musicLevel;
        float pitch = (float) Math.pow(2, TRANSPOSE[level % TRANSPOSE.length] / 12.0) * (0.84f + 0.16f * tempoNow);
        int s = stepIdx & 63, inBar = s & 7, bar = s >> 3;
        // hand drums and shaker instead of a metronome
        if (inBar == 0 || inBar == 3 || inBar == 6) note(SINE, 150, 0.16f, 0.17f, 80, 0);
        if (inBar == 2 || inBar == 5) note(SINE, 230, 0.1f, 0.11f, 150, 0);
        if ((inBar & 1) == 1) note(NOISE, 0, 0.035f, 0.03f, 0, 0);
        if (inBar == 0 || inBar == 3 || inBar == 4 || inBar == 6) {
            float f = 110f * (float) Math.pow(2, BASS[bar] / 12.0) * pitch;
            note(TRI, inBar == 6 ? f * 1.5f : f, 0.24f, 0.15f, 0, 0);
        }
        int n = LEAD[s];
        if (n >= 0) {
            float f = 440f * (float) Math.pow(2, n / 12.0) * pitch;
            note(SINE, f, 0.42f, 0.085f, 0, 0);
            note(SINE, f * 2f, 0.2f, 0.028f, 0, 0);
        }
        if (level >= 3 && inBar == 4) note(NOISE, 0, 0.03f, 0.035f, 0, 0);
        stepIdx++;
    }

    /** Fills n mono samples. */
    public void render(short[] out, int n) {
        synchronized (queue) {
            while (qHead != qTail) { trigger(queue[qHead]); qHead = (qHead + 1) & 63; }
        }
        boolean music = musicOn && enabled;
        float inv = 1f / rate;
        for (int i = 0; i < n; i++) {
            if (music) {
                tempoNow += (tempo - tempoNow) * 0.0004f;
                float bpm = (100f + musicLevel * 3f) * tempoNow;
                stepPos += bpm * 2f / 60f * inv;
                if (stepPos >= 1f) { stepPos -= 1f; musicStep(); }
            }
            float mix = 0;
            for (int v = 0; v < NV; v++) {
                if (!vOn[v]) continue;
                int pos = vPos[v]++;
                if (pos < 0) continue;
                float tt = pos * inv;
                if (tt >= vDur[v]) { vOn[v] = false; continue; }
                float env = tt < vAtk[v] ? tt / vAtk[v] : (float) Math.exp(-(tt - vAtk[v]) * 5f / vDur[v]);
                float ph = vPhase[v];
                float w;
                switch (vType[v]) {
                    case SINE: w = (float) Math.sin(ph * 6.2831853f); break;
                    case SQUARE: w = ph < 0.5f ? 0.7f : -0.7f; break;
                    case TRI: w = 4f * Math.abs(ph - 0.5f) - 1f; break;
                    case SAW: w = 2f * ph - 1f; break;
                    default:
                        seed = seed * 1103515245 + 12345;
                        float r = ((seed >>> 16) & 0x7FFF) / 16384f - 1f;
                        lp += (r - lp) * 0.45f;
                        w = lp;
                        break;
                }
                ph += vFreq[v] * inv;
                if (ph >= 1f) ph -= (int) ph;
                vPhase[v] = ph;
                vFreq[v] += vSlide[v];
                mix += w * env * vAmp[v];
            }
            mix *= 2.3f;
            mix = mix / (1f + Math.abs(mix));
            out[i] = (short) (mix * 30000f);
        }
    }
}
