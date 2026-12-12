package codeworld.puzzle;

import java.util.List;

/**
 * Production puzzles of the workshop. Every entry is an original task of the game world (spec
 * 3.12); so far P01 and P08 are implemented (stories S2-F2 and S3-F1).
 */
public final class Puzzles {

    private Puzzles() {
    }

    /** All production puzzles in registration order. */
    public static List<PuzzleDefinition> all() {
        return List.of(p01(), p08());
    }

    /**
     * P01 Vágányfoglalás (K04 interval sweep, topics T03–T06): occupied track sections and axle
     * counters on the marshalling yard. The reference sorts and merges (touching sections merge
     * too) and then uses binary search and gap measuring; the independent solution is an event
     * sweep (the spec 3.12 control); the naive model counts walking the whole line.
     */
    public static PuzzleDefinition p01() {
        PuzzleSpec spec = new PuzzleSpec("P01", "Rendezőpályaudvar",
                List.of("T03", "T04", "T05", "T06"), List.of("K04"),
                "Axle counters on occupied sections", "Longest free stretch of a huge line");
        InputGenerator generator = (seed, level) -> Tracks.generate("P01", seed, level);
        ReferenceSolver reference = (input, ops) -> {
            Tracks.Data data = Tracks.parse(input.text(), Tracks.spanOf(input.level()));
            Tracks.Merged merged = Tracks.merge(data, ops);
            long first = Tracks.part1(merged, data.queries(), ops);
            long second = Tracks.part2(merged, data.span(), ops);
            return new PuzzleAnswer(Long.toString(first), Long.toString(second));
        };
        IndependentSolver independent = (input, ops) -> {
            Tracks.Data data = Tracks.parse(input.text(), Tracks.spanOf(input.level()));
            Tracks.Merged swept = Tracks.sweep(data, ops);
            long first = Tracks.part1(swept, data.queries(), ops);
            long second = Tracks.part2(swept, data.span(), ops);
            return new PuzzleAnswer(Long.toString(first), Long.toString(second));
        };
        NaiveModel naive = new NaiveModel() {
            @Override
            public long naiveOps(PuzzleInput input) {
                Tracks.Data data = Tracks.parse(input.text(), Tracks.spanOf(input.level()));
                return Tracks.naiveOps(data);
            }

            @Override
            public String description() {
                return "checking every line position against every reservation";
            }
        };
        return new PuzzleDefinition(spec, generator, reference, independent, naive);
    }

    /**
     * P08 Fénypanel (K09 state-space BFS over bitmasks, K10 equation-system model, topics: T14):
     * fewest button presses on a lamp panel. Part 1 starts from the dark panel, part 2 from a
     * given start pattern; both ask for the shortest XOR path to the same target. The reference
     * runs breadth-first search from the source, the independent solution searches
     * bidirectionally (the spec 3.12 control), and the naive model counts every button order.
     */
    public static PuzzleDefinition p08() {
        PuzzleSpec spec = new PuzzleSpec("P08", "Diszpécserközpont", List.of("T14"),
                List.of("K09", "K10"), "Fewest presses from the dark panel to the target",
                "Fewest presses from the given start to the same target");
        InputGenerator generator = (seed, level) -> LightPanel.generate("P08", seed, level);
        ReferenceSolver reference = (input, ops) -> {
            LightPanel.Data data = LightPanel.parse(input.text());
            return new PuzzleAnswer(Integer.toString(LightPanel.part1(data, ops)),
                    Integer.toString(LightPanel.part2(data, ops)));
        };
        IndependentSolver independent = (input, ops) -> {
            LightPanel.Data data = LightPanel.parse(input.text());
            return new PuzzleAnswer(
                    Integer.toString(LightPanel.bidirectional(data.lamps(), data.buttons(), 0,
                            data.target(), ops)),
                    Integer.toString(LightPanel.bidirectional(data.lamps(), data.buttons(),
                            data.start(), data.target(), ops)));
        };
        NaiveModel naive = new NaiveModel() {
            @Override
            public long naiveOps(PuzzleInput input) {
                LightPanel.Data data = LightPanel.parse(input.text());
                return LightPanel.naiveOps(data.buttons().length);
            }

            @Override
            public String description() {
                return "trying every button order depth-first without a visited set";
            }
        };
        return new PuzzleDefinition(spec, generator, reference, independent, naive);
    }
}
