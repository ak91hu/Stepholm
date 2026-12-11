package codeworld.i18n;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class MsgTest {

    private static Msg hu(String pattern) {
        return new Msg(Lang.HU, Map.of("k", pattern));
    }

    private static Msg en(String pattern) {
        return new Msg(Lang.EN, Map.of("k", pattern));
    }

    @Test
    void plainAndNumbers() {
        assertThat(hu("Szia {name}!").get("k", "name", "Ákos")).isEqualTo("Szia Ákos!");
        assertThat(hu("{n}").get("k", "n", 15125)).isEqualTo("15 125");
        assertThat(en("{n}").get("k", "n", 15125)).isEqualTo("15,125");
        assertThat(hu("{x, number}").get("k", "x", 0.75)).isEqualTo("0,75");
        assertThat(en("{x, number}").get("k", "x", 0.75)).isEqualTo("0.75");
        assertThat(en("{x, number}").get("k", "x", 2.0)).isEqualTo("2");
        assertThat(hu("{x, number}").get("k", "x", -12345.5)).isEqualTo("−12 345,5");
        assertThat(en("{x, number}").get("k", "x", 1234.125)).isEqualTo("1,234.125");
        assertThat(hu("{n, number}").get("k", "n", 7L)).isEqualTo("7");
        assertThat(hu("{s}").number("abc")).isEqualTo("abc");
        assertThat(hu("it''s").get("k")).isEqualTo("it's");
    }

    @Test
    void pluralAndSelect() {
        String p = "{n, plural, one {# comparison} other {# comparisons}}";
        assertThat(en(p).get("k", "n", 1)).isEqualTo("1 comparison");
        assertThat(en(p).get("k", "n", 5)).isEqualTo("5 comparisons");
        assertThat(en("{n, plural, =0 {none} other {#}}").get("k", "n", 0)).isEqualTo("none");
        assertThat(hu("{n, plural, one {# összehasonlítás} other {# összehasonlítás}}").get("k", "n", 5)).isEqualTo("5 összehasonlítás");
        String s = "{g, select, a {Alfa {n}} other {Más}}";
        assertThat(en(s).get("k", "g", "a", "n", 3)).isEqualTo("Alfa 3");
        assertThat(en(s).get("k", "g", "b", "n", 3)).isEqualTo("Más");
        assertThatThrownBy(() -> en("{g, select, a {x}}").get("k", "g", "b")).isInstanceOf(IllegalArgumentException.class);
        assertThat(Msg.pluralCategory("x")).isEqualTo("other");
    }

    @Test
    void numeralForms() {
        assertThat(hu("{n, hu:art} {n, hu:ins}").get("k", "n", 6)).isEqualTo("a 6-tal");
        assertThat(hu("{n, hu:art} {n, hu:acc}").get("k", "n", 5)).isEqualTo("az 5-öt");
        assertThat(hu("{n, hu:ins}").get("k", "n", 10)).isEqualTo("10-zel");
        assertThat(en("{n, en:art} {n}").get("k", "n", 8)).isEqualTo("an 8");
        assertThat(en("{n, en:ord}").get("k", "n", 11)).isEqualTo("11th");
    }

    @Test
    void errorsAndMissingKeys() {
        assertThat(hu("x").get("missing")).isEqualTo("[missing]");
        assertThatThrownBy(() -> hu("{a}").get("k")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> hu("{a, weird}").get("k", "a", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> hu("{a").get("k", "a", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Msg.variants("one x")).isInstanceOf(IllegalArgumentException.class);
        Msg m = hu("x");
        assertThat(m.has("k")).isTrue();
        assertThat(m.keys()).containsExactly("k");
        assertThat(m.pattern("k")).isEqualTo("x");
        assertThat(m.lang()).isEqualTo(Lang.HU);
    }

    @Test
    void placeholdersIncludeNestedOnes() {
        assertThat(Msg.placeholders("{a} {b, plural, one {# {c}} other {{d, hu:ins}}}")).containsExactly("a", "b", "c", "d");
        assertThat(Msg.placeholders("no args")).isEmpty();
    }

    @Test
    void languages() {
        assertThat(Lang.fromSystem("hu-HU")).isEqualTo(Lang.HU);
        assertThat(Lang.fromSystem("de")).isEqualTo(Lang.EN);
        assertThat(Lang.fromSystem(null)).isEqualTo(Lang.EN);
        assertThat(Lang.fromCode("hu", Lang.EN)).isEqualTo(Lang.HU);
        assertThat(Lang.fromCode("xx", Lang.EN)).isEqualTo(Lang.EN);
        assertThat(Lang.HU.other()).isEqualTo(Lang.EN);
        assertThat(Lang.EN.other()).isEqualTo(Lang.HU);
        assertThat(Lang.EN.tag()).isEqualTo("en-GB");
    }

    @Test
    void pseudoLocalisationKeepsPlaceholders() {
        String p = "Compare {value} {n, plural, one {# shift} other {# shifts}}";
        String ps = Pseudo.localize(p);
        assertThat(Msg.placeholders(ps)).isEqualTo(Msg.placeholders(p));
        String plain = new Msg(Lang.EN, Map.of("k", p)).get("k", "value", 6, "n", 2);
        String pseudo = new Msg(Lang.EN, Pseudo.localize(Map.of("k", p))).get("k", "value", 6, "n", 2);
        assertThat(pseudo).contains("6").contains("2 šhîft");
        assertThat(pseudo.length()).isGreaterThanOrEqualTo((int) Math.ceil(plain.length() * 1.4));
    }

    @Test
    void bundleParser() {
        Map<String, String> m = Bundles.parse("# c\n! c\n\na = b\\\n  c\nx=line\\nbreak\ny=tab\\tz\\\\\n");
        assertThat(m).containsEntry("a", "bc").containsEntry("x", "line\nbreak").containsEntry("y", "tab\tz\\");
        assertThatThrownBy(() -> Bundles.parse("novalue")).isInstanceOf(IllegalArgumentException.class);
    }
}
