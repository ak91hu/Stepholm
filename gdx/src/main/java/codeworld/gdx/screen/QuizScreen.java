package codeworld.gdx.screen;

import codeworld.algo.trace.MarkKind;
import codeworld.content.quiz.QuizBank;
import codeworld.content.quiz.QuizQuestion;
import codeworld.content.quiz.QuizSession;
import codeworld.curriculum.Topic;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.Haptics;
import codeworld.gdx.level.Hud;
import codeworld.gdx.level.Rect;
import codeworld.gdx.ui.Palette;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import java.util.List;
import java.util.Set;

/**
 * S12 theory quiz: five questions, one right answer each; behind every wrong answer its own misconception, then
 * a short explanation with the textbook chapter. Asking for the hint costs nothing. The cards go back to the
 * forgetting model, so a missed one returns in the daily plan.
 */
public final class QuizScreen extends BaseScreen {

    private static final Rect STEM = new Rect(80, 640, 1440, 150);
    private static final Rect PROGRESS = new Rect(1180, 814, 340, 60);
    private static final Rect ANSWER = new Rect(80, 60, 1140, 150);
    private static final Rect BUTTON = new Rect(1240, 60, 280, 150);
    private static final float OPTION_TOP = 624;
    private static final float OPTION_H = 92;

    private final QuizSession quiz;
    private final Runnable back;
    private final Hud hud;
    private final int world;
    private final Vector2 tmp = new Vector2();
    private int focus;
    private boolean hint;

    public QuizScreen(CodeWorldGame game, Set<Topic> topics, Runnable back) {
        super(game);
        this.back = back;
        this.quiz = new QuizSession(QuizBank.load(services.lang()), topics, services.saveGame(), services.day(),
                game.probing() ? 1 : System.currentTimeMillis());
        this.hud = new Hud(services, draw, surfaces);
        this.world = game.worldState();
    }

    public QuizSession session() {
        return quiz;
    }

    /** Place of option {@code i}. */
    private static Rect option(int i) {
        return new Rect(80, OPTION_TOP - (i + 1) * (OPTION_H + 10), 1440, OPTION_H);
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                return key(keycode);
            }

