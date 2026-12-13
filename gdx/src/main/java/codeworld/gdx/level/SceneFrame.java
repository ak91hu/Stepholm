package codeworld.gdx.level;

/**
 * Framing of a plate in the 1600 × 900 u view: scaled about the vertical centre line and shifted, so
 * that the parts a topic plays on lie in the free band between the HUD panels. GL-free.
 *
 * @param scale plate scale (1 = the plate is as high as the view)
 * @param dy vertical shift of the scaled plate in u
 */
public record SceneFrame(float scale, float dy) {

    /** The plate exactly as rendered. */
    public static final SceneFrame FULL = new SceneFrame(1f, 0f);

    public float x(float u) {
        return PlateLayout.VIEW_W / 2 + (u - PlateLayout.VIEW_W / 2) * scale;
    }

    public float y(float u) {
        return u * scale + dy;
    }

    public Rect apply(Rect r) {
        return new Rect(x(r.x()), y(r.y()), r.w() * scale, r.h() * scale);
    }
}
