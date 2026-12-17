package codeworld.gdx;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Files that arrive after the game has started (decision 0035): the web build downloads only what the menu and the
 * map need before the first frame, and the scenes' plates and sprites behind it. A screen that draws a scene asks
 * first whether the files of its folders are there. A scene shows one light state ({@code world} 1–5) at a time, so
 * of the files rendered per state ({@code …_w2.png}, {@code …_w2_mid.jpg}) it waits only for its own state's.
 * Desktop and Android read every file from the package.
 */
public interface AssetStream {

    /** Every file is local. */
    AssetStream LOCAL = new AssetStream() {
        @Override
        public boolean ready(String prefix) {
            return true;
        }

        @Override
        public boolean ready(List<String> folders, int world) {
            return true;
        }

        @Override
        public float progress(List<String> folders, int world) {
            return 1f;
        }

        @Override
        public void prioritize(List<String> folders, int world) {
        }
    };

    /** The light-state mark of a file name: {@code _w3.} or {@code _w3_}. */
    Pattern WORLD = Pattern.compile("_w(\\d)[._]");

    /** Whether the file at {@code path} ({@code sprites/rail/…}) can be read now. */
    boolean ready(String path);

    /** Whether every file a scene of light state {@code world} reads from {@code folders} can be read now. */
    boolean ready(List<String> folders, int world);

    /** Downloaded share (0–1) of those files. */
    float progress(List<String> folders, int world);

    /** Moves those files to the front of the download queue. */
    void prioritize(List<String> folders, int world);

    /** Starts the background download; called once the game runs. */
    default void start() {
    }

    /**
     * Whether a scene of light state {@code world} reads {@code path}: the file lies in one of {@code folders} and
     * belongs to that state or to every state. {@code world} 0 takes every state.
     */
    static boolean needs(String path, List<String> folders, int world) {
        boolean inside = false;
        for (String f : folders) {
            inside |= path.startsWith(f);
        }
        if (!inside || world <= 0) {
            return inside;
        }
        Matcher m = WORLD.matcher(path.substring(path.lastIndexOf('/') + 1));
        return !m.find() || Integer.parseInt(m.group(1)) == world;
    }
}
