package codeworld.gdx.screen;

import codeworld.content.LevelCatalog;
import codeworld.curriculum.Topic;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.level.PracticeModel;
import codeworld.gdx.level.Rect;
import codeworld.gdx.ui.Palette;
import codeworld.learn.AdaptiveEngine;
import codeworld.learn.CaseId;
import codeworld.learn.GeneratorRegistry;
import codeworld.learn.RepeatScheduler;
import codeworld.learn.SaveGame;
import codeworld.learn.SkillState;
import codeworld.learn.TopicMastery;
import com.badlogic.gdx.utils.Align;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * S20 Topic details: mastery level with the condition of the next one, the topic's invariant, its mandatory
 * cases, the skill estimate, the forgetting curve with the next review, and the topics before and after it.
 * Every number comes from the save through the formulas of spec 3.5.
 */
public final class TopicScreen extends MenuScreen {

    private static final Rect PANEL = new Rect(700, 96, 860, 720);
    private static final Rect CURVE = new Rect(740, 250, 780, 130);
    /** Days shown by the forgetting curve, at least. */
    private static final int MIN_DAYS = 7;

    private final Topic topic;
    private final int world;
    private final TopicMastery mastery;
    private final int shownLevel;
    private final SkillState skill;
    private final double stability;
    private final LocalDate last;
    private final LocalDate due;
    private final double recall;
    private final List<String> missing = new ArrayList<>();

    public TopicScreen(CodeWorldGame game, Topic topic) {
        super(game);
        this.topic = topic;
        String id = topic.name();
        SaveGame save = services.saveGame();
        RepeatScheduler scheduler = services.scheduler();
        world = game.worldState();
        mastery = services.mastery(id).snapshot();
        shownLevel = scheduler.shownLevel(id, mastery.level(), services.day());
        skill = save.skills().get(GeneratorRegistry.skillKey(id));
        stability = scheduler.stability(id);
        last = scheduler.lastReview(id);
        due = scheduler.dueDate(id);
        recall = scheduler.recall(id, services.day());
        for (String pre : AdaptiveEngine.prerequisites(id)) {
            if (services.mastery(pre).level() < 3) {
                missing.add(pre);
            }
        }
        if (mastery.level() < 3) {
            item(() -> msg().get("topic.step"), () -> msg().get("mode." + game.nextMode(id).name() + ".name"),
                    () -> game.showNextStep(id));
        }
        item(() -> msg().get("topic.yard"), () -> missing.isEmpty() ? msg().get("topic.yardDesc")
                : msg().get("topic.yardLocked", "topics", String.join(", ", missing)), this::practise);
        item(() -> msg().get("today.quiz"), () -> msg().get("today.quizNew"),
                () -> game.showQuiz(EnumSet.of(topic), () -> game.showTopic(id)));
        lockedItem(() -> msg().get("topic.trial"));
        item(() -> msg().get("settings.back"), () -> null, this::back);
        panelW = 560;
        panelY = 290;
        rowH = 80;
    }

    private void practise() {
        if (missing.isEmpty()) {
            game.showPractice(topic.name());
        } else {
            services.play("ui_error");
        }
    }

    @Override
    protected boolean frostedPanel() {
        return false;
    }

    @Override
    protected void back() {
        game.showSectorMap(topic);
    }

