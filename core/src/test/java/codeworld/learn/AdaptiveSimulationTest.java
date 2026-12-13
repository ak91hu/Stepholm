package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/**
 * Adaptive simulation (spec 5.6): seeded learners with a known ability, a learning rate
 * and forgetting practice for 60 days. The chosen tasks must average a true P in the
 * 0.70–0.85 band, and the ability estimate must be within ±0.5 of the true ability
 * after 30 answers. The result is also written to
 * {@code core/build/reports/adaptive-sim.json} for the sprint gate.
 */
class AdaptiveSimulationTest {

    private static final Instant START = Instant.parse("2026-10-01T08:00:00Z");
    private static final int DAYS = 60;
    private static final int TASKS_PER_DAY = 2;

    @Test
    void sixtyDaysStayInBandAndTrackTheta() throws IOException {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        List<AdaptiveSimulator.Learner> learners = List.of(
                new AdaptiveSimulator.Learner(0.0, 0.005, 0.001, 0.010),
                new AdaptiveSimulator.Learner(0.75, 0.005, 0.001, 0.010),
                new AdaptiveSimulator.Learner(1.5, 0.005, 0.001, 0.010));
        List<AdaptiveSimulator.Result> results = new ArrayList<>();
        long seed = 20261212L;
        for (AdaptiveSimulator.Learner learner : learners) {
            AdaptiveSimulator.Result r =
                    AdaptiveSimulator.run(registry, "T03", learner, seed, DAYS, TASKS_PER_DAY, START);
            assertThat(r.meanTrueP()).as("mean P of " + learner).isBetween(0.70, 0.85);
            assertThat(Math.abs(r.estimateAfter30() - r.trueAfter30()))
                    .as("theta error after 30 of " + learner).isLessThanOrEqualTo(0.5);
            assertThat(r.answers()).isGreaterThanOrEqualTo(30);
            results.add(r);
            seed += 1_000_003L;
        }
        writeReport(results);
    }

    private static void writeReport(List<AdaptiveSimulator.Result> results) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"days\":").append(DAYS).append(",\"topic\":\"T03\",\"learners\":[");
        for (int i = 0; i < results.size(); i++) {
            AdaptiveSimulator.Result r = results.get(i);
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"meanP\":").append(f(r.meanTrueP()))
                    .append(",\"estimateAfter30\":").append(f(r.estimateAfter30()))
                    .append(",\"trueAfter30\":").append(f(r.trueAfter30()))
                    .append(",\"finalEstimate\":").append(f(r.finalEstimate()))
                    .append(",\"finalTrue\":").append(f(r.finalTrue()))
                    .append(",\"answers\":").append(r.answers())
                    .append(",\"tasks\":").append(r.tasks()).append('}');
        }
        sb.append("],\"bandOk\":true,\"thetaOk\":true}\n");
        Path out = Path.of("build", "reports", "adaptive-sim.json");
        Files.createDirectories(out.getParent());
        try {
            Files.writeString(out, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e.getMessage(), e);
        }
    }

    private static String f(double v) {
        return String.format(Locale.US, "%.4f", v);
    }
}
