package codeworld.gdx.level;

import java.util.List;

/**
 * Which plate a topic plays on and how it is framed (decision 0010: sidings and buckets share the
 * {@code rail_sort} plate; T10–T12 play in the dispatch centre, T13–T17 in the warehouse and T18–T22 in
 * the post office; T23–T30 play on the {@code rail_game} fallback until the forest plate is rendered).
 * GL-free.
 */
public final class SidingLayout {

    /** Sidings (T04, T07, T08) and the main track between the side panels and the bottom row. */
    private static final SceneFrame SIDINGS = new SceneFrame(0.8f, -22f);
    /** The main track and the ten buckets (T09). */
    private static final SceneFrame BUCKETS = new SceneFrame(0.8f, 122f);
    /** The lamp tree of the priority queue (T10). */
    private static final SceneFrame LAMPS = new SceneFrame(0.8f, -42f);
    /** The card row of the ranking board (T11, T12). */
    private static final SceneFrame CARDS = new SceneFrame(0.8f, 30f);

    /** The pigeonholes with the whole cord below them (T19). */
    private static final SceneFrame CORDS = new SceneFrame(0.9f, 46f);

    private SidingLayout() {
    }

    /** Whether the topic plays in the dispatch centre. */
    public static boolean dispatch(String topicName) {
        return "T10".equals(topicName) || "T11".equals(topicName) || "T12".equals(topicName);
    }

    /** Whether the topic plays in the warehouse (T13–T17). */
    static boolean warehouse(String topicName) {
        return topicName.compareTo("T13") >= 0 && topicName.compareTo("T17") <= 0;
    }

    /** Whether the topic plays in the post office (T18–T22). */
    static boolean post(String topicName) {
        return topicName.compareTo("T18") >= 0 && topicName.compareTo("T22") <= 0;
    }

    /** Whether the topic plays in the forest sector (T23–T30, decision 0010). */
    public static boolean forest(String topicName) {
        return topicName.compareTo("T23") >= 0 && topicName.compareTo("T30") <= 0;
    }

    /** Plate prefix of a topic. */
    public static String prefixFor(String topicName) {
        if (warehouse(topicName)) {
            return "warehouse";
        }
        if (post(topicName)) {
            return "post";
        }
        if (dispatch(topicName)) {
            return "dispatch";
        }
        if ("T04".equals(topicName) || "T07".equals(topicName) || "T08".equals(topicName)
                || "T09".equals(topicName)) {
            return "rail_sort";
        }
        if (forest(topicName)) {
            return "rail_game";
        }
        return "rail_game";
    }

    /** Every folder a scene draws from. */
    static final List<String> ALL_FOLDERS = List.of("plates/rail/", "plates/dispatch/", "plates/warehouse/",
            "plates/post/", "sprites/rail/", "sprites/rail_sort/", "sprites/dispatch/", "sprites/warehouse/",
            "sprites/post/");

    /** The plate and sprite folders the scene of a topic draws from. */
    public static List<String> assetFolders(String topicName) {
        String prefix = prefixFor(topicName);
        String plates = "plates/" + (prefix.startsWith("rail") ? "rail" : prefix) + "/";
        if (StructureView.covers(topicName)) {
            return List.of(plates, "sprites/warehouse/", "sprites/post/");
        }
        if (dispatch(topicName)) {
            return List.of(plates, "sprites/dispatch/");
        }
        return List.of(plates, "sprites/rail/", "sprites/rail_sort/");
    }

    /** Framing of the plate of a topic. */
    public static SceneFrame frameFor(String topicName) {
        if (forest(topicName)) {
            return SceneFrame.FULL;
        }
        switch (topicName) {
            case "T04":
            case "T07":
            case "T08":
                return SIDINGS;
            case "T09":
                return BUCKETS;
            case "T10":
                return LAMPS;
            case "T11":
            case "T12":
                return CARDS;
            case "T19":
                return CORDS;
            default:
                return SceneFrame.FULL;
        }
    }

    private static String base(String topicName, int world) {
        String prefix = prefixFor(topicName);
        return "plates/" + (prefix.startsWith("rail") ? "rail" : prefix) + "/" + prefix + "_w"
                + world;
    }

    /** Plate image path for a topic, world state and tier. */
    public static String plateJpg(String topicName, int world, String tier) {
        return base(topicName, world) + "_" + tier + ".jpg";
    }

    /** Anchors path for a topic and world state. */
    public static String anchorsJson(String topicName, int world) {
        return base(topicName, world) + ".anchors.json";
    }
}