    @Override
    public void render(float delta) {
        tick(delta);
        renderWorld(() -> drawPlate(services.texture(platePath(world, false))));
        presentWorld();
        draw.batch.end();
        leftShade(0.9f, 0.9f);
        draw.batch.begin();
        Palette p = services.palette;
        draw.text(services.small, topic.name() + " · " + msg().get("sector." + topic.sector().key() + ".name"), menuX(), 868,
                p.signal);
        draw.boxText(services.heading, msg().get("map.topic." + topic.name()), menuX(), 836, 580, 90, p.text, Align.left);
        drawMenu(delta);
        surfaces.band(draw.batch, PANEL.x(), PANEL.y(), PANEL.w(), PANEL.h(), 1f);
        float x = PANEL.x() + 40;
        float w = PANEL.w() - 80;
        float y = PANEL.top() - 24;
        game.skin().getDrawable("lamps_level").draw(draw.batch, x, y - 74, 300, 74);
        draw.batch.end();
        draw.beginShapes();
        for (int i = 0; i < 5; i++) {
            float cx = x + 300 * PracticeScreen.LAMP_X[i];
            draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.92f);
            draw.shapes.circle(cx, y - 37, 12, 20);
            if (i < shownLevel) {
                draw.shapes.setColor(p.signal);
                draw.shapes.circle(cx, y - 37, 8, 20);
            }
        }
        draw.endShapes();
        draw.batch.begin();
        draw.text(services.body, msg().get("topic.level", "n", shownLevel), x + 330, y - 4, p.text);
        draw.boxText(services.small, msg().get(condition()), x + 330, y - 38, w - 330, 52, p.textSecondary, Align.left);
        y -= 100;
        y -= draw.boxText(services.small, msg().get(topic.name() + ".invariant"), x, y, w, 54, p.text, Align.left) + 16;
        List<CaseId> all = AdaptiveEngine.mandatoryCases(topic.name());
        int covered = PracticeModel.coveredMandatory(topic.name(), mastery.covered()).size();
        y -= draw.text(services.small, msg().get("topic.cases", "n", covered, "max", all.size()), x, y, w, p.signal,
                Align.left) + 10;
        StringBuilder cases = new StringBuilder();
        for (CaseId c : all) {
            cases.append(cases.length() == 0 ? "" : "   ").append(mastery.covered().contains(c) ? "✓ " : "✕ ")
                    .append(msg().get("case." + c.name()));
        }
        y -= draw.boxText(services.small, cases.toString(), x, y, w, 56, p.text, Align.left) + 16;
        if (skill != null) {
            draw.fitText(services.small, msg().get("topic.skill", "theta", Math.round(skill.theta() * 100) / 100.0, "pct",
                    Math.round(skill.p(0) * 100)), x, y, w, p.text, Align.left);
            draw.fitText(services.small, msg().get("topic.skillNote"), x, y - 28, w, p.textSecondary, Align.left);
        }
        drawCurve(p, x, w);
        draw.fitText(services.small, relations(), x, PANEL.y() + 42, w, p.textSecondary, Align.left);
        draw.text(services.small, msg().get("topic.hint"), menuX(), panelY - 24, p.textSecondary);
        draw.batch.end();
    }

    private String condition() {
        if (shownLevel < mastery.level()) {
            return "topic.maintenance";
        }
        if (mastery.level() == 2 && !LevelCatalog.executable(topic)) {
            return "topic.next2p";
        }
        return "topic.next" + Math.min(3, mastery.level());
    }

    private String relations() {
        List<String> before = AdaptiveEngine.prerequisites(topic.name());
        List<String> after = AdaptiveEngine.dependents(topic.name());
        String out = before.isEmpty() ? "" : msg().get("topic.needs", "topics", String.join(", ", before));
        if (!after.isEmpty()) {
            out += (out.isEmpty() ? "" : " · ") + msg().get("topic.leads", "topics", String.join(", ", after));
        }
        return out;
    }

    /** R(t) = e^(−t/S) since the last review, the 0.85 threshold and today's point. */
    private void drawCurve(Palette p, float x, float w) {
        Rect c = CURVE;
        if (last == null) {
            draw.boxText(services.small, msg().get("topic.noData"), x, c.top(), w, 60, p.textSecondary, Align.left);
            return;
        }
        long since = ChronoUnit.DAYS.between(last, services.day());
        float days = (float) Math.max(MIN_DAYS, Math.max(since * 1.2, stability * 2));
        draw.batch.end();
        draw.beginShapes();
        draw.shapes.setColor(0.04f, 0.05f, 0.07f, 0.85f);
        draw.shapes.rect(c.x(), c.y(), c.w(), c.h());
        float limit = c.y() + c.h() * (float) RepeatScheduler.DUE_THRESHOLD;
        draw.shapes.setColor(p.signal);
        draw.shapes.rect(c.x(), limit - 1, c.w(), 2);
        draw.shapes.setColor(p.key);
        int parts = 60;
        for (int i = 0; i < parts; i++) {
            float a = (float) i / parts;
            float b = (float) (i + 1) / parts;
            draw.shapes.rectLine(c.x() + a * c.w(), c.y() + c.h() * (float) Math.exp(-a * days / stability),
                    c.x() + b * c.w(), c.y() + c.h() * (float) Math.exp(-b * days / stability), 3);
        }
        draw.shapes.setColor(p.text);
        draw.shapes.circle(c.x() + since / days * c.w(), c.y() + c.h() * (float) recall, 7, 20);
        draw.endShapes();
        draw.batch.begin();
        draw.text(services.small, msg().get("topic.curve"), c.x(), c.top() + 30, p.signal);
        double half = Math.round(stability * Math.log(2) * 10) / 10.0;
        draw.fitText(services.small, msg().get("topic.recall", "pct", Math.round(recall * 100), "days", half), x, c.y() - 14,
                w, p.text, Align.left);
        long left = Math.max(0, ChronoUnit.DAYS.between(services.day(), due));
        draw.fitText(services.small, msg().get("topic.due", "days", left), x, c.y() - 44, w, p.text, Align.left);
    }
}
