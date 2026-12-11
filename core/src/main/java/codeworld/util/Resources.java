package codeworld.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Reads bundled class-path resources of the core module. */
public final class Resources {

    private Resources() {
    }

    /** UTF-8 text of a class-path resource (absolute path without leading slash). */
    public static String text(String path) {
        try (InputStream in = Resources.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalArgumentException("Missing resource: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** True if the resource exists. */
    public static boolean exists(String path) {
        return Resources.class.getClassLoader().getResource(path) != null;
    }
}
