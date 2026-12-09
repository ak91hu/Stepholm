import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Tiltott kifejezések kapuja (spec 13.5, docx 9.8).
 *
 * <p>Használat: {@code java tools/ci/ForbiddenTerms.java config/forbidden-terms.sha256 <út>...}
 * vagy {@code java tools/ci/ForbiddenTerms.java --self-test}. Kilépési kód: 0 tiszta, 1 találat, 2 hiba.
 *
 * <p>A lista csak SHA-256 hash-eket tartalmaz; a tiltott kifejezés a kódban és a repóban sehol nem szerepel.
 * Vizsgált: fájl- és mappanevek, szövegfájlok tartalma, bináris fájlok UTF-8 és UTF-16LE karakterláncai
 * (PNG/OGG/MP3 metaadat, dex, resources.arsc), valamint ZIP-alapú csomagok (AAB, APK, JAR, DOCX) bejegyzései
 * rekurzívan.
 */
public final class ForbiddenTerms {

    private static final int MAX_NGRAM = 4;
    private static final int MIN_RUN = 4;
    private static final Set<String> SKIP_DIRS = Set.of(".git", ".gradle", ".kotlin", "node_modules", ".idea");
    private static final Set<String> ZIP_EXT = Set.of("zip", "aab", "apk", "jar", "docx", "xlsx", "pptx");
    private static final Set<String> TEXT_EXT = Set.of("java", "kts", "gradle", "properties", "json", "md", "txt",
            "xml", "html", "htm", "js", "css", "svg", "yml", "yaml", "toml", "csv", "py", "sh", "bat", "cfg", "ini");

    /** Egy tiltott bejegyzés: hash, kategória, mód (E/P), hossz. */
    record Entry(String hash, String category, boolean prefix, int length) { }

    /** Egy találat helye és kategóriája (a kifejezés maga nem kerül kiírásra). */
    record Hit(String location, String category) { }

    private final Map<Integer, Map<String, Entry>> prefixByLen = new HashMap<>();
    private final Map<String, Entry> exact = new HashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    private final MessageDigest sha;
    private final Path listFile;

    ForbiddenTerms(List<Entry> entries, Path listFile) throws NoSuchAlgorithmException {
        this.sha = MessageDigest.getInstance("SHA-256");
        this.listFile = listFile;
        for (Entry e : entries) {
            if (e.prefix()) {
                prefixByLen.computeIfAbsent(e.length(), k -> new HashMap<>()).put(e.hash(), e);
            } else {
                exact.put(e.hash(), e);
            }
        }
    }

