package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import codeworld.algo.trace.Step;
import com.badlogic.gdx.Input;
import org.junit.jupiter.api.Test;

/** GL-free mappings of the level screen: value → pitch/height, key → command, step → motion. */
class MappingTest {

    @Test
    void pitchFollowsRank() {
        ValueMapping m = new ValueMapping(new int[] {5, 2, 4, 6, 1, 3});
        assertThat(m.pitch(1)).isEqualTo(ValueMapping.PITCH_LOW);
        assertThat(m.pitch(6)).isEqualTo(ValueMapping.PITCH_HIGH);
        assertThat(m.pitch(4)).isCloseTo(0.8f + 0.8f * 3 / 5, within(1e-6f));
        assertThat(m.rank(3)).isEqualTo(2);
        for (int v = 1; v < 6; v++) {
            assertThat(m.pitch(v)).isLessThan(m.pitch(v + 1));
        }
    }

    @Test
    void pitchWithDuplicatesAndSingleValue() {
        ValueMapping m = new ValueMapping(new int[] {3, 3, 1});
        assertThat(m.rank(3)).isEqualTo(1);
        assertThat(new ValueMapping(new int[] {7}).pitch(7)).isEqualTo(1f);
        assertThat(m.rank(2)).isEqualTo(1);
    }

    @Test
    void heightIsProportional() {
        ValueMapping m = new ValueMapping(new int[] {10, 20, 30});
        assertThat(m.height(10, 100, 300)).isEqualTo(100f);
        assertThat(m.height(30, 100, 300)).isEqualTo(300f);
        assertThat(m.height(20, 100, 300)).isEqualTo(200f);
        assertThat(new ValueMapping(new int[] {4, 4}).height(4, 0, 10)).isEqualTo(5f);
    }

    @Test
    void plateTierByScreenHeight() {
        assertThat(ValueMapping.plateTier(720)).isEqualTo("low");
        assertThat(ValueMapping.plateTier(900)).isEqualTo("mid");
        assertThat(ValueMapping.plateTier(1080)).isEqualTo("mid");
        assertThat(ValueMapping.plateTier(1440)).isEqualTo("high");
    }

    @Test
    void keysMapToCommands() {
        assertThat(Command.of(Input.Keys.SPACE)).isEqualTo(Command.PLAY_PAUSE);
        assertThat(Command.of(Input.Keys.RIGHT)).isEqualTo(Command.NEXT);
        assertThat(Command.of(Input.Keys.LEFT)).isEqualTo(Command.BACK);
        assertThat(Command.of(Input.Keys.PLUS)).isEqualTo(Command.FASTER);
        assertThat(Command.of(Input.Keys.EQUALS)).isEqualTo(Command.FASTER);
        assertThat(Command.of(Input.Keys.NUMPAD_ADD)).isEqualTo(Command.FASTER);
        assertThat(Command.of(Input.Keys.MINUS)).isEqualTo(Command.SLOWER);
        assertThat(Command.of(Input.Keys.NUMPAD_SUBTRACT)).isEqualTo(Command.SLOWER);
        assertThat(Command.of(Input.Keys.R)).isEqualTo(Command.RESTART);
        assertThat(Command.of(Input.Keys.ESCAPE)).isEqualTo(Command.EXIT);
        assertThat(Command.of(Input.Keys.BACK)).isEqualTo(Command.EXIT);
        assertThat(Command.of(Input.Keys.ENTER)).isEqualTo(Command.CONFIRM);
        assertThat(Command.of(Input.Keys.NUMPAD_ENTER)).isEqualTo(Command.CONFIRM);
        assertThat(Command.of(Input.Keys.H)).isEqualTo(Command.HINT);
        assertThat(Command.of(Input.Keys.C)).isEqualTo(Command.TOGGLE_CODE);
        assertThat(Command.of(Input.Keys.NUM_1)).isEqualTo(Command.ANSWER_1);
        assertThat(Command.of(Input.Keys.NUMPAD_2)).isEqualTo(Command.ANSWER_2);
        assertThat(Command.of(Input.Keys.NUM_3)).isEqualTo(Command.ANSWER_3);
        assertThat(Command.of(Input.Keys.NUMPAD_4)).isEqualTo(Command.ANSWER_4);
        assertThat(Command.of(Input.Keys.Q)).isNull();
    }

    @Test
    void answerIndices() {
        assertThat(Command.ANSWER_1.answerIndex()).isZero();
        assertThat(Command.ANSWER_4.answerIndex()).isEqualTo(3);
        assertThat(Command.NEXT.answerIndex()).isEqualTo(-1);
    }

    @Test
    void stepsBecomeMotions() {
        Motion lift = Motion.of(new Step.Load(0, 3, 6));
        assertThat(lift).isEqualTo(new Motion(3, Motion.CRANE, 6));
        assertThat(lift.lifts()).isTrue();
        Motion shift = Motion.of(new Step.Write(4, 1, 6));
        assertThat(shift).isEqualTo(new Motion(3, 4, 6));
        assertThat(shift.lifts() || shift.lowers()).isFalse();
        Motion drop = Motion.of(new Step.Store(1, 0, 2, 4));
        assertThat(drop).isEqualTo(new Motion(Motion.CRANE, 1, 4));
        assertThat(drop.lowers()).isTrue();
        assertThat(drop.reversed()).isEqualTo(new Motion(1, Motion.CRANE, 4));
        assertThat(Motion.of(new Step.CompareValue(2, 0, 4, 1))).isNull();
    }

    @Test
    void rectHelpers() {
        Rect a = new Rect(0, 0, 10, 20);
        Rect b = new Rect(10, 20, 30, 40);
        assertThat(Rect.lerp(a, b, 0.5f)).isEqualTo(new Rect(5, 10, 20, 30));
        assertThat(a.grow(2)).isEqualTo(new Rect(-2, -2, 14, 24));
        assertThat(a.translate(1, 2)).isEqualTo(new Rect(1, 2, 10, 20));
        assertThat(b.cx()).isEqualTo(25f);
        assertThat(b.cy()).isEqualTo(40f);
        assertThat(b.top()).isEqualTo(60f);
        assertThat(b.right()).isEqualTo(40f);
    }
}
