package codeworld.content.quiz;

import codeworld.curriculum.Topic;
import codeworld.learn.ItemMemory;
import codeworld.learn.SaveGame;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One theory quiz (spec 9.6 S12): up to {@link QuizBank#QUIZ_SIZE} questions, the cards due for repetition
 * first, then new ones in seeded order; a card asked today does not come back. Every answer moves the card's
 * {@link ItemMemory} (S × 2.2 or × 0.5), so a missed card returns soon.
 */
public final class QuizSession {

    private static final String ITEM = "quiz.";

    private final List<QuizQuestion> questions;
    private final Map<String, ItemMemory> items;
    private final SaveGame save;
    private final LocalDate today;
    private int index;
    private int correct;
    private int chosen = -1;

    public QuizSession(QuizBank bank, Set<Topic> topics, SaveGame save, LocalDate today, long seed) {
        this.save = save;
        this.today = today;
        this.items = new HashMap<>(save.items());
        Set<String> asked = new HashSet<>();
        List<QuizQuestion> due = new ArrayList<>();
        for (QuizQuestion q : bank.questions()) {
            ItemMemory m = items.get(ITEM + q.id());
            if (m == null) {
                continue;
            }
            if (!m.due(today)) {
                asked.add(q.id());
            } else if (topics.contains(q.topic())) {
                due.add(q);
            }
        }
        due.sort((a, b) -> Double.compare(items.get(ITEM + a.id()).recall(today), items.get(ITEM + b.id()).recall(today)));
        List<QuizQuestion> chosenCards = new ArrayList<>(due.subList(0, Math.min(QuizBank.QUIZ_SIZE, due.size())));
        chosenCards.forEach(q -> asked.add(q.id()));
        chosenCards.addAll(bank.quiz(seed, topics, asked, QuizBank.QUIZ_SIZE - chosenCards.size()));
        this.questions = List.copyOf(chosenCards);
    }

    /** Cards of the topics that are due for repetition. */
    public static int due(QuizBank bank, Set<Topic> topics, SaveGame save, LocalDate today) {
        int n = 0;
        for (QuizQuestion q : bank.questions()) {
            ItemMemory m = save.items().get(ITEM + q.id());
            if (m != null && topics.contains(q.topic()) && m.due(today)) {
                n++;
            }
        }
        return n;
    }

    /** Questions of this quiz; empty when every card has been asked recently. */
    public List<QuizQuestion> questions() {
        return questions;
    }

    /** Index of the current question; equals the size when the quiz is over. */
    public int index() {
        return index;
    }

    public boolean finished() {
        return index >= questions.size();
    }

    public QuizQuestion current() {
        return questions.get(index);
    }

    /** The answer given to the current question, or −1. */
    public int chosen() {
        return chosen;
    }

    public int correct() {
        return correct;
    }

    /** Answers the current question once; returns whether it was right. */
    public boolean answer(int option) {
        QuizQuestion q = current();
        if (chosen >= 0 || option < 0 || option >= q.options().size()) {
            throw new IllegalStateException("No such open answer: " + option);
        }
        chosen = option;
        boolean ok = option == q.correct();
        if (ok) {
            correct++;
        }
        String key = ITEM + q.id();
        items.put(key, items.getOrDefault(key, new ItemMemory(key, 1, today)).after(ok, today));
        return ok;
    }

    /** Moves on after an answer. */
    public void next() {
        if (chosen < 0) {
            throw new IllegalStateException("The question is still open");
        }
        chosen = -1;
        index++;
    }

    /** The save with the updated cards. */
    public SaveGame save() {
        return new SaveGame(save.topics(), save.skills(), items, save.streak(), save.settings());
    }
}
