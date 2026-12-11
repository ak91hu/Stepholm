package codeworld.gdx.level;

import com.badlogic.gdx.Input;

/** Player commands of the level screen and their keys (spec S1-11). */
public enum Command {
    PLAY_PAUSE, NEXT, BACK, FASTER, SLOWER, RESTART, EXIT, CONFIRM, HINT, TOGGLE_CODE,
    ANSWER_1, ANSWER_2, ANSWER_3, ANSWER_4;

    /** Command of a key code, or null. */
    public static Command of(int keycode) {
        switch (keycode) {
            case Input.Keys.SPACE:
                return PLAY_PAUSE;
            case Input.Keys.RIGHT:
                return NEXT;
            case Input.Keys.LEFT:
                return BACK;
            case Input.Keys.PLUS:
            case Input.Keys.EQUALS:
            case Input.Keys.NUMPAD_ADD:
                return FASTER;
            case Input.Keys.MINUS:
            case Input.Keys.NUMPAD_SUBTRACT:
                return SLOWER;
            case Input.Keys.R:
                return RESTART;
            case Input.Keys.ESCAPE:
            case Input.Keys.BACK:
                return EXIT;
            case Input.Keys.ENTER:
            case Input.Keys.NUMPAD_ENTER:
                return CONFIRM;
            case Input.Keys.H:
                return HINT;
            case Input.Keys.C:
                return TOGGLE_CODE;
            case Input.Keys.NUM_1:
            case Input.Keys.NUMPAD_1:
                return ANSWER_1;
            case Input.Keys.NUM_2:
            case Input.Keys.NUMPAD_2:
                return ANSWER_2;
            case Input.Keys.NUM_3:
            case Input.Keys.NUMPAD_3:
                return ANSWER_3;
            case Input.Keys.NUM_4:
            case Input.Keys.NUMPAD_4:
                return ANSWER_4;
            default:
                return null;
        }
    }

    /** 0-based answer index of ANSWER_n, −1 for other commands. */
    public int answerIndex() {
        switch (this) {
            case ANSWER_1:
                return 0;
            case ANSWER_2:
                return 1;
            case ANSWER_3:
                return 2;
            case ANSWER_4:
                return 3;
            default:
                return -1;
        }
    }
}
