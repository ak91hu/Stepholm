package codeworld.gdx.screen;

import codeworld.content.quiz.QuizBank;
import codeworld.content.quiz.QuizSession;
import codeworld.curriculum.Sector;
import codeworld.curriculum.Topic;
import codeworld.game.PracticeSession;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.level.Rect;
import codeworld.gdx.level.SidingLayout;
import codeworld.gdx.level.ValueMapping;
import codeworld.gdx.ui.Palette;
import codeworld.learn.AdaptiveEngine;
import codeworld.learn.RepeatScheduler;
import codeworld.learn.SaveGame;
import codeworld.learn.WorldState;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * S18 Today: the day's plan from the {@link RepeatScheduler} – the due reviews in the order of their recall,
 * one new step and the optional weekly challenge – with the quiz, the streak and the next light of the world.
 */
public final class TodayScreen extends MenuScreen {

    private static final Rect PANEL = new Rect(760, 150, 780, 600);
    private static final float IMAGE_W = 700;
    private static final float IMAGE_H = 300;

    private final RepeatScheduler.Dose dose;
    private final int world;
    private final boolean done;
    private final List<String> reviews = new ArrayList<>();
    private final String step;
    private final Sector sector;
    private final double average;
    private final WorldState sectorWorld;
    private final String image;

    public TodayScreen(CodeWorldGame game) {
        super(game);
        dose = services.today();
        world = game.worldState();
        done = services.dayDone();
        SaveGame save = services.saveGame();
        for (List<RepeatScheduler.TopicDose> part : List.of(dose.repetitions(), dose.refresher())) {
            for (RepeatScheduler.TopicDose d : part) {
                if (AdaptiveEngine.unlocked(d.topic(), save.topics())) {
                    reviews.add(d.topic());
                }
            }
        }
        step = dose.newStep().map(RepeatScheduler.TopicDose::topic).orElse(null);
        sector = step == null ? Sector.RAIL_YARD : Topic.valueOf(step).sector();
        average = services.sectorMastery(sector);
        sectorWorld = WorldState.of(sector, average);
        String tier = ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight());
        int next = Math.min(5, sectorWorld.state() + 1);
        image = sector == Sector.RAIL_YARD ? "plates/rail/rail_game_w" + next + "_" + tier + ".jpg"
                : SidingLayout.plateJpg(step, next, tier);
        Set<Topic> met = metTopics();
        int dueCards = QuizSession.due(QuizBank.load(services.lang()), met, save, services.day());
        String best = services.setting("weekly.best", "");
        String week = Long.toString(RepeatScheduler.weeklySeed(services.day()) & 0xFFFFFFL);

        item(() -> msg().get(dose.repetitions().isEmpty() && !reviews.isEmpty() ? "today.mix" : "today.reviews"),
                () -> services.blockDone("rep") ? msg().get("today.done")
                        : reviews.isEmpty() ? msg().get("today.reviewsNone") : String.join(" · ", reviews),
                this::startReviews);
        item(() -> msg().get("today.step"), () -> services.blockDone("step") ? msg().get("today.done")
                : step == null ? msg().get("today.stepNone") : step + " · " + stepName(step), this::startStep);
        item(() -> msg().get("today.weekly"), () -> best.startsWith(week + ":")
                ? msg().get("today.weeklyBest", "n", Integer.parseInt(best.substring(week.length() + 1)), "max",
                        PracticeSession.WEEKLY_TASKS)
                : msg().get("today.weeklyNew"), game::showWeekly);
        item(() -> msg().get("today.quiz"), () -> dueCards > 0 ? msg().get("today.quizDue", "n", dueCards)
                : msg().get("today.quizNew"), () -> game.showQuiz(met, game::showToday));
        item(() -> msg().get("settings.back"), () -> null, game::showMenu);
        panelW = 600;
        panelY = 200;
        if (services.blockDone("rep") || reviews.isEmpty()) {
            focus = services.blockDone("step") || step == null ? 2 : 1;
        }
    }

    private String stepName(String topic) {
        return services.mastery(topic).level() >= 3 ? msg().get("topic.yard")
                : msg().get("mode." + game.nextMode(topic).name() + ".name");
    }

    /** Topics the player has already met; the first one of the curriculum for a new player. */
    private Set<Topic> metTopics() {
        Set<Topic> met = EnumSet.noneOf(Topic.class);
        for (Topic t : Topic.values()) {
            if (services.mastery(t.name()).level() > 0) {
                met.add(t);
            }
        }
        return met.isEmpty() ? EnumSet.of(Topic.T01) : met;
    }

    private void startReviews() {
        if (reviews.isEmpty() || services.blockDone("rep")) {
            services.play("ui_error");
        } else {
            game.showDose(reviews, "rep");
        }
    }

    private void startStep() {
        if (step == null) {
            services.play("ui_error");
        } else {
            game.showNextStep(step);
        }
    }

    @Override
    protected boolean frostedPanel() {
        return false;
    }

    @Override
    protected void back() {
        game.showMenu();
    }

    @Override
    public void render(float delta) {
        tick(delta);
        renderWorld(() -> drawPlate(services.texture(platePath(world, false))));
        presentWorld();
        draw.batch.end();
        leftShade(0.97f, 1f);
        draw.batch.begin();
        Palette p = services.palette;
        draw.text(services.large, msg().get("today.title"), menuX(), 850, p.text);
        draw.text(services.body, msg().get(done ? "today.done" : "today.minutes", "n", dose.estimatedMinutes()),
                menuX(), 778, 600, done ? p.ok : p.signal, Align.left);
        drawMenu(delta);
        Rect r = PANEL;
        surfaces.band(draw.batch, r.x(), r.y(), r.w(), r.h(), 1f);
        float x = r.x() + 40;
        Texture t = services.texture(image);
        if (t != null) {
            int h = t.getHeight();
            int crop = Math.min(Math.round(h * IMAGE_W / IMAGE_H), t.getWidth());
            draw.batch.draw(t, x, r.top() - 40 - IMAGE_H, IMAGE_W, IMAGE_H, (t.getWidth() - crop) / 2, 0, crop, h, false,
                    false);
        }
        float y = r.top() - 40 - IMAGE_H - 24;
        double need = sectorWorld.nextAt();
        if (Double.isNaN(need)) {
            draw.text(services.body, msg().get("today.worldBest"), x, y, IMAGE_W, p.text, Align.left);
        } else {
            draw.fitText(services.body, msg().get("today.world", "sector", msg().get("sector." + sector.key() + ".name")), x,
                    y, IMAGE_W, p.text, Align.left);
            draw.fitText(services.small, msg().get("today.worldNeed", "avg", Math.round(average * 10) / 10.0, "need", need),
                    x, y - 38, IMAGE_W, p.textSecondary, Align.left);
        }
        y -= 92;
        draw.fitText(services.body, msg().get("today.streak", "n", dose.streak()), x, y, 340, p.signal, Align.left);
        draw.fitText(services.body, msg().get("today.points", "n",
                Integer.parseInt(services.setting(PracticeSession.POINTS, "0"))), x + 360, y, 340, p.signal, Align.left);
        draw.fitText(services.small, msg().get("today.freezes", "n", dose.freezesLeft()), x, y - 38, IMAGE_W, p.textSecondary,
                Align.left);
        draw.boxText(services.small, msg().get("today.order"), x, y - 72, IMAGE_W, 56, p.textSecondary, Align.left);
        draw.text(services.small, msg().get("today.hint"), menuX(), panelY - 24, p.textSecondary);
        draw.batch.end();
    }
}
