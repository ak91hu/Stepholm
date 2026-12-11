package codeworld.puzzle;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Test-only sample tasks (never registered in production): counting box groups whose numbers add
 * up to a multiple of five. The reference solution scans bottom-up over five remainder counters,
 * the independent one recurses top-down with memoization, and the naive model counts every subset
 * explicitly (n * 2^n).
 */
final class SamplePuzzles {

    /** Fault-injection switches for the gate failure demos. */
    record Config(String id, int exampleN, int fullN, Long naiveOverride, long refPadOps,
            boolean breakIndependent, boolean bigInput) {
    }

    private SamplePuzzles() {
    }

    static PuzzleDefinition valid() {
        return definition(new Config("P99", 8, 40, null, 0, false, false));
    }

    static PuzzleDefinition naiveTooSmall() {
        return definition(new Config("P98", 8, 40, 1_000L, 0, false, false));
    }

    static PuzzleDefinition disagreeing() {
        return definition(new Config("P97", 8, 40, null, 0, true, false));
    }

    static PuzzleDefinition ratioTooSmall() {
        return definition(new Config("P96", 8, 40, 2_000_000_000L, 1_000_000_000L, false, false));
    }

    static PuzzleDefinition inputTooBig() {
        return definition(new Config("P95", 8, 40, 4_000_000_000_000L, 0, false, true));
    }

    static PuzzleDefinition definition(Config c) {
        PuzzleSpec spec = new PuzzleSpec(c.id(), "Raktárváros", List.of("T14"), List.of("K06"),
                "Groups with a sum divisible by five", "Groups with remainder one");
        return new PuzzleDefinition(spec, SamplePuzzles.generator(c), SamplePuzzles.reference(c),
                SamplePuzzles.independent(c), SamplePuzzles.naive(c));
    }

    static InputGenerator generator(Config c) {
        return (seed, level) -> {
            int n = level == SizeLevel.EXAMPLE ? c.exampleN() : c.fullN();
            SplittableRandom r = new SplittableRandom(seed);
            StringBuilder sb = new StringBuilder();
            sb.append(n).append('\n');
            for (int i = 0; i < n; i++) {
                sb.append(r.nextInt(10_000)).append('\n');
            }
            if (c.bigInput()) {
                sb.append("9\n".repeat(35_000));
            }
            return new PuzzleInput(c.id(), seed, level, sb.toString());
        };
    }

    static int[] values(PuzzleInput input) {
        String[] lines = input.text().split("\n");
        int n = Integer.parseInt(lines[0].trim());
        int[] v = new int[n];
        for (int i = 0; i < n; i++) {
            v[i] = Integer.parseInt(lines[1 + i].trim());
        }
        return v;
    }

    static ReferenceSolver reference(Config c) {
        return (input, ops) -> {
            int[] v = values(input);
            long[] dp = {1, 0, 0, 0, 0};
            for (int x : v) {
                long[] next = new long[5];
                for (int r = 0; r < 5; r++) {
                    ops.add(1);
                    next[(r + x) % 5] += dp[r];
                }
                for (int r = 0; r < 5; r++) {
                    next[r] += dp[r];
                }
                dp = next;
            }
            ops.add(c.refPadOps());
            return new PuzzleAnswer(Long.toString(dp[0]), Long.toString(dp[1]));
        };
    }

    static IndependentSolver independent(Config c) {
        return (input, ops) -> {
            int[] v = values(input);
            long[][] memo = new long[v.length + 1][5];
            boolean[][] done = new boolean[v.length + 1][5];
            long part1 = topDown(v, memo, done, ops, 0, 0);
            long part2 = topDown(v, memo, done, ops, 0, 1);
            if (c.breakIndependent()) {
                part1++;
            }
            return new PuzzleAnswer(Long.toString(part1), Long.toString(part2));
        };
    }

    private static long topDown(int[] v, long[][] memo, boolean[][] done, OpCounter ops, int i, int r) {
        if (i == v.length) {
            return r == 0 ? 1 : 0;
        }
        if (done[i][r]) {
            return memo[i][r];
        }
        ops.add(1);
        int rest = ((r - v[i]) % 5 + 5) % 5;
        long result = topDown(v, memo, done, ops, i + 1, rest) + topDown(v, memo, done, ops, i + 1, r);
        memo[i][r] = result;
        done[i][r] = true;
        return result;
    }

    static NaiveModel naive(Config c) {
        return new NaiveModel() {
            @Override
            public long naiveOps(PuzzleInput input) {
                if (c.naiveOverride() != null) {
                    return c.naiveOverride();
                }
                return (long) values(input).length * (1L << values(input).length);
            }

            @Override
            public String description() {
                return "listing every subset";
            }
        };
    }

