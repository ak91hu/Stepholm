package codeworld.puzzle;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Instance-held registry of puzzle definitions. There is no global mutable state: the gate and
 * the tests each build their own registry. The production registry stays empty until the puzzle
 * content stories (S2-F2 and later) register their tasks; the framework itself is proven by
 * test-only sample tasks.
 */
public final class PuzzleRegistry {

    private final Map<String, PuzzleDefinition> defs = new LinkedHashMap<>();

    /** Registers one puzzle; ids must be unique. */
    public void register(PuzzleDefinition def) {
        Objects.requireNonNull(def, "def");
        if (defs.containsKey(def.spec().id())) {
            throw new IllegalArgumentException("Duplicate puzzle id: " + def.spec().id());
        }
        defs.put(def.spec().id(), def);
    }

    /** Looks up a puzzle by id. */
    public PuzzleDefinition get(String id) {
        PuzzleDefinition def = defs.get(id);
        if (def == null) {
            throw new IllegalArgumentException("Unknown puzzle id: " + id);
        }
        return def;
    }

    /** Registered ids in registration order. */
    public List<String> ids() {
        return List.copyOf(defs.keySet());
    }

    /** Registered definitions in registration order. */
    public List<PuzzleDefinition> all() {
        return List.copyOf(defs.values());
    }
}
