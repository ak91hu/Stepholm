package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.gdx.screen.WorkshopScreen;
import codeworld.puzzle.AnswerCheck;
import codeworld.puzzle.OpCounter;
import codeworld.puzzle.PuzzleAnswer;
import codeworld.puzzle.PuzzleDefinition;
import codeworld.puzzle.PuzzleInput;
import codeworld.puzzle.PuzzleTexts;
import codeworld.puzzle.PuzzleTextsLoader;
import codeworld.puzzle.Puzzles;
import codeworld.puzzle.SizeLevel;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Workshop screen model (spec 3.12, 9.6 S21, story S2-31): the Pólya step state machine
 * (locks, reopening, part 2 opening only after part 1), the export file names and the
 * Megértés example gold answers. GL-free.
 */
class WorkshopModelTest {

    @Test
    void stepsLockAndReopenInOrder() {
        PuzzleTexts.PuzzleText texts = text("P01");
        WorkshopProgress progress = new WorkshopProgress(texts.understand().size());
        assertThat(progress.maxStep()).isEqualTo(0);
        assertThatThrownBy(() -> progress.reopen(1)).isInstanceOf(IllegalArgumentException.class);

        progress.answerUnderstand(false);
        assertThat(progress.maxStep()).isEqualTo(0);
        for (int i = 1; i < texts.understand().size(); i++) {
            progress.answerUnderstand(true);
            assertThat(progress.maxStep()).isEqualTo(0);
        }
        progress.answerUnderstand(true);
        assertThat(progress.maxStep()).isEqualTo(1);

        progress.choosePlan(false);
        assertThat(progress.maxStep()).isEqualTo(1);
        progress.choosePlan(true);
        assertThat(progress.maxStep()).isEqualTo(2);

        progress.answerPart(1, false);
        progress.answerPart(1, false);
        assertThat(progress.fails(1)).isEqualTo(2);
        assertThat(progress.maxStep()).isEqualTo(2);
        progress.answerPart(1, true);
        assertThat(progress.maxStep()).isEqualTo(3);
        progress.answerPart(2, false);
        assertThat(progress.fails(2)).isEqualTo(1);
        progress.answerPart(2, true);
        assertThat(progress.maxStep()).isEqualTo(4);

        progress.reopen(0);
        assertThat(progress.open()).isEqualTo(0);
        assertThat(progress.maxStep()).isEqualTo(4);
        assertThatThrownBy(() -> progress.reopen(5)).isInstanceOf(IllegalArgumentException.class);
        assertThat(progress.steps()).containsExactly(WorkshopProgress.Step.UNDERSTAND,
                WorkshopProgress.Step.PLAN, WorkshopProgress.Step.SOLVE1, WorkshopProgress.Step.SOLVE2,
                WorkshopProgress.Step.REVIEW);
    }

    @Test
    void partTwoStaysLockedBeforePartOne() {
        WorkshopProgress progress = new WorkshopProgress(3);
        progress.answerUnderstand(true);
        progress.answerUnderstand(true);
        progress.answerUnderstand(true);
        progress.choosePlan(true);
        progress.answerPart(2, true);
        assertThat(progress.maxStep()).isEqualTo(2);
        progress.answerPart(1, true);
        progress.answerPart(2, true);
        assertThat(progress.maxStep()).isEqualTo(4);
    }

    @Test
    void exportNamesUsePuzzlePrefix() {
        assertThat(WorkshopExport.dir("P01")).isEqualTo("P01");
        assertThat(WorkshopExport.inputName("P01")).isEqualTo("P01_input.txt");
        assertThat(WorkshopExport.templateNames("P01"))
                .containsExactly("P01_Solve.java", "P01_solve.py");
        assertThat(WorkshopExport.templateAssets())
                .containsExactly("puzzle/templates/Solve.java", "puzzle/templates/solve.py");
        String names = String.join(" ", WorkshopExport.templateNames("P01"));
        assertThat(names).doesNotContain("solution").doesNotContain("Solution");
    }

    @Test
    void exampleSeedAnswersMatchGoldTexts() {
        PuzzleDefinition def = Puzzles.p01();
        PuzzleInput example = def.generator().generate(WorkshopScreen.EXAMPLE_SEED, SizeLevel.EXAMPLE);
        PuzzleAnswer answer = def.reference().solve(example, new OpCounter());
        PuzzleTexts.PuzzleText hu = text("P01");
        List<String> gold = hu.understand().stream().map(PuzzleTexts.UnderstandQuestion::answer).toList();
        assertThat(gold).containsExactly("6", "5", "14");
        for (String expected : gold) {
            assertThat(AnswerCheck.matches(expected, expected)).isTrue();
        }
        assertThat(AnswerCheck.matches(gold.get(0), " " + gold.get(0) + " ")).isTrue();
        assertThat(AnswerCheck.matches(gold.get(0), "7")).isFalse();
        assertThat(answer.part1()).isNotBlank();
        assertThat(answer.part2()).isNotBlank();
        PuzzleAnswer independent = def.independent().solve(example, new OpCounter());
        assertThat(independent).isEqualTo(answer);
    }

    @Test
    void workshopCoversExpectedTopics() {
        assertThat(Puzzles.all()).hasSize(7);
        assertThat(Puzzles.p01().spec().topics()).containsExactly("T03", "T04", "T05", "T06");
        assertThat(Puzzles.p03().spec().topics()).containsExactly("T19", "T23");
        assertThat(Puzzles.p05().spec().topics()).containsExactly("T19");
        assertThat(Puzzles.p06().spec().topics()).containsExactly("T14");
        assertThat(Puzzles.p08().spec().topics()).containsExactly("T14");
        assertThat(Puzzles.p10().spec().topics()).containsExactly("T33");
        assertThat(Puzzles.p11().spec().topics()).containsExactly("T36");
    }

    private static PuzzleTexts.PuzzleText text(String id) {
        for (PuzzleTexts.PuzzleText item : PuzzleTextsLoader.loadLang("hu").items()) {
            if (item.id().equals(id)) {
                return item;
            }
        }
        throw new IllegalArgumentException("No texts for " + id);
    }
}
