package codeworld.gdx;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** S1-09: every BMFont used by the game has all 18 Hungarian accented letters (no GL needed). */
class FontCoverageTest {

    static final String HUNGARIAN = "áéíóöőúüűÁÉÍÓÖŐÚÜŰ";
    static final Path FONTS = Path.of("..", "assets", "fonts");

    static Stream<Path> fonts() throws IOException {
        List<Path> l = new ArrayList<>();
        try (Stream<Path> s = Files.list(FONTS)) {
            s.filter(p -> p.toString().endsWith(".fnt")).sorted().forEach(l::add);
        }
        assertThat(l).extracting(p -> p.getFileName().toString())
                .contains("barlow-20.fnt", "barlow-26.fnt", "barlowc-34.fnt", "barlowc-52.fnt", "stencil-96.fnt", "mono-22.fnt");
        return l.stream();
    }

    static Set<Integer> chars(Path fnt) throws IOException {
        Set<Integer> ids = new HashSet<>();
        Matcher m = Pattern.compile("(?m)^char id=(\\d+)\\s").matcher(Files.readString(fnt, StandardCharsets.UTF_8));
        while (m.find()) {
            ids.add(Integer.parseInt(m.group(1)));
        }
        return ids;
    }

    @ParameterizedTest
    @MethodSource("fonts")
    void hasAllHungarianLetters(Path fnt) throws IOException {
        Set<Integer> ids = chars(fnt);
        assertThat(HUNGARIAN.codePoints().boxed().toList()).hasSize(18).allSatisfy(cp -> assertThat(ids).contains(cp));
        assertThat(ids).contains((int) 'ő', (int) 'ű', (int) 'Ő', (int) 'Ű');
    }

    @ParameterizedTest
    @MethodSource("fonts")
    void hasTextbookSymbols(Path fnt) throws IOException {
        if (fnt.getFileName().toString().startsWith("stencil")) {
            return;
        }
        Set<Integer> ids = chars(fnt);
        for (int cp : "←↔‥▹−×·–…⌊⌋ΘΩ".codePoints().toArray()) {
            assertThat(ids).as("U+%04X in %s", cp, fnt.getFileName()).contains(cp);
        }
    }

    @ParameterizedTest
    @MethodSource("fonts")
    void hasEveryCharacterOfTheTexts(Path fnt) throws IOException {
        if (fnt.getFileName().toString().startsWith("stencil")) {
            return;
        }
        Set<Integer> ids = chars(fnt);
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            for (String key : msg.keys()) {
                msg.pattern(key).codePoints().filter(cp -> cp > 32).forEach(cp ->
                        assertThat(ids).as("U+%04X of %s in %s", cp, key, fnt.getFileName()).contains(cp));
            }
        }
    }
}
