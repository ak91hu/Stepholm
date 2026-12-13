package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.game.OpKind;
import codeworld.game.PlayerAction;
import codeworld.gdx.SafeArea;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Layout and labels of the challenge screen (spec 9.6 S09, 9.7; story S3-04): the Kompakt
 * bottom sheet and the Spacious palette stay inside the safe bounds with touch-sized
 * controls, and the operation labels use only font-covered symbols. GL-free.
 */
class ChallengeLayoutTest {

    /** Portrait phone with a top cutout and a gesture bar (Kompakt class). */
    private static final float PORTRAIT_L = 100f;
    private static final float PORTRAIT_R = 1500f;
    private static final float PORTRAIT_B = 48f;

    private static Map<OpKind, Integer> counts(int swaps, int writes) {
        Map<OpKind, Integer> m = new EnumMap<>(OpKind.class);
        for (OpKind kind : OpKind.values()) {
            m.put(kind, 0);
        }
        m.put(OpKind.SWAPS, swaps);
        m.put(OpKind.WRITES, writes);
        return m;
    }

    @Test
    void layoutClassFollowsTheScreenAspect() {
        assertThat(ChallengeScreen.kompakt(1600, 900)).isFalse();
        assertThat(ChallengeScreen.kompakt(1080, 2340)).isTrue();
    }

    @Test
    void spaciousConfirmSitsInsideTheWatcherPanel() {
        Rect confirm = ChallengeScreen.confirmRect();
        assertThat(SafeArea.inside(confirm.x(), confirm.y(), confirm.w(), confirm.h(), Hud.WATCH.x(),
                Hud.WATCH.y(), Hud.WATCH.right(), Hud.WATCH.top())).isTrue();
        assertThat(SafeArea.touchOk(confirm.w())).isTrue();
    }

    @Test
    void kompaktSheetStaysInsideTheSafeArea() {
        Rect sheet = ChallengeScreen.sheet(PORTRAIT_L, PORTRAIT_R, PORTRAIT_B, 4000, 4000);
        assertThat(SafeArea.inside(sheet.x(), sheet.y(), sheet.w(), sheet.h(), PORTRAIT_L, PORTRAIT_B,
                PORTRAIT_R, 900)).isTrue();
        Rect confirm = ChallengeScreen.sheetConfirm(sheet);
        assertThat(SafeArea.inside(confirm.x(), confirm.y(), confirm.w(), confirm.h(), sheet.x(),
                sheet.y(), sheet.right(), sheet.top())).isTrue();
        assertThat(SafeArea.touchOk(confirm.w())).isTrue();
    }

    @Test
    void sheetCapsAtTheNinePatchBudget() {
        Rect sheet = ChallengeScreen.sheet(0, 4000, 0, 700, 150);
        assertThat(sheet.w()).isLessThanOrEqualTo(700f);
        assertThat(sheet.h()).isLessThanOrEqualTo(150f);
    }

    @Test
    void shownKindsKeepsOnlyUsedOrAllowedKindsInOrder() {
        Map<OpKind, Integer> frame = counts(3, 2);
        Map<OpKind, Integer> usage = counts(1, 0);
        assertThat(ChallengeScreen.shownKinds(frame, usage))
                .containsExactly(OpKind.WRITES, OpKind.SWAPS);
        assertThat(ChallengeScreen.shownKinds(counts(0, 0), counts(0, 0))).isEmpty();
    }

    @Test
    void kindNamesAreLocalisedInBothLanguages() {
        Msg hu = Msg.load(Lang.HU);
        assertThat(ChallengeScreen.kindName(OpKind.COMPARISONS, hu)).isEqualTo("Összehasonlítás");
        assertThat(ChallengeScreen.kindName(OpKind.READS, hu)).isEqualTo("Olvasás");
        assertThat(ChallengeScreen.kindName(OpKind.WRITES, hu)).isEqualTo("Írás");
        assertThat(ChallengeScreen.kindName(OpKind.SWAPS, hu)).isEqualTo("Csere");
        assertThat(ChallengeScreen.kindName(OpKind.PROBES, hu)).isEqualTo("Kipróbálás");
        assertThat(ChallengeScreen.kindName(OpKind.DISK_READS, hu)).isEqualTo("Lemezolvasás");
        assertThat(ChallengeScreen.kindName(OpKind.MODULAR_MULS, hu)).isEqualTo("Moduláris szorzás");
        Msg en = Msg.load(Lang.EN);
        assertThat(ChallengeScreen.kindName(OpKind.COMPARISONS, en)).isEqualTo("Comparisons");
        assertThat(ChallengeScreen.kindName(OpKind.READS, en)).isEqualTo("Reads");
        assertThat(ChallengeScreen.kindName(OpKind.WRITES, en)).isEqualTo("Writes");
        assertThat(ChallengeScreen.kindName(OpKind.SWAPS, en)).isEqualTo("Swaps");
        assertThat(ChallengeScreen.kindName(OpKind.PROBES, en)).isEqualTo("Probes");
        assertThat(ChallengeScreen.kindName(OpKind.DISK_READS, en)).isEqualTo("Disk reads");
        assertThat(ChallengeScreen.kindName(OpKind.MODULAR_MULS, en)).isEqualTo("Modular multiplications");
    }

    @Test
    void opLabelsUseOneBasedNumbersAndCoveredSymbols() {
        Msg hu = Msg.load(Lang.HU);
        assertThat(ChallengeScreen.opLabel(new PlayerAction.Swap(1, 4), hu)).isEqualTo("S 2 · 5");
        assertThat(ChallengeScreen.opLabel(new PlayerAction.Write(2, 7), hu))
                .isEqualTo("W A3 ← 7");
        assertThat(ChallengeScreen.opLabel(new PlayerAction.Load(0, 2), hu))
                .isEqualTo("L R0 ← A3");
        assertThat(ChallengeScreen.opLabel(new PlayerAction.Store(2, 0), hu))
                .isEqualTo("S A3 ← R0");
        assertThat(ChallengeScreen.opLabel(new PlayerAction.BucketAppend(3, 1), hu))
                .isEqualTo("B3 ← A2");
        assertThat(ChallengeScreen.opLabel(new PlayerAction.Count("C", 2), hu)).isEqualTo("C C3 +1");
        assertThat(ChallengeScreen.opLabel(new PlayerAction.Copy("L", 0, "A", 2), hu))
                .isEqualTo("C A3 ← L1");
    }
}
