package codeworld.util;

import java.util.Arrays;

/**
 * QR Code (ISO/IEC 18004) of a byte string: byte mode, error correction level L, the smallest of the 40 versions
 * that holds the data, and the mask with the lowest penalty. Deterministic; used for the save code (spec 9.6 S16).
 */
public final class QrCode {

    /** Most bytes one code can hold (version 40, level L). */
    public static final int MAX_BYTES = 2953;

    private static final int[] EC_PER_BLOCK = {7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30, 22, 24, 28, 30, 28,
            28, 28, 28, 30, 30, 26, 28, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30};
    private static final int[] BLOCKS = {1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4, 6, 6, 6, 6, 7, 8, 8, 9, 9, 10, 12, 12,
            12, 13, 14, 15, 16, 17, 18, 19, 19, 20, 21, 22, 24, 25};

    private final int version;
    private final int size;
    private final boolean[][] dark;
    private final boolean[][] function;

    private QrCode(int version, byte[] codewords) {
        this.version = version;
        this.size = version * 4 + 17;
        this.dark = new boolean[size][size];
        this.function = new boolean[size][size];
        drawFunctionPatterns();
        drawCodewords(codewords);
        int best = 0;
        int bestPenalty = Integer.MAX_VALUE;
        for (int mask = 0; mask < 8; mask++) {
            applyMask(mask);
            drawFormat(mask);
            int p = penalty();
            if (p < bestPenalty) {
                best = mask;
                bestPenalty = p;
            }
            applyMask(mask);
        }
        applyMask(best);
        drawFormat(best);
    }

    /**
     * Encodes {@code data}.
     *
     * @throws IllegalArgumentException above {@link #MAX_BYTES}
     */
    public static QrCode of(byte[] data) {
        for (int v = 1; v <= 40; v++) {
            int lengthBits = v < 10 ? 8 : 16;
            int capacity = dataCodewords(v);
            if (4 + lengthBits + data.length * 8 <= capacity * 8) {
                return new QrCode(v, interleave(v, dataBytes(data, lengthBits, capacity)));
            }
        }
        throw new IllegalArgumentException("Too long for a QR code: " + data.length + " bytes");
    }

    /** Modules per side, without the quiet zone (4 modules). */
    public int size() {
        return size;
    }

    /** Whether the module in column {@code x}, row {@code y} (from the top left) is dark. */
    public boolean dark(int x, int y) {
        return dark[y][x];
    }

    private static int rawModules(int v) {
        int bits = (16 * v + 128) * v + 64;
        if (v >= 2) {
            int align = v / 7 + 2;
            bits -= (25 * align - 10) * align - 55;
            if (v >= 7) {
                bits -= 36;
            }
        }
        return bits;
    }

    private static int dataCodewords(int v) {
        return rawModules(v) / 8 - EC_PER_BLOCK[v - 1] * BLOCKS[v - 1];
    }

    /** Mode and length header, the data, terminator and padding. */
    private static byte[] dataBytes(byte[] data, int lengthBits, int capacity) {
        byte[] out = new byte[capacity];
        int bit = put(out, 0, 0b0100, 4);
        bit = put(out, bit, data.length, lengthBits);
        for (byte b : data) {
            bit = put(out, bit, b & 0xFF, 8);
        }
        bit = Math.min(capacity * 8, bit + 4);
        boolean first = true;
        for (int i = (bit + 7) / 8; i < capacity; i++) {
            out[i] = (byte) (first ? 0xEC : 0x11);
            first = !first;
        }
        return out;
    }

    private static int put(byte[] out, int bit, int value, int bits) {
        for (int i = bits - 1; i >= 0; i--, bit++) {
            out[bit >>> 3] |= (byte) ((value >>> i & 1) << (7 - (bit & 7)));
        }
        return bit;
    }

    /** Splits the data into blocks, adds the Reed–Solomon remainders and interleaves everything. */
    private static byte[] interleave(int v, byte[] data) {
        int blocks = BLOCKS[v - 1];
        int ec = EC_PER_BLOCK[v - 1];
        int raw = rawModules(v) / 8;
        int shortBlocks = blocks - raw % blocks;
        int shortData = raw / blocks - ec;
        byte[][] parts = new byte[blocks][];
        byte[][] checks = new byte[blocks][];
        int[] divisor = divisor(ec);
        for (int i = 0, k = 0; i < blocks; i++) {
            int len = shortData + (i < shortBlocks ? 0 : 1);
            parts[i] = Arrays.copyOfRange(data, k, k + len);
            checks[i] = remainder(parts[i], divisor);
            k += len;
        }
        byte[] out = new byte[raw];
        int at = 0;
        for (int i = 0; i <= shortData; i++) {
            for (byte[] part : parts) {
                if (i < part.length) {
                    out[at++] = part[i];
                }
            }
        }
        for (int i = 0; i < ec; i++) {
            for (byte[] check : checks) {
                out[at++] = check[i];
            }
        }
        return out;
    }

