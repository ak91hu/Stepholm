package codeworld.gdx.level;

import java.util.List;

/**
 * Export file names of the workshop (spec 9.6 S21): the player's own input plus the
 * solution-free Python 3 and Java 17 templates, all prefixed with the puzzle id.
 * GL-free.
 */
public final class WorkshopExport {

    private WorkshopExport() {
    }

    /** Export directory under the puzzle root, e.g. {@code P01}. */
    public static String dir(String puzzleId) {
        return puzzleId;
    }

    /** Input file name, e.g. {@code P01_input.txt}. */
    public static String inputName(String puzzleId) {
        return puzzleId + "_input.txt";
    }

    /** Template file names, e.g. {@code P01_Solve.java} and {@code P01_solve.py}. */
    public static List<String> templateNames(String puzzleId) {
        return List.of(puzzleId + "_Solve.java", puzzleId + "_solve.py");
    }

    /** Source asset paths of the bundled templates. */
    public static List<String> templateAssets() {
        return List.of("puzzle/templates/Solve.java", "puzzle/templates/solve.py");
    }
}
