package codeworld.lwjgl3;

import codeworld.gdx.FileExport;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Desktop file export (spec 9.6 S21): workshop files land under the user directory in
 * {@code Stepholm/puzzles/<path>}.
 */
public final class DesktopFileExport implements FileExport {

    @Override
    public void saveText(String relativePath, String content) {
        File target = new File(new File(System.getProperty("user.home"), "Stepholm/puzzles"),
                relativePath);
        try {
            Files.createDirectories(target.getParentFile().toPath());
            Files.write(target.toPath(), content.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot write " + target, e);
        }
    }
}
