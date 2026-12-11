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
 * vagy {@code java tools/ci/ForbiddenTerms.java --self-test}, illetve új listasorhoz
 * {@code java tools/ci/ForbiddenTerms.java --hash} (a kifejezés a szabványos bemeneten; kimenet: hash és hossz).
 * Kilépési kód: 0 tiszta, 1 találat, 2 hiba.
 *
 * <p>A lista csak SHA-256 hash-eket tartalmaz; a tiltott kifejezés a kódban és a repóban sehol nem szerepel.
 * Vizsgált: fájl- és mappanevek, szövegfájlok tartalma, bináris fájlok UTF-8 és UTF-16LE karakterláncai
 * (PNG/OGG/MP3 metaadat, dex, resources.arsc), valamint ZIP-alapú csomagok (AAB, APK, JAR, DOCX) bejegyzései
 * rekurzívan.
 */
public final class ForbiddenTerms {

    private static final int MAX_NGRAM = 4;
    private static final int MIN_RUN = 4;
    /** Nem szállított, gépenkénti vagy generált köztes mappák (a .gitignore szerint); a .venv* előtagra illeszt. */
    private static final Set<String> SKIP_DIRS = Set.of(".git", ".gradle", ".kotlin", "node_modules", ".idea",
            ".vscode", "build", "out", "__pycache__");
    private static final Set<String> SKIP_FILES = Set.of("local.properties", "settings.local.json");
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
    private final Map<String, Integer> masked = new HashMap<>();
    private final MessageDigest sha;
    private final Path listFile;

