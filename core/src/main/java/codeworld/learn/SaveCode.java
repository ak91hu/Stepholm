package codeworld.learn;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Save code (spec 9.6 S16): the whole save as one line of text, to carry it to another device. The form is
 * {@code S4.<CRC-32 in hex>.<Base64 of the deflated "key=value" lines>}; a damaged or foreign code is refused as a whole.
 */
public final class SaveCode {

    /** No real save comes near this size. */
    private static final int MAX_SIZE = 1 << 20;
    private static final String PREFIX = "S" + SaveGame.SCHEMA;

    private SaveCode() {
    }

    /** Code of the flat save map; keys and values may not contain line breaks. */
    public static String encode(Map<String, String> save) {
        StringBuilder sb = new StringBuilder();
        new TreeMap<>(save).forEach((k, v) -> {
            if (k.indexOf('=') >= 0 || k.indexOf('\n') >= 0 || v.indexOf('\n') >= 0) {
                throw new IllegalArgumentException("Not a flat save entry: " + k);
            }
            sb.append(k).append('=').append(v).append('\n');
        });
        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        return PREFIX + "." + checksum(bytes) + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(deflate(bytes));
    }

    /**
     * Save map of {@code code} (white space is ignored).
     *
     * @throws IllegalArgumentException if it is not a complete, undamaged save code
     */
    public static Map<String, String> decode(String code) {
        String[] parts = code.replaceAll("\\s", "").split("\\.");
        if (parts.length != 3 || !PREFIX.equals(parts[0])) {
            throw new IllegalArgumentException("Not a save code");
        }
        byte[] bytes = inflate(Base64.getUrlDecoder().decode(parts[2]));
        if (!checksum(bytes).equals(parts[1])) {
            throw new IllegalArgumentException("Damaged save code");
        }
        Map<String, String> save = new TreeMap<>();
        for (String line : new String(bytes, StandardCharsets.UTF_8).split("\n")) {
            int eq = line.indexOf('=');
            if (eq > 0) {
                save.put(line.substring(0, eq), line.substring(eq + 1));
            }
        }
        return save;
    }

    private static byte[] deflate(byte[] bytes) {
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        deflater.setInput(bytes);
        deflater.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        while (!deflater.finished()) {
            out.write(buffer, 0, deflater.deflate(buffer));
        }
        deflater.end();
        return out.toByteArray();
    }

    private static byte[] inflate(byte[] bytes) {
        Inflater inflater = new Inflater();
        inflater.setInput(bytes);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        try {
            while (!inflater.finished()) {
                int n = inflater.inflate(buffer);
                if (n == 0 || out.size() > MAX_SIZE) {
                    throw new IllegalArgumentException("Damaged save code");
                }
                out.write(buffer, 0, n);
            }
        } catch (DataFormatException e) {
            throw new IllegalArgumentException("Damaged save code", e);
        } finally {
            inflater.end();
        }
        return out.toByteArray();
    }

    private static String checksum(byte[] bytes) {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, bytes.length);
        return Long.toHexString(crc.getValue());
    }
}