            @Override
            public boolean touchDown(int sx, int sy, int pointer, int button) {
                viewport.unproject(tmp.set(sx, sy));
                return touch(tmp.x, tmp.y);
            }
        });
    }

    private static boolean inside(float x, float y, Rect r) {
        return x >= r.x() && x <= r.right() && y >= r.y() && y <= r.top();
    }

    private boolean touch(float x, float y) {
        if (inside(x, y, BUTTON)) {
            press();
            return true;
        }
        for (int i = 0; open() && i < quiz.current().options().size(); i++) {
            if (inside(x, y, option(i))) {
                answer(i);
                return true;
            }
        }
        return false;
    }

    private boolean open() {
        return !quiz.finished() && quiz.chosen() < 0;
    }

    private boolean key(int keycode) {
        boolean enter = keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.SPACE;
        if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
            services.play("ui_back");
            back.run();
        } else if (!open()) {
            if (!enter) {
                return false;
            }
            press();
        } else if (keycode == Input.Keys.H) {
            press();
        } else if (keycode == Input.Keys.UP || keycode == Input.Keys.DOWN) {
            focus = Math.floorMod(focus + (keycode == Input.Keys.DOWN ? 1 : -1), quiz.current().options().size());
            services.play("ui_hover");
        } else if (enter) {
            answer(focus);
        } else if (keycode >= Input.Keys.NUM_1 && keycode < Input.Keys.NUM_1 + quiz.current().options().size()) {
            answer(keycode - Input.Keys.NUM_1);
        } else {
            return false;
        }
        return true;
    }

    /** The button: hint while the question is open, then on to the next question or out of the quiz. */
    private void press() {
        services.play("ui_click");
        if (open()) {
            hint = true;
        } else if (quiz.finished()) {
            back.run();
        } else {
            quiz.next();
            hint = false;
            focus = 0;
        }
    }

    private void answer(int i) {
        boolean ok = quiz.answer(i);
        services.adoptSave(quiz.save());
        services.save();
        services.play(ok ? "predict_ok" : "predict_fail");
        services.buzz(ok ? Haptics.Effect.CORRECT : Haptics.Effect.WRONG);
    }

    @Override
    public Rect backSpot() {
        return new Rect(80, 816, 60, 60);
    }

    @Override
    public void render(float delta) {
        tick(delta);
        renderWorld(() -> drawPlate(services.texture(platePath(world, false))));
        presentWorld();
        draw.batch.end();
        leftShade(0.9f, 1f);
        draw.batch.begin();
        Palette p = services.palette;
        draw.text(services.large, msg().get("quiz.title"), 164, 872, p.text);
        if (quiz.finished()) {
            drawEnd(p);
        } else {
            drawQuestion(p);
        }
        draw.text(services.small, msg().get("quiz.help"), 80, 40, p.textSecondary);
        draw.batch.end();
    }

    private void drawEnd(Palette p) {
        hud.panel(STEM);
        int n = quiz.questions().size();
        String text = n == 0 ? msg().get("quiz.empty") : msg().get("quiz.result", "correct", quiz.correct(), "n", n);
        draw.boxText(n == 0 ? services.body : services.heading, text, STEM.x() + 36, STEM.top() - 34, STEM.w() - 72, 60,
                p.text, Align.left);
        if (quiz.correct() < n) {
            draw.text(services.body, msg().get("quiz.resultHint"), STEM.x() + 36, STEM.y() + 52, p.textSecondary);
        }
        drawButton("settings.back", p);
    }

    private void drawButton(String label, Palette p) {
        hud.panel(BUTTON);
        surfaces.button(draw.batch, BUTTON.x() + 58, BUTTON.cy(), 76, "hover", 1f);
        draw.fitText(services.body, msg().get(label), BUTTON.x() + 110, BUTTON.cy() + 10, BUTTON.w() - 126, p.text,
                Align.left);
    }

    private void drawQuestion(Palette p) {
        QuizQuestion q = quiz.current();
        boolean answered = quiz.chosen() >= 0;
        hud.panel(PROGRESS);
        draw.fitText(services.body, q.topic().name() + " · "
                + msg().get("quiz.progress", "k", quiz.index() + 1, "n", quiz.questions().size()), PROGRESS.x() + 20,
                PROGRESS.cy() + 10, PROGRESS.w() - 40, p.signal, Align.center);
        hud.panel(STEM);
        draw.boxText(services.body, q.stem(), STEM.x() + 36, STEM.top() - 30, STEM.w() - 72, STEM.h() - 50, p.text, Align.left);
        List<QuizQuestion.Option> options = q.options();
        for (int i = 0; i < options.size(); i++) {
            Rect r = option(i);
            hud.panel(r);
            boolean shown = answered && (i == q.correct() || i == quiz.chosen());
            String label = msg().number(i + 1) + ". " + options.get(i).text();
            float h = Math.min(62, draw.height(services.body, label, r.w() - 120));
            draw.boxText(services.body, label, r.x() + 90, r.cy() + h / 2, r.w() - 120, 62,
                    shown || !answered ? p.text : p.textSecondary, Align.left);
            draw.batch.end();
            draw.beginShapes();
            if (shown) {
                MarkKind kind = i == q.correct() ? MarkKind.PLACED : MarkKind.ERROR;
                draw.marker(kind, r.x() + 46, r.cy(), 24, p.mark(kind));
                draw.roundFrame(r.x(), r.y(), r.w(), r.h(), 10, 3, p.mark(kind));
            } else if (!answered && i == focus) {
                draw.roundFrame(r.x(), r.y(), r.w(), r.h(), 10, 3, p.signal);
            }
            draw.endShapes();
            draw.batch.begin();
        }
        if (answered || hint) {
            hud.panel(ANSWER);
            String text = q.hint();
            if (answered) {
                text = (options.get(quiz.chosen()).misconception() + " " + q.explanation()).strip() + " "
                        + msg().get("quiz.source", "chapter", q.chapter());
            }
            draw.boxText(services.small, text, ANSWER.x() + 30, ANSWER.top() - 22, ANSWER.w() - 60, ANSWER.h() - 36, p.text,
                    Align.left);
        }
        drawButton(answered ? "quiz.next" : "quiz.hintShow", p);
    }
}