    private static int multiply(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = z << 1 ^ (z >>> 7) * 0x11D;
            z ^= (y >>> i & 1) * x;
        }
        return z;
    }

    private static int[] divisor(int degree) {
        int[] d = new int[degree];
        d[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < degree; j++) {
                d[j] = multiply(d[j], root);
                if (j + 1 < degree) {
                    d[j] ^= d[j + 1];
                }
            }
            root = multiply(root, 2);
        }
        return d;
    }

    private static byte[] remainder(byte[] data, int[] divisor) {
        byte[] r = new byte[divisor.length];
        for (byte b : data) {
            int factor = (b ^ r[0]) & 0xFF;
            System.arraycopy(r, 1, r, 0, r.length - 1);
            r[r.length - 1] = 0;
            for (int i = 0; i < r.length; i++) {
                r[i] ^= (byte) multiply(divisor[i], factor);
            }
        }
        return r;
    }

    private void set(int x, int y, boolean isDark) {
        dark[y][x] = isDark;
        function[y][x] = true;
    }

    private void drawFunctionPatterns() {
        for (int i = 0; i < size; i++) {
            set(6, i, i % 2 == 0);
            set(i, 6, i % 2 == 0);
        }
        finder(3, 3);
        finder(size - 4, 3);
        finder(3, size - 4);
        int[] align = alignment();
        for (int i = 0; i < align.length; i++) {
            for (int j = 0; j < align.length; j++) {
                boolean corner = i == 0 && j == 0 || i == 0 && j == align.length - 1 || i == align.length - 1 && j == 0;
                if (!corner) {
                    for (int dy = -2; dy <= 2; dy++) {
                        for (int dx = -2; dx <= 2; dx++) {
                            set(align[i] + dx, align[j] + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
                        }
                    }
                }
            }
        }
        drawFormat(0);
        if (version >= 7) {
            int rem = version;
            for (int i = 0; i < 12; i++) {
                rem = rem << 1 ^ (rem >>> 11) * 0x1F25;
            }
            int bits = version << 12 | rem;
            for (int i = 0; i < 18; i++) {
                boolean bit = (bits >>> i & 1) != 0;
                int a = size - 11 + i % 3;
                int b = i / 3;
                set(a, b, bit);
                set(b, a, bit);
            }
        }
    }

    private void finder(int cx, int cy) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int x = cx + dx;
                int y = cy + dy;
                if (x >= 0 && x < size && y >= 0 && y < size) {
                    int d = Math.max(Math.abs(dx), Math.abs(dy));
                    set(x, y, d != 2 && d != 4);
                }
            }
        }
    }

    private int[] alignment() {
        if (version == 1) {
            return new int[0];
        }
        int n = version / 7 + 2;
        int step = version == 32 ? 26 : (version * 4 + n * 2 + 1) / (n * 2 - 2) * 2;
        int[] at = new int[n];
        at[0] = 6;
        for (int i = n - 1, pos = size - 7; i >= 1; i--, pos -= step) {
            at[i] = pos;
        }
        return at;
    }

    private void drawFormat(int mask) {
        int data = 1 << 3 | mask;
        int rem = data;
        for (int i = 0; i < 10; i++) {
            rem = rem << 1 ^ (rem >>> 9) * 0x537;
        }
        int bits = (data << 10 | rem) ^ 0x5412;
        for (int i = 0; i < 15; i++) {
            boolean bit = (bits >>> i & 1) != 0;
            if (i < 6) {
                set(8, i, bit);
            } else if (i < 8) {
                set(8, i + 1, bit);
            } else if (i == 8) {
                set(7, 8, bit);
            } else {
                set(14 - i, 8, bit);
            }
            if (i < 8) {
                set(size - 1 - i, 8, bit);
            } else {
                set(8, size - 15 + i, bit);
            }
        }
        set(8, size - 8, true);
    }

    /** Zigzag placement in column pairs from the bottom right. */
    private void drawCodewords(byte[] data) {
        int i = 0;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) {
                right = 5;
            }
            boolean up = (right + 1 & 2) == 0;
            for (int v = 0; v < size; v++) {
                int y = up ? size - 1 - v : v;
                for (int x = right; x > right - 2; x--) {
                    if (!function[y][x] && i < data.length * 8) {
                        dark[y][x] = (data[i >>> 3] >>> 7 - (i & 7) & 1) != 0;
                        i++;
                    }
                }
            }
        }
    }

    private void applyMask(int mask) {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                dark[y][x] ^= !function[y][x] && masked(mask, x, y);
            }
        }
    }

    private static boolean masked(int mask, int x, int y) {
        switch (mask) {
            case 0:
                return (x + y) % 2 == 0;
            case 1:
                return y % 2 == 0;
            case 2:
                return x % 3 == 0;
            case 3:
                return (x + y) % 3 == 0;
            case 4:
                return (x / 3 + y / 2) % 2 == 0;
            case 5:
                return x * y % 2 + x * y % 3 == 0;
            case 6:
                return (x * y % 2 + x * y % 3) % 2 == 0;
            default:
                return ((x + y) % 2 + x * y % 3) % 2 == 0;
        }
    }

    /** Runs of five or more, 2 × 2 blocks and the balance of dark modules; the mask only has to be a good one. */
    private int penalty() {
        int result = 0;
        int total = 0;
        for (int y = 0; y < size; y++) {
            int runRow = 0;
            int runColumn = 0;
            for (int x = 0; x < size; x++) {
                total += dark[y][x] ? 1 : 0;
                runRow = x > 0 && dark[y][x] == dark[y][x - 1] ? runRow + 1 : 1;
                runColumn = x > 0 && dark[x][y] == dark[x - 1][y] ? runColumn + 1 : 1;
                result += (runRow == 5 ? 3 : runRow > 5 ? 1 : 0) + (runColumn == 5 ? 3 : runColumn > 5 ? 1 : 0);
                if (x > 0 && y > 0 && dark[y][x] == dark[y][x - 1] && dark[y][x] == dark[y - 1][x]
                        && dark[y][x] == dark[y - 1][x - 1]) {
                    result += 3;
                }
            }
        }
        return result + Math.abs(total * 20 - size * size * 10) / (size * size) * 10;
    }
}
