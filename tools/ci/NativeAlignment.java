import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 16 KB-os lapméret-ellenőrzés (S1-14): minden arm64-v8a és x86_64 natív könyvtár minden PT_LOAD
 * szegmensére {@code p_align >= 0x4000}. Saját ELF-olvasó, külső eszköz nélkül.
 *
 * <p>Használat: {@code java tools/ci/NativeAlignment.java <aab|apk|zip|könyvtár|.so>...}. Futás előtt
 * önteszt (szintetikus ELF-ekkel). Kilépési kód: 0 rendben, 1 rosszul igazított vagy hiányzó natív, 2 hiba.
 */
public final class NativeAlignment {

    static final long MIN_ALIGN = 0x4000;
    private static final int PT_LOAD = 1;
    private static final Set<String> ABIS = Set.of("arm64-v8a", "x86_64");
    private static final Set<String> ZIP_EXT = Set.of("aab", "apk", "zip", "jar");

    /** Eredmény: a vizsgált fájl, és ha hibás, az ok. */
    record Result(String location, String problem) { }

    private final List<Result> results = new ArrayList<>();

    public static void main(String[] args) throws IOException {
        if (!selfTest()) {
            System.err.println("NativeAlignment self-test FAILED");
            System.exit(2);
        }
        if (args.length == 0) {
            System.err.println("usage: java tools/ci/NativeAlignment.java <aab|apk|dir|so>...");
            System.exit(2);
        }
        NativeAlignment check = new NativeAlignment();
        for (String a : args) {
            Path p = Path.of(a);
            if (!Files.exists(p)) {
                System.err.println("missing input: " + p);
                System.exit(2);
            }
            check.scanPath(p);
        }
        int bad = 0;
        for (Result r : check.results) {
            if (r.problem() == null) {
                System.out.println("OK    " + r.location());
            } else {
                System.out.println("FAIL  " + r.location() + ": " + r.problem());
                bad++;
            }
        }
        if (check.results.isEmpty()) {
            System.out.println("FAIL  no arm64-v8a / x86_64 native library found in " + String.join(", ", args));
            System.exit(1);
        }
        System.out.println("NATIVE ALIGNMENT: " + (check.results.size() - bad) + "/" + check.results.size()
                + " libraries with p_align >= 0x4000 on every LOAD segment");
        System.exit(bad == 0 ? 0 : 1);
    }

    void scanPath(Path p) throws IOException {
        if (Files.isDirectory(p)) {
            try (Stream<Path> files = Files.walk(p)) {
                for (Path f : files.filter(Files::isRegularFile).sorted().toList()) {
                    scanFile(f);
                }
            }
        } else {
            scanFile(p);
        }
    }

    private void scanFile(Path f) throws IOException {
        String name = f.getFileName().toString();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "";
        if (ZIP_EXT.contains(ext)) {
            try (InputStream in = Files.newInputStream(f)) {
                scanZip(f.toString(), in);
            }
        } else if (relevant(f.toString())) {
            check(f.toString(), Files.readAllBytes(f));
        }
    }

    private void scanZip(String location, InputStream in) throws IOException {
        ZipInputStream zip = new ZipInputStream(in);
        ZipEntry e;
        while ((e = zip.getNextEntry()) != null) {
            if (e.isDirectory()) {
                continue;
            }
            String entry = location + "!/" + e.getName();
            String lower = e.getName().toLowerCase();
            String ext = lower.contains(".") ? lower.substring(lower.lastIndexOf('.') + 1) : "";
            if (ZIP_EXT.contains(ext)) {
                scanZip(entry, zip);
            } else if (relevant(e.getName())) {
                check(entry, zip.readAllBytes());
            }
        }
    }

    /** A .so a vizsgált ABI-k egyikének könyvtárában van (lib/arm64-v8a/…, jniLibs/x86_64/…). */
    private static boolean relevant(String path) {
        String norm = path.replace('\\', '/');
        if (!norm.endsWith(".so")) {
            return false;
        }
        for (String abi : ABIS) {
            if (norm.contains("/" + abi + "/") || norm.startsWith(abi + "/")) {
                return true;
            }
        }
        return false;
    }

    void check(String location, byte[] elf) {
        results.add(new Result(location, problem(elf)));
    }

    /** Null, ha minden LOAD szegmens legalább 16 KB-ra igazított; különben az ok. */
    static String problem(byte[] b) {
        if (b.length < 52 || b[0] != 0x7f || b[1] != 'E' || b[2] != 'L' || b[3] != 'F') {
            return "not an ELF file";
        }
        boolean is64 = b[4] == 2;
        if (b[4] != 1 && !is64) {
            return "unknown ELF class " + b[4];
        }
        ByteBuffer buf = ByteBuffer.wrap(b).order(b[5] == 2 ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
        long phoff = is64 ? buf.getLong(0x20) : Integer.toUnsignedLong(buf.getInt(0x1C));
        int phentsize = Short.toUnsignedInt(buf.getShort(is64 ? 0x36 : 0x2A));
        int phnum = Short.toUnsignedInt(buf.getShort(is64 ? 0x38 : 0x2C));
        int loads = 0;
        for (int i = 0; i < phnum; i++) {
            long off = phoff + (long) i * phentsize;
            if (off + (is64 ? 56 : 32) > b.length) {
                return "truncated program header table";
            }
            int type = buf.getInt((int) off);
            if (type != PT_LOAD) {
                continue;
            }
            loads++;
            long align = is64 ? buf.getLong((int) off + 48) : Integer.toUnsignedLong(buf.getInt((int) off + 28));
            if (align < MIN_ALIGN) {
                return "LOAD segment " + i + " p_align=0x" + Long.toHexString(align) + " < 0x4000";
            }
        }
        return loads == 0 ? "no LOAD segment" : null;
    }

    /** Szintetikus ELF64 (little-endian) a megadott LOAD-igazításokkal. */
    static byte[] syntheticElf64(long... aligns) {
        int phoff = 64;
        ByteBuffer buf = ByteBuffer.allocate(phoff + 56 * (aligns.length + 1)).order(ByteOrder.LITTLE_ENDIAN);
        buf.put(0, (byte) 0x7f).put(1, (byte) 'E').put(2, (byte) 'L').put(3, (byte) 'F');
        buf.put(4, (byte) 2).put(5, (byte) 1).put(6, (byte) 1);
        buf.putLong(0x20, phoff);
        buf.putShort(0x36, (short) 56);
        buf.putShort(0x38, (short) (aligns.length + 1));
        buf.putInt(phoff, 6);
        buf.putLong(phoff + 48, 8);
        for (int i = 0; i < aligns.length; i++) {
            int off = phoff + 56 * (i + 1);
            buf.putInt(off, PT_LOAD);
            buf.putLong(off + 48, aligns[i]);
        }
        return buf.array();
    }

    static boolean selfTest() {
        return problem(syntheticElf64(0x4000, 0x10000)) == null
                && problem(syntheticElf64(0x4000, 0x1000)) != null
                && problem(syntheticElf64()) != null
                && problem(new byte[64]) != null
                && relevant("base/lib/arm64-v8a/libgdx.so")
                && relevant("x86_64/libgdx.so")
                && !relevant("base/lib/armeabi-v7a/libgdx.so");
    }
}