    ForbiddenTerms(List<Entry> entries, Path listFile) throws NoSuchAlgorithmException {
        this.sha = MessageDigest.getInstance("SHA-256");
        this.listFile = listFile;
        for (Entry e : entries) {
            String key = new String(HexFormat.of().parseHex(e.hash()), StandardCharsets.ISO_8859_1);
            if (e.prefix()) {
                prefixByLen.computeIfAbsent(e.length(), k -> new HashMap<>()).put(key, e);
            } else {
                exact.put(key, e);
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

    /** A nyers SHA-256 kivonat 32 bájtja kulcsként (a hexa formázás a forró ciklusban drága). */
    private String hash(String s) {
        return new String(sha.digest(s.getBytes(StandardCharsets.UTF_8)), StandardCharsets.ISO_8859_1);
    }

    /** Az első illeszkedő bejegyzés a szövegben, vagy null. */
    Entry find(String text) {
        List<String> w = words(text);
        for (int i = 0; i < w.size(); i++) {
            StringBuilder cat = new StringBuilder();
            for (int k = 0; k < MAX_NGRAM && i + k < w.size(); k++) {
                int before = cat.length();
                cat.append(w.get(i + k));
                String s = cat.toString();
                String hs = hash(s);
                Entry e = exact.get(hs);
                if (e == null) {
                    for (Map.Entry<Integer, Map<String, Entry>> pl : prefixByLen.entrySet()) {
                        int len = pl.getKey();
                        // Egy adott hosszú előtag csak akkor új, ha ennél a szónál éri el a hosszt.
                        if (before < len && s.length() >= len) {
                            e = pl.getValue().get(s.length() == len ? hs : hash(s.substring(0, len)));
                            if (e != null) {
                                break;
                            }
                        }
                    }
                }
                if (e != null) {
                    return e;
                }
            }
        }
        return null;
    }

    /**
     * A hely kiírható alakja: minden útszakasz (mappa, fájl, ZIP-bejegyzés), amelyben tiltott kifejezés van,
     * {@code <név #i>} jelölésre cserélődik, így a kimenetben a kifejezés a helyen keresztül sem jelenik meg.
     */
    String mask(String location) {
        List<String> segs = new ArrayList<>();
        List<Character> seps = new ArrayList<>();
        StringBuilder seg = new StringBuilder();
        for (int i = 0; i < location.length(); i++) {
            char c = location.charAt(i);
            if (c == '/' || c == '\\') {
                segs.add(seg.toString());
                seps.add(c);
                seg.setLength(0);
            } else {
                seg.append(c);
            }
        }
        segs.add(seg.toString());
        for (int i = 0; i < segs.size(); i++) {
            if (find(segs.get(i)) != null) {
                segs.set(i, label(segs.get(i)));
            }
        }
        // Szakaszhatáron átnyúló kifejezés (pl. ZIP-bejegyzés útja): a legrövidebb illeszkedő szakaszsor minden
        // tagja takarásra kerül, amíg a hely tiszta nem lesz.
        while (find(join(segs, seps, 0, segs.size())) != null) {
            int[] w = shortestWindow(segs, seps);
            boolean changed = false;
            for (int i = w[0]; i <= w[1]; i++) {
                if (!segs.get(i).startsWith("<név #")) {
                    segs.set(i, label(segs.get(i)));
                    changed = true;
                }
            }
            if (!changed) {
                return label(location);
            }
        }
        return join(segs, seps, 0, segs.size());
    }

    private int[] shortestWindow(List<String> segs, List<Character> seps) {
        for (int len = 1; len <= segs.size(); len++) {
            for (int a = 0; a + len <= segs.size(); a++) {
                if (find(join(segs, seps, a, a + len)) != null) {
                    return new int[] {a, a + len - 1};
                }
            }
        }
        return new int[] {0, segs.size() - 1};
    }

    private String label(String segment) {
        return "<név #" + masked.computeIfAbsent(segment, k -> masked.size() + 1) + ">";
    }

    private static String join(List<String> segs, List<Character> seps, int from, int to) {
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (i > from) {
                sb.append(seps.get(i - 1));
            }
            sb.append(segs.get(i));
        }
        return sb.toString();
    }

    void scanText(String location, String text) {
        scanText(location, "", text);
    }

    private void scanText(String location, String note, String text) {
        Entry e = find(text);
        if (e != null) {
            hits.add(new Hit(mask(location) + note, e.category()));
        }
    }

    /** Nyomtatható UTF-8 és UTF-16LE futamok egy bináris tartalomból (mint a strings(1)). */
    static String strings(byte[] b) {
        StringBuilder out = new StringBuilder();
        String utf8 = new String(b, StandardCharsets.UTF_8);
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < utf8.length(); ) {
            int cp = utf8.codePointAt(i);
            if (latin(cp) && !Character.isISOControl(cp)) {
                run.appendCodePoint(cp);
            } else {
                flush(run, out);
            }
            i += Character.charCount(cp);
        }
        flush(run, out);
        for (int align = 0; align < 2; align++) {
            for (int i = align; i + 1 < b.length; i += 2) {
                int cp = (b[i] & 0xFF) | ((b[i + 1] & 0xFF) << 8);
                if (Character.isHighSurrogate((char) cp) && i + 3 < b.length) {
                    char lo = (char) ((b[i + 2] & 0xFF) | ((b[i + 3] & 0xFF) << 8));
                    if (Character.isLowSurrogate(lo)) {
                        cp = Character.toCodePoint((char) cp, lo);
                        i += 2;
                    }
                }
                if (latin(cp) && wordChar(cp)) {
                    run.appendCodePoint(cp);
                } else {
                    flush(run, out);
                }
            }
            flush(run, out);
        }
        return out.toString();
    }

    /** BMP-táblák a {@link #latin} és {@link #wordChar} számára (a forró ciklusban nincs NFKD). */
    private static final boolean[] LATIN_BMP = new boolean[0x10000];
    private static final boolean[] WORD_BMP = new boolean[0x10000];

    static {
        for (int c = 0; c < 0x10000; c++) {
            LATIN_BMP[c] = !Character.isSurrogate((char) c) && latinNfkd(c);
            WORD_BMP[c] = LATIN_BMP[c] && wordNfkd(c);
        }
    }

    /**
     * Bináris tartalom előszűrője: egy kódpont akkor marad a futamban, ha NFKD-alakjának minden karaktere latin
     * (U+0000–U+024F, kombináló jelek U+0300–U+036F, Latin Extended Additional U+1E00–U+1EFF). Így a
     * kompatibilitási alakok (teljes szélességű betűk, ligatúrák, felső/alsó indexek, római számok, karikás
     * betűk, matematikai betűk) a normalizálás után ugyanúgy illeszkednek, a más írású „karakter” viszont –
     * tömörített adat zaja – elválasztónak számít. A listában csak latin betűs kifejezés van.
     */
    static boolean latin(int cp) {
        return cp < 0x10000 ? LATIN_BMP[cp] : latinNfkd(cp);
    }

    /**
     * UTF-16LE futamba illő kódpont: NFKD-alakjában betű, szám, szóköz, aláhúzás vagy kötőjel van
     * (pl. a felső indexes számjegy és a teljes szélességű szóköz is).
     */
    static boolean wordChar(int cp) {
        return cp < 0x10000 ? WORD_BMP[cp] : wordNfkd(cp);
    }

    private static boolean latinNfkd(int cp) {
        String n = Normalizer.normalize(new String(Character.toChars(cp)), Normalizer.Form.NFKD);
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if (!(c < 0x0250 || (c >= 0x0300 && c < 0x0370) || (c >= 0x1E00 && c < 0x1F00))) {
                return false;
            }
        }
        return true;
    }

