package codeworld.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Writes mono 16-bit PCM as a canonical 44-byte-header RIFF/WAVE file. */
public final class WavWriter {

    /** Header size. */
    public static final int HEADER = 44;

    private WavWriter() {
    }

    public static byte[] toWav(short[] pcm, int rate) {
        int data = pcm.length * 2;
        ByteBuffer b = ByteBuffer.allocate(HEADER + data).order(ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[] {'R', 'I', 'F', 'F'}).putInt(36 + data).put(new byte[] {'W', 'A', 'V', 'E'});
        b.put(new byte[] {'f', 'm', 't', ' '}).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(rate).putInt(rate * 2).putShort((short) 2).putShort((short) 16);
        b.put(new byte[] {'d', 'a', 't', 'a'}).putInt(data);
        for (short s : pcm) {
            b.putShort(s);
        }
        return b.array();
    }
}
