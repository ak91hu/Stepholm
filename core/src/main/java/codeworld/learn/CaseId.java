package codeworld.learn;

/** Identifier of a case a task can cover (e.g. "T03/EQUAL_KEYS"). */
public record CaseId(String topic, String name) {

    @Override
    public String toString() {
        return topic + "/" + name;
    }
}
