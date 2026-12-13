package codeworld.audio.music;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class MusicDirectorTest {

    private final MusicData data = MusicData.load();

    @Test
    void profileTableAsInTheSpec() {
        assertThat(data.profiles()).extracting(MusicData.Profile::id).containsExactly("FOCUS", "PRACTICE", "MOMENTUM", "MASTERY", "FREE");
        assertThat(data.profileForMode("PREDICT").id()).isEqualTo("FOCUS");
        assertThat(data.profileForMode("EXECUTE").gains()).containsEntry(3, -6.0);
        assertThat(data.profileForMode("MASTERY_TRIAL").gains()).containsEntry(1, -6.0);
        assertThat(data.profileForMode("MENU").allUnlocked()).isTrue();
        assertThat(data.theme(1).bpm()).isEqualTo(92);
        assertThat(data.theme(5).meter()).isEqualTo("6/8");
        assertThat(data.theme(5).beatsPerBar()).isEqualTo(2);
        assertThat(data.theme(5).beatQuarters()).isEqualTo(1.5);
        assertThat(data.themes()).hasSize(9);
        assertThat(data.sampleRate()).isEqualTo(48_000);
        assertThatThrownBy(() -> data.profile("X")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> data.profileForMode("X")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> data.theme(10)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void layersFollowWorldStateAndProfile() {
        MusicDirector free = new MusicDirector(data, 1, 3, "FREE");
        assertThat(free.gain(0)).isZero();
        assertThat(free.gain(2)).isZero();
        assertThat(free.gain(3)).isEqualTo(MusicDirector.SILENT);
        MusicDirector focus = new MusicDirector(data, 1, 5, "FOCUS");
        assertThat(focus.gain(1)).isEqualTo(-3);
        assertThat(focus.gain(2)).isEqualTo(MusicDirector.SILENT);
        assertThat(focus.gain(3)).isEqualTo(MusicDirector.SILENT);
        assertThat(new MusicDirector(data, 1, 9, "PRACTICE").gain(3)).isEqualTo(-6);
        assertThat(new MusicDirector(data, 1, 0, "PRACTICE").worldState()).isEqualTo(1);
    }

    @Test
    void gridLinesAreSampleAccurateAndWrapAtTheRenderedLoop() {
        MusicDirector d = new MusicDirector(data, 1, 5, "FREE");
        double bar = 60.0 / 92 * 4 * 48_000;
        assertThat(d.loopSamples()).isEqualTo(4_006_957L);
        assertThat(d.barLine(1)).isEqualTo(125_217L);
        assertThat(d.barLine(7)).isEqualTo(Math.round(7 * bar));
        assertThat(d.barLine(31)).isEqualTo(Math.round(31 * bar)).isEqualTo(3_881_739L);
        assertThat(d.barLine(32)).isEqualTo(4_006_957L);
        assertThat(d.beatLine(1)).isEqualTo(31_304L);
        assertThat(d.beatLine(128)).isEqualTo(4_006_957L);
        for (long loop = 0; loop < 1000; loop += 37) {
            long base = loop * 4_006_957L;
            assertThat(d.barLine(loop * 32)).isEqualTo(base);
            assertThat(d.barLine(loop * 32 + 5)).isEqualTo(base + Math.round(5 * bar));
            assertThat(d.nextBar(base + 1)).isEqualTo(base + 125_217L);
            assertThat(d.nextBar(base + 3_881_740L)).isEqualTo(base + 4_006_957L);
            assertThat(d.nextBar(base)).isEqualTo(base);
            assertThat(d.nextBeat(base + 4_006_956L)).isEqualTo(base + 4_006_957L);
            assertThat(d.nextPhrase(base + 1)).isEqualTo(base + Math.round(4 * bar));
            assertThat(d.nextPhrase(base + Math.round(29 * bar))).isEqualTo(base + 4_006_957L);
        }
        for (long i = 0; i < 32 * 3; i++) {
            assertThat(d.nextBar(d.barLine(i))).isEqualTo(d.barLine(i));
            assertThat(d.nextBar(d.barLine(i) + 1)).isEqualTo(d.barLine(i + 1));
            assertThat(d.nextBar(d.barLine(i + 1) - 1)).isEqualTo(d.barLine(i + 1));
        }
        assertThat(d.nextBar(-1)).isZero();
    }

    @Test
    void loopLengthsMatchTheRenderedAudio() throws IOException {
        for (MusicData.Theme t : data.themes()) {
            assertThat(t.loopSamples()).as("sector %d", t.sector())
                    .isEqualTo(Math.round(t.barSeconds() * t.loopBars() * data.sampleRate()));
        }
        String prov = Files.readString(Path.of("../assets/audio/provenance.json"), StandardCharsets.UTF_8);
        assertThat(renderedSamples(prov, "mus_rail_state5")).isEqualTo(data.theme(1).loopSamples());
        assertThat(renderedSamples(prov, "mus_rail_L0")).isEqualTo(data.theme(1).loopSamples());
        for (String s : List.of("correct", "streak", "mastery", "worldstate")) {
            assertThat(renderedSamples(prov, "stg_rail_" + s)).as(s).isEqualTo(data.stingerSamples(s));
        }
        assertThatThrownBy(() -> data.stingerSamples("X")).isInstanceOf(IllegalArgumentException.class);
    }

    private static long renderedSamples(String provenance, String id) {
        Matcher m = Pattern.compile("\"id\": \"" + id + "\"[^}]*?\"samples\": (\\d+)").matcher(provenance);
        assertThat(m.find()).as(id).isTrue();
        return Long.parseLong(m.group(1));
    }

    @Test
    void layerChangeStartsOnTheNextBarWithOneBarCrossfade() {
        MusicDirector d = new MusicDirector(data, 1, 5, "FREE");
        d.setProfile("FOCUS", d.barLine(3) + 17);
        List<MixPlan.Ramp> l3 = d.plan().ramps("L3");
        assertThat(l3).hasSize(1);
        assertThat(l3.get(0).start()).isEqualTo(d.barLine(4));
        assertThat(l3.get(0).end()).isEqualTo(d.barLine(5));
        assertThat(l3.get(0).toDb()).isEqualTo(MusicDirector.SILENT);
        assertThat(d.plan().ramps("L0")).isEmpty();
        long mid = (d.barLine(4) + d.barLine(5)) / 2;
        assertThat(l3.get(0).curve()).isEqualTo(MixPlan.Curve.EQUAL_POWER);
        assertThat(d.plan().gainDb("L3", mid, 0)).isCloseTo(-3.01, within(0.01));
        assertThat(d.plan().gainDb("L3", d.barLine(3), 0)).isZero();
        assertThat(d.plan().gainDb("L3", d.barLine(6), 0)).isEqualTo(MusicDirector.SILENT);
        d.setBetweenTasks(true, d.barLine(8));
        assertThat(d.plan().ramps("L2")).last().extracting(MixPlan.Ramp::toDb).isEqualTo(0.0);
        long midIn = (d.barLine(8) + d.barLine(9)) / 2;
        assertThat(d.plan().gainDb("L2", midIn, MusicDirector.SILENT)).isCloseTo(-3.01, within(0.01));
        assertThat(d.plan().ramps("L2")).last().extracting(MixPlan.Ramp::start).isEqualTo(d.barLine(8));
    }

    @Test
    void layerChangeAcrossTheLoopSeam() {
        MusicDirector d = new MusicDirector(data, 1, 5, "FREE");
        long at = 5 * d.loopSamples() + d.barLine(31) + 1;
        d.setProfile("FOCUS", at);
        MixPlan.Ramp r = d.plan().ramps("L3").get(0);
        assertThat(r.start()).isEqualTo(6 * 4_006_957L);
        assertThat(r.end()).isEqualTo(6 * 4_006_957L + 125_217L);
    }

    @Test
    void worldStateRaiseWaitsForThePhraseAndAnnouncesItself() {
        MusicDirector d = new MusicDirector(data, 1, 2, "FREE");
        long at = d.barLine(1) + 5;
        d.setWorldState(3, at);
        MixPlan.Cue cue = d.plan().cues().get(0);
        assertThat(cue.id()).isEqualTo("worldstate");
        assertThat(cue.start() - at).isBetween(0L, d.beatLine(1));
        assertThat(d.plan().ramps("music").get(1).start()).isEqualTo(cue.start() + 240_000L);
        MixPlan.Ramp in = d.plan().ramps("L2").get(0);
        assertThat(in.start()).isEqualTo(d.barLine(MusicDirector.PHRASE_BARS));
        assertThat(in.end()).isEqualTo(d.barLine(MusicDirector.PHRASE_BARS + 2));
        d.setWorldState(3, d.barLine(9));
        assertThat(d.plan().cues()).hasSize(1);
        d.setWorldState(1, d.barLine(9) + 1);
        assertThat(d.plan().ramps("L1")).last().satisfies(r -> {
            assertThat(r.start()).isEqualTo(d.barLine(10));
            assertThat(r.end()).isEqualTo(d.barLine(11));
        });
    }

    @Test
    void stingerOnTheNextBeatWithMusicDuck() {
        MusicDirector d = new MusicDirector(data, 1, 5, "FREE");
        long at = 3 * d.loopSamples() + d.beatLine(7) + 1;
        long start = d.stinger("correct", at);
        assertThat(start).isEqualTo(3 * d.loopSamples() + d.beatLine(8));
        assertThat(start - at).isLessThanOrEqualTo(d.beatLine(1));
        long len = data.stingerSamples("correct");
        List<MixPlan.Ramp> music = d.plan().ramps("music");
        assertThat(music.get(0).toDb()).isEqualTo(-4);
        assertThat(music.get(0).length()).isEqualTo(d.ms(150));
        assertThat(music.get(1).start()).isEqualTo(start + len);
        assertThat(music.get(1).length()).isEqualTo(d.ms(600));
        assertThat(d.plan().gainDb("music", start + d.ms(200), 0)).isEqualTo(-4);
        assertThat(d.plan().gainDb("music", start + len + d.ms(700), 0)).isZero();
        assertThat(d.nextBeat(d.beatLine(8))).isEqualTo(d.beatLine(8));
    }

    @Test
    void equalPowerCrossfadeKeepsThePowerSum() {
        MixPlan.Ramp out = new MixPlan.Ramp("L0", 0, 1000, 0, MusicDirector.SILENT, MixPlan.Curve.EQUAL_POWER);
        MixPlan.Ramp in = new MixPlan.Ramp("L1", 0, 1000, MusicDirector.SILENT, 0, MixPlan.Curve.EQUAL_POWER);
        for (int i = 0; i <= 10; i++) {
            double t = i / 10.0;
            double pOut = Math.pow(10, out.gainAt(t) / 10);
            double pIn = Math.pow(10, in.gainAt(t) / 10);
            assertThat(pOut + pIn).as("t=%s", t).isCloseTo(1.0, within(1e-6));
        }
        assertThat(in.gainAt(0)).isEqualTo(MusicDirector.SILENT);
        assertThat(in.gainAt(1)).isCloseTo(0, within(1e-12));
        assertThat(new MixPlan.Ramp("L3", 0, 10, 0, -6, MixPlan.Curve.EQUAL_POWER).gainAt(1)).isCloseTo(-6, within(1e-9));
        assertThat(new MixPlan.Ramp("music", 0, 10, 0, -4).gainAt(0.5)).isEqualTo(-2);
    }

    @Test
    void overlappingStingersKeepTheDuckUntilTheLastEnds() {
        MusicDirector d = new MusicDirector(data, 1, 5, "FREE");
        long first = d.stinger("mastery", 0);
        long second = d.stinger("correct", d.beatLine(2));
        long firstEnd = first + data.stingerSamples("mastery");
        long secondEnd = second + data.stingerSamples("correct");
        assertThat(secondEnd).isLessThan(firstEnd);
        assertThat(d.plan().cues()).hasSize(2);
        for (long s = d.ms(150); s < firstEnd; s += 1000) {
            assertThat(d.plan().gainDb("music", s, 0)).as("sample %d", s).isEqualTo(MusicDirector.STINGER_DUCK);
        }
        assertThat(d.plan().gainDb("music", firstEnd + d.ms(600), 0)).isZero();
        assertThat(d.plan().ramps("music")).filteredOn(r -> r.toDb() == 0).hasSize(1);

        long third = d.stinger("streak", firstEnd + d.ms(300));
        assertThat(d.plan().ramps("music")).filteredOn(r -> r.toDb() == 0).hasSize(1);
        double atThird = d.plan().gainDb("music", third, 0);
        assertThat(atThird).isBetween(-4.0, 0.0);
        assertThat(d.plan().gainDb("music", third + d.ms(150), 0)).isEqualTo(MusicDirector.STINGER_DUCK);
        long thirdEnd = third + data.stingerSamples("streak");
        assertThat(d.plan().gainDb("music", thirdEnd - 1, 0)).isEqualTo(MusicDirector.STINGER_DUCK);
        assertThat(d.plan().gainDb("music", thirdEnd + d.ms(600), 0)).isZero();
        for (long s = firstEnd; s < third; s += 500) {
            double g = d.plan().gainDb("music", s, 0);
            assertThat(g).isBetween(-4.0, atThird + 1e-9);
        }
        d.stinger("correct", thirdEnd + d.ms(5000));
        assertThat(d.plan().ramps("music")).filteredOn(r -> r.toDb() == 0).hasSize(2);
    }

    @Test
    void decisionDuck() {
        MusicDirector d = new MusicDirector(data, 1, 5, "FREE");
        d.decisionOpened(1000);
        d.decisionOpened(2000);
        assertThat(d.decisionOpen()).isTrue();
        d.decisionClosed(50_000);
        d.decisionClosed(60_000);
        assertThat(d.decisionOpen()).isFalse();
        for (String l : List.of("L2", "L4")) {
            List<MixPlan.Ramp> r = d.plan().ramps(l);
            assertThat(r).hasSize(2);
            assertThat(r.get(0).toDb() - r.get(0).fromDb()).isEqualTo(-6);
            assertThat(r.get(0).length()).isEqualTo(d.ms(400));
            assertThat(r.get(1).toDb()).isZero();
            assertThat(r.get(1).length()).isEqualTo(d.ms(600));
            assertThat(r.get(0).end()).isEqualTo(1000 + d.ms(400));
        }
        assertThat(d.plan().ramps("L0")).isEmpty();
        assertThat(d.plan().ramps()).hasSize(4);
    }

    @Test
    void retargetDuringAnOpenDecisionKeepsTheDuck() {
        MusicDirector d = new MusicDirector(data, 1, 4, "FREE");
        d.decisionOpened(1000);
        assertThat(d.gain(2)).isEqualTo(-6);
        d.setProfile("PRACTICE", 2000);
        assertThat(d.plan().ramps("L2")).hasSize(1);
        assertThat(d.gain(2)).isEqualTo(-6);
        d.setWorldState(5, 3000);
        MixPlan.Ramp l4in = d.plan().ramps("L4").get(0);
        assertThat(l4in.fromDb()).isEqualTo(MusicDirector.SILENT);
        assertThat(l4in.toDb()).isEqualTo(-6);
        long after = l4in.end() + 1;
        assertThat(d.plan().gainDb("L2", after, 0)).isEqualTo(-6);
        d.decisionClosed(after);
        for (String l : List.of("L2", "L4")) {
            MixPlan.Ramp close = d.plan().ramps(l).get(d.plan().ramps(l).size() - 1);
            assertThat(close.fromDb()).as(l).isEqualTo(-6);
            assertThat(close.toDb()).as(l).isZero();
            assertThat(close.start()).isEqualTo(after);
            assertThat(d.plan().gainDb(l, after, 0)).as(l).isEqualTo(-6);
            assertThat(d.plan().gainDb(l, after + d.ms(600), 0)).as(l).isZero();
        }
        d.decisionOpened(after + d.ms(1000));
        d.setProfile("FOCUS", after + d.ms(1100));
        d.decisionClosed(after + d.ms(5000));
        assertThat(d.gain(2)).isEqualTo(MusicDirector.SILENT);
        assertThat(d.plan().ramps("L2")).last().extracting(MixPlan.Ramp::toDb).isEqualTo(MusicDirector.SILENT);
    }

    @Test
    void compoundMetreBarIsTwoDottedQuarters() {
        MusicDirector d = new MusicDirector(data, 5, 5, "FREE");
        assertThat(d.beatLine(1)).isEqualTo(60_000);
        assertThat(d.barLine(1)).isEqualTo(120_000);
        assertThat(d.loopSamples()).isEqualTo(3_840_000);
        d.setProfile("FOCUS", 120_000 + 1);
        assertThat(d.plan().ramps("L3").get(0).start()).isEqualTo(240_000);
        assertThat(d.plan().ramps("L3").get(0).length()).isEqualTo(120_000);
    }

    @Test
    void thirtyTwoBarsMakeTheLoopOfEveryTheme() {
        for (MusicData.Theme t : data.themes()) {
            assertThat(32 * t.barSeconds()).as("sector %d", t.sector()).isCloseTo(t.loopSeconds(), within(0.05));
        }
    }

    @Test
    void tempoAndMetreMatchTheSynthesis() throws IOException {
        String py = Files.readString(Path.of("../tools/audio/music.py"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("(\\d+): dict\\(name='[^']*', root=\\d+, mode='\\w+', bpm=(\\d+), meter=\\((\\d+), (\\d+)\\)").matcher(py);
        int found = 0;
        while (m.find()) {
            MusicData.Theme t = data.theme(Integer.parseInt(m.group(1)));
            int beats = Integer.parseInt(m.group(3));
            double beatQuarters = Integer.parseInt(m.group(4)) == 3 ? 1.5 : 1.0;
            double barSeconds = 60.0 / Integer.parseInt(m.group(2)) * beatQuarters * beats;
            assertThat(t.bpm()).isEqualTo(Integer.parseInt(m.group(2)));
            assertThat(t.beatsPerBar()).isEqualTo(beats);
            assertThat(t.beatQuarters()).isEqualTo(beatQuarters);
            assertThat(t.barSeconds()).isCloseTo(barSeconds, within(1e-9));
            found++;
        }
        assertThat(found).isEqualTo(9);
    }

    @Test
    void menuThemeMatchesTheSynthesisAndDrivesTheDirector() throws IOException {
        MusicData.Theme menu = data.menuTheme();
        assertThat(menu.sector()).isZero();
        assertThat(menu.bpm()).isEqualTo(76);
        assertThat(menu.meter()).isEqualTo("4/4");
        assertThat(menu.beatsPerBar()).isEqualTo(4);
        assertThat(menu.beatQuarters()).isEqualTo(1.0);
        assertThat(menu.loopBars()).isEqualTo(16);
        assertThat(menu.loopSamples()).isEqualTo(Math.round(menu.barSeconds() * menu.loopBars() * data.sampleRate()));
        assertThat(16 * menu.barSeconds()).isCloseTo(menu.loopSeconds(), within(0.05));

        String py = Files.readString(Path.of("../tools/audio/music.py"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("MENU_MUSIC = dict\\(name='[^']*', root=\\d+, mode='(\\w+)', bpm=(\\d+), meter=\\((\\d+), (\\d+)\\)").matcher(py);
        assertThat(m.find()).isTrue();
        assertThat(menu.bpm()).isEqualTo(Integer.parseInt(m.group(2)));
        assertThat(menu.beatsPerBar()).isEqualTo(Integer.parseInt(m.group(3)));
        assertThat(menu.beatQuarters()).isEqualTo(Integer.parseInt(m.group(4)) == 3 ? 1.5 : 1.0);

        MusicDirector d = new MusicDirector(data, menu, 5, "FREE");
        assertThat(d.loopSamples()).isEqualTo(2_425_263L);
        assertThat(d.beatLine(1)).isEqualTo(Math.round(60.0 / 76 * 48_000));
        assertThat(d.barLine(1)).isEqualTo(Math.round(60.0 / 76 * 4 * 48_000));
        assertThat(d.barLine(16)).isEqualTo(2_425_263L);
        long at = d.beatLine(7) + 1;
        assertThat(d.stinger("correct", at)).isEqualTo(d.beatLine(8));

        String prov = Files.readString(Path.of("../assets/audio/provenance.json"), StandardCharsets.UTF_8);
        assertThat(renderedSamples(prov, "mus_menu")).isEqualTo(menu.loopSamples());
    }
}