    /** Brute force for tiny examples: enumerate every subset. */
    static PuzzleAnswer bruteForce(PuzzleInput input) {
        int[] v = values(input);
        long[] count = new long[5];
        for (int mask = 0; mask < 1 << v.length; mask++) {
            int sum = 0;
            for (int i = 0; i < v.length; i++) {
                if ((mask & (1 << i)) != 0) {
                    sum += v[i];
                }
            }
            count[sum % 5]++;
        }
        return new PuzzleAnswer(Long.toString(count[0]), Long.toString(count[1]));
    }

    /** Tiny valid bundle used by the text tests. */
    static String sampleHu() {
        return "{"
                + "\"lang\":\"hu\",\"modeName\":\"Feladatműhely\",\"puzzles\":[{"
                + "\"id\":\"P99\","
                + "\"story\":\"A raktárvárosi csarnokban {n} doboz áll sorban, mindegyiken egy számmal. "
                + "Azokat a dobozcsoportokat keresed, amelyekben a számok összege öttel osztható. "
                + "Az üres csoport is számít.\","
                + "\"understand\":["
                + "{\"q\":\"Mit vizsgálsz egy csoporton, mielőtt megszámolod?\","
                + "\"answer\":\"Hogy a számok összege öttel osztható-e.\"},"
                + "{\"q\":\"Hány doboz van most a csarnokban?\",\"answer\":\"{n}.\"}],"
                + "\"plan\":["
                + "{\"label\":\"Maradékok számlálása ötösével\","
                + "\"explanation\":\"Elég a maradékokat {n, hu:ins} dobozzal követni: öt számláló, egy menet.\","
                + "\"correct\":true},"
                + "{\"label\":\"Az összes csoport felsorolása\","
                + "\"explanation\":\"{n} doboznál ez több mint 40 000 milliárd lépés: reménytelen.\","
                + "\"correct\":false},"
                + "{\"label\":\"Számolgatás a példán\","
                + "\"explanation\":\"A példa {n} dobozán végigszámolod a csoportokat, "
                + "és a nagy bemenetnél is erre tippelsz.\","
                + "\"correct\":false}],"
                + "\"hints\":{\"level1\":\"Számold meg, hány részösszeg ad 0, 1, 2, 3 vagy 4 maradékot.\","
                + "\"strategy\":\"Haladj dobozról dobozra, és csak az öt maradék darabszámát tartsd fejben.\"},"
                + "\"author\":\"puzzle-designer\",\"reviewer\":\"függőben\"}]}";
    }

    static String sampleEn() {
        return "{"
                + "\"lang\":\"en\",\"modeName\":\"Puzzle Workshop\",\"puzzles\":[{"
                + "\"id\":\"P99\","
                + "\"story\":\"In the warehouse hall {n} boxes stand in a row, each with a number. "
                + "You are looking for the groups of boxes whose numbers add up to a multiple of five. "
                + "The empty group counts too.\","
                + "\"understand\":["
                + "{\"q\":\"What do you check on a group before counting it?\","
                + "\"answer\":\"Whether its numbers add up to a multiple of five.\"},"
                + "{\"q\":\"How many boxes are in the hall right now?\",\"answer\":\"{n}.\"}],"
                + "\"plan\":["
                + "{\"label\":\"Count remainders in fives\","
                + "\"explanation\":\"Track the remainders box by box with {n} boxes: five counters, one pass.\","
                + "\"correct\":true},"
                + "{\"label\":\"List every group\","
                + "\"explanation\":\"With {n} boxes that is more than 40 trillion steps: hopeless.\","
                + "\"correct\":false},"
                + "{\"label\":\"Counting on the example\","
                + "\"explanation\":\"You count the groups on the {n} boxes of the example "
                + "and guess the same for the large input.\","
                + "\"correct\":false}],"
                + "\"hints\":{\"level1\":\"Count how many partial sums leave remainder 0, 1, 2, 3 or 4.\","
                + "\"strategy\":\"Walk from box to box and keep only the five remainder tallies in mind.\"},"
                + "\"author\":\"puzzle-designer\",\"reviewer\":\"pending\"}]}";
    }

    /** All text fields of the sample pair, for the Msg formatting test. */
    static List<String> allSampleFields(PuzzleTexts texts) {
        List<String> out = new ArrayList<>();
        for (PuzzleTexts.PuzzleText t : texts.items()) {
            out.add(t.story());
            for (PuzzleTexts.UnderstandQuestion q : t.understand()) {
                out.add(q.question());
                out.add(q.answer());
            }
            for (PuzzleTexts.PlanOption o : t.plan()) {
                out.add(o.label());
                out.add(o.explanation());
            }
            out.add(t.hints().level1());
            out.add(t.hints().strategy());
        }
        return out;
    }
}
