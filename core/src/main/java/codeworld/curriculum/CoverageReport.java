package codeworld.curriculum;

import java.util.Map;

/** Markdown coverage report generated from a {@link CoverageRegistry}. */
public final class CoverageReport {

    private final CoverageRegistry registry;

    public CoverageReport(CoverageRegistry registry) {
        this.registry = registry;
    }

    /** Table: topic, title, sector, level, evidence. */
    public String markdown() {
        StringBuilder sb = new StringBuilder();
        sb.append("# Tananyag-lefedettség\n\n");
        sb.append("Generálva: `codeworld.curriculum.WriteCoverageReport`. Ne szerkeszd kézzel.\n\n");
        sb.append("| Téma | Cím | Szektor | Szint | Bizonyíték |\n");
        sb.append("|------|-----|---------|-------|------------|\n");
        int[] counts = new int[CoverageLevel.values().length];
        for (Map.Entry<Topic, CoverageRegistry.Entry> e : registry.entries().entrySet()) {
            Topic t = e.getKey();
            CoverageRegistry.Entry entry = e.getValue();
            counts[entry.level().ordinal()]++;
            sb.append("| ").append(t.name())
                    .append(" | ").append(t.huTitle())
                    .append(" | ").append(t.sector().huName())
                    .append(" | ").append(entry.level().name())
                    .append(" | ").append(describe(entry.evidence()))
                    .append(" |\n");
        }
        sb.append('\n');
        for (CoverageLevel level : CoverageLevel.values()) {
            sb.append("- ").append(level.name()).append(": ").append(counts[level.ordinal()]).append('\n');
        }
        return sb.toString();
    }

    private static String describe(Evidence ev) {
        if (ev.algorithmClass().isEmpty() && ev.testClasses().isEmpty() && ev.levelIds().isEmpty()) {
            return "–";
        }
        StringBuilder sb = new StringBuilder();
        if (!ev.algorithmClass().isEmpty()) {
            sb.append('`').append(simple(ev.algorithmClass())).append('`');
        }
        for (String test : ev.testClasses()) {
            sb.append(sb.length() == 0 ? "" : ", ").append('`').append(simple(test)).append('`');
        }
        if (!ev.levelIds().isEmpty()) {
            sb.append("; szintek: ").append(String.join(", ", ev.levelIds()));
        }
        return sb.toString();
    }

    private static String simple(String fqcn) {
        return fqcn.substring(fqcn.lastIndexOf('.') + 1);
    }
}
