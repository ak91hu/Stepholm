package codeworld.web;

import codeworld.gdx.level.ValueMapping;
import codeworld.gdx.ui.UiKit;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.github.xpenatan.gdx.teavm.backends.web.WebPreloadApplicationListener;
import com.github.xpenatan.gdx.teavm.backends.web.assetloader.AssetType;
import com.github.xpenatan.gdx.teavm.backends.web.assetloader.TeaAssetManifest;

/**
 * First download of the web game (decision 0035): only what the menu, the map and the settings read, so the first
 * frame comes after a few megabytes. The scenes' plates and sprites go to {@link WebAssetStream}, which fetches
 * them while the player is in the menu; the music engine fetches its own files when a theme starts; the Android
 * recordings and the UI kit's loose renders are never read here; of the plates only the resolution that fits the
 * window is needed ({@code Services.texture} falls back to it after a resize).
 */
final class Preloader extends WebPreloadApplicationListener {

    private final WebAssetStream stream;

    Preloader(WebAssetStream stream) {
        this.stream = stream;
    }

    @Override
    protected void preloadAssetsFile() {
        int height = Gdx.graphics.getBackBufferHeight();
        String tier = ValueMapping.plateTier(height);
        int density = UiKit.density(height);
        int wanted = 0;
        for (String line : TeaAssetManifest.getAssets()) {
            String[] f = line.split(":");
            boolean folder = f[1].equals("d");
            if (folder || needed(f[2], tier, density)) {
                assetLoader.loadAsset(f[2], folder ? AssetType.Directory : AssetType.Binary, Files.FileType.Internal, null,
                        f[4].equals("1"));
                wanted += folder ? 0 : 1;
            } else if (deferred(f[2], tier)) {
                stream.add(f[2].substring(1));
            }
        }
        assetsCount = Math.max(wanted, assetLoader.getQueue());
    }

    /** Whether the first frame needs {@code path} (manifest form, {@code /plates/…}). */
    static boolean needed(String path, String tier, int density) {
        if (path.startsWith("/audio/")) {
            return path.startsWith("/audio/web/") && !path.matches("/audio/web/(mus|amb|stg|calib)_.*");
        }
        if (path.startsWith("/ui/kit/")) {
            return path.equals("/ui/kit/ui_kit.json") || path.startsWith("/ui/kit/ui_kit@" + density + "x.");
        }
        if (path.startsWith("/sprites/")) {
            return path.startsWith("/sprites/map/");
        }
        if (path.startsWith("/plates/")) {
            return (path.startsWith("/plates/rail/") && !path.startsWith("/plates/rail/rail_sort")
                    || path.startsWith("/plates/map/")) && tierMatches(path, tier);
        }
        return !path.equals("/manifest.json") && !path.endsWith(".log") && !path.endsWith(".md")
                && !path.endsWith(".kts");
    }

    /** Whether {@code path} is a scene file that {@link WebAssetStream} fetches after the first frame. */
    static boolean deferred(String path, String tier) {
        if (path.startsWith("/sprites/")) {
            return !path.startsWith("/sprites/map/");
        }
        return path.startsWith("/plates/") && !needed(path, tier, 1) && !path.startsWith("/plates/map/")
                && tierMatches(path, tier);
    }

    private static boolean tierMatches(String path, String tier) {
        if (path.matches("/plates/.*_(low|mid|high)(_blur)?\\.jpg")) {
            return path.contains("_" + tier + ".") || path.contains("_" + tier + "_blur.");
        }
        return true;
    }
}
