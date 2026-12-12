package codeworld.content.quiz;

import codeworld.curriculum.Topic;
import codeworld.i18n.Lang;
import codeworld.util.Json;
import codeworld.util.Resources;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * The theory-quiz bank (spec 3.11, 9.6 S12) from {@code i18n/quiz_{hu,en}.json}: at least
 * three questions per topic of T01–T09, identical ids, option counts and correct indices
 * in both languages. A quiz takes 5 questions from the unlocked topics in seeded order and
 * never repeats a question asked within the same day; the caller passes those ids in.
 */
public final class QuizBank {

    /** Questions of one quiz (spec 9.6 S12). */
    public static final int QUIZ_SIZE = 5;

    private final Lang lang;
    private final List<QuizQuestion> questions;
    private final Map<String, QuizQuestion> byId;

    private QuizBank(Lang lang, List<QuizQuestion> questions) {
        this.lang = lang;
        this.questions = List.copyOf(questions);
        Map<String, QuizQuestion> m = new TreeMap<>();
        for (QuizQuestion q : questions) {
            if (m.put(q.id(), q) != null) {
                throw new IllegalArgumentException("duplicate quiz id: " + q.id());
            }
        }
        this.byId = Collections.unmodifiableMap(m);
    }

    public Lang lang() {
        return lang;
    }

    public List<QuizQuestion> questions() {
        return questions;
    }

    /** Question by id; throws if unknown. */
    public QuizQuestion byId(String id) {
        QuizQuestion q = byId.get(id);
        if (q == null) {
            throw new IllegalArgumentException("unknown quiz question: " + id);
        }
        return q;
    }

    /** Number of questions of {@code topic} (the COMPLETE gate needs at least 3). */
    public int count(Topic topic) {
        int n = 0;
        for (QuizQuestion q : questions) {
            if (q.topic() == topic) {
                n++;
            }
        }
        return n;
    }

    /**
     * Up to {@code size} questions from the unlocked topics, excluding the ones asked
     * today, in seeded order: the same (seed, unlocked, asked-today) triple always gives
     * the same quiz.
     */
    public List<QuizQuestion> quiz(long seed, Set<Topic> unlocked, Set<String> askedToday, int size) {
        List<QuizQuestion> pool = new ArrayList<>();
        for (QuizQuestion q : questions) {
            if (unlocked.contains(q.topic()) && !askedToday.contains(q.id())) {
                pool.add(q);
            }
        }
        pool.sort((a, b) -> a.id().compareTo(b.id()));
        Collections.shuffle(pool, new Random(seed));
        return List.copyOf(pool.subList(0, Math.min(size, pool.size())));
    }

    /** Hungarian–English parity problems of the two banks; empty means they match. */
    public static List<String> parity(QuizBank hu, QuizBank en) {
        List<String> problems = new ArrayList<>();
        for (String id : hu.byId.keySet()) {
            if (!en.byId.containsKey(id)) {
                problems.add(id + ": missing in en");
            }
        }
        for (String id : en.byId.keySet()) {
            if (!hu.byId.containsKey(id)) {
                problems.add(id + ": missing in hu");
            }
        }
        for (String id : hu.byId.keySet()) {
            if (en.byId.containsKey(id)) {
                compare(problems, hu.byId.get(id), en.byId.get(id));
            }
        }
        return problems;
    }

    private static void compare(List<String> problems, QuizQuestion hu, QuizQuestion en) {
        String id = hu.id();
        if (hu.topic() != en.topic()) {
            problems.add(id + ": topic differs");
        }
        if (hu.options().size() != en.options().size()) {
            problems.add(id + ": option count differs");
        }
        if (hu.correct() != en.correct()) {
            problems.add(id + ": correct index differs");
        }
    }

    /** Loads the bundled bank of one language ({@code hu} or {@code en}). */
    public static QuizBank load(Lang lang) {
        return parse(lang, Resources.text("i18n/quiz_" + lang.code() + ".json"));
    }

    /** Parses and validates one bank document. */
    @SuppressWarnings("unchecked")
    static QuizBank parse(Lang lang, String json) {
        Map<String, Object> root = Json.object(json);
        Object tag = root.get("lang");
        if (!lang.code().equals(tag)) {
            throw new IllegalArgumentException("language tag is " + tag + ", expected " + lang.code());
        }
        Object items = root.get("items");
        if (!(items instanceof List)) {
            throw new IllegalArgumentException("quiz bundle has no items list");
        }
        List<QuizQuestion> questions = new ArrayList<>();
        for (Object o : (List<Object>) items) {
            if (!(o instanceof Map)) {
                throw new IllegalArgumentException("quiz entry must be an object");
            }
            questions.add(entry((Map<String, Object>) o));
        }
        return new QuizBank(lang, questions);
    }

    @SuppressWarnings("unchecked")
    private static QuizQuestion entry(Map<String, Object> m) {
        String id = text(m, "id");
        Topic topic;
        try {
            topic = Topic.valueOf(text(m, "topic"));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("bad topic of quiz question " + id, e);
        }
        List<QuizQuestion.Option> options = new ArrayList<>();
        Object raw = m.get("options");
        if (!(raw instanceof List)) {
            throw new IllegalArgumentException("quiz question has no options: " + id);
        }
        for (Object o : (List<Object>) raw) {
            if (!(o instanceof Map)) {
                throw new IllegalArgumentException("quiz option must be an object: " + id);
            }
            Map<String, Object> om = (Map<String, Object>) o;
            options.add(new QuizQuestion.Option(text(om, "text"), string(om, "why")));
        }
        Object correct = m.get("correct");
        if (!(correct instanceof Double)) {
            throw new IllegalArgumentException("quiz question has no correct index: " + id);
        }
        return new QuizQuestion(id, topic, text(m, "chapter"), text(m, "stem"), options,
                ((Double) correct).intValue(), text(m, "explanation"), text(m, "hint"),
                text(m, "author"), text(m, "reviewer"));
    }

    private static String text(Map<String, Object> m, String key) {
        String v = string(m, key);
        if (v.isBlank()) {
            throw new IllegalArgumentException("quiz field " + key + " is blank");
        }
        return v;
    }

    private static String string(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (!(v instanceof String)) {
            throw new IllegalArgumentException("quiz field " + key + " is not a string");
        }
        return (String) v;
    }
}
