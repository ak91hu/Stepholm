package codeworld.game;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * End-of-task aggregate of a challenge run (spec 9.6 S09): the player's operation sequence
 * against the textbook order, for the summary screen (S3-04 draws from this). Only valid
 * once the session is {@link SessionState#FINISHED}; there is no per-step verdict by
 * construction (see {@link ChallengeSession#act(PlayerAction)}).
 *
 * @param playerSequence every attempted operation in order, valid and invalid alike
 * @param textbookSequence the expected executable operations in reference order
 * @param playerCounts per-kind counts over the player sequence (a valid attempt adds its
 * step cost, an invalid one adds 1 of its charged kind)
 * @param textbookCounts per-kind costs of the textbook sequence
 * @param orderAgreement longest common subsequence of the two sequences over the player
 * attempt count (1.0 for an empty run, which is trivially perfect; lower when invalid
 * attempts interleave)
 * @param usage full budget usage, including the auto-played non-executable steps
 * @param frame the allowed per-kind counts
 * @param invalidAttempts attempts that matched no expected step
 * @param withinFrame true when every usage count is within its frame
 */
public record ChallengeSummary(List<PlayerAction> playerSequence, List<PlayerAction> textbookSequence,
                               Map<OpKind, Integer> playerCounts, Map<OpKind, Integer> textbookCounts,
                               double orderAgreement, Map<OpKind, Integer> usage, Map<OpKind, Integer> frame,
                               int invalidAttempts, boolean withinFrame) {

    public ChallengeSummary {
        playerSequence = List.copyOf(playerSequence);
        textbookSequence = List.copyOf(textbookSequence);
        playerCounts = copyCounts(playerCounts);
        textbookCounts = copyCounts(textbookCounts);
        usage = copyCounts(usage);
        frame = copyCounts(frame);
    }

    private static Map<OpKind, Integer> copyCounts(Map<OpKind, Integer> counts) {
        EnumMap<OpKind, Integer> copy = new EnumMap<>(OpKind.class);
        copy.putAll(counts);
        return Collections.unmodifiableMap(copy);
    }
}
