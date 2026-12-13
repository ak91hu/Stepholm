package codeworld.learn;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.CRC32;

/**
 * Save code (spec 9.6 S16): the whole save as one line of text, to carry it to another device. The form is
 * {@code S4.<CRC-32 in hex>.<Base64 of "key=value" lines>}; a damaged or foreign code is refused as a whole.
 */
public final class SaveCode {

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
        return PREFIX + "." + checksum(bytes) + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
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
        byte[] bytes = Base64.getUrlDecoder().decode(parts[2]);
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

    private static String checksum(byte[] bytes) {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, bytes.length);
        return Long.toHexString(crc.getValue());
    }
}
