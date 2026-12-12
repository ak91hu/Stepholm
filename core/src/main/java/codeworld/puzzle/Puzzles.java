package codeworld.puzzle;

import java.util.List;

/**
 * Production puzzles of the workshop. Every entry is an original task of the game world (spec
 * 3.12); so far only P01 is implemented (story S2-F2).
 */
public final class Puzzles {

    private Puzzles() {
    }

    /** All production puzzles in registration order. */
    public static List<PuzzleDefinition> all() {
        return List.of(p01());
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
}
