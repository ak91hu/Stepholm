package codeworld.gdx.level;

import codeworld.learn.AdaptiveEngine;
import codeworld.learn.CaseId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure practice-yard helpers (spec 4.7, S2-19): the task-seed surface form and the
 * covered/missing mandatory cases. GL-free.
 */
public final class PracticeModel {

    private PracticeModel() {
    }

    /**
     * Surface form of a task seed (spec 4.7): the low 24 bits in uppercase hex, grouped
     * 4+2 ({@code 4F2A-91}).
     */
    public static String seedText(long seed) {
        String hex = String.format(Locale.ROOT, "%06X", seed & 0xFFFFFFL);
        return hex.substring(0, 4) + "-" + hex.substring(4);
    }

    /** Parses {@link #seedText(long)} (dashes and case ignored); null when invalid. */
    public static Long seedValue(String text) {
        if (text == null) {
            return null;
        }
        String hex = text.replaceAll("[^0-9A-Fa-f]", "");
        if (hex.isEmpty() || hex.length() > 6) {
            return null;
        }
        try {
            return Long.parseLong(hex, 16);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Mandatory cases of the topic already covered, canonical order. */
    public static List<CaseId> coveredMandatory(String topic, Set<CaseId> covered) {
        List<CaseId> out = new ArrayList<>();
        for (CaseId id : AdaptiveEngine.mandatoryCases(topic)) {
            if (covered.contains(id)) {
                out.add(id);
            }
        }
        return out;
    }

    /** Mandatory cases of the topic still missing, canonical order. */
    public static List<CaseId> missingMandatory(String topic, Set<CaseId> covered) {
        return AdaptiveEngine.uncoveredCases(topic, covered);
    }
}
