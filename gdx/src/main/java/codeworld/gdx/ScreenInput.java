package codeworld.gdx;

import codeworld.gdx.screen.BaseScreen;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;

/**
 * Input in front of the screen's own: the on-screen back button (the same as Esc) and the magnifier. While the view
 * is enlarged a finger may drag it, so a touch reaches the screen only when it is lifted without having moved.
 */
final class ScreenInput extends InputAdapter {

    /** Movement in screen pixels that turns a tap into a drag. */
    private static final int SLOP = 14;

    private final BaseScreen screen;
    private final InputProcessor own;
    private boolean held;
    private boolean dragged;
    private int startX;
    private int startY;
    private int lastX;
    private int lastY;

    ScreenInput(BaseScreen screen, InputProcessor own) {
        this.screen = screen;
        this.own = own;
    }

    @Override
    public boolean touchDown(int x, int y, int pointer, int button) {
        if (screen.lensHit(x, y)) {
            screen.toggleLens();
            return true;
        }
        if (screen.lens().on()) {
            held = true;
            dragged = false;
            startX = lastX = x;
            startY = lastY = y;
            return true;
        }
        return press(x, y, pointer, button);
    }

    private boolean press(int x, int y, int pointer, int button) {
        return screen.backHit(x, y) ? own.keyDown(Input.Keys.ESCAPE) : own.touchDown(x, y, pointer, button);
    }

    @Override
    public boolean touchDragged(int x, int y, int pointer) {
        if (!held) {
            return own.touchDragged(x, y, pointer);
        }
        dragged |= Math.hypot(x - startX, y - startY) > SLOP;
        if (dragged) {
            screen.dragLens(x - lastX, y - lastY);
        }
        lastX = x;
        lastY = y;
        return true;
    }

    @Override
    public boolean touchUp(int x, int y, int pointer, int button) {
        if (held) {
            held = false;
            if (!dragged) {
                press(x, y, pointer, button);
            }
        }
        return own.touchUp(x, y, pointer, button);
    }

    @Override
    public boolean keyDown(int keycode) {
        return own.keyDown(keycode);
    }

    @Override
    public boolean keyUp(int keycode) {
        return own.keyUp(keycode);
    }

    @Override
    public boolean keyTyped(char character) {
        return own.keyTyped(character);
    }

    @Override
    public boolean mouseMoved(int x, int y) {
        return own.mouseMoved(x, y);
    }

    @Override
    public boolean scrolled(float amountX, float amountY) {
        return own.scrolled(amountX, amountY);
    }
}
