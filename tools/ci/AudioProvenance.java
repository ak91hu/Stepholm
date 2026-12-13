import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Hang-eredetnyilvántartás kapuja (spec 8A.1, 13: {@code :assets:audioProvenance}).
 *
 * <p>Használat: {@code java tools/ci/AudioProvenance.java <assets mappa> <várt azonosítók listája>} vagy
 * {@code java tools/ci/AudioProvenance.java --self-test}. Az {@code <assets>/audio/provenance.json} azonosítói pontosan
 * a listában (soronként egy, {@code #} megjegyzés; {@code tools/audio/release_ids.txt}) szereplők; minden tételnek
 * megvan minden fájlja, amelyet a platform lejátszik ({@code file_android}, {@code file_web}; az útvonal az assets
 * mappához képest; lásd {@link #played}); a fájlok léteznek, SHA-256-juk egyezik a {@code sha256_android} /
 * {@code sha256_web} értékkel; az {@code <assets>/audio} alatti minden {@code .ogg} és {@code .mp3} szerepel a
 * nyilvántartásban; a tétel forrása, licence, receptje és seedje kitöltött.
 * Kilépési kód: 0 rendben, 1 eltérés, 2 hiba.
 */
public final class AudioProvenance {

    private static final String[][] FILE_KEYS = {{"file_android", "sha256_android"}, {"file_web", "sha256_web"}};
    private static final String[] REQUIRED = {"id", "source", "license", "recipe", "seed", "sha256_pcm16"};

    /**
     * Whether the platform plays the item (spec 8A.6): Android mixes the five layers, the web plays the bed of the
     * world state with the melody layer, and only the web measures the calibration impulse.
     */
    static boolean played(String id, String fileKey) {
        boolean web = fileKey.equals("file_web");
        if (id.equals("calib_impulse") || id.matches("mus_[a-z]+_state\\d")) {
            return web;
        }
        return !web || !id.matches("mus_[a-z]+_L[0134]");
    }

    private AudioProvenance() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--self-test")) {
            selfTest();
            return;
        }
        if (args.length != 2) {
            System.err.println("usage: java tools/ci/AudioProvenance.java <assets dir> <expected ids file> | --self-test");
            System.exit(2);
        }
        List<String> errors;
        try {
            errors = check(Path.of(args[0]), readIds(Path.of(args[1])));
        } catch (IOException | RuntimeException e) {
            System.err.println("audioProvenance: " + e.getMessage());
            System.exit(2);
            return;
        }
        if (!errors.isEmpty()) {
            errors.forEach(e -> System.err.println("audioProvenance: " + e));
            System.err.println("AUDIO PROVENANCE FAILED: " + errors.size() + " problem(s)");
            System.exit(1);
        }
        System.out.println("AUDIO PROVENANCE OK");
    }

    /** Returns the list of violations; empty when every release file is registered and matches. */
    static Set<String> readIds(Path file) throws IOException {
        Set<String> ids = new TreeSet<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String t = line.strip();
            if (!t.isEmpty() && !t.startsWith("#")) {
                ids.add(t);
            }
        }
        return ids;
    }

    @SuppressWarnings("unchecked")
    static List<String> check(Path assets, Set<String> expectedIds) throws IOException {
        Path audio = assets.resolve("audio");
        Path provFile = audio.resolve("provenance.json");
        List<String> errors = new ArrayList<>();
        if (!Files.isRegularFile(provFile)) {
            errors.add("missing " + provFile);
            return errors;
        }
        Object root = new Parser(Files.readString(provFile, StandardCharsets.UTF_8)).parse();
        if (!(root instanceof List)) {
            errors.add("provenance.json is not a JSON array");
            return errors;
        }
        Set<Path> registered = new TreeSet<>();
        Set<String> ids = new TreeSet<>();
        int files = 0;
        for (Object o : (List<Object>) root) {
            if (!(o instanceof Map)) {
                errors.add("entry is not an object: " + o);
                continue;
            }
            Map<String, Object> e = (Map<String, Object>) o;
            String id = String.valueOf(e.get("id"));
            if (!ids.add(id)) {
                errors.add(id + ": duplicate id");
            }
            for (String k : REQUIRED) {
                Object v = e.get(k);
                if (v == null || v.toString().isBlank()) {
                    errors.add(id + ": missing " + k);
                }
            }
            for (String[] fk : FILE_KEYS) {
                if (!e.containsKey(fk[0])) {
                    if (played(id, fk[0])) {
                        errors.add(id + ": missing " + fk[0]);
                    }
                    continue;
                }
                String rel = String.valueOf(e.get(fk[0]));
                Path p = assets.resolve(rel).normalize();
                registered.add(p.toAbsolutePath());
                if (!p.startsWith(audio.normalize())) {
                    errors.add(id + ": " + fk[0] + " outside assets/audio: " + rel);
                } else if (!Files.isRegularFile(p)) {
                    errors.add(id + ": missing release file " + rel);
                } else if (!sha256(p).equals(e.get(fk[1]))) {
                    errors.add(id + ": " + fk[1] + " mismatch for " + rel + " (actual " + sha256(p) + ")");
                } else {
                    files++;
                }
            }
        }
        for (String id : expectedIds) {
            if (!ids.contains(id)) {
                errors.add(id + ": expected id not in provenance.json");
            }
        }
        for (String id : ids) {
            if (!expectedIds.contains(id)) {
                errors.add(id + ": id not in the expected list");
            }
        }
        if (Files.isDirectory(audio)) {
            try (Stream<Path> s = Files.walk(audio)) {
                for (Path p : (Iterable<Path>) s::iterator) {
                    String n = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                    if (Files.isRegularFile(p) && (n.endsWith(".ogg") || n.endsWith(".mp3"))
                            && !registered.contains(p.normalize().toAbsolutePath())) {
                        errors.add("not in provenance.json: " + assets.relativize(p).toString().replace('\\', '/'));
                    }
                }
            }
        }
        if (errors.isEmpty()) {
            System.out.println("audioProvenance: " + ids.size() + " entries, " + files + " release files verified");
        }
        return errors;
    }

    static String sha256(Path p) throws IOException {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void selfTest() throws IOException {
        Path dir = Files.createTempDirectory("audio-provenance-selftest");
        try {
            Path audio = dir.resolve("audio");
            Files.createDirectories(audio.resolve("android"));
            Files.createDirectories(audio.resolve("web"));
            Files.write(audio.resolve("android/a.ogg"), new byte[] {1, 2, 3});
            Files.write(audio.resolve("web/a.mp3"), new byte[] {4, 5, 6});
            Files.write(audio.resolve("web/calib_impulse.mp3"), new byte[] {7});
            String good = "[{\"id\": \"a\", \"file_android\": \"audio/android/a.ogg\", \"file_web\": \"audio/web/a.mp3\","
                    + " \"source\": \"synth\", \"license\": \"saját mű\", \"recipe\": \"r\", \"seed\": 1, \"sha256_pcm16\": \"x\","
                    + " \"libs\": {\"numpy\": \"2\"}, \"sha256_android\": \"" + sha256(audio.resolve("android/a.ogg")) + "\","
                    + " \"sha256_web\": \"" + sha256(audio.resolve("web/a.mp3")) + "\"},"
                    + " {\"id\": \"calib_impulse\", \"file_web\": \"audio/web/calib_impulse.mp3\", \"source\": \"synth\", \"license\": \"saját mű\","
                    + " \"recipe\": \"c\", \"seed\": 0, \"sha256_pcm16\": \"y\", \"sha256_web\": \""
                    + sha256(audio.resolve("web/calib_impulse.mp3")) + "\"}]";
            Path prov = audio.resolve("provenance.json");
            Set<String> expected = Set.of("a", "calib_impulse");
            Map<String, String> cases = new LinkedHashMap<>();
            Files.writeString(prov, good, StandardCharsets.UTF_8);
            expect(check(dir, expected), null, "valid set");

            Files.write(audio.resolve("web/orphan.mp3"), new byte[] {9});
            expect(check(dir, expected), "not in provenance.json: audio/web/orphan.mp3", "unregistered file");
            Files.delete(audio.resolve("web/orphan.mp3"));

            Files.write(audio.resolve("android/a.ogg"), new byte[] {1, 2, 4});
            expect(check(dir, expected), "a: sha256_android mismatch", "changed file");
            Files.write(audio.resolve("android/a.ogg"), new byte[] {1, 2, 3});

            Files.delete(audio.resolve("web/a.mp3"));
            expect(check(dir, expected), "a: missing release file audio/web/a.mp3", "missing file");
            Files.write(audio.resolve("web/a.mp3"), new byte[] {4, 5, 6});

            cases.put(good.replace("\"license\": \"saját mű\", \"recipe\": \"r\"", "\"license\": \"\", \"recipe\": \"r\""),
                    "a: missing license");
            cases.put(good.replace("\"file_android\": \"audio/android/a.ogg\", ", ""), "a: missing file_android");
            cases.put(good.replace(sha256(audio.resolve("web/calib_impulse.mp3")), "00"), "calib_impulse: sha256_web mismatch");
            for (Map.Entry<String, String> c : cases.entrySet()) {
                Files.writeString(prov, c.getKey(), StandardCharsets.UTF_8);
                expect(check(dir, expected), c.getValue(), c.getValue());
            }
            Files.writeString(prov, good, StandardCharsets.UTF_8);
            expect(check(dir, expected), null, "restored set");
            expect(check(dir, Set.of("a", "b", "calib_impulse")), "b: expected id not in provenance.json", "missing entry");
            expect(check(dir, Set.of("calib_impulse")), "a: id not in the expected list", "unexpected entry");

            String withoutA = "[" + good.substring(good.indexOf("{\"id\": \"calib_impulse\""));
            Files.writeString(prov, withoutA, StandardCharsets.UTF_8);
            Files.delete(audio.resolve("android/a.ogg"));
            Files.delete(audio.resolve("web/a.mp3"));
            expect(check(dir, expected), "a: expected id not in provenance.json", "entry deleted with its files");
        } finally {
            try (Stream<Path> s = Files.walk(dir)) {
                for (Path p : s.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    Files.delete(p);
                }
            }
        }
        System.out.println("AudioProvenance self-test OK");
    }

    private static void expect(List<String> errors, String prefix, String what) {
        boolean ok = prefix == null ? errors.isEmpty() : errors.stream().anyMatch(e -> e.startsWith(prefix));
        if (!ok) {
            System.err.println("AudioProvenance self-test FAILED (" + what + "): " + errors);
            System.exit(2);
        }
    }

    /** Minimal JSON reader: objects, arrays, strings, numbers, booleans, null. */
    private static final class Parser {
        private final String s;
        private int i;

        Parser(String s) {
            this.s = s;
        }

        Object parse() {
            Object v = value();
            ws();
            if (i != s.length()) {
                throw error("trailing data");
            }
            return v;
        }

        private Object value() {
            ws();
            if (i >= s.length()) {
                throw error("unexpected end");
            }
            char c = s.charAt(i);
            if (c == '{') {
                i++;
                Map<String, Object> m = new LinkedHashMap<>();
                ws();
                if (peek('}')) {
                    return m;
                }
                do {
                    ws();
                    String k = string();
                    ws();
                    expectChar(':');
                    m.put(k, value());
                    ws();
                } while (peek(','));
                expectChar('}');
                return m;
            }
            if (c == '[') {
                i++;
                List<Object> l = new ArrayList<>();
                ws();
                if (peek(']')) {
                    return l;
                }
                do {
                    l.add(value());
                    ws();
                } while (peek(','));
                expectChar(']');
                return l;
            }
            if (c == '"') {
                return string();
            }
            for (String lit : new String[] {"true", "false", "null"}) {
                if (s.startsWith(lit, i)) {
                    i += lit.length();
                    return lit.equals("null") ? null : Boolean.valueOf(lit);
                }
            }
            int st = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) {
                i++;
            }
            if (st == i) {
                throw error("unexpected '" + c + "'");
            }
            return s.substring(st, i);
        }

        private String string() {
            expectChar('"');
            StringBuilder b = new StringBuilder();
            while (i < s.length() && s.charAt(i) != '"') {
                char c = s.charAt(i++);
                if (c == '\\') {
                    char e = s.charAt(i++);
                    switch (e) {
                        case 'n' -> b.append('\n');
                        case 't' -> b.append('\t');
                        case 'r' -> b.append('\r');
                        case 'b' -> b.append('\b');
                        case 'f' -> b.append('\f');
                        case 'u' -> {
                            b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                        }
                        default -> b.append(e);
                    }
                } else {
                    b.append(c);
                }
            }
            expectChar('"');
            return b.toString();
        }

        private void ws() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
        }

        private boolean peek(char c) {
            if (i < s.length() && s.charAt(i) == c) {
                i++;
                return true;
            }
            return false;
        }

        private void expectChar(char c) {
            if (!peek(c)) {
                throw error("expected '" + c + "'");
            }
        }

        private IllegalArgumentException error(String msg) {
            return new IllegalArgumentException("provenance.json: " + msg + " at offset " + i);
        }
    }
}
