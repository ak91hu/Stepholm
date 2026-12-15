package codeworld.gdx.audio;

import codeworld.algo.trace.Step;
import codeworld.curriculum.Sector;
import java.util.List;

/**
 * Asset ids of the sound world per theme (spec 8A.4, 8A.5), shared by the three music engines. A sector with its
 * own recording has five layers, five state beds, four cues and three ambiences; the menu plays a single bed.
 * GL-free.
 */
public final class SceneSounds {

    /** Theme key of the menu and the sector map. */
    public static final String MENU = "menu";
    /** Cues of every recorded sector. */
    public static final List<String> CUES = List.of("correct", "streak", "mastery", "worldstate");
    /** Sectors with their own layers, beds, cues and ambience. */
    private static final int RECORDED = 9;

    private SceneSounds() {
    }

    /** Theme key of a sector. */
    public static String key(int sector) {
        return "sector:" + sector;
    }

    private static int sector(String themeKey) {
        return themeKey.startsWith("sector:") ? Integer.parseInt(themeKey.substring(7)) : 0;
    }

    /** Whether the theme has layers of its own (and not a single bed). */
    public static boolean layered(String themeKey) {
        int s = sector(themeKey);
        return s >= 1 && s <= RECORDED;
    }

    private static String prefix(String themeKey) {
        return Sector.values()[layered(themeKey) ? sector(themeKey) - 1 : 0].key();
    }

    /** Stem of a layer: one of five, or the single bed on layer 0 (null above it). */
    public static String stem(String themeKey, int layer) {
        if (layered(themeKey)) {
            return "mus_" + prefix(themeKey) + "_L" + layer;
        }
        return layer == 0 ? bed(themeKey, 1) : null;
    }

    /** Full mix of a world state. */
    public static String bed(String themeKey, int worldState) {
        if (layered(themeKey)) {
            return "mus_" + prefix(themeKey) + "_state" + worldState;
        }
        return themeKey.equals(MENU) ? "mus_menu" : "mus_theme_s" + sector(themeKey);
    }

    /** Musical cue in the key of the theme; themes without one borrow the first sector's. */
    public static String cue(String themeKey, String cue) {
        return "stg_" + prefix(themeKey) + "_" + cue;
    }

    /** Diegetic sound of a step in a sector's scene (spec 8A.5), or null when the step moves nothing there. */
    public static String step(Sector sector, Step step) {
        boolean put = step instanceof Step.Write || step instanceof Step.Store;
        boolean link = step instanceof Step.WriteAt || step instanceof Step.StoreAt;
        switch (sector) {
            case RAIL_YARD:
                return step instanceof Step.Load ? "rail_crane_start" : step instanceof Step.Store ? "rail_container_thud"
                        : step instanceof Step.Write ? "rail_buffer_clank" : step instanceof Step.Swap ? "rail_wheel_squeal" : null;
            case DISPATCH:
                return put || step instanceof Step.Swap ? "dispatch_relay" : null;
            case WAREHOUSE:
                return put ? "warehouse_crate" : link ? "warehouse_rope" : null;
            case POST_OFFICE:
                return put ? "post_slot" : link ? "post_paper" : null;
            case FOREST:
                return put ? "forest_leaves" : link ? "forest_rope" : step instanceof Step.Swap ? "forest_disc" : null;
            case ARCHIVE:
                return put ? "archive_box" : link ? "archive_shelf" : null;
            case DRAFTING_OFFICE:
                return put || link ? "drafting_pencil" : step instanceof Step.Swap ? "drafting_compass" : null;
            case SIGNAL_TOWER:
                return put ? "signal_telegraph" : link ? "signal_needle" : null;
            case VAULT:
                return put ? "vault_bolt" : link ? "vault_dial" : step instanceof Step.Swap ? "vault_hinge" : null;
            default:
                return null;
        }
    }

    /** Ambience of a world state (recorded for 1, 3 and 5), or null where nothing sounds around. */
    public static String ambience(String themeKey, int worldState) {
        if (!layered(themeKey)) {
            return null;
        }
        return "amb_" + prefix(themeKey) + "_state" + (worldState <= 1 ? 1 : worldState == 5 ? 5 : 3);
    }
}
