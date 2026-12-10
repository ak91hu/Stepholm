package codeworld.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonTest {

    @Test
    void parsesAllValueTypes() {
        Map<String, Object> m = Json.object(" {\"a\": [1, -2.5e1, true, false, null], \"s\": \"x\\n\\t\\r\\b\\f\\\"\\u0151\\/\", \"o\": {}, \"e\": []} ");
        assertThat((List<?>) m.get("a")).isEqualTo(java.util.Arrays.asList(1.0, -25.0, true, false, null));
        assertThat(m.get("s")).isEqualTo("x\n\t\r\b\f\"ő/");
        assertThat((Map<?, ?>) m.get("o")).isEmpty();
        assertThat((List<?>) m.get("e")).isEmpty();
        assertThat(Json.parse("3")).isEqualTo(3.0);
    }

    @Test
    void rejectsMalformedInput() {
        for (String bad : List.of("", "{", "[1 2]", "{\"a\" 1}", "{\"a\":1 \"b\":2}", "\"abc", "tru", "{} x", "@", "{1:2}")) {
            assertThatThrownBy(() -> Json.parse(bad)).as(bad).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> Json.object("[]")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resources() {
        assertThat(Resources.exists("i18n/messages_hu.properties")).isTrue();
        assertThat(Resources.exists("nope.txt")).isFalse();
        assertThatThrownBy(() -> Resources.text("nope.txt")).isInstanceOf(IllegalArgumentException.class);
    }
}
