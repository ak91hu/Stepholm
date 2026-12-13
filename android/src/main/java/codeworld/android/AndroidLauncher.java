package codeworld.android;

import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import codeworld.audio.music.MusicData;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.DisplayState;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;

/**
 * Android launcher: OpenGL ES 3.0, landscape, edge-to-edge with a sticky immersive
 * mode (spec 4.6, S02). The system bars hide and reappear transiently on gesture;
 * the display cutout and the persistent insets reach the game as a safe area
 * through the shared {@link DisplayState} (platform-independent {@code Services}
 * API on the gdx side). Haptics use the spec 8A.7 table with
 * {@code VibrationEffect.createWaveform}.
 */
public class AndroidLauncher extends AndroidApplication {

    private final DisplayState display = new DisplayState();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidApplicationConfiguration config = new AndroidApplicationConfiguration();
        config.useGL30 = true;
        config.useImmersiveMode = true;
        config.useAccelerometer = false;
        config.useCompass = false;
        CodeWorldGame game = new CodeWorldGame(new AndroidHaptics(this), display);
        // Sample-accurate adaptive music on the device speakers (spec 8A.6, S2-24):
        // five streamed OGG stems mixed on the engine's own sample clock.
        game.setMusicEngine(new AudioTrackMusicEngine(this, MusicData.load()));
        game.setFileExport(new AndroidFileExport(this));
        applyEdgeToEdge();
        initialize(game, config);
        watchInsets();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyEdgeToEdge();
        }
    }

    /** Hides the system bars (transient on gesture) and lets the game draw behind them. */
    private void applyEdgeToEdge() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                getWindow().setDecorFitsSystemWindows(false);
                if (getWindow().getInsetsController() != null) {
                    getWindow().getInsetsController().hide(
                            WindowInsets.Type.systemBars());
                    getWindow().getInsetsController().setSystemBarsBehavior(
                            android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                }
                WindowManager.LayoutParams attrs = getWindow().getAttributes();
                attrs.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                getWindow().setAttributes(attrs);
            } else {
                View decor = getWindow().getDecorView();
                int flags = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
                decor.setSystemUiVisibility(flags);
                if (Build.VERSION.SDK_INT >= 28) {
                    WindowManager.LayoutParams attrs = getWindow().getAttributes();
                    attrs.layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                    getWindow().setAttributes(attrs);
                }
            }
        } catch (RuntimeException ignored) {
            // Full screen is best-effort; the game renders the safe area in any case.
        }
    }

    /** Forwards the cutout and system-bar insets to the game as its safe area. */
    private void watchInsets() {
        try {
            View decor = getWindow().getDecorView();
            decor.setOnApplyWindowInsetsListener((v, insets) -> {
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                    android.graphics.Insets cut = insets.getInsets(WindowInsets.Type.displayCutout());
                    display.set(Math.max(bars.left, cut.left), Math.max(bars.top, cut.top),
                            Math.max(bars.right, cut.right), Math.max(bars.bottom, cut.bottom));
                } else {
                    int l = insets.getSystemWindowInsetLeft();
                    int t = insets.getSystemWindowInsetTop();
                    int r = insets.getSystemWindowInsetRight();
                    int b = insets.getSystemWindowInsetBottom();
                    if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) {
                        android.view.DisplayCutout cut = insets.getDisplayCutout();
                        l = Math.max(l, cut.getSafeInsetLeft());
                        t = Math.max(t, cut.getSafeInsetTop());
                        r = Math.max(r, cut.getSafeInsetRight());
                        b = Math.max(b, cut.getSafeInsetBottom());
                    }
                    display.set(l, t, r, b);
                }
                return insets;
            });
            decor.requestApplyInsets();
        } catch (RuntimeException ignored) {
            // Without insets the game uses the full design view.
        }
    }
}
