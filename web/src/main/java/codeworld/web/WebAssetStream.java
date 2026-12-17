package codeworld.web;

import codeworld.gdx.AssetStream;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.github.xpenatan.gdx.teavm.backends.web.assetloader.AssetInstance;
import com.github.xpenatan.gdx.teavm.backends.web.assetloader.AssetLoaderListener;
import com.github.xpenatan.gdx.teavm.backends.web.assetloader.AssetType;
import com.github.xpenatan.gdx.teavm.backends.web.assetloader.WebBlob;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The scene files the {@link Preloader} left out (decision 0035), fetched a few at a time after the first frame,
 * scene by scene in the order the sectors open; a scene the player opens moves to the front.
 */
final class WebAssetStream implements AssetStream {

    /** Parallel downloads: enough to fill the line, few enough that a prioritised scene starts at once. */
    private static final int PARALLEL = 4;
    /** Failed downloads are tried again this many times before the file counts as missing. */
    private static final int ATTEMPTS = 3;
    /** Order of the scenes, as the sectors open. */
    private static final String[] ORDER = {"sprites/rail/", "plates/rail/", "sprites/rail_sort/", "plates/dispatch/",
        "sprites/dispatch/", "plates/warehouse/", "sprites/warehouse/", "plates/post/", "sprites/post/"};

    private final List<String> all = new ArrayList<>();
    private final List<String> pending = new ArrayList<>();
    private final Set<String> running = new HashSet<>();
    /** Pending and running files: not readable yet. */
    private final Set<String> remaining = new HashSet<>();
    private final Map<String, Integer> failures = new HashMap<>();
    private boolean started;

    /** Registers a file (path without the leading slash) for the background download. */
    void add(String path) {
        all.add(path);
        pending.add(path);
        remaining.add(path);
    }

    @Override
    public void start() {
        if (started) {
            return;
        }
        started = true;
        List<String> sorted = new ArrayList<>();
        for (String prefix : ORDER) {
            for (String p : pending) {
                if (p.startsWith(prefix)) {
                    sorted.add(p);
                }
            }
        }
        for (String p : pending) {
            if (!sorted.contains(p)) {
                sorted.add(p);
            }
        }
        pending.clear();
        pending.addAll(sorted);
        pump();
    }

    @Override
    public boolean ready(String path) {
        return !remaining.contains(path);
    }

    @Override
    public boolean ready(List<String> folders, int world) {
        for (String p : remaining) {
            if (AssetStream.needs(p, folders, world)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public float progress(List<String> folders, int world) {
        int total = 0;
        int left = 0;
        for (String p : all) {
            if (AssetStream.needs(p, folders, world)) {
                total++;
                if (remaining.contains(p)) {
                    left++;
                }
            }
        }
        return total == 0 ? 1f : 1f - (float) left / total;
    }

    @Override
    public void prioritize(List<String> folders, int world) {
        List<String> first = new ArrayList<>();
        List<String> rest = new ArrayList<>();
        for (String p : pending) {
            (AssetStream.needs(p, folders, world) ? first : rest).add(p);
        }
        pending.clear();
        pending.addAll(first);
        pending.addAll(rest);
        pump();
    }

    private void pump() {
        if (!started) {
            return;
        }
        while (running.size() < PARALLEL && !pending.isEmpty()) {
            String path = pending.remove(0);
            if (Gdx.files.internal(path).exists()) {
                remaining.remove(path);
                continue;
            }
            running.add(path);
            AssetInstance.getLoaderInstance().loadAsset(path, AssetType.Binary, Files.FileType.Internal,
                    new AssetLoaderListener<WebBlob>() {
                        @Override
                        public void onSuccess(String url, WebBlob result) {
                            running.remove(path);
                            remaining.remove(path);
                            pump();
                        }

                        @Override
                        public void onFailure(String url) {
                            running.remove(path);
                            int n = failures.merge(path, 1, Integer::sum);
                            if (n < ATTEMPTS) {
                                pending.add(path);
                            } else {
                                remaining.remove(path);
                            }
                            pump();
                        }
                    });
        }
    }
}
