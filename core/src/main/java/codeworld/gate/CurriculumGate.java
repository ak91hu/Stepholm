package codeworld.gate;

import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.curriculum.CoverageRegistry;
import codeworld.curriculum.Topic;
import codeworld.game.Mode;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Sprint curriculum gate. Arguments: sprint number, repository root, skipVisual (true/false). */
public final class CurriculumGate {

    private CurriculumGate() {
    }

    public static void main(String[] args) {
        int sprint = Integer.parseInt(args[0]);
        Path root = Path.of(args.length > 1 ? args[1] : ".").toAbsolutePath().normalize();
        boolean skipVisual = args.length > 2 && Boolean.parseBoolean(args[2]);
        List<String> fails = new GateCheck(root, CoverageRegistry.current(), LevelCatalog::exists,
                CurriculumGate::executeLevels, QuizCounts.load()).check(sprint, skipVisual);
        if (skipVisual) {
            System.out.println("NOTE: probe images skipped (-PskipVisual=true)");
        }
        if (!fails.isEmpty()) {
            for (String f : fails) {
                System.out.println("GATE FAIL: " + f);
            }
            System.out.println("CURRICULUM GATE FAILED: S" + sprint + " (" + fails.size() + " problems)");
            System.exit(1);
        }
        System.out.println("CURRICULUM GATE OK: S" + sprint);
    }

    /** Catalog level ids of the topic whose modes include EXECUTE. */
    static List<String> executeLevels(Topic topic) {
        List<String> ids = new ArrayList<>();
        for (Level level : LevelCatalog.forTopic(topic)) {
            if (level.modes().contains(Mode.EXECUTE)) {
                ids.add(level.id());
            }
        }
        return ids;
    }
}
