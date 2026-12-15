package codeworld.i18n;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.util.Json;
import codeworld.util.Resources;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** The 156 checked forms of tools/i18n/numerals.py (golden data generated with --json). */
class NumeralsTest {

    private static final String[] HU_FORMS = {"art", "adj", "acc", "ins", "sup"};

    @SuppressWarnings("unchecked")
    static Stream<Arguments> golden() {
        Map<String, Object> g = Json.object(Resources.text("i18n/numerals_golden.json"));
        List<Arguments> l = new ArrayList<>();
        for (Object row : (List<Object>) g.get("hu")) {
            List<Object> r = (List<Object>) row;
            long n = ((Double) r.get(0)).longValue();
            for (int i = 0; i < HU_FORMS.length; i++) {
                l.add(Arguments.of("hu", n, HU_FORMS[i], r.get(i + 1)));
            }
        }
        for (Object row : (List<Object>) g.get("en")) {
            List<Object> r = (List<Object>) row;
            long n = ((Double) r.get(0)).longValue();
            l.add(Arguments.of("en", n, "art", r.get(1)));
            l.add(Arguments.of("en", n, "ord", r.get(2)));
        }
        return l.stream();
    }

    @Test
    void goldenDataHas156Forms() {
        assertThat(golden().count()).isEqualTo(156);
    }

    @ParameterizedTest(name = "{0} {1} {2} = {3}")
    @MethodSource("golden")
    void matchesGolden(String lang, long n, String form, String expected) {
        String got = lang.equals("hu") ? Numerals.hu(n, form) : Numerals.en(n, form);
        assertThat(got).isEqualTo(expected);
    }

    @Test
    void otherForms() {
        assertThat(Numerals.hu(6, "ine")).isEqualTo("6-ban");
        assertThat(Numerals.hu(5, "sub")).isEqualTo("5-re");
        assertThat(Numerals.hu(2, "all")).isEqualTo("2-höz");
        assertThat(Numerals.hu(5, "Art")).isEqualTo("Az");
        assertThat(Numerals.hu(10, "Art")).isEqualTo("A");
        assertThat(Numerals.hu(3_000_000_000L, "acc")).isEqualTo("3 000 000 000-ot");
        assertThat(Numerals.hu(-5, "acc")).isEqualTo("−5-öt");
        assertThat(Numerals.formatHu(1234)).isEqualTo("1234");
        assertThat(Numerals.formatHu(15125)).isEqualTo("15 125");
        assertThat(Numerals.formatEn(15125)).isEqualTo("15,125");
        assertThat(Numerals.formatEn(-123)).isEqualTo("−123");
        assertThat(Numerals.huArticle(0)).isEqualTo("a");
        assertThat(Numerals.en(0, "art")).isEqualTo("a");
        assertThat(Numerals.en(8_000_000_000L, "art")).isEqualTo("an");
        assertThatThrownBy(() -> Numerals.hu(1, "xyz")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Numerals.en(1, "xyz")).isInstanceOf(IllegalArgumentException.class);
    }
}
