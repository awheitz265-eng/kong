package uhrwerk.tools;

import java.io.*;
import uhrwerk.core.Synth;

/** Renders the tune and every effect to a WAV file and prints level statistics. */
public final class WavDump {
    public static void main(String[] a) throws Exception {
        Synth s = new Synth(48000);
        s.music(true, 0);
        short[] buf = new short[480];
        ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        long sumSq = 0; int peak = 0, n = 0, clipped = 0;
        for (int block = 0; block < 100 * 24; block++) {
            if (block % 150 == 75) s.play((block / 150) % 15);
            if (block == 1200) s.setTempo(0.6f);
            if (block == 1700) s.setTempo(1f);
            s.render(buf, buf.length);
            for (short v : buf) {
                pcm.write(v & 255); pcm.write((v >> 8) & 255);
                sumSq += (long) v * v; peak = Math.max(peak, Math.abs(v)); n++;
                if (Math.abs(v) > 29500) clipped++;
            }
        }
        byte[] d = pcm.toByteArray();
        try (DataOutputStream o = new DataOutputStream(new FileOutputStream(a[0]))) {
            o.writeBytes("RIFF"); o.writeInt(Integer.reverseBytes(36 + d.length)); o.writeBytes("WAVEfmt ");
            o.writeInt(Integer.reverseBytes(16)); o.writeShort(Short.reverseBytes((short) 1)); o.writeShort(Short.reverseBytes((short) 1));
            o.writeInt(Integer.reverseBytes(48000)); o.writeInt(Integer.reverseBytes(96000)); o.writeShort(Short.reverseBytes((short) 2));
            o.writeShort(Short.reverseBytes((short) 16)); o.writeBytes("data"); o.writeInt(Integer.reverseBytes(d.length)); o.write(d);
        }
        System.out.printf("samples %d, peak %d, rms %.0f, near-clip samples %d%n", n, peak, Math.sqrt(sumSq / (double) n), clipped);
    }
}
