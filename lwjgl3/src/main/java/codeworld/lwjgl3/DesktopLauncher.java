package codeworld.lwjgl3;

import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.LaunchOptions;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Desktop (development) launcher; also hosts the VisualProbe switches (spec 5.5). */
public final class DesktopLauncher {

    private DesktopLauncher() {
    }

    public static void main(String[] args) {
        int[] size = {1600, 900};
        LaunchOptions options = LaunchOptions.parse(takeSize(args, size));
        if (options.probing()) {
            options = withOut(options, resolve(options.out()));
        }
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Stepholm");
        config.setWindowIcon("ui/logo.png");
        config.setWindowedMode(size[0], size[1]);
        config.setResizable(!options.probing());
        config.setForegroundFPS(60);
        config.useVsync(true);
        config.setBackBufferConfig(8, 8, 8, 8, 16, 0, 0);
        CodeWorldGame game = new CodeWorldGame(options);
        game.setFileExport(new DesktopFileExport());
        new Lwjgl3Application(game, config);
    }

    /** Takes {@code --size=<width>x<height>} (window size, default 1600x900) out of the arguments. */
    private static String[] takeSize(String[] args, int[] size) {
        List<String> rest = new ArrayList<>();
        for (String a : args) {
            if (a.startsWith("--size=")) {
                String[] wh = a.substring(7).split("x");
                size[0] = Integer.parseInt(wh[0]);
                size[1] = Integer.parseInt(wh[1]);
            } else {
                rest.add(a);
            }
        }
        return rest.toArray(new String[0]);
    }

    /** Relative probe paths are taken from the project root (the run task works in assets/). */
    private static String resolve(String out) {
        File f = new File(out);
        if (!f.isAbsolute()) {
            f = new File(System.getProperty("codeworld.root", "."), out);
        }
        File dir = f.getAbsoluteFile().getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
            throw new IllegalStateException("Cannot create " + dir);
        }
        return f.getAbsolutePath();
    }

    private static LaunchOptions withOut(LaunchOptions o, String out) {
        return new LaunchOptions(o.probe(), out, o.frames(), o.lang(), o.pseudo());
    }
}
