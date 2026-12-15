package codeworld.puzzle;

import java.util.List;

/**
 * Production puzzles of the workshop. Every entry is an original task of the game world (spec
 * 3.12); P01 and P08 came from stories S2-F2 and S3-F1, P03/P05/P06 from S4-F1, P10/P11 from
 * S5-F1.
 */
public final class Puzzles {

    private Puzzles() {
    }

    /** All production puzzles in registration order. */
    public static List<PuzzleDefinition> all() {
        return List.of(p01(), p03(), p05(), p06(), p08(), p10(), p11());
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
     * P03 Levélútvonalak (K11 memoized depth-first search on a DAG, topics T19/T23): belt routes
     * of the post-office sorting hall. Part 1 counts every route from the BE intake to the KI
     * dispatch; part 2 counts the routes through the customs machine that avoid the broken one.
     * The reference is a memoized depth-first search, the independent solution a topological
     * dynamic program (the spec 3.12 control), and the naive model counts listing every route.
     */
    public static PuzzleDefinition p03() {
        PuzzleSpec spec = new PuzzleSpec("P03", "Postahivatal", List.of("T19", "T23"),
                List.of("K11"), "Every route from the intake to the dispatch hall",
                "Routes through customs avoiding the broken sorter");
        InputGenerator generator = (seed, level) -> MailRoutes.generate("P03", seed, level);
        ReferenceSolver reference = (input, ops) -> {
            MailRoutes.Data data = MailRoutes.parse(input.text());
            String customs = MailRoutes.customsOf(input.seed(), input.level());
            String broken = MailRoutes.brokenOf(input.seed(), input.level());
            return new PuzzleAnswer(Long.toString(MailRoutes.part1(data, ops)),
                    Long.toString(MailRoutes.part2(data, customs, broken, ops)));
        };
        IndependentSolver independent = (input, ops) -> {
            MailRoutes.Data data = MailRoutes.parse(input.text());
            String customs = MailRoutes.customsOf(input.seed(), input.level());
            String broken = MailRoutes.brokenOf(input.seed(), input.level());
            return new PuzzleAnswer(Long.toString(MailRoutes.topoPart1(data, ops)),
                    Long.toString(MailRoutes.topoPart2(data, customs, broken, ops)));
        };
        NaiveModel naive = new NaiveModel() {
            @Override
            public long naiveOps(PuzzleInput input) {
                return MailRoutes.naiveOps(MailRoutes.parse(input.text()));
            }

            @Override
            public String description() {
                return "listing every route one by one without memoisation";
            }
        };
        return new PuzzleDefinition(spec, generator, reference, independent, naive);
    }

    /**
     * P05 Csomagszámok (K02 search-space reversal: generation instead of filtering, topics:
     * T19): valid parcel codes of the post office. Part 1 counts the codes whose digit sum
     * leaves the required remainder; part 2 keeps only the codes with no two equal adjacent
     * digits. The reference builds the codes position by position with memoized recursion, the
     * independent solution counts with a bottom-up table (the spec 3.12 control), and the naive
     * model counts walking the whole value range.
     */
    public static PuzzleDefinition p05() {
        PuzzleSpec spec = new PuzzleSpec("P05", "Postahivatal", List.of("T19"), List.of("K02"),
                "Valid parcel codes with the required digit-sum remainder",
                "Valid codes with no two equal adjacent digits");
        InputGenerator generator = (seed, level) -> ParcelCodes.generate("P05", seed, level);
        ReferenceSolver reference = (input, ops) -> {
            ParcelCodes.Data data = ParcelCodes.parse(input.text());
            return new PuzzleAnswer(Long.toString(ParcelCodes.part1(data, ops)),
                    Long.toString(ParcelCodes.part2(data, ops)));
        };
        IndependentSolver independent = (input, ops) -> {
            ParcelCodes.Data data = ParcelCodes.parse(input.text());
            return new PuzzleAnswer(Long.toString(ParcelCodes.tablePart1(data, ops)),
                    Long.toString(ParcelCodes.tablePart2(data, ops)));
        };
        NaiveModel naive = new NaiveModel() {
            @Override
            public long naiveOps(PuzzleInput input) {
                return ParcelCodes.naiveOps(ParcelCodes.parse(input.text()));
            }

            @Override
            public String description() {
                return "walking the whole value range and testing every candidate";
            }
        };
        return new PuzzleDefinition(spec, generator, reference, independent, naive);
    }

    /**
     * P06 Rakodótér (K03 grid modelling with an adjacency rule and a fixpoint simulation,
     * topics: T14): crates on the loading bay of Warehouse Town. An empty slot fills when at
     * least two of its four side neighbours hold a crate; every round fills all ripe slots at
     * once. Part 1 asks after how many rounds the bay settles, part 2 for the final crate
     * count. The reference scans the whole floor every round, the independent solution
     * propagates from a frontier worklist (the spec 3.12 control), and the naive model counts
     * running every round with a full-floor neighbourhood re-scan.
     */
    public static PuzzleDefinition p06() {
        PuzzleSpec spec = new PuzzleSpec("P06", "Raktárváros", List.of("T14"), List.of("K03"),
                "Rounds until the loading bay settles", "Final crate count of the settled bay");
        InputGenerator generator = (seed, level) -> LoadingBay.generate("P06", seed, level);
        ReferenceSolver reference = (input, ops) -> {
            LoadingBay.Data data = LoadingBay.parse(input.text());
            LoadingBay.Result result = LoadingBay.simulate(data, ops);
            return new PuzzleAnswer(Integer.toString(result.rounds()),
                    Long.toString(result.crates()));
        };
        IndependentSolver independent = (input, ops) -> {
            LoadingBay.Data data = LoadingBay.parse(input.text());
            LoadingBay.Result result = LoadingBay.propagate(data, ops);
            return new PuzzleAnswer(Integer.toString(result.rounds()),
                    Long.toString(result.crates()));
        };
        NaiveModel naive = new NaiveModel() {
            @Override
            public long naiveOps(PuzzleInput input) {
                return LoadingBay.naiveOps(LoadingBay.parse(input.text()));
            }

            @Override
            public String description() {
                return "running every round with a full-floor neighbourhood re-scan";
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

    /**
     * P10 Magszóródás (K06 count propagation instead of set propagation, topics: T33): seed
     * dispersal timelines on the forest floor of the Erdő. Seeds drift from the mother tree to
     * the far glade, one step right or down at a time; storm-felled trunks block cells. Part 1
     * counts every timeline, part 2 the timelines through the sunny clearing that avoid the fresh
     * windfall. The reference is a memoized depth-first count, the independent solution a
     * bottom-up table in row-major order (the spec 3.12 control), and the naive model counts
     * listing every timeline one by one.
     */
    public static PuzzleDefinition p10() {
        PuzzleSpec spec = new PuzzleSpec("P10", "Erdő", List.of("T33"), List.of("K06"),
                "Every dispersal timeline from the mother tree to the far glade",
                "Timelines through the clearing avoiding the fresh windfall");
        InputGenerator generator = (seed, level) -> SeedScatter.generate("P10", seed, level);
        ReferenceSolver reference = (input, ops) -> {
            SeedScatter.Data data = SeedScatter.parse(input.text());
            int clearing = SeedScatter.clearingOf(input.seed(), input.level());
            int windfall = SeedScatter.windfallOf(input.seed(), input.level());
            return new PuzzleAnswer(Long.toString(SeedScatter.part1(data, ops)),
                    Long.toString(SeedScatter.part2(data, clearing, windfall, ops)));
        };
        IndependentSolver independent = (input, ops) -> {
            SeedScatter.Data data = SeedScatter.parse(input.text());
            int clearing = SeedScatter.clearingOf(input.seed(), input.level());
            int windfall = SeedScatter.windfallOf(input.seed(), input.level());
            return new PuzzleAnswer(Long.toString(SeedScatter.tablePart1(data, ops)),
                    Long.toString(SeedScatter.tablePart2(data, clearing, windfall, ops)));
        };
        NaiveModel naive = new NaiveModel() {
            @Override
            public long naiveOps(PuzzleInput input) {
                return SeedScatter.naiveOps(SeedScatter.parse(input.text()));
            }

            @Override
            public String description() {
                return "listing every dispersal timeline one by one";
            }
        };
        return new PuzzleDefinition(spec, generator, reference, independent, naive);
    }

    /**
     * P11 Rakománypakolás (K12 necessary conditions, pruning and backtracking, topics: T36):
     * parcels into carts at the forest loading yard. Every cart carries a bounded total parcel
     * size; part 1 asks how many carts the total size alone already forces (the area-based
     * necessary condition), part 2 for the fewest carts that truly suffice. The reference is a
     * branch-and-bound backtracking search pruned by the greedy start and the area bound, the
     * independent solution an exact subset dynamic program over masks (the spec 3.12 control),
     * and the naive model counts trying every assignment of parcels to carts.
     */
    public static PuzzleDefinition p11() {
        PuzzleSpec spec = new PuzzleSpec("P11", "Erdő", List.of("T36"), List.of("K12"),
                "Carts forced by the total parcel size alone",
                "Fewest carts that truly hold every parcel");
        InputGenerator generator = (seed, level) -> CargoPack.generate("P11", seed, level);
        ReferenceSolver reference = (input, ops) -> {
            CargoPack.Data data = CargoPack.parse(input.text());
            return new PuzzleAnswer(Integer.toString(CargoPack.part1(data, ops)),
                    Integer.toString(CargoPack.part2(data, ops)));
        };
        IndependentSolver independent = (input, ops) -> {
            CargoPack.Data data = CargoPack.parse(input.text());
            return new PuzzleAnswer(Integer.toString(CargoPack.part1(data, new OpCounter())),
                    Integer.toString(CargoPack.subsetPart2(data, ops)));
        };
        NaiveModel naive = new NaiveModel() {
            @Override
            public long naiveOps(PuzzleInput input) {
                return CargoPack.naiveOps(CargoPack.parse(input.text()));
            }

            @Override
            public String description() {
                return "trying every assignment of parcels to carts";
            }
        };
        return new PuzzleDefinition(spec, generator, reference, independent, naive);
    }
}
