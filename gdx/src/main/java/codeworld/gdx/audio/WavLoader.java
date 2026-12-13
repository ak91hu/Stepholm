package codeworld.gdx.audio;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal WAV reader for the desktop engine's masters (RIFF/WAVE, PCM 16-bit or IEEE
 * float 32-bit, any channel count, always 48 kHz from {@code tools/audio}). Deliberately
 * dependency-free so the plan evaluation stays testable without GL or audio devices.
 */
public final class WavLoader {

    private WavLoader() {
    }

    /** Loads {@code ids} (without extension) from {@code dir} as stereo float frames. */
    public static StemBank load(Path dir, List<String> ids) throws IOException {
        Map<String, float[][]> stems = new LinkedHashMap<>();
        for (String id : ids) {
            Path wav = dir.resolve(id + ".wav");
            if (!Files.isRegularFile(wav)) {
                wav = dir.resolve(id + ".pcm16.wav");
            }
            stems.put(id, readStereo(Files.readAllBytes(wav)));
        }
        int rate = rateOf(dir, ids.get(0));
        return new StemBank(rate, stems);
    }

    /** Sample rate of the first id's file (the build renders everything at 48 kHz). */
    static int rateOf(Path dir, String id) throws IOException {
        Path wav = dir.resolve(id + ".wav");
        if (!Files.isRegularFile(wav)) {
            wav = dir.resolve(id + ".pcm16.wav");
        }
        ByteBuffer b = ByteBuffer.wrap(Files.readAllBytes(wav)).order(ByteOrder.LITTLE_ENDIAN);
        if (b.getInt(0) != riff("RIFF") || b.getInt(8) != riff("WAVE")) {
            throw new IOException("not a WAV file: " + wav);
        }
        return b.getInt(chunk(b, 12, riff("fmt ")) + 8);
    }

    /** Reads a WAV file into stereo float frames in −1…1. */
    public static float[][] readStereo(byte[] wav) throws IOException {
        ByteBuffer b = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
        if (b.getInt(0) != riff("RIFF") || b.getInt(8) != riff("WAVE")) {
            throw new IOException("not a WAV file");
        }
        int fmt = chunk(b, 12, riff("fmt "));
        int format = b.getShort(fmt) & 0xFFFF;
        int channels = b.getShort(fmt + 2) & 0xFFFF;
        int data = chunk(b, 12, riff("data"));
        int bytes = b.getInt(data + 4);
        int pos = data + 8;
        if (format != 1 && format != 3) {
            throw new IOException("unsupported WAV format: " + format);
        }
        int width = format == 1 ? 2 : 4;
        int frames = bytes / (width * channels);
        float[][] out = new float[2][frames];
        for (int i = 0; i < frames; i++) {
            for (int c = 0; c < 2; c++) {
                int at = pos + (i * channels + Math.min(c, channels - 1)) * width;
                out[c][i] = format == 1 ? b.getShort(at) / 32768f : b.getFloat(at);
            }
        }
        return out;
    }

    private static int riff(String fourcc) {
        return (fourcc.charAt(3) << 24) | (fourcc.charAt(2) << 16) | (fourcc.charAt(1) << 8) | fourcc.charAt(0);
    }

    private static int chunk(ByteBuffer b, int from, int id) throws IOException {
        int p = from;
        while (p + 8 <= b.limit()) {
            int got = b.getInt(p);
            int size = b.getInt(p + 4);
            if (got == id) {
                return p + 8;
            }
            p += 8 + size + (size & 1);
        }
        throw new IOException("WAV chunk not found");
    }
}
