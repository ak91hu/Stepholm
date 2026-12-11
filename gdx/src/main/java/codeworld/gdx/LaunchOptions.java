package codeworld.gdx;

/**
 * Command-line switches of the development launcher (VisualProbe, spec 5.5):
 * {@code --probe=<menu|settings|sector-map|level-watch|level-predict|level-feedback|level-correct|level-result>}, {@code --out=<png>},
 * {@code --frames=<n>} (default 30), {@code --lang=<hu|en>}, {@code --pseudo}.
 */
public record LaunchOptions(String probe, String out, int frames, String lang, boolean pseudo) {

    /** Default number of rendered frames before the probe screenshot. */
    public static final int DEFAULT_FRAMES = 30;

    public static LaunchOptions none() {
        return new LaunchOptions(null, null, DEFAULT_FRAMES, null, false);
    }

    public static LaunchOptions parse(String[] args) {
        String probe = null;
        String out = null;
        int frames = DEFAULT_FRAMES;
        String lang = null;
        boolean pseudo = false;
        for (String a : args) {
            if (a.startsWith("--probe=")) {
                probe = a.substring(8);
            } else if (a.startsWith("--out=")) {
                out = a.substring(6);
            } else if (a.startsWith("--frames=")) {
                frames = Math.max(1, Integer.parseInt(a.substring(9)));
            } else if (a.startsWith("--lang=")) {
                lang = a.substring(7);
            } else if (a.equals("--pseudo")) {
                pseudo = true;
            } else {
                throw new IllegalArgumentException("Unknown option: " + a);
            }
        }
        if (probe != null && out == null) {
            out = probe + ".png";
        }
        return new LaunchOptions(probe, out, frames, lang, pseudo);
    }

    public boolean probing() {
        return probe != null;
    }
}
