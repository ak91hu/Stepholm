package codeworld.gdx;

import java.util.Objects;

/**
 * Export of workshop files (spec 9.6 S21): desktop saves under the user directory, web
 * downloads a Blob, Android shares or saves into Downloads. The player seed behind the
 * input never leaves the device inside the exported files. Implemented per platform;
 * installed on the game like the haptic channel.
 */
public interface FileExport {

    /** Writes {@code content} as UTF-8 to {@code relativePath} under the puzzle export root. */
    void saveText(String relativePath, String content);

    /** No-op export for tests and the VisualProbe. */
    final class Silent implements FileExport {
        @Override
        public void saveText(String relativePath, String content) {
            Objects.requireNonNull(relativePath, "relativePath");
            Objects.requireNonNull(content, "content");
        }
    }
}
