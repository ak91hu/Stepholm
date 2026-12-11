package codeworld.curriculum;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes {@code docs/curriculum-coverage.md} from the current registry. */
public final class WriteCoverageReport {

    private WriteCoverageReport() {
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args.length > 0 ? args[0] : "docs/curriculum-coverage.md");
        Path parent = out.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Files.writeString(out, new CoverageReport(CoverageRegistry.current()).markdown(), StandardCharsets.UTF_8);
        System.out.println("Coverage report written: " + out);
    }
}
