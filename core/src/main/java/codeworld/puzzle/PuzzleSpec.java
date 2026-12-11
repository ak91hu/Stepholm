package codeworld.puzzle;

import java.util.List;

/**
 * Static description of a workshop puzzle: P-numbered id, home sector, related curriculum topics
 * (T..) and complementary techniques (K..), plus a one-line summary of each of the two parts.
 */
public record PuzzleSpec(String id, String sector, List<String> topics, List<String> techniques,
        String part1, String part2) {

    /** Validates the id shape (P01, P02, …) and that every text is present. */
    public PuzzleSpec {
        if (id == null || !id.matches("P\\d{2,}")) {
            throw new IllegalArgumentException("Puzzle id must look like P01, got: " + id);
        }
        if (sector == null || sector.isBlank()) {
            throw new IllegalArgumentException("Sector must be non-blank");
        }
        if (topics == null || topics.isEmpty()) {
            throw new IllegalArgumentException("At least one topic is required");
        }
        if (techniques == null || techniques.isEmpty()) {
            throw new IllegalArgumentException("At least one technique is required");
        }
        if (part1 == null || part1.isBlank()) {
            throw new IllegalArgumentException("Part 1 summary must be non-blank");
        }
        if (part2 == null || part2.isBlank()) {
            throw new IllegalArgumentException("Part 2 summary must be non-blank");
        }
        topics = List.copyOf(topics);
        techniques = List.copyOf(techniques);
    }
}
