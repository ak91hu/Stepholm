package codeworld.game;

/** Star rules: 3 = no mistake and no hint, 2 = at most two mistakes, 1 = finished. */
public final class Scoring {

    /** Points per correct prediction. */
    public static final int POINTS_PER_CORRECT = 100;

    private Scoring() {
    }

    public static int stars(Mode mode, int errors, int hints) {
        if (mode == Mode.WATCH) {
            return 0;
        }
        if (errors == 0 && hints == 0) {
            return 3;
        }
        return errors <= 2 ? 2 : 1;
    }

    public static int score(int correct) {
        return correct * POINTS_PER_CORRECT;
    }
}
