package codeworld.puzzle;

import java.util.List;
import java.util.Optional;

/**
 * Technique map registry (story S3-F1): the complementary techniques behind the workshop puzzles.
 * So far K09 and K10 of P08 are registered; the full twelve-day map screen is out of scope.
 */
public final class TechTree {

    private TechTree() {
    }

    /** Registered techniques in registration order. */
    public static List<Technique> all() {
        return List.of(k09(), k10());
    }

    /** Looks up a technique by code. */
    public static Optional<Technique> find(String code) {
        for (Technique technique : all()) {
            if (technique.code().equals(code)) {
                return Optional.of(technique);
            }
        }
        return Optional.empty();
    }

    /** K09 state-space search breadth-first over bitmasks (Diszpécserközpont, topics: T14). */
    public static Technique k09() {
        return new Technique("K09", "Állapottér-keresés szélességben (bitmaszk)",
                "Breadth-first state-space search (bitmask)", "Diszpécserközpont", List.of("T14"));
    }

    /** K10 modelling as an equation system, integer programming (Diszpécserközpont, topics: T14). */
    public static Technique k10() {
        return new Technique("K10", "Modellezés egyenletrendszerként",
                "Modelling as an equation system", "Diszpécserközpont", List.of("T14"));
    }
}
