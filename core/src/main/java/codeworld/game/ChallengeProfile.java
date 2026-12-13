package codeworld.game;

import codeworld.algo.trace.Metrics;
import codeworld.algo.trace.Trace;
import codeworld.learn.CaseId;
import codeworld.learn.Difficulty;
import codeworld.learn.Task;
import codeworld.learn.TaskGenerator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Input profile of a challenge level: the generator seed that fixes the task series plus a
 * frame multiplier that derives the operation frame from the reference trace. The same seed
 * always gives the same series and the same frame; the multiplier is at least 1 so the
 * textbook sequence itself always fits the frame.
 *
 * @param seed generator seed of the task series
 * @param frameMultiplier frame allowance per kind is {@code ceiling(textbook × multiplier)}
 */
public record ChallengeProfile(long seed, double frameMultiplier) {

    public ChallengeProfile {
        if (Double.isNaN(frameMultiplier) || Double.isInfinite(frameMultiplier) || frameMultiplier < 1.0) {
            throw new IllegalArgumentException("frameMultiplier must be finite and at least 1.0");
        }
    }

    /**
     * Frame allowances for one reference run: each kind allows
     * {@code ceiling(textbook count × multiplier)}.
     */
    public Map<OpKind, Integer> frameFor(Trace textbook) {
        Objects.requireNonNull(textbook, "textbook");
        Metrics metrics = textbook.metrics();
        EnumMap<OpKind, Integer> frame = new EnumMap<>(OpKind.class);
        for (OpKind kind : OpKind.values()) {
            frame.put(kind, (int) Math.ceil(kind.countIn(metrics) * frameMultiplier));
        }
        return Collections.unmodifiableMap(frame);
    }

    /**
     * Deterministic task series of {@code count} tasks: task {@code i} is
     * {@code generator.generate(seed + i, difficulty, mustCover)}.
     */
    public List<Task> tasks(TaskGenerator generator, Difficulty difficulty, int count,
            Set<CaseId> mustCover) {
        Objects.requireNonNull(generator, "generator");
        Objects.requireNonNull(difficulty, "difficulty");
        Objects.requireNonNull(mustCover, "mustCover");
        if (count < 1) {
            throw new IllegalArgumentException("count must be positive");
        }
        List<Task> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            out.add(generator.generate(seed + i, difficulty, Set.copyOf(mustCover)));
        }
        return List.copyOf(out);
    }
}
