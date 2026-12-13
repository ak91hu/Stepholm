package codeworld.web;

import codeworld.gdx.level.ValueMapping;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.github.xpenatan.gdx.teavm.backends.web.WebPreloadApplicationListener;
import com.github.xpenatan.gdx.teavm.backends.web.assetloader.AssetType;
import com.github.xpenatan.gdx.teavm.backends.web.assetloader.TeaAssetManifest;

/**
 * First download of the web game: everything the screens read synchronously, and nothing else. The music engine
 * fetches its own files when a theme starts, the Android recordings are never played here, and of the plates only
 * the resolution that fits the window is needed ({@code Services.texture} falls back to it after a resize).
 */
final class Preloader extends WebPreloadApplicationListener {

    @Override
    protected void preloadAssetsFile() {
        String tier = ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight());
        int wanted = 0;
        for (String line : TeaAssetManifest.getAssets()) {
            String[] f = line.split(":");
            if (needed(f[2], tier)) {
                boolean folder = f[1].equals("d");
                assetLoader.loadAsset(f[2], folder ? AssetType.Directory : AssetType.Binary, Files.FileType.Internal, null,
                        f[4].equals("1"));
                wanted += folder ? 0 : 1;
            }
        }
        assetsCount = Math.max(wanted, assetLoader.getQueue());
    }

    /** Whether the game reads {@code path} (manifest form, {@code /plates/…}) without fetching it itself. */
    static boolean needed(String path, String tier) {
        if (path.startsWith("/audio/")) {
            return path.startsWith("/audio/web/") && !path.matches("/audio/web/(mus|amb|stg|calib)_.*");
        }
        if (path.matches("/plates/.*_(low|mid|high)(_blur)?\\.jpg")) {
            return path.contains("_" + tier + ".") || path.contains("_" + tier + "_blur.");
        }
        return true;
    }
}