    static List<Entry> readList(Path p) throws IOException {
        List<Entry> out = new ArrayList<>();
        for (String raw : Files.readAllLines(p, StandardCharsets.UTF_8)) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] f = line.split("\\s+");
            if (f.length != 4 || f[0].length() != 64) {
                throw new IOException("hibás sor a listában: " + line);
            }
            out.add(new Entry(f[0].toLowerCase(Locale.ROOT), f[1], f[2].equals("P"), Integer.parseInt(f[3])));
        }
        if (out.isEmpty()) {
            throw new IOException("üres tiltólista: " + p);
        }
        return out;
    }

    /** NFKD, ékezetjelek nélkül, kisbetű, szavak a nem betű/szám karaktereknél. */
    static List<String> words(String text) {
        String n = Normalizer.normalize(text, Normalizer.Form.NFKD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        List<String> w = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                cur.append(c);
            } else if (Character.isLetterOrDigit(c)) {
                cur.append(c);
            } else if (cur.length() > 0) {
                w.add(cur.toString());
                cur.setLength(0);
            }
        }
        if (cur.length() > 0) {
            w.add(cur.toString());
        }
        return w;
    }

    private String hash(String s) {
        return HexFormat.of().formatHex(sha.digest(s.getBytes(StandardCharsets.UTF_8)));
    }

    void scanText(String location, String text) {
        List<String> w = words(text);
        for (int i = 0; i < w.size(); i++) {
            StringBuilder cat = new StringBuilder();
            for (int k = 0; k < MAX_NGRAM && i + k < w.size(); k++) {
                cat.append(w.get(i + k));
                String s = cat.toString();
                Entry e = exact.get(hash(s));
                if (e == null) {
                    for (Map.Entry<Integer, Map<String, Entry>> pl : prefixByLen.entrySet()) {
                        if (s.length() >= pl.getKey()) {
                            e = pl.getValue().get(hash(s.substring(0, pl.getKey())));
                            if (e != null) {
                                break;
                            }
                        }
                    }
                }
                if (e != null) {
                    hits.add(new Hit(location, e.category()));
                    return;
                }
            }
        }
    }

    /** Nyomtatható UTF-8 és UTF-16LE futamok egy bináris tartalomból (mint a strings(1)). */
    static String strings(byte[] b) {
        StringBuilder out = new StringBuilder();
        String utf8 = new String(b, StandardCharsets.UTF_8);
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < utf8.length(); i++) {
            char c = utf8.charAt(i);
            if (c != '�' && !Character.isISOControl(c)) {
                run.append(c);
            } else {
                flush(run, out);
            }
        }
        flush(run, out);
        for (int align = 0; align < 2; align++) {
            for (int i = align; i + 1 < b.length; i += 2) {
                char c = (char) ((b[i] & 0xFF) | ((b[i + 1] & 0xFF) << 8));
                if (Character.isLetterOrDigit(c) || c == ' ' || c == '_' || c == '-') {
                    run.append(c);
                } else {
                    flush(run, out);
                }
            }
            flush(run, out);
        }
        return out.toString();
    }

    private static void flush(StringBuilder run, StringBuilder out) {
        if (run.length() >= MIN_RUN) {
            out.append(run).append('\n');
        }
        run.setLength(0);
    }

    static String ext(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    void scanBytes(String location, String name, byte[] data, int depth) throws IOException {
        scanText(location + " [név]", name);
        String e = ext(name);
        if (ZIP_EXT.contains(e) && depth < 4) {
            try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(data))) {
                ZipEntry ze;
                while ((ze = z.getNextEntry()) != null) {
                    if (!ze.isDirectory()) {
                        scanBytes(location + "!/" + ze.getName(), ze.getName(), readAll(z), depth + 1);
                    }
                }
            }
            return;
        }
        if (TEXT_EXT.contains(e)) {
            scanText(location, new String(data, StandardCharsets.UTF_8));
        } else {
            scanText(location, strings(data));
        }
    }

    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        in.transferTo(bo);
        return bo.toByteArray();
    }

    void scanPath(Path root) throws IOException {
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes a) {
                String n = dir.getFileName() == null ? "" : dir.getFileName().toString();
                if (SKIP_DIRS.contains(n)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                scanText(dir + " [mappanév]", n);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                if (listFile != null && f.toAbsolutePath().normalize().equals(listFile.toAbsolutePath().normalize())) {
                    return FileVisitResult.CONTINUE;
                }
                scanBytes(f.toString(), f.getFileName().toString(), Files.readAllBytes(f), 0);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Önteszt kanári kifejezéssel: a detektornak ékezetes, tagolt, toldalékos és csomagolt alakot is látnia kell. */
    static int selfTest() throws Exception {
        String canary = "codeworldkanariszo";
        String h = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canary.getBytes(StandardCharsets.UTF_8)));
        ForbiddenTerms ft = new ForbiddenTerms(List.of(new Entry(h, "T", true, canary.length())), null);
        String[] must = {"CodeWorld kanári szó", "CODE-WORLD_Kanári-szóval", "codeworld KANARI‑SZO", "Code World Kanári Szó"};
        String[] mustNot = {"CodeWorld kanári", "kanári szó CodeWorld", "codeworldkanar"};
        int fail = 0;
        for (String s : must) {
            ft.hits.clear();
            ft.scanText("must", s);
            if (ft.hits.isEmpty()) {
                System.err.println("ÖNTESZT HIBA: nem talált: " + s);
                fail++;
            }
        }
        for (String s : mustNot) {
            ft.hits.clear();
            ft.scanText("mustNot", s);
            if (!ft.hits.isEmpty()) {
                System.err.println("ÖNTESZT HIBA: tévesen talált: " + s);
                fail++;
            }
        }
        ft.hits.clear();
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zo = new java.util.zip.ZipOutputStream(bo)) {
            zo.putNextEntry(new ZipEntry("res/raw/a.bin"));
            zo.write(new byte[] {7, 20, 0}); // páratlan eltolás + u16 hossz, mint a resources.arsc-ben
            zo.write("CodeWorld Kanári szó".getBytes(StandardCharsets.UTF_16LE));
            zo.closeEntry();
        }
        ft.scanBytes("test.aab", "test.aab", bo.toByteArray(), 0);
        if (ft.hits.isEmpty()) {
            System.err.println("ÖNTESZT HIBA: csomagolt UTF-16LE alakot nem talált");
            fail++;
        }
        System.out.println(fail == 0 ? "FORBIDDEN-TERMS SELF-TEST PASSED" : "FORBIDDEN-TERMS SELF-TEST FAILED: " + fail);
        return fail == 0 ? 0 : 1;
    }

    public static void main(String[] args) throws Exception {
        System.setOut(new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, StandardCharsets.UTF_8));
        System.setErr(new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.err), true, StandardCharsets.UTF_8));
        if (args.length == 1 && args[0].equals("--self-test")) {
            System.exit(selfTest());
        }
        if (args.length < 2) {
            System.err.println("használat: ForbiddenTerms <lista.sha256> <út>... | --self-test");
            System.exit(2);
        }
        Path list = Path.of(args[0]);
        ForbiddenTerms ft = new ForbiddenTerms(readList(list), list);
        for (int i = 1; i < args.length; i++) {
            Path p = Path.of(args[i]);
            if (Files.exists(p)) {
                ft.scanPath(p);
            }
        }
        Set<String> uniq = new TreeSet<>();
        for (Hit h : ft.hits) {
            uniq.add(h.category() + "  " + h.location());
        }
        if (uniq.isEmpty()) {
            System.out.println("FORBIDDEN-TERMS PASSED");
            System.exit(0);
        }
        System.err.println("FORBIDDEN-TERMS FAILED: " + uniq.size() + " hely (kategória, hely):");
        uniq.forEach(s -> System.err.println("  " + s));
        System.exit(1);
    }
}
