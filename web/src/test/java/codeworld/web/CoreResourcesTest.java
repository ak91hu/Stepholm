package codeworld.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** A resource missing from the list compiles, but stops the browser game when its screen opens. */
class CoreResourcesTest {

    @Test
    void everyRuntimeResourceOfTheCoreIsEmbedded() throws IOException {
        Path root = Path.of("../core/src/main/resources");
        try (Stream<Path> files = Files.walk(root)) {
            List<String> needed = files.filter(Files::isRegularFile)
                    .map(f -> root.relativize(f).toString().replace('\\', '/'))
                    .filter(n -> !n.contains("provenance")).toList();
            assertThat(new CoreResources().supplyResources(null)).containsExactlyInAnyOrderElementsOf(needed);
        }
    }
}