    private static boolean wordNfkd(int cp) {
        String n = Normalizer.normalize(new String(Character.toChars(cp)), Normalizer.Form.NFKD);
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if (Character.isLetterOrDigit(c) || Character.isSpaceChar(c) || c == '_' || c == '-') {
                return true;
            }
        }
        return false;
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
        scanText(location, " [név]", name);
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
                if (!dir.equals(root) && (SKIP_DIRS.contains(n) || n.startsWith(".venv"))) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                scanText(dir.toString(), " [mappanév]", n);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                if (SKIP_FILES.contains(f.getFileName().toString())
                        || listFile != null && f.toAbsolutePath().normalize().equals(listFile.toAbsolutePath().normalize())) {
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
        // Névben lévő kifejezés: a kiírt hely nem tartalmazhatja (fájl-, mappa- és ZIP-bejegyzésnév).
        ft.hits.clear();
        bo = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zo = new java.util.zip.ZipOutputStream(bo)) {
            zo.putNextEntry(new ZipEntry("res/Code-World_Kanári-szó/a.txt"));
            zo.closeEntry();
            zo.putNextEntry(new ZipEntry("res/codeworld/kanari_szo.bin"));
            zo.closeEntry();
            zo.putNextEntry(new ZipEntry("a/codeworld/kanari/szo/b.txt"));
            zo.closeEntry();
        }
        Path tmp = Files.createTempDirectory("ftself");
        try {
            Path dir = Files.createDirectories(tmp.resolve("ok").resolve("CodeWorld kanári szóval"));
            Files.writeString(dir.resolve("semleges.txt"), "semleges");
            Files.write(tmp.resolve("ok").resolve("codeworld-KANARI-szo.zip"), bo.toByteArray());
            Files.write(tmp.resolve("ok").resolve("semleges.zip"), bo.toByteArray());
            // Mappahatárokon átnyúló út, a végén semleges szakasszal; a tartalom miatt jelez.
            Path span = Files.createDirectories(tmp.resolve("ok").resolve("codeworld").resolve("kanari szo"));
            Files.writeString(span.resolve("x.txt"), "CodeWorld kanári szó");
            ft.scanPath(tmp);
        } finally {
            try (var s = Files.walk(tmp)) {
                s.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        if (ft.hits.size() < 8) {
            System.err.println("ÖNTESZT HIBA: névben lévő alakot nem talált (" + ft.hits.size() + " találat)");
            fail++;
        }
        for (Hit hit : ft.hits) {
            String joined = String.join("", words(hit.location()));
            if (ft.find(hit.location()) != null || !hit.location().contains("<név #")
                    || joined.contains("codeworld") || joined.contains("kanari")) {
                System.err.println("ÖNTESZT HIBA: a kiírt hely nincs (teljesen) takarva");
                fail++;
            }
        }
        // Bináris tartalom kompatibilitási alakokkal (NFKD): teljes szélességű, matematikai félkövér
        // (UTF-16 helyettesítő párok) és ligatúrás alak, UTF-8 és páratlan eltolású UTF-16LE kódolásban.
        StringBuilder fullwidth = new StringBuilder();
        StringBuilder mathBold = new StringBuilder();
        for (char c : "CodeWorld kanari szo".toCharArray()) {
            fullwidth.appendCodePoint(c == ' ' ? 0x3000 : c + 0xFEE0);
            mathBold.appendCodePoint(c == ' ' ? ' ' : Character.isUpperCase(c) ? 0x1D400 + c - 'A' : 0x1D41A + c - 'a');
        }
        String lig = "codeworldfistkanari";
        String ligH = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(lig.getBytes(StandardCharsets.UTF_8)));
        ForbiddenTerms ft2 = new ForbiddenTerms(List.of(new Entry(h, "T", true, canary.length()),
                new Entry(ligH, "T", false, lig.length())), null);
        String[] compat = {fullwidth.toString(), mathBold.toString(), "Code World ﬁﬆ kanári"};
        for (String s : compat) {
            for (java.nio.charset.Charset cs : List.of(StandardCharsets.UTF_8, StandardCharsets.UTF_16LE)) {
                ByteArrayOutputStream bin = new ByteArrayOutputStream();
                bin.write(new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, (byte) 0xE7, (byte) 0xA1});
                bin.write(s.getBytes(cs));
                bin.write(new byte[] {(byte) 0xFF, (byte) 0xD8, 0});
                ft2.hits.clear();
                ft2.scanBytes("x.bin", "x.bin", bin.toByteArray(), 0);
                if (ft2.hits.isEmpty()) {
                    System.err.println("ÖNTESZT HIBA: bináris kompatibilitási alakot nem talált (" + cs + ", "
                            + s.codePointAt(0) + ")");
                    fail++;
                }
            }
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
        if (args.length == 1 && args[0].equals("--hash")) {
            // Új listasorhoz: a kifejezést a szabványos bemenetről olvassa, és csak a hash-t és a hosszt írja ki.
            String norm = String.join("", words(new String(System.in.readAllBytes(), StandardCharsets.UTF_8)));
            System.out.println(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(norm.getBytes(StandardCharsets.UTF_8))) + " " + norm.length());
            System.exit(0);
        }
        if (args.length < 2) {
            System.err.println("használat: ForbiddenTerms <lista.sha256> <út>... | --self-test | --hash < kifejezés");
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
