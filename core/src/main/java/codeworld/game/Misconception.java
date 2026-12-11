package codeworld.game;

/** Misconceptions behind wrong Predict-mode options (insertion sort, spec 3.6 and S1-06). */
public enum Misconception {
    /** The key always goes to the front. */
    KEY_TO_FRONT,
    /** The key ends one place too far left (shifted once too often). */
    OFF_BY_ONE_LEFT,
    /** The key ends one place too far right (stopped one comparison too early). */
    OFF_BY_ONE_RIGHT,
    /** On an equal key the loop goes on: stability is broken. */
    STOP_ON_EQUAL_SWAPPED;

    /** i18n key of the explanation. */
    public String explanationKey() {
        return "misconception." + name() + ".explain";
    }

    /** i18n key of the short name. */
    public String titleKey() {
        return "misconception." + name() + ".title";
    }
}
