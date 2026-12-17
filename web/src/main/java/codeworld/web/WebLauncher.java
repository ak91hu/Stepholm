package codeworld.web;

import codeworld.audio.music.MusicData;
import codeworld.gdx.CodeWorldGame;
import codeworld.web.audio.WebAudioMusicEngine;
import com.github.xpenatan.gdx.teavm.backends.web.WebApplication;
import com.github.xpenatan.gdx.teavm.backends.web.WebApplicationConfiguration;
import java.util.Locale;
import org.teavm.jso.JSBody;

/** Browser launcher (gdx-teavm, WebGL 2); started by the loader in {@code index.html}. */
public final class WebLauncher {

    private WebLauncher() {
    }

    @JSBody(params = {}, script = "return navigator.language || 'en';")
    private static native String browserLanguage();

    public static void main(String[] args) {
        // TeaVM's default locale is fixed; the first start follows the browser's language
        Locale.setDefault(new Locale(browserLanguage().startsWith("hu") ? "hu" : "en"));
        WebApplicationConfiguration config = new WebApplicationConfiguration("canvas");
        config.useGL30 = true;
        config.width = 0;
        config.height = 0;
        config.usePhysicalPixels = true;
        config.storagePrefix = "codeworld";
        CodeWorldGame game = new CodeWorldGame();
        game.setMusicEngine(new WebAudioMusicEngine(MusicData.load()));
        game.setFileExport(new WebFileExport());
        WebAssetStream stream = new WebAssetStream();
        game.setAssetStream(stream);
        new WebApplication(game, new Preloader(stream), config);
    }
}
