package codeworld.gdx.screen;

import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.SafeArea;
import codeworld.gdx.ui.Surfaces;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Base of the menu screens: a column of brass push buttons with labels on a frosted-glass panel,
 * keyboard focus (up/down/Enter/Esc, left/right for value rows) and mouse hover/click.
 */
abstract class MenuScreen extends BaseScreen {

    /** One menu row. */
    protected static final class Item {
        final Supplier<String> label;
        final Supplier<String> detail;
        final Runnable action;
        final Runnable left;
        final Runnable right;
        /** Not built yet: shown with a padlock, cannot be started. */
        boolean locked;

        Item(Supplier<String> label, Supplier<String> detail, Runnable action, Runnable left, Runnable right) {
            this.label = label;
            this.detail = detail;
            this.action = action;
            this.left = left;
            this.right = right;
        }
    }

    protected final List<Item> items = new ArrayList<>();
    protected int focus;
    private int hover = -1;
    private int pressed = -1;
    private float pressTime;
    protected float panelX = 96;
    protected float panelY = 150;
    protected float panelW = 464;
    protected float rowH = 96;
    private final Vector2 tmp = new Vector2();

    /**
     * Left edge of the menu column in design units, shifted into the safe area
     * (display cutout and system insets). Zero insets keep the designed coordinate.
     */
    protected float menuX() {
        return SafeArea.shiftX(panelX, panelW, safeL() + 24, safeR());
    }

    /** Menu column width, clamped so the column stays inside the safe area. */
    protected float menuW() {
        return Math.min(panelW, Math.max(0, safeR() - menuX() - 16));
    }

    MenuScreen(CodeWorldGame game) {
        super(game);
    }

    protected Item item(Supplier<String> label, Supplier<String> detail, Runnable action) {
        Item i = new Item(label, detail, action, null, null);
        items.add(i);
        return i;
    }

    /** A part of the game that is not built yet: its row carries a padlock and only says so. */
    protected Item lockedItem(Supplier<String> label) {
        Item i = item(label, () -> msg().get("lock.later"), () -> { });
        i.locked = true;
        return i;
    }

    /** A row changed with left/right; its label sits in the upper half, the subclass draws the control below. */
    protected Item valueItem(Supplier<String> label, Runnable left, Runnable right) {
        Item i = new Item(label, () -> null, right, left, right);
        items.add(i);
        return i;
    }

    /** Frosted glass panel (false: a wide smoke band with no nine-patch stretch limit). */
    protected boolean frostedPanel() {
        return true;
    }

    protected abstract void back();

    protected float panelH() {
        return items.size() * rowH + 48;
    }

    private float rowTop(int i) {
        return panelY + panelH() - 24 - i * rowH;
    }

    private int rowAt(float x, float y) {
        float mx = menuX();
        float mw = menuW();
        for (int i = 0; i < items.size(); i++) {
            float top = rowTop(i);
            if (x >= mx && x <= mx + mw && y <= top && y > top - rowH) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                return key(keycode);
            }

            @Override
            public boolean mouseMoved(int sx, int sy) {
                viewport.unproject(tmp.set(sx, sy));
                int r = rowAt(tmp.x, tmp.y);
                if (r >= 0 && r != hover) {
                    focus = r;
                    services.play("ui_hover");
                }
                hover = r;
                return true;
            }

            @Override
            public boolean touchDown(int sx, int sy, int pointer, int button) {
                viewport.unproject(tmp.set(sx, sy));
                return touchDownAt(tmp.x, tmp.y);
            }
        });
    }

    /** Touch in design units; subclasses may overlay dialogs in front of the menu. */
    protected boolean touchDownAt(float x, float y) {
        int r = rowAt(x, y);
        if (r >= 0) {
            focus = r;
            activate(r);
            return true;
        }
        return click(x, y);
    }

    /** Clicks outside the menu column; return true if consumed. */
    protected boolean click(float x, float y) {
        return false;
    }

    protected boolean key(int keycode) {
        if (keycode == Input.Keys.DOWN || keycode == Input.Keys.TAB) {
            move(1);
        } else if (keycode == Input.Keys.UP) {
            move(-1);
        } else if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.SPACE) {
            activate(focus);
        } else if (keycode == Input.Keys.LEFT && items.get(focus).left != null) {
            items.get(focus).left.run();
            services.play("ui_click");
        } else if (keycode == Input.Keys.RIGHT && items.get(focus).right != null) {
            items.get(focus).right.run();
            services.play("ui_click");
        } else if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
            services.play("ui_back");
            back();
        } else {
            return false;
        }
        return true;
    }

    private void move(int d) {
        focus = Math.floorMod(focus + d, items.size());
        services.play("ui_hover");
    }

    private void activate(int i) {
        if (items.get(i).locked) {
            services.play("ui_error");
            return;
        }
        pressed = i;
        pressTime = 0.12f;
        services.play("ui_click");
        items.get(i).action.run();
    }

    /** Draws the glass panel with the button rows; the batch must be running. */
    protected void drawMenu(float delta) {
        pressTime -= delta;
        float mx = menuX();
        float mw = menuW();
        float ph = panelH();
        if (frostedPanel()) {
            surfaces.glass(draw.batch, mx, panelY, mw, ph, false, 1f);
        } else {
            surfaces.band(draw.batch, mx, panelY, mw, ph, 1f);
        }
        float btn = Math.min(92, rowH - 4);
        for (int i = 0; i < items.size(); i++) {
            float top = rowTop(i);
            float cy = top - rowH / 2;
            String state = items.get(i).locked ? "disabled" : i == pressed && pressTime > 0 ? "pressed" : i == focus ? "hover" : "normal";
            surfaces.button(draw.batch, mx + 30 + btn / 2, cy, btn, state, 1f);
            Item it = items.get(i);
            String label = it.label.get();
            String detail = it.detail.get();
            float tx = mx + 30 + btn + 14;
            float tw = mw - (tx - mx) - 28;
            boolean f = i == focus;
            if (detail == null && it.left == null) {
                draw.fitText(services.heading, label, tx, cy + 21, tw, f ? services.palette.text : services.palette.textSecondary, Align.left);
            } else {
                draw.fitText(services.heading, label, tx, cy + 30, tw, f ? services.palette.text : services.palette.textSecondary, Align.left);
                if (detail != null) {
                    draw.fitText(services.small, detail, tx, cy - 8, tw, services.palette.textSecondary, Align.left);
                }
            }
        }
        draw.batch.end();
        draw.beginShapes();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).locked) {
                draw.lock(mx + 30 + btn / 2, rowTop(i) - rowH / 2, btn * 0.36f,
                        i == focus ? services.palette.signal : services.palette.text);
            }
        }
        float cy = rowTop(focus) - rowH / 2;
        draw.ring(menuX() + 30 + btn / 2, cy, Surfaces.bezelRadius(btn) + 5, 3, services.palette.signal);
        draw.endShapes();
        draw.batch.begin();
    }
}
