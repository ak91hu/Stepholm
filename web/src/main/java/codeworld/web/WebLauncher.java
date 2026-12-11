package codeworld.web;

import codeworld.gdx.CodeWorldGame;
import com.github.xpenatan.gdx.teavm.backends.web.WebApplication;
import com.github.xpenatan.gdx.teavm.backends.web.WebApplicationConfiguration;

/** Browser launcher (gdx-teavm, WebGL 2); started by the loader in {@code index.html}. */
public final class WebLauncher {

    private WebLauncher() {
    }

    public static void main(String[] args) {
        WebApplicationConfiguration config = new WebApplicationConfiguration("canvas");
        config.useGL30 = true;
        config.width = 0;
        config.height = 0;
        config.usePhysicalPixels = true;
        config.storagePrefix = "codeworld";
        new WebApplication(new CodeWorldGame(), config);
    }
}
