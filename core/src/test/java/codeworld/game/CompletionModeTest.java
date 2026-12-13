package codeworld.game;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import org.junit.jupiter.api.Test;

/** The completion rung (spec 3.3): the same run as the execution, with every second step given. */
class CompletionModeTest {

    private static int play(Level level, Mode mode) {
        LevelSession s = level.session(mode);
        int steps = 0;
        while (s.state() != SessionState.FINISHED) {
            assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
            assertThat(s.act(PlayerAction.from(s.nextStep())).correct()).isTrue();
            steps++;
        }
        assertThat(s.position()).isEqualTo(s.size());
        assertThat(s.result().mode()).isEqualTo(mode);
        assertThat(s.result().stars()).isEqualTo(3);
        assertThat(s.result().correct()).isEqualTo(steps);
        return steps;
    }

    @Test
    void everyExecutableLevelCanBeCompletedWithHalfOfTheSteps() {
        for (Level level : LevelCatalog.all()) {
            assertThat(level.modes().contains(Mode.COMPLETE)).isEqualTo(level.modes().contains(Mode.EXECUTE));
            if (level.modes().contains(Mode.COMPLETE)) {
                int all = play(level, Mode.EXECUTE);
                int half = play(level, Mode.COMPLETE);
                assertThat(half).as(level.id()).isBetween(Math.max(1, all / 2), all / 2 + 1);
            }
        }
    }

    @Test
    void mistakesAndUndoWorkAsInTheExecution() {
        LevelSession s = LevelCatalog.byId("T03-L1").session(Mode.COMPLETE);
        int at = s.position();
        assertThat(at).isPositive();
        assertThat(s.act(new PlayerAction.Swap(0, 5)).correct()).isFalse();
        assertThat(s.position()).isEqualTo(at);
        s.act(PlayerAction.from(s.nextStep()));
        assertThat(s.position()).isGreaterThan(at);
        s.undo();
        assertThat(s.position()).isEqualTo(at);
        assertThat(s.errors()).isEqualTo(1);
    }
}
