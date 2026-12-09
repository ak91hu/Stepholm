CodeWorld
Algoritmusok – kézbe véve
Végrehajtható specifikáció Claude Code-hoz – v3.4
Tananyag: egyetemi algoritmus-tematika, 47 téma (T01–T47); alapmű: Cormen–Leiserson–Rivest–Stein: Új algoritmusok (Scolar, 2003).
Változat: v3.4 — végleges specifikáció (2026. december 8.). Célplatform: böngésző és Android; magyar és angol felület; fotorealisztikus, előre renderelt 2.5D és felület; saját szintézisű adaptív zene és hang; végtelen, adaptív tanulás; Feladatműhely kétrészes algoritmikus feladatokhoz.
Stack: Java 25 (bytecode 17) · libGDX 1.14.2 · gdx-teavm 1.6.2 · AGP 9.5.1 · LWJGL 3.4.3 · Gradle 9.9.1 · JUnit 6.1.3 · ArchUnit 1.5.1 · JaCoCo 0.8.15 · Blender 5.0.1 (bpy)
Bemenet a Claude Code-nak: kizárólag ez a fájl. A benne lévő 69 fájl (vezérlés, agentek, build, Sprint 1 story-k) SHA-256-tal ellenőrzötten bontható ki.
Kelt: 2026. december 8.
Tartalom
Indítás egy lépésben
0. Indítási protokoll (a Claude Code-nak)
1. Mi változott az előző tervhez képest
1A. A v3.4 végleges specifikáció
2. Tananyag-lefedettség
3. Játékterv: végtelen, adaptív tanulás
4. Architektúra
5. Minőségbiztosítás
6. Technológia és verziók
7. Agentek és munkafolyamat
8. Hangeffektek
8A. Zene, diegetikus hang, ambiens (v3.3)
9. Vizuális nyelv: fotorealisztikus, előre renderelt 2.5D
10. Sprint-terv
11. Kockázatok és ellenőrzési állapot
12. Tanítási terv témánként
13. Fotorealisztikus pipeline és világállapotok
A. függelék – Beágyazott szöveges fájlok
B. függelék – Bináris fájl (base64)
C. függelék – Eljárásnevek

# Indítás egy lépésben
Ez a dokumentum az egyetlen bemenet. Minden más – a Claude Code vezérlőfájljai, az agentek, a Gradle-build, a Sprint 1 story-jai – benne van, és a Claude Code maga bontja ki belőle, ellenőrzőösszeggel.

### Előfeltételek a gépen
JDK 17 vagy újabb (a Gradle futtatásához; a 25-ös toolchaint a build magától letölti).
git 2.28+, Claude Code (Windows alatt Git Bash-sel), hálózat a Maven Centralhoz és a services.gradle.org-hoz.
Grafikus kijelző ajánlott (a képernyőképes ellenőrzéshez); nélküle a gate -PskipVisual=true kapcsolóval fut.
Android SDK (cmdline-tools, platform 36; ANDROID_HOME) az Android-buildhez; nélküle az Android-story BLOCKED, a gate -PskipAndroid=true kapcsolóval fut.
Python 3.11 és pip install bpy==5.0.1 (fej nélküli Blender) a fotorealisztikus asset-pipeline-hoz; a betűtípusok (Anton, Inter — SIL OFL) a tools/art/fonts/ mappába kerülnek (az S1-15 tölti le).

### Sprint 1 indítása
Hozz létre egy üres mappát, és másold bele ezt a fájlt CodeWorld_Spec.docx néven.
A mappában indítsd el: claude
Írd be ezt az egy sort (a /goal után a teljes feltétel egy sorban):
/goal Olvasd el a munkakönyvtárban lévő CodeWorld_Spec.docx fájlt (a Read eszköz nem nyitja meg: Bash-sel alakítsd szöveggé), hajtsd végre a 0. fejezet indítási protokollját, majd a CLAUDE.md sprint-protokollja szerint teljesítsd a Sprint 1-et. A cél teljesült, ha a main ágon a transcriptben látszik, hogy a ./gradlew sprintGate -Psprint=1 utolsó futása kiírta: SPRINT GATE PASSED: S1, utána a git status --porcelain kimenete üres, és a git tag --list sprint-1 kimenete: sprint-1. Ha a környezet miatt ez lehetetlen, rögzítsd a pontos hibát a BLOCKED.md-ben, és állj meg.

A /goal egy teljesítési feltételt rögzít: minden kör végén egy külön kiértékelő modell eldönti a transcript alapján, teljesült-e. Ha nem, Claude folytatja – addig, amíg a sprint-gate zöld, a munka commitolva és felcímkézve van. Nem kell közben jóváhagynod semmit, ha az engedélyezési mód "auto" (interaktív sessionben ez az alapértelmezés; ha nem, Shift+Tab-bal válts rá).

### Felügyelet nélkül (headless)
claude -p --permission-mode auto "/goal <a fenti feltétel szövege>"

### Későbbi sprintek (N = 2…8)
Ugyanabban a mappában, új sessionben, N helyére a sprint számát írva:
/goal A munkakönyvtár a CodeWorld projekt. A CLAUDE.md sprint-protokollja szerint teljesítsd a Sprint N-et; a backlogot a docs/spec/spec.md 10. fejezetéből tervezd meg. A cél teljesült, ha a main ágon a transcriptben látszik, hogy a ./gradlew sprintGate -Psprint=N utolsó futása kiírta: SPRINT GATE PASSED: SN, utána a git status --porcelain kimenete üres, és a git tag --list sprint-N kimenete: sprint-N. Ha a környezet miatt ez lehetetlen, rögzítsd a pontos hibát a BLOCKED.md-ben, és állj meg.

### Megszakadt munka folytatása
Ugyanazt a /goal sort add ki újra (vagy claude --continue). A protokoll idempotens: a SPRINT_STATUS.md és a git-történet alapján onnan folytatja, ahol abbamaradt.
Időigény: egy sprint több órás, nagy tokenfelhasználású munka. Érdemes külön gépi felhasználóval vagy konténerben futtatni; a .claude/settings.json a push-t, a history-átírást és a git clean-t tiltja.

# 0. Indítási protokoll (a Claude Code-nak)
Ezt a fejezetet a Claude Code hajtja végre. Ember számára elég a fenti "Indítás egy lépésben" rész.
Olvasás. Ha ezt olvasod, a docx-et már szöveggé alakítottad. Az alábbi lépésekben minden fájl byte-pontosan, a docx XML-jéből kerül ki – nem a szöveges kivonatból.
Folytatás-ellenőrzés. Ha a munkakönyvtárban már van .git könyvtár és SPRINT_STATUS.md: ez folytatás. Ugorj a 8. lépésre.
Előfeltételek. Futtasd: java -version (17+ kell) és git --version (2.28+). Hiány esetén írd a pontos kimenetet a BLOCKED.md-be, és állj meg.
Kinyerő átírása. Hozd létre a tools/DocxExtract.java fájlt az alábbi listából. A szöveggé alakításkor a behúzás és a többszörös szóköz elveszhet – Java-ban ez nem számít, de a kódot pontosan írd át. Ha nem fordul, javítsd: a 5. lépés úgyis a kanonikus változattal írja felül.
Kibontás. java tools/DocxExtract.java CodeWorld_Spec.docx . – minden sor [OK] legyen, a végén Files OK: 69, failed: 0. SHA-256 eltérés = sérült docx: írd a BLOCKED.md-be, és állj meg.
Spec áthelyezése. mkdir -p docs/spec && mv CodeWorld_Spec.docx docs/spec/, majd java tools/DocxExtract.java docs/spec/CodeWorld_Spec.docx . --verify-only --text docs/spec/spec.md. Innentől a spec szövegét a docs/spec/spec.md-ből olvasd (a Read eszközzel).
Git. chmod +x gradlew; git init -b main; ha nincs globális git-identitás: git config user.name "CodeWorld Dev" és git config user.email "dev@codeworld.local"; git add -A; git commit -m "chore: bootstrap from CodeWorld_Spec.docx"; git switch -c sprint/1.
Munka. Olvasd el a CLAUDE.md-t, és kövesd a "Sprint-protokoll" részt a SPRINT_STATUS.md első nem DONE storyjától. A subagentek (.claude/agents/) a kibontás után másodperceken belül elérhetők; ha mégsem, add át a feladatot egy általános subagentnek az agent-fájl tartalmával.

## A kinyerő forráskódja
A jelölősorok formátuma: @@@BEGIN FILE path=<relatív út> sha256=<hex> encoding=<text|base64> [eol=<lf|crlf>] mode=<644|755> … @@@END FILE. Szöveges fájlnál minden bekezdés egy sor; a kinyerő a sorokat a megadott sorvéggel fűzi össze, és az utolsó sor után is sorvéget tesz.
tools/DocxExtract.java  (7731 bájt)
@@@BEGIN FILE path=tools/DocxExtract.java sha256=8abc2fb845af84b126f07d6d23c437760548d58bfc86073b9e92ba0e35f7ae28 encoding=text eol=lf mode=644
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;

public final class DocxExtract {

    private static final String W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    private static final String BEGIN = "@@@BEGIN FILE ";
    private static final String END = "@@@END FILE";

    record Para(String style, String text, boolean inTable, boolean rowEnd) {}

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: java DocxExtract.java <spec.docx> <outDir> [--verify-only] [--text <file>]");
            System.exit(2);
        }
        Path docx = Path.of(args[0]);
        Path out = Path.of(args[1]).toAbsolutePath().normalize();
        boolean verifyOnly = List.of(args).contains("--verify-only");
        int t = List.of(args).indexOf("--text");
        List<Para> paras = readParagraphs(docx);
        if (t >= 0) {
            writeText(paras, Path.of(args[t + 1]));
        }
        int ok = 0;
        int bad = 0;
        for (int i = 0; i < paras.size(); i++) {
            String line = paras.get(i).text();
            if (!line.startsWith(BEGIN)) {
                continue;
            }
            Map<String, String> attr = parseAttributes(line.substring(BEGIN.length()));
            List<String> body = new ArrayList<>();
            int j = i + 1;
            while (j < paras.size() && !paras.get(j).text().equals(END)) {
                body.add(paras.get(j).text());
                j++;
            }
            if (j == paras.size()) {
                throw new IllegalStateException("Missing " + END + " for " + attr.get("path"));
            }
            i = j;
            byte[] bytes = materialize(body, attr);
            String path = attr.get("path");
            String actual = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            if (!actual.equals(attr.get("sha256"))) {
                System.out.println("[FAIL] " + path + " sha256 mismatch: expected " + attr.get("sha256") + " got " + actual);
                bad++;
                continue;
            }
            Path target = out.resolve(path).normalize();
            if (!target.startsWith(out) || Path.of(path).isAbsolute()) {
                throw new SecurityException("Path escapes output directory: " + path);
            }
            if (!verifyOnly) {
                Files.createDirectories(target.getParent());
                Files.write(target, bytes);
                if ("755".equals(attr.getOrDefault("mode", "644"))) {
                    target.toFile().setExecutable(true, false);
                }
            }
            System.out.println("[OK]   " + path + " (" + bytes.length + " bytes)");
            ok++;
        }
        System.out.println("Files OK: " + ok + ", failed: " + bad);
        System.exit(bad == 0 && ok > 0 ? 0 : 1);
    }

    static byte[] materialize(List<String> body, Map<String, String> attr) {
        if ("base64".equals(attr.get("encoding"))) {
            return Base64.getDecoder().decode(String.join("", body).replaceAll("\\s", ""));
        }
        String eol = "crlf".equals(attr.get("eol")) ? "\r\n" : "\n";
        StringBuilder sb = new StringBuilder();
        for (String line : body) {
            sb.append(line).append(eol);
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    static Map<String, String> parseAttributes(String s) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String token : s.trim().split("\\s+")) {
            int eq = token.indexOf('=');
            map.put(token.substring(0, eq), token.substring(eq + 1));
        }
        return map;
    }

    static List<Para> readParagraphs(Path docx) throws Exception {
        List<Para> result = new ArrayList<>();
        try (ZipFile zip = new ZipFile(docx.toFile());
             InputStream in = zip.getInputStream(zip.getEntry("word/document.xml"))) {
            XMLInputFactory factory = XMLInputFactory.newInstance();
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
            XMLStreamReader r = factory.createXMLStreamReader(in);
            StringBuilder text = null;
            String style = "";
            int tableDepth = 0;
            boolean inText = false;
            boolean skip = false;
            while (r.hasNext()) {
                int ev = r.next();
                if (ev == XMLStreamConstants.START_ELEMENT && W.equals(r.getNamespaceURI())) {
                    switch (r.getLocalName()) {
                        case "tbl" -> tableDepth++;
                        case "p" -> { text = new StringBuilder(); style = ""; }
                        case "pStyle" -> style = r.getAttributeValue(W, "val");
                        case "t" -> inText = !skip;
                        case "tab" -> { if (text != null && !skip) text.append('\t'); }
                        case "br", "cr" -> { if (text != null && !skip) text.append('\n'); }
                        case "noBreakHyphen" -> { if (text != null) text.append('-'); }
                        case "del" -> skip = true;
                        default -> { }
                    }
                } else if (ev == XMLStreamConstants.CHARACTERS && inText && text != null) {
                    text.append(r.getText());
                } else if (ev == XMLStreamConstants.END_ELEMENT && W.equals(r.getNamespaceURI())) {
                    switch (r.getLocalName()) {
                        case "t" -> inText = false;
                        case "del" -> skip = false;
                        case "p" -> { result.add(new Para(style, text.toString(), tableDepth > 0, false)); text = null; }
                        case "tc" -> result.add(new Para("", "\u0000CELL", true, false));
                        case "tr" -> result.add(new Para("", "\u0000ROW", true, true));
                        case "tbl" -> tableDepth--;
                        default -> { }
                    }
                }
            }
        }
        return result;
    }

    static void writeText(List<Para> paras, Path file) throws Exception {
        StringBuilder sb = new StringBuilder();
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        for (Para p : paras) {
            if (p.inTable()) {
                switch (p.text()) {
                    case "\u0000CELL" -> { cells.add(cell.toString().trim()); cell.setLength(0); }
                    case "\u0000ROW" -> { sb.append("| ").append(String.join(" | ", cells)).append(" |\n"); cells.clear(); }
                    default -> cell.append(cell.isEmpty() ? "" : " / ").append(p.text());
                }
                continue;
            }
            String prefix = switch (p.style() == null ? "" : p.style()) {
                case "Heading1" -> "\n# ";
                case "Heading2" -> "\n## ";
                case "Heading3" -> "\n### ";
                default -> "";
            };
            sb.append(prefix).append(p.text()).append('\n');
        }
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        System.out.println("Text written: " + file);
    }
}
@@@END FILE

# 1. Mi változott az előző tervhez képest
Az előző három dokumentum (koncepció, agent-spec, master spec + bootstrap.sh) átvizsgálásakor az alábbi hibák és hiányok derültek ki. Mindegyikre van javítás ebben a specben.
| Terület | Probléma az előző tervben | Javítás most |
| Tananyag | A tematika PDF-et a terv nem dolgozta fel. Benne volt a buborékrendezés, gráfbejárás, optimális BST, utazó ügynök – egyik sincs a tematikában. Kimaradt a beszúró rendezés, a kiválasztás átlagosan lineáris időben, a mediánok és rendezett minták, a közvetlen címzés, a mutatók tömbös ábrázolása, a gyökeres fák ábrázolása, a megelőző/rákövetkező, a rendezett-minta-fa és az elsőbbségi sor. | A tematika 47 témára bontva (T01–T47), betűre a tematika szóhasználatával; nyomon követési mátrix (2. fejezet), és a sprint-gate gépileg ellenőrzi a lefedettséget. |
| Játékmenet | A játékos algoritmust választott és nézte az animációt: ez vizualizáló, nem játék. | A játékos maga hajtja végre a lépéseket (Jóslás, Végrehajtás); ez pontosan a vizsga 15 pontos gyakorlati részének formája. |
| Motor | Szinkron, statikus EventBus: az egész rendezés egy frame alatt lefutott, az animáció szétesett; a dispose()-beli EventBus.clear() minden feliratkozót törölt. | Trace-modell: az algoritmus rögzített lépéslistát ad, a megjelenítés ezt játssza le; nincs globális állapot. |
| Build | Gradle 9-ben megszűnt sourceCompatibility; hiányzó junit-platform-launcher; a megszűnt oss.sonatype snapshot-repó; nem létező gradle/wrapper könyvtárba írás; hibás wrapper-letöltés. | Gradle 9.9.1, version catalog, toolchain; a build-szkriptek konfigurációja Gradle 8.14-en --warning-mode=fail mellett tisztán lefut (az eltávolított API-k figyelmeztetést adnának). |
| Minőségkapu | A qa_check.sh set -e mellett ((PASS++))-t használt, ami az első sikeres ellenőrzésnél kiléptette a szkriptet; az architektúraszabályt grep vizsgálta. | Modulhatár fordítási szinten (a core-nak nincs libGDX-függősége), ArchUnit-tesztek, JaCoCo-küszöb, CurriculumGate, egyetlen sprintGate parancs. |
| Agentek | Az agentek csak prózában léteztek; a .claude/agents/*.md fájlok nem készültek el; a terv nem létező claude --sprint parancsra épült, és elavult modellneveket használt. | Öt valódi subagent-fájl frontmatterrel, eszközkorlátozással; modell: inherit vagy alias. |
| Autonómia | Nem volt mechanizmus arra, hogy a CLI "addig dolgozzon, amíg kész". | /goal gépileg ellenőrizhető feltétellel (gate-kimenet, tiszta git, tag); újraindítható állapot a SPRINT_STATUS.md-ben. |
| Egyetlen fájl | A bootstrap.sh is kellett; a docx kódblokkjai egyetlen bekezdésbe olvadtak, így fájl nem volt kinyerhető belőlük. | Csak a docx kell. Soronkénti bekezdések, SHA-256-tal ellenőrzött kinyerő; a kinyerést ezen a dokumentumon próbáltuk ki. |
| Assetek | Kitalált Kenney-fájlnevek (pl. digital17.ogg) és csomagok; a Kenney-letöltés adományoldalon át megy, az agent nem tudja automatizálni. | Procedurális grafika, kódból szintetizált, determinisztikus hangok (26 db, receptjük a 8. fejezetben); nincs licenc- és letöltési függőség. |
| Verziók | libGDX 1.14.0, Java 21, JUnit 5.11, Gradle 9.2. | libGDX 1.14.2, Java 25 LTS + LWJGL 3.4.3, JUnit 6.1.3, Gradle 9.9.1 (6. fejezet). |
| Magyar UI | Az ő/ű megjelenítése nem volt kezelve. | Külön story, teszttel (S1-09). |

# 1A. A v3.4 végleges specifikáció
Ez a docx a CodeWorld v3.4 végleges specifikációja a Claude Code számára. Tartalmazza a kétnyelvű (magyar és angol) felületet, a Feladatműhelyt, a webes és androidos célplatformot, a fotorealisztikus, előre renderelt képi világot és felületet a minőségi kapuikkal, a saját szintézisű adaptív zenét és hangvilágot a hangkapuval, a végtelen, adaptív tanulási modellt, a témánkénti tanítási tervet és a magyar kiadás eljárásneveit. A mellé kiadott PDF (CodeWorld_Specifikacio_v3_4.pdf) ugyanezt képernyőtervekkel, renderekkel és mért hangábrákkal mutatja, a hangreferencia-csomag (CodeWorld_hangreferencia_v3_3.zip, a v3.4-ben változatlan) meghallgatható; a fejlesztéshez egyik sem kell, minden döntés itt is szerepel.
Az alábbi táblázat a v2-höz képesti változásokat sorolja fel; mindegyik át van vezetve a megfelelő fejezetben és a beágyazott fájlokban.
| # | Terület | Változás (hol a docx-ben) |
| 1 | Célplatform, agentek | Web + Android; asztali csak fejlesztés. Új agentek: platform-engineer, art-pipeline (A. függelék, 7. fejezet). |
| 2 | Modulok | Új: web, android, tools/art; a core és a gdx bytecode-szintje 17 (4.6, CLAUDE.md). |
| 3 | Verziók | libGDX 1.14.2, gdx-teavm 1.6.2 Gradle-plugin, AGP 9.5.1, compileSdk/targetSdk 36, minSdk 26, Blender 5.0.1 (6. fejezet, libs.versions.toml). |
| 4 | Grafika | Procedurális rajzolás helyett fotorealisztikus, előre renderelt 2.5D: plate + slot-sprite-ok + LayeredCompositor, asset-manifest, fotoreál kapu, világállapotok (9. és 13. fejezet). |
| 5 | UI | Komponensek, design-tokenek, a 21 képernyő (S01–S21) és az elrendezési osztályok (9.5–9.7). |
| 6 | Játékterv | Hat végtelen mód, hatfokú didaktikai lépcső, tudásszint 0–5, adaptív motor, felejtés, hibás algoritmus-modellek, korlátok (3. fejezet). |
| 7 | Tartalom | Témánkénti TaskGenerator és BuggyModel-ek; tanítási terv mind a 47 témára (4.7, 12. fejezet). |
| 8 | Tanulói modell | SkillState, ItemMemory, TopicMastery, WorldState; mentési séma 4 migrációval (4.8). |
| 9 | Minőség | Generátor-tulajdonságtesztek, adaptív szimuláció, szakmai átvétel, gamifikációs korlátok tesztje, referencia-eszközök (5.6–5.8). |
| 10 | Sprintek | Párhuzamos P/A/D sávok sprintenként; Sprint 1 új story-jai: S1-13…S1-16 (10. fejezet, A. függelék). |
| 11 | T26 mechanika | TRANSPLANT helyett a tankönyv 2. kiadásának törlése (Fából-törlés: a rákövetkező kulcsának átmásolása). |
| 12 | Terminológia | Felületi eljárásnevek a magyar kiadás szerint, kódazonosítók a CLRS szerint (C. függelék, i18n/terms_hu.properties). |
| 13 | Hang (v3.3) | Saját szintézisű, 5 rétegű adaptív zene szektoronként, zenei jelzések, diegetikus hangok, ambiensek; forráspolitika, hangkapu, lejátszó-motorok (8A. fejezet, tools/audio, S1-18, audio-designer agent). |
| 14 | Fotoreál UI (v3.3) | A kezelőszervek renderelt tárgyak; UI-anyagkészlet, UI-kapu, NinePatch-skin (9.4, tools/art/ui_kit.py, S1-19). |
| 15 | Semleges azonosítás (v3.3) | Tárgy-, kód-, félév- és intézménynév sehol; hash-alapú forbiddenTerms kapu (5.9, tools/ci, S1-17). |
| 16 | Kétnyelvűség (v3.4) | Magyar és brit angol felület, egyenrangúan; codeworld.i18n (Msg, Numerals), nyelvhelyességi kapuk, mintapárok (3.11, S1-20). |
| 17 | Feladatműhely (v3.4) | Felkészítés kétrészes algoritmikus feladatokra: saját feladatok, K01–K12 kiegészítő technikák, Saját kód mód, Téli sorozat (3.12, F-sáv, puzzle-designer agent, forbiddenBrands kapu). |
Fejezetsorrend a v2-höz képest: a 3. és a 9. fejezet teljesen új; a 4., 5., 6. és 10. fejezet kiegészült; új a 8A. fejezet (Zene, diegetikus hang, ambiens), a 12. fejezet (Tanítási terv témánként), a 13. fejezet (Fotorealisztikus pipeline és világállapotok) és a C. függelék (Eljárásnevek).

# 2. Tananyag-lefedettség
Forrás: egyetemi algoritmus-tematika (47 téma); kötelező irodalom: Cormen–Leiserson–Rivest–Stein: Új algoritmusok (Scolar, 2003). A vizsga elméleti tesztkérdésekből (5 pont) és gyakorlati feladatokból (15 pont) áll; értékelés: 0–9: 1, 10–12: 2, 13–15: 3, 16–18: 4, 19–20: 5.
A tematika minden mondata egy vagy több témára bomlik. A Topic enum huTitle mezője betűre egyezik a táblázat "Téma" oszlopával; a sector a szektorszám, a plannedSprint a sprint.

## Lefedettségi szintek
| Szint | Jelentés | Gépi bizonyíték (CurriculumGate) |
| NONE | Még nincs a játékban. | – |
| ENGINE | Az algoritmus trace-szel megvalósítva, tesztelve. | Az algoritmus-osztály betölthető; a tesztosztályok JUnit XML-je: tests > 0, failures = 0, errors = 0. |
| PLAYABLE | ENGINE + legalább 3 szint, Megfigyelés és Jóslás módban játszható. | Mint fent + a levelIds a LevelCatalog-ban léteznek. |
| COMPLETE | PLAYABLE + Végrehajtás mód (ha a témának van végrehajtható algoritmusa) + legalább 3 kvízkérdés. | Mint fent + a kvízbank témánkénti darabszáma ≥ 3. |

## Nyomon követési mátrix
| ID | Téma | Szektor | Sprint | Fő játékmechanika |
| T01 | Algoritmusok hatékonysága | Rendezőpályaudvar | 2 | Lépésszámláló minden szinten; "mérés vs. elmélet" grafikon |
| T02 | Aszimptotikus függvényosztályok | Rendezőpályaudvar | 2 | Növekedési verseny: függvények rendezése, O/Θ/Ω állítások |
| T03 | Beszúró rendezés | Rendezőpályaudvar | 1 | Kulcs helyének jóslása, eltolások végrehajtása |
| T04 | Összefésülő rendezés | Rendezőpályaudvar | 2 | Összefésülés lépésenként, rekurziós fa |
| T05 | Kupacrendezés | Rendezőpályaudvar | 2 | MAX-HEAPIFY cseréi tömb- és fanézetben |
| T06 | Gyorsrendezés | Rendezőpályaudvar | 2 | PARTITION határainak mozgatása, pivot |
| T07 | Leszámláló rendezés | Rendezőpályaudvar | 2 | C tömb kitöltése, stabil visszaírás |
| T08 | Számjegyes rendezés | Rendezőpályaudvar | 2 | Helyiértékenkénti stabil menetek |
| T09 | Edényrendezés | Rendezőpályaudvar | 2 | Elemek edénybe dobása, edényen belüli rendezés |
| T10 | Elsőbbségi sorok megvalósítása kupacokkal | Diszpécserközpont | 3 | Beérkező hívások: beszúrás, maximum kivétele, kulcsnövelés |
| T11 | Mediánok és rendezett minták | Diszpécserközpont | 3 | Minimum és maximum egyszerre, párokban összehasonlítva |
| T12 | Kiválasztás átlagosan lineáris időben | Diszpécserközpont | 3 | RANDOMIZED-SELECT: melyik oldalon keresünk tovább |
| T13 | Dinamikus halmazok | Raktárváros | 4 | Műveletkártyák: keresés, beszúrás, törlés, min, max, megelőző, rákövetkező |
| T14 | Vermek és sorok megvalósítása tömbökkel | Raktárváros | 4 | Körkörös fej/vég index, túl- és alulcsordulás |
| T15 | Láncolt listák | Raktárváros | 4 | Kétirányú lista őrszemmel: mutatók átkötése |
| T16 | Mutatók és objektumok ábrázolása tömbökkel | Raktárváros | 4 | Többtömbös és egytömbös ábrázolás, szabad lista |
| T17 | Gyökeres fák ábrázolása | Raktárváros | 4 | Bal-gyerek, jobb-testvér ábrázolás |
| T18 | Közvetlen címzésű táblázatok | Postahivatal | 4 | Kulcs = rekesz |
| T19 | Hasító táblázatok, ütközés feloldása láncolással | Postahivatal | 4 | Levelek rekeszekbe, láncok építése |
| T20 | Hasító függvények | Postahivatal | 4 | Osztó és szorzó módszer kiszámítása |
| T21 | Nyílt címzés: lineáris és négyzetes kipróbálás | Postahivatal | 4 | Kipróbálási sorozat jóslása |
| T22 | Dupla hasítás | Postahivatal | 4 | h1 + i·h2 sorozat |
| T23 | Bináris keresőfák: fabejárás | Erdő | 5 | Inorder, preorder, postorder sorrend |
| T24 | Adott kulcsú elem, maximum és minimum keresése | Erdő | 5 | Bal/jobb döntések a gyökértől |
| T25 | Megelőző és rákövetkező meghatározása | Erdő | 5 | Jobb részfa minimuma vagy felfelé lépés |
| T26 | Beszúrás és törlés bináris keresőfában | Erdő | 5 | a törlés három esete (Fából-törlés) |
| T27 | Piros-fekete fák: forgatások | Erdő | 5 | Bal- és jobbforgatás mutatói |
| T28 | Piros-fekete fák: beszúrás | Erdő | 5 | RB-INSERT-FIXUP eseteinek felismerése |
| T29 | Adatszerkezetek kibővítése: rendezett-minta-fák | Erdő | 5 | OS-SELECT, OS-RANK, méret mező karbantartása |
| T30 | Intervallum-fák | Erdő | 5 | max mező, INTERVAL-SEARCH |
| T31 | B-fák: létrehozás, keresés | Archívum | 6 | Lemezlapok olvasása, kulcskeresés csúcson belül |
| T32 | B-fák: csúcs szétvágása, kulcs beszúrása | Archívum | 6 | SPLIT-CHILD a medián kulcsnál, INSERT-NONFULL |
| T33 | Dinamikus programozás | Tervezőiroda | 6 | Részprobléma-tábla, kitöltési sorrend, visszakövetés |
| T34 | Mátrixok véges sorozatainak szorzása | Tervezőiroda | 6 | m és s tábla, optimális zárójelezés |
| T35 | Leghosszabb közös részsorozat | Tervezőiroda | 6 | c tábla és nyilak, LCS kiolvasása |
| T36 | Mohó algoritmusok | Tervezőiroda | 7 | Mohó választás és optimális részstruktúra |
| T37 | Az esemény kiválasztási probléma | Tervezőiroda | 7 | Legkorábban végződő esemény választása |
| T38 | A Huffman-kód | Tervezőiroda | 7 | Két legkisebb gyakoriság összevonása |
| T39 | Közelítő algoritmusok | Tervezőiroda | 7 | Közelítési arány mérése optimumhoz |
| T40 | A mohó halmazlefogási algoritmus | Tervezőiroda | 7 | Legtöbb fedetlen elemet lefogó halmaz |
| T41 | A mintaillesztési probléma, egyszerű mintaillesztés | Jeltorony | 7 | Eltolások és karakter-összehasonlítások |
| T42 | A Rabin-Karp algoritmus | Jeltorony | 7 | Gördülő hash, hamis találat |
| T43 | Mintaillesztés véges automatákkal | Jeltorony | 7 | Átmenetfüggvény építése és futtatása |
| T44 | A Knuth-Morris-Pratt algoritmus | Jeltorony | 7 | Prefixfüggvény, π szerinti visszalépés |
| T45 | Titkosítás, digitális aláírás | Trezor | 8 | Nyilvános és titkos kulcs szerepe, aláírás ellenőrzése |
| T46 | A Rivest-Shamir-Adleman nyilvános kulcsú titkosírás | Trezor | 8 | Kulcsgenerálás, titkosítás, visszafejtés kis prímekkel |
| T47 | Az RSA számelméleti alapjai | Trezor | 8 | Euklidesz, bővített Euklidesz, inverz, ismételt négyzetre emelés |

Szándékosan kimaradt, mert nincs a tematikában: buborékrendezés, gráfbejárás (BFS/DFS), optimális bináris keresőfa, utazó ügynök probléma, piros-fekete fából törlés, B-fából törlés.

# 3. Játékterv: végtelen, adaptív tanulás

## 3.1 Alapötlet
A CodeWorld infrastruktúrája leállt; a játékos rendszermérnök, aki szektorról szektorra indítja újra a rendszereket. Minden rendszer egy algoritmus, és csak az indíthatja újra, aki lépésről lépésre végre tudja hajtani. A játéknak nincs vége, a tanulásnak van iránya: a tankönyvi példák után minden téma végtelen, generált és referencia-implementációval ellenőrzött feladatfolyamot ad, amelyet az adaptív motor a tudásszinthez és a felejtéshez igazít.
Három pillér: fotorealisztikus világ (a tanulás hihető, fizikai helyen történik, a világ a tudással együtt fejlődik), pedagógiai mélység (minden algoritmust az invariánsán keresztül tanítunk, kidolgozott példától az önálló végrehajtásig, tévhit-diagnózissal), végtelen játék (generált feladatok, adaptív nehézség, elosztott ismétlés).

## 3.2 Didaktikai elvek
| Elv | Megvalósítás a CodeWorldben | Szakirodalmi alap |
| Kidolgozott példa, fokozatos visszavonás | Megfigyelés → Jóslás → Kiegészítés → Végrehajtás; minden lépcső egy támaszt vesz el | Sweller (kognitív terhelés); Renkl és Atkinson (fading) |
| Előrejelzés–megfigyelés–magyarázat | minden döntési pont: jósolj → nézd meg → indokold | White és Gunstone (POE) |
| Önmagyarázat | „Miért?” kérdés a helyes válasz után is; a válaszok az invariánsra hivatkoznak | Chi és mtsai |
| Felidézéses gyakorlás | az ismétlés mindig feladat, sosem újraolvasás | Roediger és Karpicke (tesztelési hatás) |
| Elosztott gyakorlás | ismétlés növekvő időközökkel, felejtési modell alapján | Cepeda és mtsai |
| Váltogatott gyakorlás | a Végtelen műszak vegyes témákból válogat: az algoritmust is fel kell ismerni | Rohrer és Taylor |
| Elsajátítás alapú haladás | új téma csak az előfeltételek 3. tudásszintje után nyílik | Bloom (mastery learning) |
| Tévhit-alapú visszajelzés | a rossz válasz egy futtatható hibás modellhez tartozik; célzott magyarázat | Hattie és Timperley (visszajelzés) |
| Kettős kódolás, jelzés | fotorealisztikus jelenet + absztrakt nézet; kiemelés csak az aktív elemen | Paivio; Mayer (multimédia-elvek) |
| Kívánatos nehézség | a feladatválasztás ~75% várható sikerre céloz (70–85%) | Bjork; Wilson és mtsai (85%-os szabály) |

## 3.3 Tanulási lépcső és tudásszint
Témánként hat lépcsőfok: Megfigyelés → Jóslás → Kiegészítés → Végrehajtás → Végtelen gyakorlás → Mesterpróba. Minden fok egy támaszt vesz el (narráció, kiemelés, tipp, kész részlépések). A tudásszint a lépcsőfokokhoz és az esetfedéshez kötött:
| Tudásszint | Név | Feltétel | Mit nyit meg |
| 0 | Ismeretlen | — | Megfigyelés |
| 1 | Látta | a Megfigyelés végig lejátszva | Jóslás |
| 2 | Követi | Jóslás ≥ 80% helyes | Kiegészítés |
| 3 | Végrehajtja | Végrehajtás hibátlanul a tankönyvi bemeneten | Végtelen gyakorlás; a ráépülő témák (3.3 Előfeltétel) |
| 4 | Önálló | képesség-becslés ≥ küszöb és minden kötelező eset (3.3) lefedve | Mesterpróba |
| 5 | Mester | Mesterpróba + a 3.3 mesterszint-kritériuma | a szektor világállapota lép; Fotómód-nézőpont |
A szint csökken, ha egy esedékes ismétlés 7 napig kimarad (a téma „karbantartást kér”, nem büntet); egyetlen sikeres ismétlés visszaállítja, legfeljebb a 3. szintig. A felület nem ír „elvesztett” szót.

## 3.4 Végtelen játékmódok
| Mód | Mit ad | Feladatforrás | Hossz | Visszajelzés |
| Napi terv („Ma”) | esedékes ismétlések, egy új lépcsőfok, egy kihívás — a nap ajánlott adagja | ütemező + tudástérkép | 10–15 perc | sorozat, tudáspont |
| Gyakorlópálya | egy téma végtelen, adaptív feladatai | a téma generátora | tetszőleges | tudásszint, esetfedés |
| Végtelen műszak | vegyes témák, 3 biztonsági ponttal; hibánál teljes magyarázat, utána folytatódik | feloldott + esedékes témák | 5–20 perc | személyes rekord, műszak-statisztika |
| Heti kihívás | rögzített heti seed, témahét (pl. „Fák hete”); a seed megosztható | seed | ~15 perc | jelvény |
| Mesterpróba | támasz nélküli, maximális nehézségű generált feladat | a téma generátora | 5–10 perc | 5. tudásszint |
| Próbavizsga | 5 + 15 pont, generált feladatokkal, a hivatalos ponthatárokkal | kérdésbank + generátorok | 90 perc (állítható) | érdemjegy, javaslatok |

## 3.5 Adaptív motor
Készség = téma × döntéstípus (pl. T28 / eset felismerése). Készségenként egy képesség-becslés θ (kezdetben 0).
Feladat-nehézség döntési pontonként: b = b_fok + b_típus + 0,25·(n − n0) + 0,5·u. b_fok: Megfigyelés −2,0 · Jóslás −1,2 · Kiegészítés −1,0 · Végrehajtás és Végtelen gyakorlás −0,7 · Mesterpróba −0,2. b_típus: összehasonlítás, eltolás, csere 0 · index- és címszámítás 0,3 · táblacella 0,4 · moduláris lépés 0,5 · eset-azonosítás 0,6. n0 = a tankönyvi bemenet mérete (12. fejezet, A.1); u = 1, ha a döntési pont a játékosnak új esetet hoz.
Valószínűség: P(helyes) = 1 / (1 + e^−(θ − b)). Válasz után θ ← θ + K·(y − P), y ∈ {0, 1}; K = 0,4 az első 10 válaszig, utána 0,15.
Választás: a jelölt feladatok közül az, amelynek P-je a 0,75-hoz legközelebb esik (sáv 0,70–0,85); elsőbbséget kap a még le nem fedett kötelező eset; ugyanaz a feladat 24 órán belül nem ismétlődik; legfeljebb 2 egymás utáni feladat ugyanabból a témából.
Felejtés: R(t) = e^(−t/S); sikeres ismétlés után S × 2,2, sikertelen után S × 0,5; esedékes, ha R < 0,85. Napi terv: esedékes tételek + 1 új lépcsőfok + 1 kihívás, legfeljebb 15 perc.
| Számpélda | Érték |
| θ (T03 / eltolás) | 0.4 |
| b = −0,7 + 0 + 0,25·(6 − 6) + 0 | -0.7 |
| P(helyes) | 0.75 |
| helyes válasz után θ | 0.437 |
| hibás válasz után θ | 0.287 |

## 3.6 Hibás algoritmus-modellek
Minden tévhit egy futtatható hibás változat. A generátor a helyes és a hibás változatot ugyanazon a bemeneten futtatja; ahol a két trace először eltér, ott döntési pont keletkezik, és a hibás lépés lesz a csali. Ha a hibás változat ugyanazt adja, ott nincs döntési pont. A teljes lista témánként a 8. fejezet katalógusában (tévhit-azonosítók) és a 12. fejezetben.
| Azonosító | Téma | Hibás modell | Visszajelzés (rövidítve) |
| INS_SWAP | T03 | a kulcsot cseréli a nagyobb elemmel | A kulcs a daruban marad; a nagyobb elem egy hellyel jobbra gördül, a kulcs csak a végén kerül le. |
| INS_NOCMP | T03 | a kulcsot összehasonlítás nélkül teszi le | Minden eltolás előtt összehasonlítás kell: A[i] > kulcs. |
| HEAP_SMALLCHILD | T05 | a kisebb gyerekkel cserél | A nagyobbik gyerekkel cserélünk, különben a kupactulajdonság sérül. |
| PART_PIVOTSIDE | T06 | A[j] = x esetén nem lép | A[j] ≤ x esetén i nő és csere: az egyenlő elem balra kerül. |
| LP_NOWRAP | T21 | m−1 után „tele” táblát jelez | h(k, i) = (h′(k) + i) mod m: a 10. rekesz után a 0. jön. |
| RB_UNCLE | T28 | piros nagybácsinál forgat | Piros nagybácsi: csak átszínezés, és a probléma két szinttel feljebb lép. |
| BT_SPLITMED | T32 | a bal középső kulcsot viszi fel | 2t−1 kulcsból a t-edik (medián) lép fel a szülőbe. |
| KMP_RESTART | T44 | eltérésnél q ← 0 | q ← π[q]: a már egyező prefixet nem vizsgáljuk újra. |
| RSA_PHI | T46 | d-t mod n szerint invertálja | d = e⁻¹ mod φ(n), itt φ = 2668, d = 157. |

## 3.7 Jutalmak és világállapotok
| Elem | Működés | Miért segíti a tanulást |
| Világállapot | Szektoronként öt, előre renderelt állapot az átlagos tudásszint szerint: hajnali csend → nappali üzem → esti műszak lámpákkal → éjszakai teljes üzem → különleges részlet (pl. eső utáni tükröződés). A kód csak választ; minden állapot a pipeline renderje. | a haladás látható és tárgyiasult, nem pontszám |
| Fotómód | Mester szintű témák után szektoronként 4 kameraállás × a feloldott napszakok, 4K-s renderek; képtérben expozíció, mélységélesség-hangsúly, képarány; mentés az eszközre. | a figyelem a fizikai metaforán marad; ösztönzi az ismételt visszatérést |
| Tudáspont | csak tanulási cselekvésért: új helyes döntés indoklással, esedékes ismétlés, Mesterpróba. Mester témában a jutalom 10%-ra csökken. | nem éri meg a könnyű, már tudott feladatokat „farmolni” |
| Sorozat | a Napi terv teljesítése; hetente 2 fagyasztás; kihagyáskor csak a számláló nullázódik | rendszeresség, büntetés nélkül |
| Jelvények | tanulási mérföldkövek: „Minden RB-eset”, „INS_SWAP legyőzve” (10 egymás utáni helyes), első Mesterpróba, 5 Próbavizsga ≥ 16 pont | a jutalom a megértést jelzi, nem az időráfordítást |

## 3.8 Amit szándékosan nem teszünk
Nincs reklám, lootbox, energiarendszer, időnyomás a tanulási módokban, büntetés kihagyott napért, sebesség szerinti ranglista.
Jutalom csak tanulási cselekvésért jár; mester szintű témán a tudáspont 10%; a 3. szintű tipp után a feladat nem számít bele a mesterszint-kritériumba.
Értesítés legfeljebb napi egy, csak bekapcsolva.

## 3.9 Hatékonyság mint játékgazdaság
Minden trace Metrics-et ad (összehasonlítás, olvasás, írás, csere, kipróbálás, lemezolvasás, moduláris szorzás …). Kihívás módban a művelet ára súlyozott, a játékosnak költségvetésből kell gazdálkodnia. A Növekedési verseny ugyanazt a bemenetcsaládot több algoritmussal futtatja, és a mért lépésszámokat ábrázolja.

## 3.10 Próbavizsga és hatásmérés
5 elméleti kérdés (1–1 pont) és 3 gyakorlati feladat (5–5 pont, feladatonként 5 ellenőrzőpont) a feloldott témák generátoraiból; az időkeret állítható. A Próbavizsga gyakorlás, a hivatalos vizsga szabályait nem írja felül.
| Mérés | Módszer | Siker |
| Tanulási nyereség | szektoronként 5 tételes elő- és utóteszt, generált párhuzamos változatokkal | szignifikáns javulás szektoronként |
| Megtartás | késleltetett teszt 14 nap után | ≥ 80%-a az utóteszt eredményének |
| Tévhitek | tévhit-gyakoriság a gyakorlás során | csökkenő trend minden gyakori tévhitre |
| Vizsgára való átvitel | Próbavizsga-pontszám a félév során | növekedés az első és harmadik kitöltés között |
| Szakmai átvétel | a tárgyfelelős a 3.2–3.3 és az A.4 minden sorát átvételi lapon ellenőrzi (13.3) | aláírt átvételi lap; az S2 kapu feltétele |
| Nehézség-kalibráció | félévente: a hallgatók által önkéntesen exportált anonim válasznaplókon (CSV) logisztikus regresszió a b_fok és b_típus együtthatókra | új együtthatók tartalomfrissítésként; a 0,70–0,85 sáv tartása |

## 3.11 Szövegirányelvek, kétnyelvűség és terminológia
A játék teljesen kétnyelvű: magyar (hu-HU) és brit angol (en-GB), egyenrangúan. Minden szöveg mindkét nyelven, önállóan megírva — gépi vagy szó szerinti fordítás nincs. Első indításkor a rendszer nyelve dönt (hu → magyar, más → angol); a nyelv a Főmenüben és a Beállításokban újraindítás nélkül váltható.
| Kérdés | Magyar | Angol |
| Hangnem | tegező, személyes, tömör; cselekvő igék („Nézd meg, hová kerül a kulcs.”) | second person, plain English, active voice (“Watch where the key goes.”) |
| Szakszókincs | a magyar kiadás (Új algoritmusok) szóhasználata: kulcs, eltolás, kupac, hasító táblázat, nyílt címzés | a CLRS eredeti terminológiája: key, shift, heap, hash table, open addressing |
| Eljárásnév a felületen | az A.4 magyar nevei | a CLRS eredeti nevei (INSERTION-SORT, MAX-HEAPIFY …) — azonosak a kódazonosítóval |
| Pszeudokód | a magyar kiadás jelölése: hossz[A], kupac-méret[A], ←, NIL, „és” | a CLRS 2. kiadás jelölése: length[A], heap-size[A], ←, NIL, “and”; a sorszámozás azonos, így a kiemelés nyelvfüggetlen |
| Számok | 1234; 15 125 (ötjegyűtől nem törő szóköz); tizedesvessző: 0,75 | 1,234; 15,125; decimal point: 0.75 |
| Írásjelek | „…” és »…«; tartomány nagykötőjellel: 2–5 | ‘…’ és “…”; en dash in ranges: 2–5 |
| Dátum, idő | 2026. december 8., 14:05 | 8 December 2026, 14:05 |
| Többes szám | számnév után egyes szám: „5 összehasonlítás” | CLDR one / other: “1 comparison”, “5 comparisons” |
| Számnév + toldalék | a kiejtett alak szerint: „a 6-ossal”, „az 5-öt”, „a 10-zel” (2.11) | névelő a kiejtés szerint: “an 8”, “an 11”, “a 9”; 1st, 2nd, 3rd, 11th |
| Kis- és nagybetű | mondatkezdő minden feliratban | sentence case in all labels |
| Elem | Szabály |
| Fájlok | i18n/messages_{hu,en}.properties, terms_{hu,en}.properties, misconceptions_{hu,en}.json, quiz_{hu,en}.json, puzzles_{hu,en}.json, store_{hu,en}.md (UTF-8) |
| Formázó | codeworld.i18n.Msg (core): ICU-részhalmaz (plural, select), CLDR többesszám-szabályok, helyi számformátum, és számnév-formázók: {n, hu:acc} → „6-ot”, {n, hu:ins} → „6-tal”, {n, hu:art} → „a”/„az”, {n, en:art}, {n, en:ord} |
| Hiányzó kulcs | a build bukik; futásidejű visszaesés a másik nyelvre nincs (fejlesztői módban a kulcs látszik szögletes zárójelben) |
| Kulcs- és helyőrző-egyezés | minden kulcs mindkét nyelven; a helyőrzők halmaza azonos; az ICU-szintaxis érvényes (teszt) |
| Terminológia | szakkifejezés csak a terms_* fájlból; tiltott változatok listája (pl. „hash tábla”, „hashtable”) — a lint bukik rájuk |
| Helyesírás | hunspell hu_HU és en_GB + projektszótár (eljárásnevek, jelölések); 0 ismeretlen szó |
| Hossz | minden kulcsnak szélesség-kerete van u-ban a Kompakt osztályra; a valódi betűkészlettel mérve; képernyőkép-teszt mindkét nyelven, mind a 4 osztályban (13) |
| Pszeudo-lokalizáció | külön build-cél: +40% hossz, ékezetes helyettesítés — levágás és beégetett szöveg kiszűrésére |
| Beégetett szöveg | renderben nincs nyelvfüggő felirat: a díszlet felirata szám, jelölés vagy nemzetközi jelzés (pl. konténer-stencil, IEC be/ki jel); a táblák, címkék szövege vektoros réteg (6.4) |
| Szerzőség | minden tartalomtétel mellett author és reviewer mező mindkét nyelvre; kiadás előtt anyanyelvi átnézés nyelvenként |
| Helyzet | Magyar | English |
| Megfigyelés (narráció) | A kulcs (1) elindul balra: a 6-os nagyobb nála, ezért egy hellyel jobbra csúszik. | The key (1) sets off to the left: the 6 is larger, so it slides one place to the right. |
| Jóslás (kérdés) | Mi történik, amikor a kulcs a 6-ossal találkozik? | What happens when the key meets the 6? |
| Helyes válasz | Pontosan: 6 > 1, ezért a 6-os lép jobbra. Még három összehasonlítás (5, 4, 2), és a kulcs a sor elejére ér. | Exactly: 6 > 1, so the 6 moves right. Three more comparisons (5, 4 and 2) and the key reaches the front. |
| Tévhit: csere | Itt nem csere történik: a 6-os jobbra csúszik, a kulcs a darun marad, amíg meg nem találja a helyét. A csere lépésenként két írás — az eltolás csak egy. | This is not a swap: the 6 slides right while the key stays on the crane until it finds its place. A swap costs two writes per step — a shift costs one. |
| Tipp (2. szint) | Mit vizsgál az 5. sor? Nézd meg, melyik feltétel dől el előbb: i > 0 vagy A[i] > kulcs. | What does line 5 test? Check which condition is decided first: i > 0 or A[i] > key. |
| Mesterszint | Mesterszint: a beszúró rendezés minden esetét megoldottad, a fordított sorrendet is. 14 nap múlva visszajön ismétlésre. | Mastery: you have handled every case of insertion sort, reversed order included. It returns for review in 14 days. |
| Feladatműhely (Terv) | Az útvonalak egyenkénti bejárása itt több mint 4,6 · 10¹⁰ lépés. Egy gépről mindig ugyanannyi út visz a KI csúszdáig — elég egyszer kiszámolni. | Walking the routes one by one would take more than 4.6 × 10¹⁰ steps here. The number of routes from a machine to the exit never changes, so compute it once. |
| Saját kód: eltérés | Ez a válasz nem egyezik. Érdemes a példán is lefuttatni: ott 5 útvonalnak kell kijönnie. | That answer doesn’t match. Try it on the example first: it should give 5 routes. |
| Szám | névelő | -s képző | tárgyeset | -val/-vel | -on/-en/-ön |
| 1 | az | 1-es | 1-et | 1-gyel | 1-en |
| 2 | a | 2-es | 2-t | 2-vel | 2-n |
| 3 | a | 3-as | 3-at | 3-mal | 3-on |
| 5 | az | 5-ös | 5-öt | 5-tel | 5-ön |
| 6 | a | 6-os | 6-ot | 6-tal | 6-on |
| 8 | a | 8-as | 8-at | 8-cal | 8-on |
| 10 | a | 10-es | 10-et | 10-zel | 10-en |
| 20 | a | 20-as | 20-at | 20-szal | 20-on |
| 50 | az | 50-es | 50-et | 50-nel | 50-en |
| 100 | a | 100-as | 100-at | 100-zal | 100-on |
| 1000 | az | 1000-es | 1000-et | 1000-rel | 1000-en |
| 15 125 | a | 15 125-ös | 15 125-öt | 15 125-tel | 15 125-ön |
| Szám | article | ordinal |
| 1 | a | 1st |
| 2 | a | 2nd |
| 3 | a | 3rd |
| 4 | a | 4th |
| 8 | an | 8th |
| 11 | an | 11th |
| 12 | a | 12th |
| 13 | a | 13th |
| 18 | an | 18th |
| 21 | a | 21st |
| 22 | a | 22nd |
| 80 | an | 80th |
| Magyar | English | Magyar | English |
| Rendezőpályaudvar | Marshalling Yard | Megfigyelés | Observe |
| Diszpécserközpont | Dispatch Centre | Jóslás | Predict |
| Raktárváros | Warehouse District | Kiegészítés | Complete |
| Postahivatal | Post Office | Végrehajtás | Execute |
| Erdő | Forest | Végtelen gyakorlás | Endless practice |
| Archívum | Archive | Mesterpróba | Mastery trial |
| Tervezőiroda | Drafting Office | Tudásszint | Mastery level |
| Jeltorony | Signal Tower | Világállapot | World state |
| Trezor | Vault | Tévhit | Misconception |
| Ma (napi terv) | Today | Végtelen műszak | Endless Shift |
| Gyakorlópálya | Practice Yard | Heti kihívás | Weekly Challenge |
| Próbavizsga | Mock Exam | Fotómód | Photo Mode |
| Feladatműhely | Puzzle Workshop | Téli sorozat | Winter Series |
| Megértés · Terv · Megoldás · Visszatekintés | Understand · Plan · Solve · Look back | Saját kód | Your own code |
A felületen (pszeudokód-panel, narráció, tippek, Próbavizsga) magyarul a tankönyv magyar kiadásának (Új algoritmusok, Scolar 2003) eljárásnevei és jelölései szerepelnek (C. függelék); a kód a CLRS angol azonosítóit használja. A megfeleltetés: core/src/main/resources/i18n/terms_hu.properties.
Képernyőn egy magyarázat legfeljebb 220 karakter; számokat csak tesztelt (számított) értékből írunk.
A kód 0-alapú indexel; a képernyőn a tankönyvvel egyező 1-alapú index jelenik meg, és ezt a súgó jelzi.

## 3.12 Feladatműhely: felkészítés kétrészes algoritmikus feladatokra
A decemberi programozási feladatnaptárak és versenyfeladatok más képességet kérnek, mint a vizsga: történetbe csomagolt problémából modellt és algoritmust kell választani, a bemenetet feldolgozni, és a második részben — ahol a feltétel vagy a méret megváltozik — a naiv megoldást hatékonyra cserélni. A Feladatműhely ezt tanítja, a játék saját világában, saját feladatokkal. Kiindulópont: a felhasználó 2025-ös, 12 napos megoldásgyűjteménye (github.com/ak91hu/AoC-2025, Python); a technikatérkép a kódjából készült, a feladatszövegek nélkül.
Tartalompolitika: minden feladat saját (történet, bemenet-formátum, generátor, referencia- és független megoldás). Külső feladatnaptár szövege, példája vagy bemenete nem kerülhet a repóba és a játékba; a felület nem utánoz más oldalt, és a mód neve sem hasonlít más feladatoldal nevére (forbiddenBrands kapu). Kódfuttatás a játékban nincs.
| Lépés (Pólya) | Mit csinál a játékos | Mit tanul | Megjelenés |
| 1. Megértés | a példán kézzel válaszol 2–3 rövid kérdésre (pl. „hány találat, ha egy lekérdezés kétszer szerepel?”) | a szöveg pontos olvasása, szélső esetek | a szektor 3D jelenete a példával |
| 2. Terv | modellt és algoritmust választ a bemenet mérete alapján (4.15); a rossz opciók valós stratégiai tévhitek | mintafelismerés, lépésszám-becslés | S21 |
| 3a. Saját kód | letölti a saját, seedből generált bemenetét; bármilyen nyelven megoldja; beírja a választ | teljes megvalósítás, bemenet-feldolgozás | S21 jobb oldala |
| 3b. Vezetett megoldás | a példán lépésenként végrehajtja a választott algoritmust (a megszokott lépcső 1–4. foka) | a technika mechanikája | a szektor jelenete |
| 4. Visszatekintés | a 2. rész új feltétele; a naiv és a hatékony megközelítés lépésszáma a saját bemeneten | skálázás, általánosítás | S21 alja |
Téli sorozat: december 1–12., naponta egy kétrészes feladat (P01–P12) mind a 9 szektorban. Végtelen műhely: egész évben, a 12 feladattípus generátora új bemenettel és változattal. Feloldás: a kapcsolódó T-témák legalább 2. szintje, vagy a K-technika elkezdése a Technikatárban.
Saját kód: a játékos letölti a seedből generált bemenetét (Python 3 és Java 17 sablonnal, megoldás nélkül), bármilyen nyelven megoldja, beírja a választ; pontos egyezés, nincs „túl nagy / túl kicsi”, nincs várakoztatás, nincs ranglista; két hibás próbálkozás után tipp.
Technikatérkép. A 12 nap technikája a megoldásgyűjtemény kódjából, és a tankönyvi téma, amelyre épít:
| Nap | Technika (1. rész → 2. rész) | Tankönyvi témák | Kiegészítő |
| 1 | körkörös számláló, maradékos lépés → átfordulások száma osztással, szimuláció nélkül | T47, T01 | K01 |
| 2 | mintázatos számok tartományokban: a jelöltek generálása a tartományok bejárása helyett → többszörös ismétlés, halmaz a duplikátumokra | T19, T02 | K02 |
| 3 | legnagyobb kétjegyű részsorozat → legnagyobb k jegyű részsorozat mohó, csúszó ablakkal | T36 | — |
| 4 | rács 8-szomszédsága → ismételt eltávolítás fixpontig | T14 | K03 |
| 5 | pont az intervallumokban → intervallumok összevonása rendezéssel és söpréssel, a lefedett hossz | T03–T06, T30, T37 | K04 |
| 6 | oszlopokba tördelt szöveg feldolgozása → függőleges olvasat transzponálással | — | K05 |
| 7 | nyaláb terjedése a rácsban halmazzal → az idővonalak száma: darabszám-terjesztés (DP) | T33–T35 | K06 |
| 8 | térbeli pontok, az összes pár távolság szerint rendezve, unió–holtpont → amíg egyetlen komponens marad (Kruskal) | T03–T06 | K07 |
| 9 | legnagyobb téglalap pontpárokból → téglalap a derékszögű sokszögön belül: pont a sokszögben, élmetszés | T03–T06 | K08 |
| 10 | legkevesebb gombnyomás: szélességi keresés bitmaszk-állapotokon (XOR) → egészértékű lineáris programozás | T14 | K09, K10 |
| 11 | utak száma irányított körmentes gráfban emlékezetes kereséssel → kötelező csúcsokon át: szorzatfelbontás, mindkét sorrendben | T33, T23 | K11 |
| 12 | alakzatok elhelyezése régiókba: a megoldás területalapú szükséges feltétellel dönt | T36 | K12 |
Kiegészítő technikák (K01–K12) a tananyagon túl; a hibás stratégia-modellek a Terv lépés csalijai:
| K | Technika | Szektor (vizuális világ) | Hibás stratégia-modellek (a Terv lépés csalijai) |
| K01 | moduláris számolás, zárt alakú számlálás | Trezor (számzár) | lépésenkénti szimuláció óriási lépésekkel; negatív maradék kezelése nélkül |
| K02 | a keresési tér megfordítása: generálás szűrés helyett | Postahivatal | a teljes értéktartomány bejárása; duplikátum kétszer számolva |
| K03 | rácsmodellezés, szomszédság, fixpont-szimuláció | Raktárváros | 4- és 8-szomszédság keverése; eltávolítás menet közben (nem egyszerre) |
| K04 | intervallum-söprés és -összevonás | Rendezőpályaudvar | összevonás rendezés nélkül; szomszédos (érintkező) intervallum külön marad |
| K05 | bemenet-feldolgozás: tagolás, transzponálás, robusztus olvasás | Archívum | szóközök összevonása ott, ahol az oszlop pozíciója jelentést hordoz |
| K06 | állapot-terjesztés: halmazról darabszámra (DP) | Tervezőiroda | halmaz darabszám helyett; útvonalak egyenkénti felsorolása |
| K07 | unió–holtpont, Kruskal-algoritmus | Jeltorony | úttömörítés nélküli fák; minden él után teljes újraszámolás |
| K08 | számítási geometria: pont a sokszögben, élmetszés | Tervezőiroda | csak a csúcsok ellenőrzése; határon fekvő pont kétértelmű kezelése |
| K09 | állapottér-keresés szélességben (bitmaszk) | Diszpécserközpont | mélységi keresés a legkevesebb lépéshez; látogatott-halmaz nélkül |
| K10 | modellezés egyenletrendszerként, egészértékű programozás | Diszpécserközpont | mohó gombnyomás; lebegőpontos megoldás kerekítése ellenőrzés nélkül |
| K11 | irányított körmentes gráf, emlékezetes mélységi keresés | Postahivatal | útvonal-felsorolás emlékezet nélkül; a kötelező csúcsok sorrendje egy irányban |
| K12 | szükséges feltételek, metszés, visszalépéses keresés | Raktárváros | szükséges feltétel elégségesként kezelve; metszés nélküli teljes keresés |
Az első három műhelyfeladat a Téli sorozat seedjeivel (tools/puzzles/workshop.py). A naiv lépésszám a nehezebb részre vonatkozik, képletből számolva (P03-nál alsó korlát: legalább annyi lépés, ahány útvonal); a hatékony lépésszám a futtatott referencia-megoldás számlálója:
| Jellemző | P01 Vágányfoglalás | P02 Jelárbóc-hálózat | P03 Levélútvonalak |
| Szektor | Rendezőpályaudvar | Jeltorony | Postahivatal |
| K | K04 | K07 | K11 |
| Kérdések | 1. rész: hány tengelyszámláló esik foglalt szakaszra; 2. rész: a leghosszabb szabad szakasz | 1. rész: hány hálózat marad a küszöbnél rövidebb kábelekkel; 2. rész: a legkisebb teljes kábelhossz | 1. rész: az útvonalak száma; 2. rész: a vámon átmenő, a hibás gépet elkerülő útvonalak |
| Teljes bemenet | 240 foglalás, 1500 lekérdezés, vonalhossz 4,0 · 10¹⁴ | 2000 árboc (1 999 000 pár) | 366 gép, 1011 szalag |
| Méret | 30,4 kB | 23,0 kB | 8,4 kB |
| Válasz 1. / 2. rész | 1229 / 5 078 741 401 448 | 1227 / 3 597 419 | 46 610 915 752 / 3 065 283 702 |
| Naiv lépés | 9,6 · 10¹⁶ | 4,0 · 10⁹ | ≥ 4,7 · 10¹⁰ |
| Hatékony lépés | 2206 | 4,4 · 10⁷ | 879 |
| Kontroll | eseménysöprés | Prim-algoritmus | topologikus DP |
Bemenetméret → algoritmus heurisztika (a Terv lépés ezt tanítja):
| Méret (n vagy értéktartomány) | Még belefér | Tipikus technika | Példa a műhelyben |
| n ≤ 20 | 2ⁿ · n | bitmaszk, teljes keresés metszéssel | K09, K12 |
| n ≤ 500 | n³ | DP háromszoros ciklussal, Floyd-típusú | T34 |
| n ≤ 5 000 | n² | összes pár, egyszerű DP | P02 1. rész (pár-távolságok) |
| n ≤ 10⁶ | n log n | rendezés + söprés, kupac, unió–holtpont | P01, P02 2. rész |
| n ≤ 10⁸ | n | egy menet, darabszám-terjesztés | K06 |
| értéktartomány 10¹² felett | nem járható be | intervallum-aritmetika, zárt képlet, generálás | P01 2. rész, K01, K02 |
| útvonalak / állapotok száma exponenciális | nem sorolható fel | emlékezetes keresés, DP | P03 |
Megvalósítás a CLI-ben:
| Elem | Tartalom |
| codeworld.puzzle (core) | PuzzleSpec (azonosító, szektor, T- és K-hivatkozások, két rész), InputGenerator (seed, méretszint), ReferenceSolver és IndependentSolver, NaiveModel műveletszámlálással, AnswerCheck |
| Szövegek | puzzles_hu.json, puzzles_en.json: történet, kérdések, tippek, Terv-opciók magyarázattal — mindkét nyelven önállóan megírva (2.11) |
| Sablonok | assets/puzzle/templates/: solve.py, Solve.java; a bemenet a játékos könyvtárában, a sablon nem tartalmaz megoldást |
| Ellenőrzés a CI-ben | 10 000 seed feladatonként: a referencia és a független megoldás egyezik; a nehezebb rész naiv lépésszáma ≥ 10⁹ és ≥ 50-szerese a hatékonynak (a naiv út gyakorlatilag nem fut le); a bemenet ≤ 64 kB |
| Prototípus | tools/puzzles/workshop.py (P01–P03) a Java-megvalósítás arany adatai |
A képernyő (S21 Feladatműhely — Terv) a 9.6 képernyőlistájában szerepel; a P01–P03 arany adatai a tools/puzzles/workshop.py kimenetei.

# 4. Architektúra

## 4.1 Modulok
| Modul | Tartalom | Függ | Miért így |
| core | algo, game, curriculum, content, audio, gate; magyar i18n bundle | csak JDK | A logika GL nélkül, gyorsan tesztelhető; a libGDX-import fordítási hiba. |
| gdx | Képernyők, TracePlayer, renderelők, Scene2D UI, input, hang lejátszás | core, gdx | A megjelenítés cserélhető, a szabályokat nem duplikálja. |
| lwjgl3 | DesktopLauncher, VisualProbe kapcsolók, csomagolás | gdx, LWJGL3 backend | Platformfüggő rész egy helyen. |

## 4.2 Trace-modell
Az algoritmus nem eseményeket dob a megjelenítésnek, hanem egy Trace-t ad: kezdőállapot, lépések (Step), döntési pontok (DecisionPoint), metrikák, seed. Az algoritmus a Traced* adatszerkezeteken dolgozik (TracedIntArray, később TracedTree, TracedHashTable …), így minden olvasás, írás és összehasonlítás automatikusan lépés lesz – a trace nem térhet el a valódi futástól.
Ebből következik: az animáció tetszőleges sebességgel, előre-hátra léptethető (TraceReplayer snapshotokkal); a Jóslás és a Végrehajtás mód ugyanazt a trace-t használja elvárt megoldásként; a teszt a trace-t a valódi végállapottal veti össze.
Algorithm.run(input, seed) ──► Trace ──► LevelSession(mode) ◄──► StepJudge
                                              │
                                              ▼
                         gdx: TracePlayer (tween) ──► ArrayView / TreeView / TableView


## 4.3 Lépéstípusok a teljes tananyagra
A Sprint 1 csak a tömbös lépéseket valósítja meg; a többit a megfelelő sprint veszi fel a Step sealed interface-be.
| Terület | Lépéstípusok | Döntési pontok (Jóslás) |
| Tömb (T03–T12, T14) | Compare, CompareValue, Load, Store, Write, Swap, Mark, Unmark, Count(k), BucketAppend | Kulcs helye, eltolás/megállás, pivot-oldal, melyik gyerek, melyik edény |
| Mutatós szerkezet (T15–T17) | NodeAlloc, NodeFree, PointerSet(node, field, target), FreeListPush/Pop | Melyik mutató változik és mire |
| Hasítás (T18–T22) | Hash(k, h), Probe(k, i, slot, result), ChainInsert, MarkDeleted | Következő kipróbált rekesz |
| Fák (T23–T32) | Visit, Descend(LEFT|RIGHT), Rotate(dir, x), Recolor(x, c), Transplant(u, v), FieldUpdate(x, size|max), SplitChild(x, i), DiskRead(x), DiskWrite(x) | Merre lép, melyik FIXUP-eset, melyik forgatás, hol vágunk |
| Táblák (T33–T35) | CellCompute(i, j, value, from), TracebackStep(i, j) | Cella értéke, a nyíl iránya |
| Mohó (T36–T40) | Choose(item), Reject(item), Merge(z, x, y) | Mit választ a mohó lépés |
| Szöveg (T41–T44) | Shift(s), CharCompare(i, j, eq), WindowHash(s, value), Transition(q, a, q2), PrefixStep(q, k) | Következő eltolás / állapot |
| Számelmélet (T45–T47) | DivStep(a, b, q, r), ExtEuclidRow, SquareMultiply(bit, acc), KeyGenStep | Következő maradék, bit szerinti lépés |

## 4.4 Determinizmus
Minden véletlen SplittableRandom(seed); a szintek seedje rögzített, így a trace és a teszt reprodukálható.
A hangszintézis StrictMath-ot használ (platformfüggetlen), a WAV-fájlok bájtra azonosak minden gépen.
Nincs statikus változtatható állapot és nincs singleton eseménybusz; a képernyők a sessiont konstruktorban kapják.

## 4.5 Csomagszabályok (ArchUnit)
| Szabály | Ok |
| codeworld.algo nem függ game, content, curriculum, gate csomagtól | Az algoritmus a játéktól függetlenül helyes és tesztelhető. |
| codeworld.game nem függ content-től | A szabályok adattól függetlenek. |
| Nincs ciklus a codeworld.* csomagok között | Karbantarthatóság. |
| Nincs public static nem-final mező a core-ban | Determinizmus, tesztelhetőség. |
| core modul: libGDX nincs az osztályúton | Fordítási szinten kizárva (nem csak teszt). |

## 4.6 Platform-modulok
| Cél | Futtatókörnyezet | Támogatott minimum | Szerep |
| Web | gdx-teavm backend, WebGL 2; JavaScript build (alapértelmezett) és Wasm GC build (progresszív) | JS: a WebGL 2-t futtató asztali és mobil böngészők; Wasm GC: Chrome/Edge 119+, Firefox 120+ (Safari: JS build) | Kiadás: statikus tárhely, PWA, offline |
| Android | libGDX Android backend, OpenGL ES 3.0 | Android 8.0 (API 26), 3 GB RAM, ES 3.0 GPU | Kiadás: Google Play (AAB), targetSdk 36 |
| Asztali | LWJGL3 backend | Fejlesztői gépek | Csak fejlesztés, vizuális tesztek, képernyőképek |
Új modulok: web (gdx-teavm 1.6.2 Gradle-plugin, gdxTeaVM {} blokk, js("release") és wasm("release") cél; WebGL 2), android (AGP 9.5.1, compileSdk/targetSdk 36, minSdk 26, AAB), tools/art (Python + Blender bpy jelenet-szkriptek, nem Gradle-modul). A core és a gdx bytecode-szintje 17 (options.release = 17): record és sealed használható, a Java 21-es switch-mintaillesztés nem. A lwjgl3 asztali modul csak fejlesztésre, vizuális tesztekre és képernyőképekre szolgál.

## 4.7 Feladatgenerátorok
A végtelen játék tartalmát témánként egy determinisztikus generátor adja. A generátor soha nem talál ki választ: minden feladat helyes megoldása a referencia-implementáció trace-e, minden rossz opciója egy hibás algoritmus-modell trace-e ugyanazon a bemeneten.
public interface TaskGenerator {            // témánként egy: T01 … T47
    String topic();
    int version();                            // a seed értelmezése ehhez kötött
    Task generate(long seed, Difficulty d, Set<CaseId> mustCover);
}
public record Difficulty(int n, int valueRange, int decisions, boolean scaffolds) {}
public record Task(String topic, long seed, int genVersion, Object input, Trace reference,
                   List<DecisionPoint> decisions, Set<CaseId> covered, double b) {}
public interface BuggyModel {                 // pl. INS_SWAP, LP_NOWRAP
    String misconceptionId();
    String topic();
    Trace run(Object input);
}
| Lépés | Mit csinál | Elutasítás, ha… |
| 1 Bemenet | seedelt sorsolás a téma korlátain belül (SplittableRandom) | nem felel meg a 3.3 bemeneti feltételeinek |
| 2 Referencia | a tankönyvi algoritmus futása nyomkövetett szerkezeten | invariáns-ellenőrzés hibát jelez |
| 3 Esetfedés | a lefedett esetek (pl. RB 1–3. eset, tükörkép) kigyűjtése | a kért mustCover eset hiányzik |
| 4 Csalik | minden hibás modell lefut; az első eltérő lépésnél döntési pont | nincs legalább 2 diagnosztikus csali |
| 5 Egyértelműség | az opciók utóállapotai páronként különböznek | két opció ugyanahhoz az állapothoz vezet |
| 6 Nehézség | b becslése n, esetek, döntéstípus és csalik alapján (4.5) | — |
Legfeljebb 50 újrasorsolás; utána a téma kézzel ellenőrzött tartalék-bemenetbankjából választ, és a CI-napló jelzi.
Ugyanaz a (topic, genVersion, seed, Difficulty) bitre azonos feladatot ad minden platformon. A seed felületi alakja: 4F2A-91 (32 bit + generátorverzió).
A bemenet kanonikus hash-e alapján ugyanaz a feladat 24 órán belül nem ismétlődik; a tankönyvi (arany) bemenet a generált sorban nem jelenik meg.
| Téma | Bemenet-tér | Nehézségi paraméterek | Kikényszeríthető esetek |
| T03 Beszúró rendezés | különböző egészek 1–99 | n = 5–10; inverziók száma | rendezett előtag, fordított sorrend, j-edik elem a helyén marad |
| T21 Nyílt címzés | kulcsok, m = 7–13, lineáris / négyzetes / dupla | telítettség α; ütközési lánc hossza | körbefordulás m−1 után, törölt rekesz |
| T28 RB-beszúrás | beszúrási sorozat 6–12 kulccsal | FIXUP-iterációk száma; eset-lánc hossza | 1., 2., 3. eset és tükörképeik, gyökér-átszínezés |
| T32 B-fa beszúrás | t = 2–3, 8–20 kulcs | szétvágások száma, mélység | gyökér szétvágása, levél-szétvágás láncban |
| T41 LCS | két szó az {A, B, C, D} ábécén, 5–9 betű | táblaméret; döntetlen cellák száma | egyenlő szomszédok (↑ vs ←) |
| T46 RSA | p, q prímek 11–97 között, e relatív prím φ-hez | a bővített euklideszi lépések száma | e = 3 elutasítása, negatív együttható normalizálása |

## 4.8 Tanulói modell és mentés
public record SkillState(String skill, double theta, int n) {
    double p(double b) { return 1 / (1 + Math.exp(-(theta - b))); }
    SkillState update(boolean ok, double b) {
        double k = n < 10 ? 0.4 : 0.15;
        return new SkillState(skill, theta + k * ((ok ? 1 : 0) - p(b)), n + 1);
    }
}
public record ItemMemory(String item, double stabilityDays, LocalDate last) {
    double recall(LocalDate now) { return Math.exp(-DAYS.between(last, now) / stabilityDays); }
    boolean due(LocalDate now) { return recall(now) < 0.85; }
    ItemMemory after(boolean ok, LocalDate now) {
        return new ItemMemory(item, stabilityDays * (ok ? 2.2 : 0.5), now); }
}
public record TopicMastery(String topic, int level, Set<CaseId> covered) {}
public record WorldState(Sector sector, int state) {}   // 1–5, levezetett
| Adat | Forrás | Ki írja |
| SkillState | téma × döntéstípus; minden válasz | AdaptiveEngine |
| ItemMemory | tévhit- és eset-tételek; minden ismétlés | Scheduler |
| TopicMastery | lépcsőfokok és esetfedés (4.3) | MasteryTracker |
| WorldState | nem tárolt forrásadat: a szektor témáinak átlagos szintjéből számolt | WorldDirector |
| Napi terv | esedékes tételek + 1 új fok + 1 kihívás; reggel 4-kor, helyi idő szerint áll össze | DailyPlanner |
| # | Komponens | Lépés | Eredmény |
| 1 | Scheduler | esedékes tételek (R < 0,85) és feloldott témák listája | jelölt készségek |
| 2 | AdaptiveEngine | készség választása (váltogatás: legfeljebb 2 egymás utáni azonos téma), célnehézség P ≈ 0,75-höz | (topic, Difficulty, mustCover) |
| 3 | TaskGenerator | bemenet, referencia-trace, csalik a hibás modellekből, egyértelműség (11.6) | ellenőrzött Task |
| 4 | SceneDirector | a trace lejátszása a döntési pontig az aktuális világállapot plate-jén | kérdés a képernyőn |
| 5 | StepJudge | a válasz összevetése; rossz opciónál a csali tévhit-azonosítója | y ∈ {0, 1}, tévhit |
| 6 | Feedback | helyesnél rövid megerősítés; hibánál tévhit-kártya (S07), visszajátszás a két trace eltérési pontjától | magyarázat |
| 7 | modellfrissítés | θ ← θ + K(y − P); a tétel S-e × 2,2 / × 0,5; esetfedés; tudásszint; világállapot újraszámolása | mentés (11.4) |
Mentési séma 4: topics (szint, lefedett esetek), skills (θ, n), items (S, utolsó ismétlés), streak, world, settings. A 3-as séma (csillagok, Leitner-doboz) automatikusan migrálódik: csillag → tudásszint (0: 1; 1–2: 2; 3: 3), Leitner-doboz → S = 1, 3, 7, 14, 30 nap, θ = 0.

# 5. Minőségbiztosítás

## 5.1 Tesztszintek
| Szint | Eszköz | Mit ellenőriz | Hol |
| Egység | JUnit 6 + AssertJ | Algoritmusok, Traced szerkezetek, szabályok, szintézis | core |
| Tulajdonság (seedelt) | @ParameterizedTest + @MethodSource (≥200 seed) | Helyesség referenciával, invariánsok, lépésszám-korlátok | core |
| Visszajátszás | TraceReplayer | A trace a kezdőállapotból pontosan a végállapotot adja | core |
| Architektúra | ArchUnit | 4.5 szabályai | core |
| Lefedettség | JaCoCo 0.8.15 | core: sor ≥ 90%, ág ≥ 80% | core |
| Megjelenítési logika | JUnit (GL nélkül) | Leképezések, layout-számítás, billentyűparancsok | gdx |
| Vizuális | VisualProbe + Read | Képernyőképek; qa-reviewer megnézi | lwjgl3 |
| Tananyag | CurriculumGate | A sprint témái a megkövetelt szinten, bizonyítékkal | core |

## 5.2 Invariánsok
| Algoritmus / szerkezet | Minden lépés után vagy a végén ellenőrzött |
| Rendezések | Az eredmény permutáció és rendezett; stabil rendezésnél azonos kulcsok sorrendje megmarad; beszúró: eltolások = inverziók száma. |
| Kupac, elsőbbségi sor | Kupactulajdonság minden MAX-HEAPIFY után; méret és tartalom multiset-egyezése. |
| RANDOMIZED-SELECT | Az eredmény = rendezett tömb i. eleme, minden seedre. |
| Verem, sor, lista | Túl- és alulcsordulás jelezve; a lista előre és hátra bejárva ugyanazt adja. |
| Hasítás | Minden beszúrt kulcs megtalálható; kipróbálási sorozat permutáció (dupla hasításnál h2 és m relatív prím). |
| BST / piros-fekete fa | Inorder bejárás rendezett; RB: gyökér fekete, nincs piros-piros él, egyenlő fekete-magasság. |
| Rendezett-minta-, intervallum-fa | size(x) = size(bal) + size(jobb) + 1; max(x) a részfa legnagyobb végpontja. |
| B-fa | Minden nem gyökér csúcsban t−1…2t−1 kulcs; minden levél azonos mélységben; kulcsok rendezettek. |
| DP | A tábla értéke = brute-force optimum kis bemenetre (n ≤ 8). |
| Mohó, közelítő | Esemény-kiválasztás optimális (brute-force, n ≤ 12); halmazlefogás eredménye fed, arány mérve. |
| Mintaillesztés | Minden algoritmus találatai = naiv algoritmus találatai; Rabin-Karp hamis találatai külön számolva. |
| RSA | e·d ≡ 1 (mod φ(n)); visszafejtés(titkosítás(M)) = M minden M < n-re; moduláris hatvány = BigInteger.modPow. |

## 5.3 Ellenőrző példák (kiszámolt értékek)
Ezeket az értékeket ennek a specnek a készítésekor egy önálló referencia-implementáció ténylegesen kiszámolta. A tesztekben elvárt eredményként szerepelnek.
| Téma | Bemenet | Elvárt eredmény |
| T03 beszúró | A = ⟨5, 2, 4, 6, 1, 3⟩ | ⟨1, 2, 3, 4, 5, 6⟩; 12 kulcs-összehasonlítás, 9 eltolás (= inverziók száma) |
| T34 mátrixlánc | p = ⟨30, 35, 15, 5, 10, 20, 25⟩ | m[1, 6] = 15 125 skalárszorzás |
| T35 LCS | X = ABCBDAB, Y = BDCABA | Az LCS hossza 4 |
| T37 esemény-kiválasztás | s = ⟨1, 3, 0, 5, 3, 5, 6, 8, 8, 2, 12⟩ / f = ⟨4, 5, 6, 7, 9, 9, 10, 11, 12, 14, 16⟩ | {a1, a4, a8, a11} |
| T38 Huffman | Gyakoriság (ezer): a 45, b 13, c 12, d 16, e 9, f 5 | Kódolt hossz: 224 ezer bit |
| T44 KMP | P = ababaca | π[1..7] = 0, 0, 1, 2, 3, 0, 1 |
| T44 KMP | T = abababacaba, P = ababaca | Egy találat, eltolás s = 2 |
| T46 RSA | p = 47, q = 59, e = 17; M = 327 | n = 2773, φ(n) = 2668, d = 157; C = 575, visszafejtve 327 |
| T47 számelmélet | lnko(30, 21) | 3 |
| T47 Fermat-teszt | n = 561 = 3·11·17, a = 7 | 7^560 mod 561 = 1, pedig 561 összetett (Carmichael-szám) |

## 5.4 Kapuk
| Kapu | Parancs | Feltétel |
| Story | ./gradlew check + qa-reviewer | Zöld build, minden elfogadási kritérium bizonyítékkal, nincs blocker/major megállapítás. |
| Sprint | ./gradlew sprintGate -Psprint=N | check minden modulban + CurriculumGate + probe-képek; utolsó sor: SPRINT GATE PASSED: SN. |
| Spec-egyezés | java tools/DocxExtract.java docs/spec/CodeWorld_Spec.docx . --verify-only | A spec A függelékének fájljai (a változtatás nélkülieknél) egyeznek; a szándékos eltérés a docs/decisions-ben dokumentált. |

## 5.5 VisualProbe
A DesktopLauncher --probe=<képernyő> --out=<png> --frames=<n> kapcsolókkal n frame után PNG-be menti a framebuffert és kilép. Az agentek a Read eszközzel megnézik a képet (levágott szöveg, átfedés, ékezetek, kontraszt). Grafikus kijelző nélkül a gate -PskipVisual=true-val fut, és a sprint-review ezt jelzi.

## 5.6 Generátor-, adaptív- és pedagógiai tesztek
| Szint | Mit | Eszköz | Kapu |
| Generátor-tulajdonság | témánként 10 000 seed: megoldható; pontosan egy helyes opció; minden csali egy hibás modell valódi trace-e; az opciók utóállapotai különböznek | jqwik (tulajdonságalapú teszt) | 0 sértés |
| Esetfedés | minden 3.3 kötelező eset kikényszeríthető mustCover-rel; 1 000 véletlen seedből az esetek eloszlása nem degenerált | jqwik + statisztika | minden eset ≥ 3% |
| Hibás modellek | minden hibás modell legalább egy bemeneten eltér a referenciától, és a magyarázata a saját eltérési pontjára vonatkozik | egységteszt + tartalmi ellenőrzés | 0 hiány |
| Adaptív szimuláció | szimulált tanulók (ismert θ, tanulási ráta, felejtés) 60 napon: a választott feladatok átlagos P-je 0,70–0,85; a θ-becslés 30 válasz után ±0,5-en belül | saját szimulátor (core) | mindkettő teljesül |
| Ütemező | esedékes tétel 48 órán belül sorra kerül; napi terv ≤ 15 perc becsült idő | szimulátor | teljesül |
| Szakmai átvétel | a tárgyfelelős témánként egy átvételi lapon igazolja: eljárásnevek és jelölés (A.4), arany eredmény (3.2), cél, invariáns, kötelező esetek (3.3), tévhit-magyarázatok, Próbavizsga-minták; eltérés → content-author story | docs/review/T01…T47.md, aláírt átvételi lap | mind a 47 lap elfogadva az S2 kapuig |
| Fotoreál kapu | az 5.12 kritériumai plate-enként; emberi art review kéthetente | linter + review | minden plate átment |

## 5.7 Gamifikációs korlátok tesztje
Automatikus ellenőrzés: mester szintű témára a tudáspont 10%-ra csökken; a 3. szintű tipp után a feladat nem számít bele a mesterszint-kritériumba.
A műszakban legfeljebb 2 egymás utáni feladat ugyanabból a témából; ugyanaz a feladat 24 órán belül nem ismétlődik.
Értesítés legfeljebb napi egy, csak bekapcsolva; nincs olyan képernyő, amely kihagyott nap miatt veszteséget mutat.

## 5.8 Referencia-eszközök
| Osztály | Referencia-eszköz | Adatok | Cél |
| Android minimum | Samsung Galaxy A21s (SM-A217F, 3 GB) | Exynos 850, Mali-G52 MP1, 720 × 1600 (20:9), Android 10 (12-ig frissíthető) | ≥ 30 fps, Low csomag |
| Android közép | Samsung Galaxy A35 5G (6 GB) | Exynos 1380, Mali-G68 MP5, 1080 × 2340 (19,5:9), Android 14 | 60 fps, Mid csomag |
| Android táblagép | Samsung Galaxy Tab S10 FE (SM-X520, 8 GB) | Exynos 1580, 10,9″, 2304 × 1440 (16:10), Android 15 | 60 fps, High csomag |
| 16 KB-os lapméret | Google Pixel 8 fejlesztői 16 KB-os módban; Android Studio 16 KB-os emulátor | arm64, Android 15+ | indul, nincs összeomlás |
| Asztali böngésző | Chrome/Edge, Firefox (Wasm GC és JS), Safari (JS) | aktuális stabil verziók | 60 fps |
| Mobil böngésző | Chrome Androidon (Wasm GC) a Galaxy A35-ön; Safari iOS-en (JS) | aktuális stabil verziók | ≥ 30 fps |

## 5.9 Tiltott kifejezések és kapuk
A tematikát adó tárgy neve, kódja, félévjele és az intézmény neve a kész alkalmazásban és a dokumentumokban sem szerepelhet. A kapu a kifejezéseket csak hash-ként ismeri.
| Elem | Megoldás |
| Lista | config/forbidden-terms.sha256: csak SHA-256 hash-ek kategóriával (név, kód, intézmény, félévjel); a kifejezések szövege sehol nem szerepel a repóban |
| Normalizálás | NFKD, ékezetjelek elhagyása, kisbetű, szavakra bontás minden nem betű/szám karakternél; az 1–4 egymást követő szó elválasztó nélkül összefűzve |
| Illesztés | teljes egyezés vagy előtag (a toldalékos alakokhoz, pl. „…-ből”); tagolt, kötőjeles, aláhúzásos, nagybetűs alak is fennakad |
| Hatókör | forrásfa, assets/, store/ (áruházi szövegek), docs/, tools/, a kész web-dist és az AAB; ZIP-alapú csomagok rekurzívan, bináris fájlokban UTF-8 és UTF-16LE karakterláncok (dex, resources.arsc, PNG/OGG/MP3 metaadat) |
| Eszköz | tools/ci/ForbiddenTerms.java (egyfájlos Java, függőség nélkül); ./gradlew forbiddenTerms, a check és a sprintGate része |
| Önteszt | kanári kifejezéssel: ékezetes, tagolt, toldalékos és csomagolt UTF-16LE alakot is meg kell találnia, a részleges egyezést nem; különben a kapu bukik |
| Kimenet | találatnál csak a kategória és a hely (fájl, ZIP-bejegyzés) jelenik meg; a kifejezés maga a naplóba sem kerül |
| Márkanév (v3.4) | config/forbidden-brands.sha256 és forbiddenBrands: más feladatoldal neve nem szerepelhet az alkalmazásban (forrás, asset, áruházi szöveg, csomag); a dokumentáció hivatkozhat rá (4.12) |
| Kapu | Eszköz | Mikor | Feltétel |
| Fotoreál plate-kapu | tools/art/gate | minden plate-render után | 5.12: linter 0 hiba, mikrorészlet, tónus, art review |
| UI-anyagkapu | tools/art/ui_gate.py | az UI-készlet renderje után | 6.6: linter, texelsűrűség, alfa-perem, 9-szelet geometria |
| Hangkapu | tools/audio/gate.py | minden hangbuild után | 12.8: hangosság, csúcs, varrat, mono, determinizmus |
| Eredet | :assets:audioProvenance, assets/manifest.json | check | minden asset eredete és licence nyilvántartva |
| Tiltott kifejezések, márkanév | forbiddenTerms, forbiddenBrands | check, sprintGate | 0 találat, önteszt zöld |
| Nyelvi kapuk | i18n-tesztek, hunspell, pszeudo-lokalizáció | check | kulcs- és helyőrző-egyezés, 0 ismeretlen szó, nincs levágás (2.10) |
| Feladatműhely | :core:puzzleGate | check | 10 000 seed, két független megoldás egyezik, naiv ≥ 10⁹ (4.15) |
| Sprint-kapu | sprintGate | sprint végén | a fentiek + tesztek, képernyőképek, 16 KB, csomagméret (13.2) |

# 6. Technológia és verziók
Minden verzió egyetlen helyen van: gradle/libs.versions.toml. Rögzítve 2026. december 7-én; az S1-01 story újra ellenőrzi a Maven Centralon, van-e újabb stabil patch.
| Komponens | Verzió | Megjegyzés |
| Java (toolchain) | 25 (LTS) · bytecode 17 | A foojay-resolver-convention plugin letölti. A core és a gdx options.release = 17 (TeaVM és Android D8 miatt); a lwjgl3 25. |
| Gradle (wrapper) | 9.9.1 | A legfrissebb 9.x patch. A wrapper-fájlok a B függelékből jönnek; az S1-01 a 9.9.1 saját fájljaira frissíti. Ha a gdx-teavm plugin 9.9.1-gyel nem működik, 9.7.1 (S1-13). |
| foojay-resolver-convention | 1.0.0 | Toolchain automatikus letöltése. |
| libGDX (gdx, backendek, gdx-platform) | 1.14.2 | A legfrissebb stabil kiadás (2026-06-05); minden modulban ugyanez. |
| gdx-teavm (Gradle-plugin) | 1.6.2 | libGDX 1.14.2 / TeaVM 0.15.0, Java 17+; com.github.xpenatan.gdx-teavm, gdxTeaVM {} blokk; useGL30 alapból igaz (WebGL 2). |
| Android Gradle Plugin | 9.5.1 | compileSdk = targetSdk = 36, minSdk = 26; minimum Gradle 9.6.0. |
| LWJGL3 | 3.4.3 | A gdx-liftoff 1.14.2.2 alapértelmezése; a lwjgl3 modul resolutionStrategy-val kényszeríti. |
| gdx-freetype (+ platform) | 1.14.2 | Csak ha az S1-09 szerint az alapfont nem elég. |
| JUnit (BOM) | 6.1.3 | Gradle 9 alatt a junit-platform-launcher kifejezett testRuntimeOnly függőség. |
| AssertJ | 3.27.7 | Fluent assertek. |
| ArchUnit | 1.5.1 | Architektúra-szabályok tesztként. |
| JaCoCo | 0.8.15 | Java 25 és 26 támogatás. |
| Blender (bpy modul) | 5.0.1, Python 3.11 | Fej nélküli renderelés a tools/art pipeline-hoz (pip install bpy==5.0.1). |
| numpy / scipy | 2.5.3 / 1.18.1 | A tools/audio hangszintézis rögzített verziói (tools/audio/requirements.txt); a determinizmus-teszt ezekre vonatkozik. |
| ffmpeg | 6.1 vagy újabb, libvorbis + libmp3lame | OGG Vorbis (Android) és MP3 (web) kódolás, ebur128 keresztellenőrzés. |
| Claude Code | aktuális | /goal, subagentek (.claude/agents), auto engedélyezési mód. |

## Tudatos kihagyások
Külső UI-skin (pl. VisUI): nincs; a Scene2D skin programból épül, így nincs verziókompatibilitási függőség.
Külön property-based tesztkönyvtár: nincs; a seedelt @ParameterizedTest determinisztikus és nem hoz be újabb test engine-t.
Kenney- vagy más letöltött asset: a v1-ben nincs; grafika és hang kódból készül (8., 8A. és 9. fejezet). Külső hang csak a 8A.1 engedélylistája szerint (CC0, kivételesen CC BY), eredetnyilvántartással.
Kotlin, buildSrc: nincs; három modul, modulonként rövid Kotlin DSL build-szkript.

# 7. Agentek és munkafolyamat

## 7.1 Indítás: /goal
A /goal <feltétel> parancs teljesítési feltételt állít be. Minden kör végén egy külön kiértékelő modell a transcript alapján dönti el, teljesült-e; ha nem, Claude a következő körrel folytatja. A kiértékelő nem futtat parancsot, csak azt látja, ami a transcriptben megjelent – ezért a feltétel konkrét parancskimenetekre hivatkozik (gate-sor, üres git status, tag), és a protokoll ezeket a munka végén kifejezetten lefuttatja.
A feltétel legfeljebb 4000 karakter; a borítón lévő változat ennél jóval rövidebb. Interaktív sessionben a munkakönyvtárat egyszer megbízhatónak kell jelölni (workspace trust); headless (-p) módban ez a lépés kimarad.

## 7.2 Agentek
| Agent | Felelősség | Eszközök | Modell |
| fő session (orchestrátor) | Sprint-protokoll, delegálás, SPRINT_STATUS.md, commit, merge, tag | mind | a session modellje |
| build-engineer | Gradle, verziók, wrapper, gate, VisualProbe-infrastruktúra | Read, Edit, Write, Bash, Grep, Glob | inherit |
| algo-engineer | core: algoritmusok, trace, szabályok, szintézis, tesztek (teszt először) | Read, Edit, Write, Bash, Grep, Glob | inherit |
| gdx-engineer | gdx + lwjgl3: képernyők, animáció, UI, input, hang, probe-képek | Read, Edit, Write, Bash, Grep, Glob | inherit |
| audio-designer | tools/audio, assets/audio, codeworld.audio.music: zene, jelzések, diegetikus hang, ambiens, hangkapu | Read, Edit, Write, Bash, Grep, Glob | inherit |
| puzzle-designer | codeworld.puzzle, puzzles_{hu,en}.json, sablonok: saját kétrészes feladatok, generátor, referencia- és független megoldás | Read, Edit, Write, Bash, Grep, Glob | inherit |
| content-author | Magyar szövegek, szintek, tévhitek, kvíz | Read, Edit, Write, Bash, Grep, Glob | sonnet |
| qa-reviewer | Független ellenőrzés, PASS/FAIL formátumú ítélet; fájlt nem módosít | Read, Bash, Grep, Glob | inherit |
A subagent-fájlok a .claude/agents/ alatt vannak (A függelék). Az implementáló agentek nem commitolnak: a commit az orchestrátoré, és csak a qa-reviewer PASS ítélete után történik.

## 7.3 Sprint-protokoll
Tiszta munkakönyvtár, sprint/N ág.
Ha nincs stories/SN-*.md: tervezés a 10. fejezet táblázatából a stories/_TEMPLATE.md alapján.
Story-nként: IN_PROGRESS → implementáló agent → ./gradlew check → qa-reviewer → PASS: DONE + commit; FAIL: vissza (legfeljebb 3 kör), utána BLOCKED és tovább a nem függő storyval.
Minden DONE → ./gradlew sprintGate -Psprint=N → sprint-review → merge --no-ff a main-be → git tag sprint-N.
Záró ellenőrzés a main-en: gate újra, git status --porcelain, git tag --list sprint-N – ezek kimenete a transcript utolsó eredménye.

## 7.4 Git
| Elem | Szabály |
| Ágak | main (csak sprint-merge), sprint/N (munkaág). |
| Commit | Conventional Commits story-azonosítóval: feat(S1-05): beszúró rendezés trace-szel. |
| Címke | sprint-N a merge-commiton. |
| Tiltott | git push, git remote, git reset --hard, git clean, git rebase, --no-verify – a .claude/settings.json deny szabályai is tiltják. |
| Verzió alatt | Forrás, tesztek, docs, assets/sfx/*.wav, probe-képek; nem: build/, .gradle/. |

## 7.5 Engedélyek és biztonság
Ajánlott engedélyezési mód: auto – a tool-hívásokat egy osztályozó hagyja jóvá; a kockázatos műveleteket megállítja.
A projekt .claude/settings.json allow-listája a gradlew, a kinyerő és a git munkaparancsait engedi; a deny-lista az irreverzibilis git-műveleteket tiltja.
Ha a szervezet az auto módot letiltotta: --permission-mode acceptEdits, és a Bash-parancsokat az allow-lista fedi le.

## 7.6 Folytatás
A SessionStart hook a session indulásakor és tömörítés után a SPRINT_STATUS.md-t a kontextusba tölti; a protokoll 2. lépése felismeri a folytatást. Megszakítás után ugyanaz a /goal sor újra kiadható.

# 8. Hangeffektek
Minden hang kódból szintetizálódik (codeworld.audio), a ./gradlew :core:generateSfx 44 100 Hz-es, mono, 16 bites WAV-fájlokat ír az assets/sfx/ alá. Nincs letöltött vagy licencelt hangfájl. A recepteket ennek a specnek a készítésekor egy referencia-szintetizátor ténylegesen lerenderelte: mind a 26 hang első és utolsó mintája 0 (nincs kattanás), két futás bájtra azonos, a csúcs nem lépi túl a hangerőt; összesen 461 KB.

## 8.1 Szintézis szabályai
Szegmensenként a frekvencia lineárisan változik f0-ról f1-re; a fázis folytonosan halad (fázisakkumulátor).
Hullámformák: SINE = sin(2πφ), SQUARE = φ < duty ? 1 : −1, TRIANGLE = 1 − 4·|φ − 0,5|, SAW = 2φ − 1, NOISE = determinisztikus 64 bites LCG (szorzó 6364136223846793005, növekmény 1442695040888963407, seed = id.hashCode() · 0x9E3779B97F4A7C15).
Burkoló: e(i) = min(1, i / attackMinták, (n − 1 − i) / releaseMinták); minta = hullám · e · volume, [−1, 1]-re vágva, ×32767 kerekítve.
Vibrato: f · (1 + mélység · sin(2π · vibratoHz · t)). Minden szinusz StrictMath.sin.
Futás közben a step_compare hangmagassága a Sound.play(volume, pitch, pan) pitch paraméterével az érték rangjához igazodik (0,8–1,6).

## 8.2 Katalógus
| Azonosító | Esemény | Terület | Hangerő | Recept (szegmensenként) | Hossz | Méret |
| ui_click | Gomb aktiválása | Globális | 0,35 | SQUARE 880,00 Hz, 0,040 s, att 4 ms, rel 20,0 ms, duty 0,50 | 0,040 s | 3,5 KB |
| ui_hover | Fókusz/hover gombon | Globális | 0,20 | SINE 1320,00 Hz, 0,030 s, att 4 ms, rel 15,0 ms | 0,030 s | 2,6 KB |
| ui_back | Vissza (Esc) | Globális | 0,35 | SQUARE 660,00→440,00 Hz, 0,080 s, att 4 ms, rel 30,0 ms, duty 0,50 | 0,080 s | 6,9 KB |
| ui_error | Tiltott művelet, zárolt szektor | Globális | 0,40 | SAW 220,00→160,00 Hz, 0,180 s, att 4 ms, rel 40,0 ms, vibrato 8 Hz × 0,03 | 0,180 s | 15,5 KB |
| step_compare | Compare / CompareValue (hangmagasság: érték rangja 0,8–1,6) | Tömb | 0,30 | TRIANGLE 600,00 Hz, 0,050 s, att 4 ms, rel 25,0 ms | 0,050 s | 4,3 KB |
| step_swap | Swap | Tömb | 0,35 | SQUARE 300,00→500,00 Hz, 0,090 s, att 4 ms, rel 30,0 ms, duty 0,50 | 0,090 s | 7,8 KB |
| step_write | Write / Store / eltolás | Tömb | 0,30 | TRIANGLE 500,00→420,00 Hz, 0,060 s, att 4 ms, rel 30,0 ms | 0,060 s | 5,2 KB |
| step_visit | Visit, Descend | Fák | 0,30 | SINE 700,00 Hz, 0,050 s, att 4 ms, rel 25,0 ms | 0,050 s | 4,3 KB |
| step_probe | Probe (szabad rekesz) | Hasítás | 0,25 | SQUARE 1000,00 Hz, 0,030 s, att 4 ms, rel 15,0 ms, duty 0,50 | 0,030 s | 2,6 KB |
| step_collision | Probe foglalt rekeszen, ütközés | Hasítás | 0,35 | NOISE 0,00 Hz, 0,070 s, att 4 ms, rel 30,0 ms | 0,070 s | 6,1 KB |
| step_rotate | Rotate | Fák | 0,35 | SAW 350,00→700,00 Hz, 0,120 s, att 4 ms, rel 30,0 ms | 0,120 s | 10,4 KB |
| step_recolor | Recolor | Fák | 0,30 | SINE 900,00→1200,00 Hz, 0,080 s, att 4 ms, rel 30,0 ms | 0,080 s | 6,9 KB |
| step_split | SplitChild | B-fa | 0,35 | SQUARE 500,00→250,00 Hz, 0,120 s, att 4 ms, rel 30,0 ms, duty 0,50 | 0,120 s | 10,4 KB |
| step_cell | CellCompute | DP | 0,25 | TRIANGLE 760,00 Hz, 0,035 s, att 4 ms, rel 17,5 ms | 0,035 s | 3,1 KB |
| step_shift | Shift (minta eltolása) | Szöveg | 0,30 | TRIANGLE 450,00→520,00 Hz, 0,040 s, att 4 ms, rel 20,0 ms | 0,040 s | 3,5 KB |
| step_char_match | CharCompare egyezés | Szöveg | 0,25 | SINE 1000,00 Hz, 0,030 s, att 4 ms, rel 15,0 ms | 0,030 s | 2,6 KB |
| step_modmul | SquareMultiply, DivStep | Számelmélet | 0,30 | SQUARE 640,00 Hz, 0,050 s, att 4 ms, rel 25,0 ms, duty 0,50 | 0,050 s | 4,3 KB |
| predict_ok | Helyes jóslás / lépés | Visszajelzés | 0,40 | SINE 660,00→990,00 Hz, 0,140 s, att 4 ms, rel 30,0 ms | 0,140 s | 12,1 KB |
| predict_fail | Hibás jóslás / lépés | Visszajelzés | 0,40 | SQUARE 300,00→200,00 Hz, 0,220 s, att 4 ms, rel 40,0 ms, duty 0,50, vibrato 7 Hz × 0,04 | 0,220 s | 19,0 KB |
| star_earned | Csillag megszerzése | Visszajelzés | 0,40 | SINE 1046,50→1568,00 Hz, 0,250 s, att 4 ms, rel 30,0 ms | 0,250 s | 21,6 KB |
| level_complete | Szint vége | Visszajelzés | 0,35 | SQUARE 523,25 Hz, 0,090 s, att 3 ms, rel 30,0 ms, duty 0,25 / SQUARE 659,25 Hz, 0,090 s, att 3 ms, rel 30,0 ms, duty 0,25 / SQUARE 783,99 Hz, 0,090 s, att 3 ms, rel 30,0 ms, duty 0,25 / SQUARE 1046,50 Hz, 0,180 s, att 3 ms, rel 30,0 ms, duty 0,25 | 0,450 s | 38,8 KB |
| sector_unlock | Új szektor nyílik | Szektortérkép | 0,35 | SINE 392,00 Hz, 0,110 s, att 4 ms, rel 30,0 ms / SINE 523,25 Hz, 0,110 s, att 4 ms, rel 30,0 ms / SINE 659,25 Hz, 0,110 s, att 4 ms, rel 30,0 ms / SINE 783,99 Hz, 0,200 s, att 4 ms, rel 30,0 ms | 0,530 s | 45,7 KB |
| budget_warning | Kihívás: a költségvetés 80%-a elfogyott | Kihívás | 0,35 | SQUARE 880,00 Hz, 0,080 s, att 3 ms, rel 30,0 ms, duty 0,25 / SQUARE 660,00 Hz, 0,080 s, att 3 ms, rel 30,0 ms, duty 0,25 / SQUARE 880,00 Hz, 0,080 s, att 3 ms, rel 30,0 ms, duty 0,25 / SQUARE 660,00 Hz, 0,080 s, att 3 ms, rel 30,0 ms, duty 0,25 | 0,320 s | 27,6 KB |
| exam_pass | Próbavizsga: legalább 2-es | Próbavizsga | 0,35 | TRIANGLE 523,25 Hz, 0,100 s, att 4 ms, rel 30,0 ms / TRIANGLE 659,25 Hz, 0,100 s, att 4 ms, rel 30,0 ms / TRIANGLE 783,99 Hz, 0,100 s, att 4 ms, rel 30,0 ms / TRIANGLE 1046,50 Hz, 0,100 s, att 4 ms, rel 30,0 ms / TRIANGLE 1318,51 Hz, 0,250 s, att 4 ms, rel 30,0 ms | 0,650 s | 56,0 KB |
| exam_fail | Próbavizsga: 1-es | Próbavizsga | 0,35 | SAW 392,00 Hz, 0,160 s, att 4 ms, rel 30,0 ms / SAW 329,63 Hz, 0,160 s, att 4 ms, rel 30,0 ms / SAW 261,63 Hz, 0,300 s, att 4 ms, rel 30,0 ms | 0,620 s | 53,4 KB |
| game_complete | Mind a 47 téma COMPLETE | Játék vége | 0,35 | SQUARE 523,25 Hz, 0,120 s, att 3 ms, rel 30,0 ms, duty 0,25 / SQUARE 659,25 Hz, 0,120 s, att 3 ms, rel 30,0 ms, duty 0,25 / SQUARE 783,99 Hz, 0,120 s, att 3 ms, rel 30,0 ms, duty 0,25 / SQUARE 1046,50 Hz, 0,120 s, att 3 ms, rel 30,0 ms, duty 0,25 / SQUARE 783,99 Hz, 0,120 s, att 3 ms, rel 30,0 ms, duty 0,25 / SQUARE 1046,50 Hz, 0,400 s, att 3 ms, rel 30,0 ms, duty 0,25 | 1,000 s | 86,2 KB |

# 8A. Zene, diegetikus hang, ambiens (v3.3)
A 8. fejezet 26 UI-jele változatlan. Mellé kerül a teljes hangvilág: szektoronként 5 rétegű adaptív zene, zenei jelzések, fizikai modellű diegetikus hangok és világállapotonkénti ambiensek — mind saját, determinisztikus szintézis a tools/audio könyvtárból (az A. függelékben beágyazva). A Rendezőpályaudvar teljes készlete a specifikáció készítésekor lerenderelve és mérve; a számok ebből a referencia-renderből származnak.

## 8A.1 Forráspolitika
| Forrás | Licenc | Döntés | Feltétel, indok |
| Saját szintézis (tools/audio, codeworld.audio) | saját mű | elsődleges | recept + seed + könyvtárverzió a nyilvántartásban; újragenerálható a repóból |
| Kenney hangcsomagok | CC0 1.0 | engedélyezett | kereskedelmi célra is szabad, forrásmegjelölés nem kötelező; a csomag licencfájlja a nyilvántartásba |
| Freesound — CC0 szűrővel | CC0 | engedélyezett | letöltési URL, szerző, dátum, eredeti fájl SHA-256-ja |
| Freesound / OpenGameArt — CC BY, OGA-BY | CC BY 3.0/4.0, OGA-BY | kivételesen | a Névjegy képernyő stáblistájába és a LICENSES.md-be; reviewer jóváhagyás |
| Freesound — CC BY-NC, Sampling+ | nem kereskedelmi / visszavont | kizárt | a terjesztés módja (áruház) nem zárható ki biztosan kereskedelmiként; a Sampling+ visszavont licenc |
| OpenGameArt — CC BY-SA, GPL | továbbadási kötelezettség | kizárt | a feltétel a feldolgozott assetekre is kiterjedne |
| Sonniss GDC-csomagok | jogdíjmentes EULA | kizárt a v1-ből | a nyers fájl változatlanul nem tehető közzé, így a repóból nem reprodukálható; a 2024-es feltételek AI-tanítást tiltanak |
| Generatív AI-zene és -hang | szolgáltatásfüggő | kizárt | eredet- és licencbizonytalanság; nem determinisztikus |
// assets/audio/provenance.json – egy tétel
{ "id": "mus_rail_L2",
  "file_android": "audio/android/mus_rail_L2.ogg",
  "file_web": "audio/web/mus_rail_L2.mp3",
  "source": "synth",   // vagy cc0, cc-by
  "generator": "tools/audio@<git-hash>",
  "recipe": "music.render_stems(sector=1).L2",
  "seed": 101, "license": "saját mű",
  "sha256_pcm16": "…" }

## 8A.2 Rétegek, buszok, duckolás
| Réteg | Tartalom | Szintézis | Busz / csúszka | Cél (12.7) |
| Zene | szektoronként 32 ütemes hurok 5 rétegben (L0–L4) | tools/audio/music.py | Zene | I = −18 LUFS (5. állapot) |
| Zenei jelzés | helyes jóslás, sorozat, mesterszint, világállapot-váltás — a szektor hangnemében, ütemre igazítva | music.stinger() | Zene | M = −15 LUFS |
| Diegetikus | a helyszín tárgyainak hangja (9. fejezet táblái), a trace-eseményekhez kötve | tools/audio/sfx.py | Környezet | M = −16 LUFS |
| Folyamatos diegetikus | motorok, zúgás: indul / jár (hurok) / leáll hármas | sfx.py | Környezet | I = −22 LUFS |
| Ambiens | szektor × világállapot hurok (60 s): ágy + ritka távoli események | sfx.ambience_* | Környezet | I = −28 LUFS |
| UI-jel | a v2 katalógus 26 jele (12.9) | codeworld.audio (Java) | Felület | M = −20 LUFS |
Buszok: Mester ← Zene, Környezet, Felület; három csúszka (alapállás 80% = −1,9 dB). Jelzés-duck: Zene −4 dB, 150 ms / 600 ms. Döntés-duck: L2 és L4 −6 dB 400 ms alatt, a válasz után 600 ms-mal vissza. Mester-korlátozó ≤ −1 dBTP.
Legfeljebb 12 egyidejű hang; ugyanaz a diegetikus hang 60 ms-on belül nem indul újra. Nincs ének, beszéd, narráció; hibás válaszra nincs büntető zenei jelzés.

## 8A.3 Szintézis-mag
| Modell | Mire | Lényeg |
| Karplus–Strong húr | pengetett osztinátó, hárfa, pizzicato | blokkos, vektorizált visszacsatolás; törtkésleltetés lineáris interpolációval; puha pengetés (az energia az alsó 4–14 felhangban); hangolási hiba ≤ 1 cent (mérve 110–440 Hz-en) |
| Modális szintézis | vibrafon, marimba, harang, fémes ütés, ütköző | csillapított szinuszok fizikai módusarányokkal (vibrafon 1 : 3,98 : 9,88; szabad gerenda 1 : 2,756 : 5,404 …), ütőfej-tranziens |
| Két operátoros FM | elektromos zongora | lecsengő modulációs index + rövid hangvilla-felhang (7,03 ×) |
| Sávkorlátozott fűrész (PolyBLEP) | pad, vonós | három elhangolt hang, kétpólusú aluláteresztő, lassú ADSR; vibrato 5,1 Hz |
| Zajmodellek | seprű, shaker, szél, városzaj, gördülés | szűrt, burkolt zaj; barna zaj a távoli városzajhoz |
| Szintetikus terem | zengetés minden réteghez | sávonként eltérő lecsengésű, dekorrelált zaj-impulzusválasz + korai visszaverődések; közép/oldal szélesség-korlát |
| Hurokképzés | zene, ambiens, motor | zene: a hurok utáni lecsengés az elejére hajtva (tail folding); zajágy: egyenletes teljesítményű keresztáttűnés; a szűrés mindig vágás előtt |
| Mérés | kapu | ITU-R BS.1770-4 (K-súlyozás, kapuzás), valódi csúcs 4× túlmintavételezéssel, LRA; független ellenőrzés ffmpeg ebur128-cal |

## 8A.4 Adaptív zene
| # | Szektor | Hangnem | BPM | Metrum | Hurok | L1 pulzus | L2 dallam | L3 ritmus | L4 teljesség |
| 1 | Rendezőpályaudvar | D mixolíd | 92 | 4/4 | 83,5 s | pengetett húr (KS) | vibrafon (modális) | seprű-dob, shaker, lábdob | vonós (sávkorl. fűrész) |
| 2 | Diszpécserközpont | A dór | 84 | 4/4 | 91,4 s | FM-zongora | harang/cseleszta (modális) | seprű-dob, shaker, lábdob | vonós (sávkorl. fűrész) |
| 3 | Raktárváros | E eol (moll) | 100 | 4/4 | 76,8 s | marimba (modális) | vibrafon (modális) | lábdob, shaker | vonós (sávkorl. fűrész) |
| 4 | Postahivatal | G ión (dúr) | 96 | 4/4 | 80,0 s | pengetett húr (KS) | harang/cseleszta (modális) | shaker, lábdob | vonós (sávkorl. fűrész) |
| 5 | Erdő | C líd | 72 | 6/8 | 80,0 s | pengetett húr (KS) | vibrafon (modális) | shaker, lábdob | vonós (sávkorl. fűrész) |
| 6 | Archívum | B ión (dúr) | 66 | 4/4 | 116,4 s | FM-zongora | vibrafon (modális) | seprű-dob, shaker, lábdob | vonós (sávkorl. fűrész) |
| 7 | Tervezőiroda | A ión (dúr) | 88 | 4/4 | 87,3 s | marimba (modális) | FM-zongora | shaker, lábdob | harang/cseleszta (modális) |
| 8 | Jeltorony | C♯ eol (moll) | 108 | 4/4 | 71,1 s | pengetett húr (KS) | FM-zongora | lábdob, shaker | harang/cseleszta (modális) |
| 9 | Trezor | D eol (moll) | 80 | 4/4 | 96,0 s | marimba (modális) | harang/cseleszta (modális) | lábdob, shaker | vonós (sávkorl. fűrész) |
| Állapot | Aktív rétegek | Mért I |
| 1. | L0 | −23,35 LUFS |
| 2. | L0 + L1 | −21,22 LUFS |
| 3. | L0 + L1 + L2 | −19,92 LUFS |
| 4. | L0 + L1 + L2 + L3 | −18,53 LUFS |
| 5. | L0 + L1 + L2 + L3 + L4 | −18,00 LUFS |
| Módprofil | Mely módokban | Rétegek |
| Fókusz | Megfigyelés, Jóslás, Kiegészítés, Kvíz, Próbavizsga | L0 + L1 (−3 dB); L2 csak feladatok között |
| Gyakorlás | Végrehajtás, Végtelen gyakorlás, Gyakorlópálya | minden feloldott réteg; L3 −6 dB |
| Lendület | Végtelen műszak, Heti kihívás | minden feloldott réteg |
| Mesterpróba | Mesterpróba | L0 + L1 (−6 dB) |
| Szabad | menü, szektortérkép, Fotómód | minden feloldott réteg |
Rétegváltás a következő ütemhatáron, 1 ütemnyi egyenletes teljesítményű áttűnéssel; világállapot-emelés után az új réteg a következő 4 ütemes frázishatáron, 2 ütem alatt úszik be, előtte a worldstate jelzés szól. Jelzések a következő ütésre igazítva, a szektor tonikáján.

## 8A.5 Diegetikus hangok és ambiensek
| Hang | Kiváltó esemény | Modell | Hossz | M (LUFS) | TP (dBTP) | Késés (ms) |
| kerékcsikorgás | SHIFT vége (megállás) | kerékmódusok 2,15 / 3,42 / 5,23 kHz, remegő frekvencia + gördülési zaj | 1,70 s | −16,0 | −12,2 | 2,2 |
| ütközőcsattanás | kocsi összekapcsol (WRITE) | acélgerenda-módusok (1 : 2,756 : 5,404 …), ütési tranziens, 55 Hz-es lökés | 1,30 s | −16,2 | −3,0 | 0,0 |
| darumotor indul | kulcs felemelése | 100 Hz-es zúgás felharmonikusai + 980 Hz-es horonyfrekvencia felfutó fordulattal | 1,20 s | −16,0 | −9,8 | 0,4 |
| darumotor jár | daru mozgás közben | ugyanez állandó fordulaton, varrat nélküli hurok | 4,00 s | −21,9 | −16,0 | 0,0 |
| darumotor leáll | kulcs letétele előtt | lefutó fordulat, a nyüszítés a fordulat négyzetével halkul | 1,40 s | −16,0 | −7,9 | 0,0 |
| konténer-koppanás | konténer letétele | üreges doboz alacsony módusai (68–388 Hz) + zörgés | 1,10 s | −16,4 | −3,0 | 0,0 |
| távoli tolatási kürt | ambiens esemény, 5–11 s-onként | kéthangú nádsíp formánsokkal, távolság: aluláteresztés + terem | 2,60 s | −16,0 | −8,6 | 1,8 |
| Szektor | Hang a 9. fejezetből → modell |
| Diszpécserközpont | relékattanás → modális fém + rövid zaj; telefoncsengés → kétharangos modális + 25 Hz-es kalapács-moduláció; izzózúgás → 100 Hz felharmonikusok |
| Raktárváros | targonca → motorhármas (indul/jár/leáll); kötél suhanása → szűrt zaj Doppler-söpréssel; láda koppanása → fa-módusok |
| Postahivatal | papír suhanása → szűrt zaj-burok; fa rekesz → fa-módusok; bélyegző → gumi + fa ütés; óra ketyegése → modális kattanás (ambiens) |
| Erdő | avar → szemcsés zaj-rácsszintézis; kötél nyikordulása → stick-slip modell; fémkorong → modális; madarak → FM-csiripelés |
| Archívum | lámpazúgás → 100 Hz; doboz csúszása → súrlódási zaj; polc nyikorgása → stick-slip; távoli csöpögés → rezonáns kattanás + terem |
| Tervezőiroda | kréta/ceruza → sávszűrt zaj, nyomásburok; körző kattanása → modális; csésze letétele → kerámia-módusok |
| Jeltorony | relé és távíró → modális kattanás-sorozat; mutató sercegése → finom zaj; csengő → harang-modális; szél → szűrt zaj |
| Trezor | tárcsa kattanása → modális; zárnyelvek → fém-módusok + súrlódás; ajtózsanér → stick-slip; szellőző → szűrt zaj (ambiens) |

## 8A.6 Lejátszás, formátumok, méret
| Platform | Motor | Zene | Rövid hangok | Memória (számított) |
| Android | AudioTrackMusicEngine: saját keverőszál, stem-enként MediaCodec streaming dekóder, mintapontos rétegkeverés | 5 stem, OGG Vorbis q4, 48 kHz sztereó | libGDX Sound (SoundPool), WAV 16 bit | dekóder-pufferek, < 4 MB |
| Web, teljes | WebAudioMusicEngine: AudioBufferSourceNode-ok ugyanazzal a start(when)-del, loopStart/loopEnd mintában | állapot-ágy + L2 dallam, MP3 128 kbps | Web Audio, WAV 16 bit | 2 × 32 MB, áttűnéskor 3 × 32 MB |
| Web, takarékos | ugyanaz; navigator.deviceMemory < 4 vagy iOS | csak állapot-ágy; döntés-duck a teljes zenére (−3 dB) | Web Audio | 1 × 32 MB, áttűnéskor 2 × 32 MB |
| Asztali (fejlesztés) | GdxAudioDeviceMusicEngine | WAV stemek | libGDX | — |
Web: a hurok elé és mögé 4096 mintányi körbefordított tartalom; loopStart/loopEnd mintában a manifestből; indításkor a calib_impulse.mp3 (impulzus a 4800. mintán) dekódolásával mért eltolással korrigálva; a Playwright-teszt Chrome, Firefox, Safari alatt méri.
| Tétel | Android (OGG) | Web (MP3) | Számítás alapja |
| Zene, 9 szektor | 48,5 MB | 83,8 MB | a Rendezőpályaudvar mért bitrátája × szektoronkénti hurokhossz; Android 5 stem, web 7 fájl |
| Ambiens, 9 × 5 állapot | 31,4 MB | 31,0 MB | a mért 60 s-os ambiens mérete × 45 |
| Diegetikus + jelzések | 3,2 MB | 3,5 MB | a Rendezőpályaudvar mért készlete × 9 |
| Összesen | 83,1 MB | 118,4 MB | web: szektoronként lustán töltve, Service Worker gyorsítótárral; egy szektor első belépése ≈ 4 MB |

## 8A.7 Hangosság és akadálymentesség
| Kategória | Mérőszám | Cél | Valódi csúcs |
| Zene (5. állapot) | integrált (I) | −18 LUFS ± 0,5 | ≤ −1 dBTP |
| Zenei jelzés | max. momentán (M, 400 ms) | −15 LUFS ± 0,5 | ≤ −1 dBTP |
| Diegetikus esemény | M | −16 LUFS ± 0,5 | ≤ −3 dBTP |
| Folyamatos diegetikus | I | −22 LUFS ± 0,5 | ≤ −3 dBTP |
| Ambiens | I | −28 LUFS ± 0,5 | ≤ −6 dBTP |
| UI-jel | M | −20 LUFS ± 1 | ≤ −3 dBTP |
| Teljes kimenet | I, 60 s játékhelyzet | −18 LUFS ± 2 | ≤ −1 dBTP |
| Esemény | Minta | Esemény | Minta |
| helyes jóslás | 1 × 20 ms | csillag / mesterszint | 30 ms / 2 × 30 ms |
| hibás válasz | 2 × 20 ms, 60 ms szünet | szektor-feloldás, világállapot | 3 × 15 ms |
Három csúszka + Némítás; Mono kapcsoló ((L + R) / 2); hangfeliratok a jelzésekhez; startle-korlát: M ≤ −12 LUFS; minden hangnak vizuális párja van.

## 8A.8 Hangkapu
| Szabály (tételenként) | Küszöb |
| hangosság a kategória céljához | ± 0,5 LU |
| valódi csúcs | kategória-plafon |
| kodek utáni csúcs (OGG) | ≤ −1 dBTP |
| kodek utáni hangosság-eltérés | ≤ 0,3 LU |
| egyenáram | ≤ 0,001 |
| mono-veszteség | ≤ 3 LU |
| ütés-jellegű hang késése | ≤ 5 ms |
| startle-korlát (M) | ≤ −12 LUFS |
| varrat: ugrás a hurokponton | ≤ max(4; 1,25 × legélesebb belső ütemhatár) |
| varrat: spektrális fluxus | ≤ 1,25 × belső max. |
| Globális feltétel | Mért |
| állapotlépcső monoton, ≤ 2,5 LU | 2,13, 1,30, 1,39, 0,53 LU |
| 1. állapot ≥ −25 LUFS | −23,35 LUFS |
| teljes kimenet −18 ± 2 LUFS, ≤ −1 dBTP | −17,81 LUFS |
| determinizmus (két render bitre egyezik) | igen |
| saját mérés vs. ffmpeg ebur128 | −18,0 / −18,0, −28,0 / −28,0, −17,4 / −17,4, −17,8 / −17,8 |
| MP3 dekóder-eltolás (ffmpeg) | 0 minta |
| Tétel | I | TP | OGG | MP3 |
| mus_rail_state1 | −23,4 | −11,1 | 826,6 kB | 1308,0 kB |
| mus_rail_state5 | −18,0 | −4,7 | 1275,3 kB | 1308,0 kB |
| stg_rail_worldstate | −18,7 | −5,6 | 78,4 kB | 79,1 kB |
| amb_rail_state3 | −28,0 | −11,3 | 714,7 kB | 705,9 kB |
| rail_crane_loop | −22,0 | −16,0 | 39,5 kB | 66,0 kB |
pip install -r tools/audio/requirements.txt   # numpy, scipy (+ matplotlib az ábrákhoz)
python3 tools/audio/build_reference.py build/audio
python3 tools/audio/gate.py build/audio/gate_audio.json      # AUDIO GATE PASSED (33 tétel)
python3 tools/audio/figures.py build/audio build/audio/img

# 9. Vizuális nyelv: fotorealisztikus, előre renderelt 2.5D

## 9.1 Elvek
Minden környezet és objektum előre renderelt kép a tools/art pipeline-ból (Blender 5.0.1 bpy modul, Cycles CPU, 40 minta, OpenImageDenoise, AgX). Kézzel rajzolt bináris grafika nincs a repóban; minden kép kódból, seedből, reprodukálhatóan készül.
Rétegek: 20:9-es plate (objektumok nélküli környezet) + slot-sprite-ok (objektum a rekeszpozícióban, a plate kamerájával) + árnyék- és emissziós passz + UI-réteg. A matt üveg panelek a plate elmosott változatát használják.
Felbontási szintek: 1600 × 720 („alacsony”), 2400 × 1080 („közép”), 3200 × 1440 („magas”); a 16:9-es középső rész az akció-biztos terület, minden adatszerkezet-elem ott van.
A tervezési nézet 1600 × 900 (16:9): a plate-kamera függőleges látószöge megegyezik a 16:9-es kamera látószögével (lib3d.plate_camera()), így a 20:9-es plate középső része pontosan a tervezési nézet.

## 9.2 Fotorealizmus mint minőségi kapu
Egy plate csak akkor kerülhet csomagba, ha az automatikus ellenőrzéseken és az art review-n átment. A kapu része a sprint-kapunak (A-sáv). Eszközök: tools/art/lib3d.py (normalize_materials, lint), tools/art/gate/metrics.py, tools/art/gate/lint_all.py.
| Kritérium | Követelmény (küszöb) | Ellenőrzés |
| Albedó | nem fémes felület bázisszíne 0,03–0,85 lineáris luminancia; a pipeline anyag-normalizálója a tartományba skáláz, a linter 0 eltérést enged | lib3d.normalize_materials, lib3d.lint |
| Mikrorészlet | 1600 × 900-as 16:9 nézetben a nem-égbolt 200 × 200 px-es ablakok Laplace-varianciája (8 bites luminancia): 10. percentilis ≥ 15 és medián ≥ 50; égbolt = a render alfa-maszkja. A szektor referencia-fényén (nappali, 2–3. állapot) kötelező; az 1., 4. és 5. állapotban (köd, alkony, éjszaka) ugyanaz a geometria és anyag, ott a fény és a pára csökkenti a helyi kontrasztot, ezért a mért érték tájékoztató | gate/metrics.py |
| Tónus | csúcsfény-levágás (bármely csatorna ≥ 254) < 0,5% pixel; teljesen fekete (L ≤ 2) < 10% pixel; AgX | gate/metrics.py |
| Fény | egy fizikailag hihető fő fényforrás + égbolt vagy motivált belső fények; ambiens kitöltés (háttér luminancia × erősség) ≤ 0,05 | lib3d.lint |
| Kamera | perspektivikus objektív 28–55 mm, mélységélesség bekapcsolva; ortografikus csak a Tervezőiroda rajzlapja | lib3d.lint |
| Kopás, szennyeződés | élkopás és AO-vezérelt piszok minden festett fémen és fán | art review |
| Referencia | anyagonként ≥ 2 valós referenciafotó a look-dev során; egymás melletti összevetés | art review |
| Méretarány | méterben modellezett jelenetek valós arányokkal (sín, ajtó, rekesz, lámpaoszlop, polc) | art review |

## 9.3 Világállapotok
Minden szektor öt renderelt állapotban létezik; a látható állapotot a szektor témáinak átlagos tudásszintje választja ki. A jelenet-szkriptek --world N kapcsolóval állítják elő (a Rendezőpályaudvar referencia-megvalósítása a tools/art/railyard.py).
| Állapot | Feltétel (átlagos tudásszint) | Nap / fő fény | Pára sűrűség (1/m) | Távoli kocsik | Expozíció | Különleges |
| 1 Hajnal | [0; 1) | 1,2°, 0,9, #ffb88a | 0,010 (9 m-es talajköd) | 0 | +0,4 | köd a vágányok felett |
| 2 Reggel | [1; 2) | 8°, 3,0, #ffd6a8 | 0,0012 | 3 | 0 | — |
| 3 Nappali üzem | [2; 3) | 16°, 3,8, #ffdcb4 | 0,0004 | 7 | 0 | a játék alapállapota |
| 4 Esti műszak | [3; 4,5) | 0,8°, 1,6, #ff8a4a + 7 reflektor | 0,0006 | 7 | 0 | munkafények a kocsik alatt |
| 5 Éjszakai teljes üzem | [4,5; 5] | hold 0,25 + 17 reflektor | 0,0008 | 9 | +1,6 | nedves burkolat, jelzőfények |
| Szektor | 1 | 2 | 3 | 4 | 5 |
| Diszpécserközpont | sötét terem, egy izzó | ügyeleti fény, fél tábla | teljes tábla, fénycsövek | esti ügyelet, asztali lámpa | csúcsforgalom: minden izzó ég |
| Raktárváros | zárt csarnok, por a fénysávban | tetőablak-fény, kevés láda | teli polcok, targonca | esti műszak, sárga lámpák | éjszakai rakodás, villogó jelzők |
| Postahivatal | leengedett redőny, hajnali fény | nyitás, első levelek | teli rekeszfal | esti zárás, zöld lámpa | ünnepi csúcs, csomaghalmok |
| Erdő | köd a tisztáson | reggeli fénysugarak | nyári dél, foltos fény | őszi naplemente | holdfény, szentjánosbogarak |
| Archívum | sötét alagsor, egy lámpa | ablakfény, porszemek | teljes világítás | esti olvasólámpa | minden fiók rendezve, réz csillogás |
| Tervezőiroda | üres asztal, hajnali fény | első vázlatok | teljes tervrajz, körző | esti rajzlámpa | kész tervek a falon |
| Jeltorony | ködös hajnal | reggeli jelforgalom | teljes műszerfal | alkonyat, ablakfény | éjszakai vihar, minden jelzőfény |
| Trezor | zárt ajtó, egy spot | szolgálati fény | teljes világítás | esti őrjárat | nyitott ajtó, fény a páncélteremben |

## 9.4 UI-réteg: a kezelőszervek is renderelt tárgyak
A fotorealizmus a felületre is vonatkozik: minden kezelőszerv, panel és kijelző fizikai anyagból renderelt tárgy ugyanabban a pipeline-ban, ugyanazzal az anyag-linterrel, mint a világ. Vektoros csak a szöveg (MSDF) és a fókuszgyűrű; a fotorealizmus nem mehet az olvashatóság rovására.
| Kérdés | Szabály |
| Olvashatóság | a szöveg kontrasztja a tényleges (homályosított, tónusozott) háttéren mérve ≥ 4,5 : 1, nagy szövegnél ≥ 3 : 1; a renderelt tárgyon lévő felirat színe világos/sötét jelöltből a valódi háttér alapján választódik, ha a tervezett szín a küszöb alatt maradna; a képernyőkép-teszt számolja (13) |
| Állapot | minden interaktív elem minden állapota külön render (alap, rámutatás, lenyomva, tiltott, fókusz); nincs futásidejű „szürkítés” szűrővel |
| Fókusz | a fókuszgyűrű az egyetlen vektoros díszítőelem: 3 u széles, signal szín, a tárgy körvonalát követi (akadálymentesség) |
| Méretezés | NinePatch: a sarkok változatlanok, élek és közép legfeljebb 2,0× nyújtva; nagyobb panelhez nagyobb alapméretű render (S, M, L) |
| Sűrűség | 1×, 2×, 3× sprite-ok; a futásidő a nézet magasságából választ (ceil(h / 900)); a texel : pixel arány minden referencia-eszközön ≥ 1 (6.6) |
A UI-anyagkészlet (tools/art/ui_kit.py, 3× sűrűségű render átlátszó háttérrel és árnyékfogó síkkal) és a UI-kapu (tools/art/gate/ui_gate.py) eredménye a referencia-renderből:
| Elem | Leírás | 1× méret (px) | 9-szelet B/J/F/L (1× px) | Mikrorészlet (2×) |
| Matt üveg panel | csiszolt alumínium keret, 4 csavar, mikrokarcos üveg; a plate homályosított képe átlátszik | 405 × 275 | 37 / 37 / 37 / 37 | 290,6 |
| Papírkártya | kétrétegű karton, csipesz; tévhit-kártya, jegyzet | 275 × 265 | 52 / 37 / 37 / 37 | 12,9 |
| Zománctábla | pattogzott élű zománc, sárgaréz szegecsek; felirat nélkül renderelve, a szektor neve vektoros réteg (HU/EN) | 345 × 110 | 32 / 32 / 47 / 47 | 93,4 |
| Lapozós számjegy | Solari-modul, nyugalmi állapot; HUD-számláló | 110 × 140 | — | 2,4 |
| Lapozós számjegy, lapozás közben | a lehulló lap 60°-nál; az animáció köztes kockája | 110 × 140 | — | 2,8 |
| Gomb — alap | sárgaréz perem, zománcozott sapka | 115 × 115 | — | 21,4 |
| Gomb — rámutatás | meleg LED-gyűrű a perem alatt | 115 × 115 | — | 30,9 |
| Gomb — lenyomva | a sapka 0,7 egységgel lejjebb, kisebb kontaktárnyék | 115 × 115 | — | 23,2 |
| Gomb — tiltott | matt, telítetlen sapka | 115 × 115 | — | 6,0 |
| Kapcsoló — KI | bakelitgombos acélkar sárgaréz lapon; IEC be/ki jel (I / O), nyelvsemleges | 110 × 150 | — | 3,4 |
| Kapcsoló — BE | a kar a másik végállásban | 110 × 150 | — | 3,4 |
| Műszer — tudásszint | zománc számlap 0–5, piros mutató, fedőüveg; a címke vektoros réteg | 235 × 235 | — | 14,2 |
| Tolószabályzó — hangerő | alumínium lap, gumi fogantyú bordákkal | 430 × 80 | 40 / 40 / 15 / 15 | 127,8 |
| Lámpasor — tudásszint | 5 jelzőlámpa, 3 ég | 345 × 85 | — | 6,1 |
| Ellenőrzés | Eredmény |
| anyag-linter (albedó 0,03–0,85, környezeti fény) | 0 hiba |
| texel : pixel ≥ 1 minden referencia-eszközön | teljesül |
| premultiplikált tárolás, átlátszó pixel szín nélkül | teljesül |
| 9-szelet beszúrás < 90% méret | teljesül |
| mikrorészlet ≥ 2,0 (lapos kontroll: 0,0) | teljesül |
| UI-kapu | PASS |
| Eszköz | Nézet | Sűrűség | Texel : pixel |
| Galaxy A21s | 720 px | 1× | 1,60 |
| Galaxy A35 5G | 1080 px | 2× | 2,14 |
| Galaxy Tab S10 FE | 1440 px | 2× | 1,60 |
| asztali 1080p | 1080 px | 2× | 2,14 |
| asztali 1440p | 1440 px | 2× | 1,60 |
| asztali 4K | 2160 px | 3× | 1,60 |
Futásidejű kompozitálás alulról: plate → a plate homályosított, tónusozott kivágata a matt üveg alatt (Kawase, 4 menet) → premultiplikált sprite kontaktárnyékkal → vektoros szöveg és fókuszgyűrű. Referencia-modell: tools/art/ui_hero_mock.py (a szöveg-kontrasztot a valódi háttéren méri).
| Réteg (alulról) | Forrás | Futásidőben |
| 1. plate | plates/rail_predict | statikus kép, parallaxis |
| 2. homályosított kivágat | a plate a panel alatt | Kawase 4 menet, füstüveg-tónus × 0,64 (világos háttér előtt × 0,48), enyhe hideg eltolás |
| 3. kontaktárnyék | a sprite alfája | premultiplikált keverés |
| 4. tárgy-sprite | assets/ui/kit | NinePatch / állapotváltás; a szektorfény tónusa |
| 5. szöveg, fókuszgyűrű | MSDF-betű, tokenek | éles minden sűrűségen |
A tokenek (assets/ui/tokens.json) a színeket, méreteket, mozgást adják; a skin a panelek és gombok helyén a készlet NinePatch-sprite-jaira hivatkozik. Inter betűcsalád, JetBrains Mono a pszeudokódhoz; a szektorok színkódja a térképen és a fejlécben.
Állapotnyelv minden módban azonos: vizsgált (◆, borostyán), kulcs (▲, kék), helyén (✓, zöld), hiba (✕, piros); a szín mellett mindig alak is jelöl (színtévesztő-barát).
Magyar ékezetes font kötelező (ő, ű); a pszeudokód-panel a tankönyvi jelölést követi (hossz[A], kupac-méret[A], ←, NIL).

## 9.5 UI-komponensek és design-tokenek
A méretek u egységben értendők a Tágas osztályban (1600 × 900 u referencia-nézet). A komponensek Scene2D-widgetek egy közös skin-ből; minden szín, méret és mozgás a tokenfájlból (assets/ui/tokens.json) jön, amelyből a build a skin JSON-t és a UiTokens Java-osztályt generálja.
| Komponens | Tágas (u) | Kompakt (dp) | Szabály |
| Gomb | magasság 64, vízszintes belső margó 30 | 52 | egy képernyőn legfeljebb egy elsődleges gomb |
| Ikongomb | 64 × 64, ikon 28 | 52 × 52, ikon 24 | mindig van szöveges tooltipje és akadálymentes neve |
| Címke (chip) | magasság 36 | 32 | csak információ, nem kattintható — kivéve szűrőként |
| Kapcsoló / csúszka | 64 × 36 / sáv 6, fogantyú 28 | 56 × 32 / 6, 28 | értékváltás azonnal hat, nincs „Mentés” gomb |
{
  "color": {
    "bg.depth": "#0E1116", "panel.base": "#1A1E24", "panel.tint": [0.62, 0.74],
    "text.1": "#F4F1EA", "text.2": "#B9B3A7", "text.cap": "#9C968A",
    "signal": "#F2B233", "key": "#7AA7FF",
    "ok": "#3FBF7F", "bad": "#E5484D", "info": "#4FB0C6"
  },
  "radius": { "button": 16, "panel": 22, "chip": 18, "card": 16 },
  "size":   { "button.h": { "tagas": 64, "kozepes": 56, "kompakt": 52 },
              "touch.min.dp": 48, "grid": 8 },
  "motion": { "step.ms": 280, "panel.ms": [220, 160], "ease": [0.2, 0, 0, 1] }
}
| Komponens | Viselkedés |
| Válaszkártya | Koppintás kiválaszt (nem küld be). Beküldés az „Ellenőrzés” gombbal vagy Enter-rel; dupla koppintás = kiválasztás + beküldés. Kiértékelés után a helyes kártya mindig zöld lesz, a nem választottak elhalványulnak. |
| HUD-metrika | Az érték változáskor 120 ms-ig felnagyul (1,15×). A metrikák készlete szintfüggő: a szint adatfájlja sorolja fel (pl. hasításnál „Kipróbálás”). |
| Idővonal | Egy osztás = egy trace-lépés. Jóslás módban az aktuális döntési pont utáni szakasz zárolt, amíg nem válaszolt. |
| Pszeudokód-panel | A tankönyvi pszeudokód, 1-től számozott sorokkal; a végrehajtott sor borostyán sávval kiemelve. Kompakt osztályban lenyitható fiók. |
| Változófigyelő | A változók a pszeudokód neveivel; a kulcs kék, a vizsgált elem borostyán — ugyanaz a színkód, mint a 3D jeleneten. |
| Tömbnézet | Az adatszerkezet absztrakt alakja (tömb, fa, tábla) a fizikai jelenet mellett: a jelenet és a tankönyvi ábra közötti hidat adja. |
| # | Elem | Akadálymentes név (példa) | Billentyű |
| 1 | Szünet menü | „Szünet” | Esc |
| 2–5 | Válaszkártyák A–D | „A válasz: a 6-os konténer egy hellyel jobbra gördül” | 1–4, ↑/↓ |
| 6 | Ellenőrzés | „Ellenőrzés, kiválasztva: A” | Enter |
| 7 | Tipp | „Tipp, 3-ból 0 felhasználva” | H |
| 8 | Idővonal | „13. lépés a 31-ből, következő döntési pont: 14.” | ←/→ |
| 9 | Pszeudokód-panel | „5. sor: while i nagyobb mint 0 és A[i] nagyobb mint kulcs” | C (ki/be) |
| Elem | Megjelenés | Eltűnés | Hang / haptika |
| Tévhit-visszajelzés | hibás válasz után 200 ms-mal, a válaszpanel helyén | csak gombbal | predict_fail · dupla rövid rezgés |
| Helyes válasz | azonnal, a jelenet felett középen | 1,6 s után magától | predict_ok · rövid rezgés |
| Útmutató buborék | egy funkció első használatakor, legfeljebb 3 lépés | koppintás bárhová | — |
| Megerősítő párbeszéd | visszafordíthatatlan műveletnél (kilépés, adattörlés) | gombbal; Esc = mégse | ui_click |
| Szektorkártya | a szektortérképen; a gyűrű a teljesített témák aránya | — | sector_unlock feloldáskor |
| Osztály (gdx modul) | Alap | Megjegyzés |
| OptionCard | Button | állapotok: alap, kiválasztott, helyes, hibás, halvány; a tévhit-azonosítót hordozza |
| MetricTile | Table | érték + címke + ikon; változáskor scaleTo akció |
| TimelineBar | Widget | saját rajzolás ShapeDrawer-rel; húzás, döntésipont-ugrás |
| CodePanel | Table | monospace MSDF-betű; kiemelt sor animált háttérrel; Kompaktban fiók |
| WatchPanel · ArrayStrip | Table | a trace aktuális állapotából frissül, nem a jelenetből |
| MisconceptionCard · Toast | Window · Container | szöveg a misconceptions_hu.json-ból |
| FrostedPanel | Drawable | a plate elmosott textúráját rajzolja a képernyő-pozíció szerinti UV-val + tónus |
| SectorCard · ProgressRing | Button · Widget | zárolt / elérhető / folyamatban / teljesítve |

## 9.6 Képernyők (S01–S21)
Minden képernyő a Tágas osztályban (1600 × 900 u) tervezett; a számozott elemek a PDF képernyőterveinek jelölései. A képernyőket a VisualProbe --probe=<név> kapcsolója rendereli képernyőképpé.

### S01 – Betöltés és első indítás
Kontextus: Web · első indítás · példaállapot
1. Márka: Anton + borostyán; a háttér a szektortérkép renderje, sötétített vignettával.
2. Kétszintű folyamatjelző: felül az alkalmazás (JS vagy Wasm GC), alatta az első szektorcsomag letöltése, valós bájtszámmal.
3. Tipp-kártya: véletlen elméleti tény a feloldott témákból; betöltés közben is tanul a játékos.
4. Hang-engedélyezés: web: a WebAudio csak gesztus után indul; Androidon nem jelenik meg.
5. Verzió: build hash a hibajelentésekhez.
Viselkedés:
A shell betöltése után azonnal megjelenik; a csomagletöltés a háttérben fut.
Ha a betöltés 8 s-nál tovább tart, megjelenik a „Lassú kapcsolat — alacsony minőség?” javaslat.
Első indításkor a betöltés után adatvédelmi kártya következik (telemetria alapból ki), majd a Főmenü.
Állapotok és szélső esetek:
Offline első indítás: „Az első indításhoz internet kell” + Újra gomb.
Megszakadt letöltés: folytatás a letöltött bájttól (HTTP Range).
Wasm hiba: automatikus visszaváltás a JS buildre, naplózva.
Elfogadási feltételek:
Web: első interakció ≤ 6 s 20 Mbit/s-on, hideg gyorsítótárral.
A folyamatjelző soha nem áll 100%-on 1 s-nál tovább.
Android: hidegindítás ≤ 3 s a referencia minimum eszközön.

### S02 – Főmenü
Kontextus: Minden platform · visszatérő játékos · példaállapot
1. Márka és tárgy: a háttér a pályaudvar alacsony nézőpontú renderje; a bal oldali sötétítés a panelek kontrasztjáért van.
2. Folytatás-kártya: pontosan a megszakított lépéstől indít; a folyamatjelző a trace-lépések aránya.
3. Fő menüpontok: a fókusz (kék keret) billentyűzettel/kontrollerrel mozgatható; zárolt pont oka látható.
4. Profil, állapot, nyelv: helyi profil becenévvel; offline jelzés tájékoztató, nem hiba; a nyelvkapcsoló (HU · EN) azonnal vált, újraindítás nélkül (2.10).
5. Mai ismétlés: az ütemező napi adagja; a tévhit-azonosítók mutatják, miből jön.
Viselkedés:
Indításkor a „Folytatás” kártya kap fókuszt.
A háttér 30 s-onként lassan változik (fényállapot-áttűnés); „Kevesebb mozgás” módban statikus.
Android vissza-gesztus: kilépés megerősítéssel.
Állapotok és szélső esetek:
Új játékos: a Folytatás helyén „Kezdés: Rendezőpályaudvar”.
Nincs esedékes ismétlés: a kártya „Mára kész” állapotot mutat.
Teljesített játék: a Próbavizsga kerül előre.
Elfogadási feltételek:
Minden menüpont egy koppintással/kattintással elérhető.
Kompakt osztályban a menü ugyanezekkel az elemekkel, egy oszlopban (8. fejezet).
Képernyőkép-teszt mind a négy osztályban.

### S03 – Szektortérkép
Kontextus: Minden platform · 1–2. szektor elérhető · példaállapot
1. Fejléc: összesített haladás; a Próbavizsga zárolt, amíg egy szektor sincs teljesítve.
2. Próbavizsga-gomb: letiltott állapot + lakat; rámutatásra/hosszú nyomásra kiírja a feltételt.
3. Aktív szektor: vastag szektorszínű keret, folyamatjelző a teljesített témák arányával.
4. Zárolt szektor: üvegbúra a renderben + lakat a címkén; a feltétel buborékban.
5. Szektorcímke: a dioráma-elem elé rögzített UI-címke; Kompakt osztályban csak szám + ikon.
6. Kiválasztott szektor: belépés vagy a témalista; a kártya a kiválasztást követi.
Viselkedés:
Koppintás egy diorámára = kiválasztás (2. koppintás = belépés).
Feloldáskor a búra felemelkedik (0,8 s), majd sector_unlock hang.
A még le nem töltött szektor címkéjén letöltés-ikon; belépéskor letöltés indul.
Állapotok és szélső esetek:
Zárolt szektorra koppintás: buborék a feltétellel, belépés nincs.
Letöltés közben a búra mögött folyamatjelző gyűrű.
Minden szektor kész: arany fény a diorámán, „Próbavizsga” kiemelve.
Elfogadási feltételek:
A 9 szektor bármelyike legfeljebb 2 lépésből elérhető.
A címkék a 20:9 és 4:3 kivágásban sem lógnak ki a képből.
A búrák renderje átlátszó: a zárolt szektor tartalma is felismerhető.

### S04 – Szint-eligazítás
Kontextus: Minden platform · T03, 2. szint
1. Téma-azonosító: T-kód és szektor; a tankönyvi fejezet hivatkozása a cím alatt.
2. Cél: egy mondatban, a világ nyelvén és a tankönyv nyelvén is (kulcs).
3. Bemenet: absztrakt tömbnézetben, 1-től indexelve — ugyanaz, mint a Végrehajtás tömbnézete.
4. Módlépcső: teljesített, aktuális és zárolt módok; a zárolt mód feltétele kiírva.
5. Csillag-feltételek: a szint indítása előtt ismert, mi számít jó eredménynek.
6. Indítás: az egyetlen elsődleges gomb; Enter.
Viselkedés:
A háttér a szint plate-jének elmosott változata: a játékos már látja, hová érkezik.
Módot váltani csak feloldott módra lehet; a zárolt sorra koppintás a feltételt villantja.
Az eligazítás átugorható, ha a szintet már teljesítette („Ne mutasd újra”).
Állapotok és szélső esetek:
Kihívás szinten a bemenet „?” — csak a méret és a keret látszik.
Hiányzó szektorcsomag: az Indítás helyén letöltésjelző.
Hosszú témacím: két sorra tördel, nem kicsinyít.
Elfogadási feltételek:
A bemenet és a csillag-feltételek a szint adatfájljából jönnek, nem kódból.
Billentyűzettel: Tab sorrend cél → módok → Vissza → Indítás.
A szöveg 140%-os méretnél sem lóg ki a panelből.

### S05 – Megfigyelés
Kontextus: Diszpécserközpont · T10 Elsőbbségi sor · max-kupac ⟨16, 14, 10, 8, 7, 9, 3, 2, 4, 1⟩
1. Szintfejléc: Megfigyelés mód: nincs pontozás.
2. HUD: ebben a szintben összehasonlítás és csere számlálódik.
3. Pszeudokód: teljes eljárás; a futó sor kiemelve, a hívott eljárás (Maximum-kupacol) koppintásra kinyílik.
4. Narráció: felirat minden lépéshez; hangos narráció nincs, a felirat a képernyőolvasónak is elérhető (élő régió).
5. Kulcs: a gyökér lámpája = A[1]; a kupacsorrend fában és a tömbben egyszerre látszik.
6. Utolsó elem: a következő lépésben a gyökérbe kerül — a jelölés előre jelzi.
7. Lejátszósáv: karcsú változat a tábla keretén, hogy a tömbnézetet ne takarja.
Viselkedés:
Automatikus lejátszás 1×-en; minden lépés után 0,6 s szünet a narrációnak.
Koppintás a jeleneten = szünet/folytatás; húzás az idővonalon = tekerés.
A teljes futás végén „Most te jósolj!” átvezetés a Jóslás szintre.
Állapotok és szélső esetek:
A kupac fa- és tömbnézete egyszerre frissül; eltérés nem lehetséges (egy trace).
„Kevesebb mozgás”: a lámpák áttűnéssel cserélnek helyet, nem repülnek.
Kompakt osztályban a narráció a lejátszósáv fölötti egysoros feliratba kerül.
Elfogadási feltételek:
A narráció szövege a lépés típusából és paramétereiből generálódik (sablon), nem kézzel lépésenként.
Lejátszás közben 60 fps a referencia középkategóriás eszközön.
Az eljárásnevek a tankönyv magyar kiadását követik (A.4 függelék).

### S06 – Jóslás
Kontextus: Rendezőpályaudvar · T03 Beszúró rendezés · ⟨5, 2, 4, 6, 1, 3⟩, j = 5 · 1. döntési pont
1. Szintfejléc: szektor, téma, szint, mód.
2. HUD-metrikák: mért összehasonlítás, eltolás, lépés; szintenként konfigurálható.
3. Tipp és szünet: a tipp háromszintű; a szünet menü Esc / vissza-gesztus.
4. Kérdés: a döntési pont kontextusa a tankönyv változóneveivel.
5. Válaszkártyák: 4 opció; a rossz opciók tévhiteket képviselnek (INS_SWAP, INS_NOCMP…).
6. Ellenőrzés: csak kiválasztás után aktív; Enter.
7. Vizsgált elem: UI-dekál: borostyán keret + ◆ címke a 3D konténeren.
8. Kulcs: kék keret + ▲; a daru tartja, alatta az üres 5. hely szaggatott jelölése.
9. Indexcímkék: A[1]…A[6] a kocsik alatt; a kiemelt indexek színe = állapotszín.
10. Pszeudokód: görgetett 5 soros ablak a kiemelt sor körül; koppintásra kinyílik.
11. Tömbnézet: a jelenet absztrakt párja — a vizsgán ezt kell lerajzolni.
12. Idővonal: 31 lépés, 6 döntési pont (◇); a jövő zárolt.
13. Léptetés: előre és lejátszás tiltva, amíg nincs válasz; vissza szabad.
Viselkedés:
A futás a döntési pont előtt megáll; a jelenet nem változik, amíg nincs válasz.
Helyes válasz: toast (1,6 s), majd a lépés lejátszódik 0,28 s alatt.
Hibás válasz: S07 tévhit-visszajelzés; a lépés csak utána játszódik le helyesen.
Állapotok és szélső esetek:
Visszalépés döntési pont elé: a korábbi válasz megmarad, nem lehet újra pontot szerezni.
Tipp 3. szintje után a 3. csillag elveszik (jelezve).
Kompakt osztályban a kérdés alsó lapon jelenik meg, a kód fiókba kerül (8.2).
Elfogadási feltételek:
A metrikák minden lépésben egyeznek a trace-szel (4 összehasonlítás, 2 eltolás ezen a ponton).
A 3D jelenet, a tömbnézet és a változók ugyanabból a trace-állapotból rajzolódnak.
Minden opció egy kattintással/billentyűvel választható.

### S07 – Jóslás — tévhit-visszajelzés
Kontextus: Ugyanaz a pont, a játékos a C) választ adta
1. Tévhit neve: nem „Rossz!”, hanem mi volt a gondolkodási hiba; a belső azonosító kicsiben (naplózáshoz).
2. Választott és helyes: egymás mellett: piros ✕ és zöld ✓ — a különbség a lényeg.
3. Magyarázat: két mondat, a pszeudokód-sorra hivatkozva.
4. Visszajátszás: a helyes 2 lépést lassítva (0,5×) mutatja.
5. Hibás elem: piros keret a vizsgált konténeren, 3× rázkódás (Kevesebb mozgás módban villanás).
6. Helyes mozgás: zöld szaggatott nyíl: a 6-os az üres 5. helyre gördül.
Viselkedés:
200 ms késleltetéssel jelenik meg a hibahang után.
A „Visszajátszás” után a kártya visszatér; a „Tovább” lejátssza a helyes lépést.
A tévhit-számláló nő; az ütemező mini-feladatot tesz a következő napi adagba.
Állapotok és szélső esetek:
Ugyanaz a tévhit 3× egy szinten: a 3. alkalommal a Megfigyelés-részlet automatikusan indul.
Képernyőolvasó: a kártya címe és magyarázata élő régióként felolvasódik.
Hang nélkül: a kártya és a piros keret elegendő jelzés.
Elfogadási feltételek:
Minden rossz opcióhoz tartozik tévhit-szöveg (tartalmi ellenőrzés a CI-ben).
A kártya nem zárható be véletlenül (nincs háttérre koppintásos bezárás).
A szöveg ≤ 280 karakter.

### S08 – Végrehajtás
Kontextus: Postahivatal · T21 · m = 11, kulcsok: 10, 22, 31, 4, 15, 28, 17, 88, most: 59
1. Szintfejléc: Végrehajtás mód: minden lépést a játékos tesz meg.
2. HUD: kipróbálások száma — a keret itt pontosan 5.
3. Feladatkártya: a hasítófüggvény és a kipróbálási képlet a tankönyv jelölésével; a már kipróbált i értékek kiírva.
4. Kipróbált rekeszek: piros keret + „i = … ✕”: foglalt; a játékos koppintással „nyitotta meg” őket.
5. Célrekesz: húzás közben a szaggatott zöld keret csak akkor jelenik meg, ha a következő helyes kipróbálás ide mutat.
6. Húzott levél: a levél a pultról indul (szaggatott hely); elengedéskor a rekeszbe csúszik.
7. Tömbnézet: T[0‥10]; az új kulcs zölden, a többi a tábla tartalma.
8. Visszavonás, tipp, elhelyezés: visszavonás csak az utolsó lépést; hibás elhelyezés nem hajtódik végre.
Viselkedés:
A játékos egy rekeszre koppint = kipróbálás (step_probe); foglaltnál piros, üresnél a levél elhelyezhető.
Rossz rekesz kipróbálása (nem a sorozat következő eleme): hiba, magyarázattal; nem számít kipróbálásnak.
A 10. rekesz után a 0. következik — erre külön döntési pont épül (LP_NOWRAP).
Állapotok és szélső esetek:
Tele tábla: „Túlcsordulás” állapot, a szint ezt is tanítja (Kihívás).
Húzás megszakítása (ujj le a képernyőről a rekeszen kívül): a levél visszacsúszik.
Billentyűzet: ←/→ rekesz választása, Space kipróbál, Enter elhelyez.
Elfogadási feltételek:
A végső tábla: [22, 88, –, –, 4, 15, 28, 17, 59, 31, 10]; 5 kipróbálás (4, 5, 6, 7, 8).
Minden kipróbálás azonos a trace Probe(k, i, slot, result) lépésével.
A célrekesz-jelzés soha nem árulja el a választ a kipróbálás előtt.

### S09 – Kihívás
Kontextus: Erdő · T28 · a fa 11, 2, 14, 1, 7, 15, 5, 8 beszúrása után, most: 4
1. Szintfejléc: Kihívás: a visszajelzés csak a végén, összesítve.
2. Műveleti keret: legfeljebb 3 művelet (1. eset: átszínezés; 2. eset: balra forgatás; 3. eset: jobbra forgatás + átszínezés).
3. Feladat: a sérült tulajdonság megnevezve; a javítás (PF-fába-beszúr-javít) esetét a játékosnak kell felismernie.
4. Szabálysértés: piros keret a két egymás alatti piros csomóponton.
5. Nagybácsi: szaggatott kék keret: a döntés kulcsa (piros nagybácsi → 1. eset).
6. Műveletpaletta: művelet kiválasztása, majd a célcsomópont koppintása a jeleneten.
7. Végrehajtás: a kiválasztott művelet és cél összefoglalva a gombon.
Viselkedés:
Forgatáskor a „fák” fizikailag átrendeződnek (0,6 s), a kötelek újrafeszülnek; átszínezéskor a korong átfordul.
A keret túllépése nem tiltott, de a csillag elveszik.
A végén összegzés: a játékos műveletsora vs. a tankönyvi sorrend.
Állapotok és szélső esetek:
A helyes sorozat: átszínezés (5, 8 fekete; 7 piros), balra forgatás 2 körül, jobbra forgatás 11 körül + átszínezés.
Végeredmény: gyökér 7 (fekete); 2 és 11 piros; 1, 5, 8, 14 fekete; 4 és 15 piros.
Érvénytelen művelet (pl. forgatás levélen) nem hajtódik végre, de számít a keretbe.
Elfogadási feltételek:
A végső fa a RB referencia-implementációval egyezik (arany teszt).
Minden köztes állapotban látszik, mely tulajdonság sérül (UI-jelölés).
A paletta Kompakt osztályban alsó lapként jelenik meg.

### S10 – Szint eredménye
Kontextus: Rendezőpályaudvar · T03 · Jóslás · ⟨5, 2, 4, 6, 1, 3⟩ → ⟨1, 2, 3, 4, 5, 6⟩
1. Eredmény: mód és szint; a háttér a rendezett sor első konténerének közeli renderje (részlet-kamera, 55 mm).
2. Csillagok: 520 ms-os rugós animáció, egymás után; 2/3, mert 5/6 = 83% < 95%.
3. Metrikák: valódi számok: 12 összehasonlítás, 9 eltolás (= a ⟨5, 2, 4, 6, 1, 3⟩ inverzióinak száma).
4. Elméleti sáv: a mért érték a legjobb és legrosszabb eset között; a sáv a T01 „hatékonyság” témát köti a szinthez.
5. Tévhit-összegzés: a szint alatt elkövetett hibák típusai és az ütemezett ismétlés.
6. Következő lépés: az elsődleges gomb a következő feloldott mód.
Viselkedés:
A panel a rendezés utolsó lépése után 0,8 s-mal csúszik be; közben a kamera nem mozog.
Új rekord esetén „Új legjobb” címke a metrikán.
A 3. csillag feltétele kiírva, ha nem sikerült („≥ 95%, tipp nélkül”).
Állapotok és szélső esetek:
Hiba nélküli szint: a tévhit-blokk helyén „Hibátlan” jelvény.
Kihívás szint: a metrika-blokkban a keret is szerepel (pl. 3/3).
Offline: minden adat helyben; nincs szinkronizálási hiba.
Elfogadási feltételek:
A számok a trace-ből jönnek; ugyanaz a bemenet mindig ugyanazt adja.
A „Végrehajtás szint” csak akkor elsődleges, ha a feltétel teljesült (≥ 1 ★).
A képernyő 2 s-on belül interaktív.

### S11 – Növekedési verseny
Kontextus: Labor · T01 Algoritmusok hatékonysága, T02 Aszimptotikus függvényosztályok
1. Mért összehasonlítások: a játék trace-motorja futtatja a két algoritmust n = 2…32 fordított bemeneten; minden pont valódi lépésszám.
2. Elméleti görbék: n(n−1)/2 és n lg n, szaggatottan; a mért pontok rájuk illeszkednek.
3. Sorrend-feladat: húzható függvénykártyák; a helyesen elhelyezett kártya zöld keretet kap.
4. Húzott kártya: emelt, döntött kártya árnyékkal; elengedéskor a legközelebbi helyre ugrik.
5. O/Θ/Ω állítás: igaz/hamis, majd a definíció konstansainak megadása (c₁, c₂, n₀) haladó szinten.
6. Adatforrás: a grafikon nem illusztráció: a számok a futásból származnak.
Viselkedés:
A játékos n-t csúszkával is állíthatja (2…64); a pontok élőben, a trace futtatásával számolódnak.
A sorrend-feladat ellenőrzése: a szomszédos párokra külön visszajelzés.
Az állítás helyes indoklása (pl. c₁ = 1, c₂ = 2, n₀ = 3) extra csillagot ér.
Állapotok és szélső esetek:
n ≥ 48-nál a beszúró rendezés animációja kikapcsol, csak a számlálás fut.
Egyenlő növekedésű kártyák (pl. n és 2n): közös helyre tehetők — Θ-osztály.
Kompakt osztályban a grafikon és a feladat külön fülön.
Elfogadási feltételek:
A grafikon minden pontja reprodukálható a seedből és n-ből.
Az n·⌈lg n⌉ érték n = 32-re 160; n(n−1)/2 = 496 — a képernyő ezeket mutatja.
Akadálymentes alternatíva: táblázatos nézet ugyanazokkal a számokkal.

### S12 – Elméleti kvíz
Kontextus: Az 5 pontos elméleti rész gyakorlása · T04 Összefésülő rendezés
1. Kvízfejléc: téma-chip, haladás, kilépés; a kvíz megszakítható.
2. Kérdés: képlet monospace-szel, kiemelve; a kontextus egy mondat.
3. Opciók: egyetlen helyes; a rossz opciók tipikus tévesztések (pl. Θ(n²) a „két rekurzív hívás” miatt).
4. Tipp-címke: koppintásra kibomlik: a mester-tétel 2. esete; használata nem csökkenti a pontot, csak naplózódik.
5. Ellenőrzés: kiválasztás után; Enter.
6. Ismétlés: a Leitner-dobozok vizuálisan; a hibás kártya az 1-es dobozba kerül.
Viselkedés:
Egy kvíz 5 kérdés a feloldott témákból; a sorrend véletlen, de seedelt.
Válasz után a magyarázat 1–2 mondat + tankönyvi hivatkozás (fejezet).
A kvíz kártyái a Mai ismétlésbe kerülnek.
Állapotok és szélső esetek:
Képletes válasz (pl. Θ-osztály beírása) haladó szinten: szimbólum-billentyűzettel.
Ugyanaz a kérdés egy napon belül nem ismétlődik.
Hosszú képlet: tördelés operátoroknál, nem kicsinyítés.
Elfogadási feltételek:
A kérdésbank minden eleméhez forrás (tankönyvi fejezet) tartozik.
Minden témához legalább 6 elméleti kártya.
Billentyűzettel teljesen kezelhető (1–4, Enter, Esc).

### S13 – Próbavizsga — feladat
Kontextus: Példaállapot: G1, KMP prefixfüggvény · P = ababaca
1. Feladatnavigáció: E1–E5 elmélet, G1–G3 gyakorlat; zöld: kitöltve, borostyán: aktuális.
2. Időkeret: nagy Anton számokkal; az utolsó 5 percben borostyán, az utolsó percben piros.
3. Feladat: tankönyvi megfogalmazás és jelölés; 5 ellenőrzőpont = 5 pont.
4. Kitöltendő sor: π[6] fókuszban (kék); billentyűzet vagy a képernyő számbillentyűzete.
5. Beviteli segéd: csak a feladathoz szükséges jelek; mobilon nem nyílik meg a rendszerbillentyűzet.
6. Feladatsor és szabályok: a hivatalos ponthatárok; a Próbavizsga gyakorlás, nem hivatalos vizsga.
7. Automatikus mentés: minden bevitel után helyben; áramszünet/bezárás után folytatható.
Viselkedés:
A feladatok a feloldott témák bankjából, seed szerint; ugyanaz a seed ugyanazt a sort adja.
Nincs azonnali visszajelzés; az értékelés a beadás után (S14).
A helyes π: 0, 0, 1, 2, 3, 0, 1 — a 6. cella most következik.
Állapotok és szélső esetek:
Idő lejárta: automatikus beadás, a kitöltött részek értékelődnek.
Alkalmazás bezárása: a vizsga folytatható, az óra a bezárás alatt nem áll meg (beállítható).
Akadálymentesség: +50% idő kapcsolható.
Elfogadási feltételek:
Pontozás ellenőrzőpontonként, a tankönyvi megoldáshoz hasonlítva.
A navigáció a kitöltött válaszokat nem veszíti el.
Az időzítő pontos ±1 s / 90 perc.

### S14 – Próbavizsga — eredmény
Kontextus: Példaállapot: 4 + 5 + 4 + 3 = 16 pont → 4 (jó)
1. Összpontszám: a 20 pontos skála, nagy Anton számokkal.
2. Érdemjegy: a hivatalos ponthatárok szerint: 16 pont = 4 (jó); előző kísérlet összevetésként.
3. Részpontok: feladatonként; a sáv a feladat témájának szektorszíne.
4. Javasolt ismétlés: a pontvesztés helyéből és a tévhitekből; koppintásra mini-feladatok indulnak.
5. Következő lépés: az ismétlés az elsődleges; a megoldások lépésenként visszajátszhatók.
Viselkedés:
A pontszám 0-tól számlál fel 1 s alatt, majd a jegy megjelenik (exam_pass ≥ 10 pontnál, különben exam_fail).
A „Megoldások” feladatonként a tankönyvi megoldást és a saját választ egymás mellett mutatja.
Az eredmény a Haladás képernyőn idővonalon is megjelenik.
Állapotok és szélső esetek:
0–9 pont: a jegy piros, a javaslat a legtöbb pontot érő témával kezd.
Megszakított vizsga: „Nem teljes” címke, a jegy nem számolódik.
A Próbavizsga nem hivatalos — a képernyő alján egysoros jelzés.
Elfogadási feltételek:
Ponthatárok: 0–9: 1 · 10–12: 2 · 13–15: 3 · 16–18: 4 · 19–20: 5 (egységteszt minden határra).
A részpontok összege mindig egyenlő az összpontszámmal.
A javaslatok legalább egy, legfeljebb három témát tartalmaznak.

### S15 – Haladás
Kontextus: Mind a 47 téma egy képernyőn · illusztratív felhasználói állapot
1. Összesítés: teljesített témák és csillagok; a „Példaállapot” címke csak a dokumentumban szerepel.
2. Nézetek: Témák · Idővonal (Próbavizsga-eredmények) · Tévhitek (gyakoriság szerint).
3. Szektorsor: szektorszín, szám, név, T-tartomány.
4. Témacsempe: T-kód, csillagok, rövid cím; koppintásra a téma szintjei.
5. Zárolt témák: halványítva, lakattal; a feltétel a csempén rámutatásra.
Viselkedés:
A csempék sorrendje a tematika sorrendje.
A „Tévhitek” nézet a leggyakoribb hibákat mutatja, mindegyikhez „Gyakorlás” gombbal.
Hosszú nyomás egy csempén: utolsó eredmény és legjobb metrika.
Állapotok és szélső esetek:
Nulla haladás: minden csempe üres, a Rendezőpályaudvar kiemelve.
Teljes haladás: arany keret a szektorsoron.
Kompakt osztályban szektoronként összecsukható lista.
Elfogadási feltételek:
Mind a 47 téma látható görgetés nélkül a Tágas osztályban.
A csempék tartalma a curriculum.json-ból jön.
Képernyőolvasó: „T03 Beszúró rendezés, 2 csillag a 3-ból”.

### S16 – Beállítások — Akadálymentesség
Kontextus: Minden platform
1. Kategóriák: hat fül; az aktív fül borostyán bal sávval.
2. Kevesebb mozgás: alapértéke követi a rendszer „animációk csökkentése” beállítását (web: prefers-reduced-motion).
3. Színtévesztő mód: négy állás; az előnézet azonnal frissül.
4. Szövegméret: 90–140%, 10%-os lépésben; a minta élőben változik.
5. Előnézet: a négy szemantikus állapot az aktuális palettával.
6. Deuteranóp paletta: kék–narancs alapú pár; a pontos értékek szimulációval ellenőrzöttek (13. fejezet).
Viselkedés:
Minden változás azonnal hat és mentődik; nincs „Mentés” gomb.
Az „Adatok” fülön: mentési kód exportja/importja (szöveg + QR), telemetria-hozzájárulás, minden adat törlése.
A „Névjegy” fül a licenceket sorolja (libGDX, gdx-teavm, Lucide, Inter, Anton, JetBrains Mono).
Állapotok és szélső esetek:
Webes első indításkor a „Kevesebb mozgás” a böngésző beállításából öröklődik.
Grafikai minőség (Megjelenítés fül): Automatikus / Alacsony / Közép / Magas — a csomagok újratöltését kérheti.
Hang fül: zene, effektek, narráció külön csúszkával.
Elfogadási feltételek:
A beállítások a profil részei; a mentési kód tartalmazza őket.
A színtévesztő palettákat szimulált látással ellenőrizzük: a szemantikus párok ΔE ≥ 20.
Minden vezérlő billentyűzettel és képernyőolvasóval kezelhető.

### S17 – Végtelen műszak
Kontextus: Vegyes, generált feladatok · Rendezőpályaudvar, 4. világállapot · ⟨4, 6, 1, 5, 3, 2⟩, j = 4
1. Végtelen műszak: vegyes témák rögzíthető seeddel; a világállapot (itt: esti műszak) a háttér.
2. Biztonsági pontok: 3 pont; hibánál egy elvész, de előbb teljes tévhit-magyarázat jön — a tanulás nem vész el.
3. Generált feladat: a T03 generátora: friss permutáció, ugyanaz a döntési pont-logika, mint a tankönyvi szinten.
4. Vizsgált elem: ugyanaz az állapotnyelv minden módban.
5. Kulcs: az új bemenet kulcsa a darun.
6. Következő feladatok: váltogatott sor: új eset, esedékes ismétlés, nehezebb változat, új téma.
7. Pszeudokód és tömbnézet: a támaszok itt is elérhetők; a Mesterpróbában rejtettek.
8. Műszak-statisztika: pontosság és átlagos nehézség; nincs időmérés, hacsak a játékos be nem kapcsolja.
Viselkedés:
Minden feladat a 4.5 adaptív motor választása; a nehézség a várható 75%-os sikerhez igazodik.
Hibánál: tévhit-kártya (S07), egy biztonsági pont elvész, a műszak folytatódik.
A műszak végén összegzés: témák, tévhitek, ütemezett ismétlések, személyes rekord.
Állapotok és szélső esetek:
0 biztonsági pont: a műszak véget ér, de a hibázott döntések mini-feladatként az ütemezőbe kerülnek.
Ugyanaz a seed ugyanazt a sort adja (heti kihívás, megosztás).
Ha egy téma gyorsan mester szintre ér, kikerül a sorból (nincs „farmolás”).
Elfogadási feltételek:
Minden generált feladatot a referencia-implementáció ellenőriz, mielőtt megjelenik.
A rossz opciók a hibás algoritmus-modellekből jönnek (4.6), mindegyikhez van magyarázat.
A műszak sorában legfeljebb 2 egymás utáni feladat ugyanabból a témából.

### S18 – Ma — napi terv
Kontextus: Minden platform · a 4.4 „Napi terv” módja · példaállapot
1. Napi keret: becsült idő és sorozat; a fagyasztás automatikus, ha egy nap kimarad.
2. Esedékes ismétlés: felidéző feladatok (sosem újraolvasás); a sorrend a felejtési valószínűség szerint.
3. Új lépcsőfok: egy témában pontosan egy fok előre — a kognitív terhelés kicsi marad.
4. Kihívás: opcionális, vegyes (váltogatott) feladatok rögzített heti seeddel.
5. Világállapot-előnézet: a következő fotorealisztikus állapot képe és a hiányzó tudásszint.
6. Összesítés: csak tanulással szerzett pont; a már mester témák 10%-ot érnek.
Viselkedés:
Indításkor a főmenü első kártyája; egy koppintással indul az első blokk.
A blokkok sorrendje kötött (ismétlés → új → kihívás), de bármelyik kihagyható.
A terv a nap folyamán nem változik, csak ha új esedékesség keletkezik.
Állapotok és szélső esetek:
Nincs esedékes elem: az 1. blokk helyén „Ma nincs ismétlés” és egy rövid váltogatott sor.
Minden téma mester: a terv Mesterpróba-ismétlést és Próbavizsgát ajánl.
Offline: a terv helyben számolódik.
Elfogadási feltételek:
A terv 10–15 perc közé esik (becslés a feladatok várható idejéből).
Az ismétlések sorrendje egyezik a 4.5 felejtési modell R értékeivel.
A sorozat soha nem nullázódik fagyasztás nélkül, ha van még fagyasztás.

### S19 – Fotómód
Kontextus: Rendezőpályaudvar · 4. világállapot (esti műszak) · a háttér valódi render
1. Fotómód: jutalom a mester szintű témákért; a világ a tudással együtt nyílik meg.
2. Kameraállások: szektoronként 4 előre renderelt nézőpont; a kiválasztott borostyán kerettel.
3. Napszak: csak a feloldott világállapotok választhatók; az „Éjjel” 4,5-ös átlagos tudásszintnél nyílik.
4. Képtéri állítások: expozíció, mélységélesség-hangsúly (a render mélységi térképéből), filmszemcse — valós idejű, olcsó utómunka.
5. Mentés: a 4K-s render a beállításokkal, az eszköz galériájába / letöltésként.
6. Eredet: mely témák nyitották meg; a kép a pipeline valódi renderje.
Viselkedés:
A felület 3 s tétlenség után elrejtőzik (harmadolás-rács marad, kapcsolható).
A kameraállás-váltás 0,4 s áttűnés; a 4K-s kép lusta letöltéssel érkezik.
Mentéskor a kép sarkában opcionális, kis „CodeWorld · T01–T04” jelölés.
Állapotok és szélső esetek:
Még nem letöltött 4K-s kép: a „közép” plate látszik, letöltésjelzővel.
Zárolt napszak: koppintásra a feltétel (pl. „T05–T09 átlag ≥ 4,5”).
Kevés tárhely: mentés helyett megosztás.
Elfogadási feltételek:
A mélységélesség-hangsúly a plate-hez sütött 16 bites mélységi térképet használja.
A Fotómód nem ad tudáspontot (nem tanulási cselekvés).
Képarány-váltásnál a kivágás az akció-biztos területet tartja középen.

### S20 – Téma-részletek: tudásszint és ismétlés
Kontextus: Erdő · T28 Piros-fekete beszúrás · példaállapot
1. Téma és mód: Gyakorlópálya (végtelen, adaptív) elsődleges; a Mesterpróba zárolt, amíg egy kötelező eset hiányzik.
2. Tudásszint: a 4.3 lépcső szerint; a következő szint feltétele látható.
3. Esetfedés: a 3.3 kötelező esetei; a hiányzót a generátor kikényszeríti.
4. Készségek: θ készségenként; P egy átlagos (b = 0) feladatra: 1 / (1 + e^−θ).
5. Felejtési görbe: R(t) = e^(−t/S); a 0,85-ös küszöb adja az esedékességet; a számok számítottak.
6. Kapcsolatok: előfeltétel és ráépülő témák a tudástérképen, és a téma invariánsa.
Viselkedés:
A Haladás (S15) csempéjére koppintva nyílik.
A Mesterpróba csak 4. szinttől és teljes esetfedésnél aktív; itt a 2. eset tükörképe hiányzik, ezért a gomb letiltott, és rámutatásra a hiányzó esetet mutatja.
A görbe a következő esedékességet mutatja, nem kötelezettséget.
Állapotok és szélső esetek:
Új téma: a görbe és a készségek helyén „Még nincs adat”.
Elmaradt ismétlés: „karbantartást kér” jelzés, a görbe a küszöb alatt.
Képernyőolvasó: a görbe helyett szöveges összegzés.
Elfogadási feltételek:
A θ, P, S és t értékek a 4.5 képleteiből számolódnak, a mentett adatokból.
A kötelező esetek listája a 3.3 táblázatból jön.
Minden szám egy koppintással megmagyarázható („Mit jelent?”).

### S21 – Feladatműhely — Terv
Kontextus: Postahivatal · P03 Levélútvonalak · a számok a referencia-generátor valódi kimenetei
1. Feladatműhely: saját, kétrészes feladat egy szektor világában; itt a Téli sorozat 11. napja.
2. Megoldási lépcső: Megértés → Terv → Megoldás → Visszatekintés; a lépések bármikor visszanyithatók.
3. Feladat és méret: a történet mellett a bemenet mérete: ebből becsülhető, mely algoritmus fér bele.
4. Terv: a rossz opciók valós stratégiai tévhitek; mindegyikhez magyarázat és a saját bemeneten mért lépésszám.
5. Példa: apró, kézzel követhető bemenet a válaszokkal; a Vezetett megoldás ezen a 3D jelenetben fut.
6. Saját kód: letölthető, a játékoshoz generált bemenet és Python- vagy Java-sablon; a választ a referencia-megoldás ellenőrzi.
7. Visszatekintés: a naiv és a hatékony megközelítés lépésszáma a saját bemeneten; a 2. rész új feltétele.
Viselkedés:
A 2. rész csak az 1. helyes válasza után nyílik; ugyanazt a bemenetet új kérdéssel használja.
Hibás válasznál nincs büntetés és várakozás: két próbálkozás után nyílik az első tipp (a kérdés újrafogalmazása), majd a stratégia-tipp.
A Vezetett megoldás a példán lépésenként mutatja a memoizált keresést a postagépeken.
Állapotok és szélső esetek:
A bemenet a játékos seedjéből készül; ugyanaz a seed ugyanazt a bemenetet és választ adja.
Offline is működik: a generátor és az ellenőrző a core-ban fut.
Webes letöltés fájlként; Androidon megosztás vagy mentés a Letöltések mappába.
Elfogadási feltételek:
Minden feladat saját szövegű és saját bemenetű; külső feladatgyűjtemény szövege vagy bemenete nem szerepel.
Mindkét nyelven teljes szöveg (HU/EN), a számnevek toldalékolása a 2.11 szerint.
A referencia-megoldást független második algoritmus ellenőrzi a CI-ben (pl. topologikus DP a memoizált DFS mellett).

## 9.7 Reszponzív elrendezés
| Osztály | Feltétel (fekvő nézet magassága) | Referencia-vászon | Tipikus eszköz |
| Kompakt | H < 480 dp | 916 × 412 u | telefon, fekvő |
| Közepes | 480 ≤ H < 720 dp | 1280 × 720 u | kis táblagép, laptop-böngészőablak |
| Tágas | H ≥ 720 dp | 1600 × 900 u | táblagép, asztali böngésző, kivetítő |
Skálázás: 1 u = H / H_ref dp, a [0,85; 1,4] tartományba szorítva. A minimális érintési cél 48 dp; a Kompakt osztályban 52 u-s gombmagassággal teljesül 360 dp magasságtól.
| Elem | Kompakt | Közepes | Tágas |
| Fejléc | egysoros, 44 u | két sor, 76 u | két sor, 92 u |
| HUD-metrikák | betűjel + szám | 3 csempe | 3 csempe + ikon |
| Kérdés + válaszok | alsó lap, 2 × 2 | panel, 2 × 2 | panel, 2 × 2 |
| Pszeudokód | bal oldali fiók | egy sor a vezérlősávban | 5 soros panel |
| Tömbnézet | a fiókban | a fiókban | állandó panel |
| Idővonal | a fiókban + mini-csík | vezérlősáv | saját panel |
| Narráció | egysoros felirat | felirat | narrációs panel |
| Esemény | Viselkedés |
| Ablak átméretezése (web, Android szabad ablak) | az osztály és a skála 150 ms-os stabilizálás után vált; a szint állapota változatlan |
| Osztott képernyő, H < 360 dp vagy képarány < 4:3 | „Túl kicsi ablak” fedőlap, a játék szünetel |
| Tájolásváltás nagy képernyőn (API 37-célzásnál) | Játékok kategóriában a zár érvényes; ha nem, forgatási fedőlap (8.3) |
| Billentyűzet csatlakoztatása Androidon | a billentyű-tippek megjelennek, a fókuszgyűrű bekapcsol |

# 10. Sprint-terv
A SprintPlan kumulatív: egy sprint követelményei a korábbi sprintek követelményeit is tartalmazzák, és szint soha nem csökken. A probe-képek helye docs/visual/sprint-N/<név>.png.
| Sprint | Cél | Új követelmény (minimális szint) | Kötelező probe-képek |
| 1 – Járható váz | Build, minőségkapuk, trace-mag, hangszintézis, kétnyelvű (magyar és angol) UI; a beszúró rendezés Megfigyelés és Jóslás módban játszható. | T03 ≥ PLAYABLE | menu, sector-map, level-watch, level-predict |
| 2 – Rendezőpályaudvar | A teljes rendezés-fejezet, a Végrehajtás mód, a Növekedési verseny és a kvízbank. | T01–T09 = COMPLETE | level-execute, growth-race, heap-view, merge-view |
| 3 – Diszpécserközpont | Elsőbbségi sor, rendezett minták, kiválasztás; Kihívás mód és ismétlés-ütemező. | T10–T12 = COMPLETE | challenge, pq-view |
| 4 – Raktárváros és Postahivatal | Alapvető adatszerkezetek és a teljes hasítás-fejezet. | T13–T22 = COMPLETE | list-view, hash-view |
| 5 – Erdő | Bináris keresőfák, piros-fekete fák, kibővített adatszerkezetek. | T23–T30 = COMPLETE | tree-view, rb-rotate |
| 6 – Archívum és dinamikus programozás | B-fák és a dinamikus programozás. | T31–T35 = COMPLETE | btree-view, dp-table |
| 7 – Tervezőiroda és Jeltorony | Mohó és közelítő algoritmusok, mintaillesztés. | T36–T44 = COMPLETE | huffman-view, pattern-view |
| 8 – Trezor, Próbavizsga, kiadás | Kriptográfia és számelmélet, Próbavizsga, telepíthető csomag. | T45–T47 = COMPLETE; így mind a 47 téma COMPLETE | vault-view, exam-result |

## Sprint 1 – Járható váz
A Sprint 1 story-jai teljes szöveggel az A függelékben vannak (stories/S1-*.md), a bootstrap kibontja őket. Végrehajtási sorrend: a táblázat sorrendje (függőségi sorrend).
| Story | Cím | Agent | Témák |
| S1-01 | Build-alap, wrapper-frissítés, verzióellenőrzés | build-engineer | – |
| S1-02 | Tananyag-modell és lefedettség-nyilvántartás | algo-engineer | T01–T47 |
| S1-03 | Minőségkapuk: ArchUnit, JaCoCo, CurriculumGate, sprintGate | build-engineer | – |
| S1-17 | Tiltott kifejezések kapuja (hash-lista, önteszt, csomagvizsgálat) | build-engineer | – |
| S1-13 | Web modul: gdx-teavm 1.6.2, JS build, betöltő | platform-engineer | – |
| S1-14 | Android modul: AGP 9.5.1, AAB, 16 KB-os ELF-ellenőrzés | platform-engineer | – |
| S1-04 | Trace-mag: Step, TracedIntArray, Trace, visszajátszás, metrikák | algo-engineer | T01 |
| S1-05 | Beszúró rendezés trace-szel és döntési pontokkal | algo-engineer | T03 |
| S1-06 | Játékszabályok: módok, LevelSession, StepJudge, pontozás | algo-engineer | – |
| S1-16 | Didaktika és végtelen gyakorlás a beszúró rendezésre (D1) | algo-engineer | T03 |
| S1-07 | Hangszintézis és a teljes hangkatalógus | algo-engineer | – |
| S1-18 | Hang-pipeline, hangkapu, MusicDirector; a Rendezőpályaudvar zenéje és hangjai | audio-designer | T01–T09 |
| S1-08 | Magyar szövegek és a beszúró rendezés szintjei | content-author | T03 |
| S1-20 | Kétnyelvű felület alapjai: Msg, Numerals, nyelvváltás, T03 szövegei angolul is | content-author | T03 |
| S1-09 | Magyar ékezetes font | gdx-engineer | – |
| S1-15 | Art pipeline: Rendezőpályaudvar plate-ek, slot-sprite-ok, fotoreál kapu | art-pipeline | T03 |
| S1-19 | Fotoreál UI-anyagkészlet, UI-kapu, NinePatch-skin | art-pipeline | – |
| S1-10 | Alkalmazásváz: főmenü, szektortérkép, paletta, skin, VisualProbe | gdx-engineer | – |
| S1-11 | Szintképernyő (plate + slot-sprite-ok), TracePlayer, Megfigyelés és Jóslás mód | gdx-engineer | T03 |
| S1-12 | Vizuális ellenőrzés, README, lefedettségi riport | gdx-engineer | T03 |

## Sprint 2 – Rendezőpályaudvar
Tervezéskor a fenti sorokból a stories/_TEMPLATE.md alapján stories/S2-xx.md fájlok készülnek; az elfogadási kritériumokat a 2–5. fejezet (témák, mechanika, architektúra, invariánsok) adja.
| Story | Cím | Agent | Témák |
| S2-01 | Végrehajtás mód a core-ban: PlayerAction tömbműveletekre, StepJudge kiterjesztése, hibaszámláló élet nélkül (hibás lépés nem hajtódik végre, magyarázat) | algo-engineer | – |
| S2-02 | Végrehajtás interakciók a képernyőn (kijelölés, csere, mozgatás, kulcs fel/le) | gdx-engineer | – |
| S2-03 | Összefésülő rendezés (MERGE segédtömbökkel, ∞ őrszemmel), rekurziós fa adatai | algo-engineer | T04 |
| S2-04 | Kupacrendezés: MAX-HEAPIFY, BUILD-MAX-HEAP, HEAPSORT | algo-engineer | T05 |
| S2-05 | Gyorsrendezés: PARTITION (tankönyvi), RANDOMIZED-QUICKSORT seedelt pivottal | algo-engineer | T06 |
| S2-06 | Leszámláló, számjegyes (stabil leszámlálóval) és edényrendezés | algo-engineer | T07–T09 |
| S2-07 | Fa- és rekurziónézet, segédtömbök (C, B) megjelenítése | gdx-engineer | T04–T09 |
| S2-08 | Növekedési verseny core: függvényosztályok, O/Θ/Ω állítások, mért lépésszámok | algo-engineer | T01, T02 |
| S2-09 | Növekedési verseny képernyő | gdx-engineer | T01, T02 |
| S2-10 | Kvízmodell és kvízbank (≥ 3 kérdés témánként T01–T09) | content-author | T01–T09 |
| S2-11 | Szintek és tévhitek T04–T09 (≥ 3 szint témánként) | content-author | T04–T09 |
| S2-F1 | Feladatműhely-keret (core codeworld.puzzle): PuzzleSpec, generátor, referencia- és független megoldás, naiv modell, AnswerCheck; Saját kód (letöltés, Python/Java sablon); S21 képernyő | puzzle-designer | – |
| S2-F2 | P01 Vágányfoglalás (K04 intervallum-söprés), HU/EN; arany adatok a tools/puzzles/workshop.py-ból | puzzle-designer | T03–T06 |
| S2-12 | Probe-képek, lefedettségi riport | gdx-engineer | – |

## Sprint 3 – Diszpécserközpont
Tervezéskor a fenti sorokból a stories/_TEMPLATE.md alapján stories/S3-xx.md fájlok készülnek; az elfogadási kritériumokat a 2–5. fejezet (témák, mechanika, architektúra, invariánsok) adja.
| Story | Cím | Agent | Témák |
| S3-01 | Elsőbbségi sor: MAX-HEAP-INSERT, HEAP-MAXIMUM, HEAP-EXTRACT-MAX, HEAP-INCREASE-KEY | algo-engineer | T10 |
| S3-02 | Minimum és maximum egyszerre (párokban), RANDOMIZED-SELECT | algo-engineer | T11, T12 |
| S3-03 | Kihívás mód core: bemenetprofilok, súlyozott költség, költségvetés | algo-engineer | T01 |
| S3-04 | Kihívás mód képernyő | gdx-engineer | – |
| S3-05 | Diszpécser-nézet: hívásfa + rangsor | gdx-engineer | T10–T12 |
| S3-06 | Ismétlés-ütemező: hibázott témák a Napi gyakorlásban | algo-engineer | – |
| S3-07 | Szintek, tévhitek, kvíz T10–T12 | content-author | T10–T12 |
| S3-F1 | P08 Fénypanel (K09 állapottér-BFS bitmaszkkal, K10 egyenletrendszer-modell), HU/EN; Technikatár K09–K10 | puzzle-designer | T14 |
| S3-08 | Probe-képek, lefedettségi riport | gdx-engineer | – |

## Sprint 4 – Raktárváros és Postahivatal
Tervezéskor a fenti sorokból a stories/_TEMPLATE.md alapján stories/S4-xx.md fájlok készülnek; az elfogadási kritériumokat a 2–5. fejezet (témák, mechanika, architektúra, invariánsok) adja.
| Story | Cím | Agent | Témák |
| S4-01 | Dinamikus halmaz interfész és műveletkártyák | algo-engineer | T13 |
| S4-02 | Verem és sor tömbben (körkörös sor, túl-/alulcsordulás) | algo-engineer | T14 |
| S4-03 | Kétirányú láncolt lista őrszemmel: LIST-SEARCH, LIST-INSERT, LIST-DELETE | algo-engineer | T15 |
| S4-04 | Objektumok tömbös ábrázolása: több- és egytömbös, ALLOCATE-OBJECT, FREE-OBJECT | algo-engineer | T16 |
| S4-05 | Gyökeres fák: bal-gyerek, jobb-testvér ábrázolás | algo-engineer | T17 |
| S4-06 | Hasítás: közvetlen címzés, láncolás, osztó és szorzó módszer, lineáris és négyzetes kipróbálás, dupla hasítás | algo-engineer | T18–T22 |
| S4-07 | Mutató-nézet (csomópontok + nyilak + memória-tömb) | gdx-engineer | T14–T17 |
| S4-08 | Postahivatal-nézet (rekeszek, láncok, kipróbálási sorozat) | gdx-engineer | T18–T22 |
| S4-09 | Szintek, tévhitek, kvíz T13–T22 | content-author | T13–T22 |
| S4-F1 | P03 Levélútvonalak (K11), P05 Csomagszámok (K02), P06 Rakodótér (K03), HU/EN; arany adatok P03-ra a prototípusból | puzzle-designer | T14, T19, T23 |
| S4-10 | Probe-képek, lefedettségi riport | gdx-engineer | – |

## Sprint 5 – Erdő
Tervezéskor a fenti sorokból a stories/_TEMPLATE.md alapján stories/S5-xx.md fájlok készülnek; az elfogadási kritériumokat a 2–5. fejezet (témák, mechanika, architektúra, invariánsok) adja.
| Story | Cím | Agent | Témák |
| S5-01 | BST: bejárások, keresés, min/max, megelőző/rákövetkező | algo-engineer | T23–T25 |
| S5-02 | BST beszúrás és törlés (Fából-törlés, 2. kiadás: a rákövetkező kulcsának átmásolása) | algo-engineer | T26 |
| S5-03 | Forgatások, RB-INSERT, RB-INSERT-FIXUP; invariáns minden lépés után | algo-engineer | T27, T28 |
| S5-04 | Rendezett-minta-fa: size mező, OS-SELECT, OS-RANK | algo-engineer | T29 |
| S5-05 | Intervallum-fa: max mező, INTERVAL-SEARCH | algo-engineer | T30 |
| S5-06 | Fa-renderelő: automatikus elrendezés, forgatás-animáció | gdx-engineer | T23–T30 |
| S5-07 | Erdő-képernyő, Végrehajtás interakciók (irány, FIXUP-eset, forgatás) | gdx-engineer | T23–T30 |
| S5-08 | Szintek, tévhitek, kvíz T23–T30 | content-author | T23–T30 |
| S5-F1 | P10 Magszóródás az Erdőben (K06 darabszám-terjesztés), P11 Rakománypakolás (K12 metszés, visszalépés), HU/EN | puzzle-designer | T33, T36 |
| S5-09 | Probe-képek, lefedettségi riport | gdx-engineer | – |

## Sprint 6 – Archívum és dinamikus programozás
Tervezéskor a fenti sorokból a stories/_TEMPLATE.md alapján stories/S6-xx.md fájlok készülnek; az elfogadási kritériumokat a 2–5. fejezet (témák, mechanika, architektúra, invariánsok) adja.
| Story | Cím | Agent | Témák |
| S6-01 | B-fa: CREATE, SEARCH, SPLIT-CHILD, INSERT, INSERT-NONFULL; lemezolvasás-számláló | algo-engineer | T31, T32 |
| S6-02 | DP-keret: DpTable lépések, függőségek, visszakövetés | algo-engineer | T33 |
| S6-03 | Mátrixlánc (m, s tábla, zárójelezés) és LCS (c tábla, kiolvasás) | algo-engineer | T34, T35 |
| S6-04 | Archívum-nézet | gdx-engineer | T31, T32 |
| S6-05 | DP-táblanézet: kitöltési sorrend, nyilak, visszakövetés | gdx-engineer | T33–T35 |
| S6-06 | Szintek, tévhitek, kvíz T31–T35 | content-author | T31–T35 |
| S6-F1 | P07 Kartoték-oszlopok (K05 bemenet-feldolgozás), P09 Tervrajz-téglalapok (K08 geometria), HU/EN | puzzle-designer | T03–T06 |
| S6-07 | Probe-képek, lefedettségi riport | gdx-engineer | – |

## Sprint 7 – Tervezőiroda és Jeltorony
Tervezéskor a fenti sorokból a stories/_TEMPLATE.md alapján stories/S7-xx.md fájlok készülnek; az elfogadási kritériumokat a 2–5. fejezet (témák, mechanika, architektúra, invariánsok) adja.
| Story | Cím | Agent | Témák |
| S7-01 | Mohó elv és esemény-kiválasztás | algo-engineer | T36, T37 |
| S7-02 | Huffman-kód: építés elsőbbségi sorral, kódtábla, kódolás/dekódolás | algo-engineer | T38 |
| S7-03 | Közelítő algoritmusok, mohó halmazlefogás, arány mérése | algo-engineer | T39, T40 |
| S7-04 | Naiv, Rabin-Karp, véges automata, KMP | algo-engineer | T41–T44 |
| S7-05 | Mohó és közelítő nézetek (idővonal, Huffman-fa, halmazok) | gdx-engineer | T36–T40 |
| S7-06 | Jeltorony-nézet (szalag, minta-ablak, automata) | gdx-engineer | T41–T44 |
| S7-07 | Szintek, tévhitek, kvíz T36–T44 | content-author | T36–T44 |
| S7-F1 | P02 Jelárbóc-hálózat (K07 unió–holtpont, Kruskal), P12 Jelzőszám (mohó részsorozat, T36), HU/EN; arany adatok P02-re a prototípusból | puzzle-designer | T36 |
| S7-08 | Probe-képek, lefedettségi riport | gdx-engineer | – |

## Sprint 8 – Trezor, Próbavizsga, kiadás
Tervezéskor a fenti sorokból a stories/_TEMPLATE.md alapján stories/S8-xx.md fájlok készülnek; az elfogadási kritériumokat a 2–5. fejezet (témák, mechanika, architektúra, invariánsok) adja.
| Story | Cím | Agent | Témák |
| S8-01 | Számelmélet: EUCLID, EXTENDED-EUCLID, moduláris inverz, ismételt négyzetre emelés, Fermat-teszt (561 mint ellenpélda) | algo-engineer | T47 |
| S8-02 | RSA kulcsgenerálás, titkosítás, visszafejtés; digitális aláírás és ellenőrzés | algo-engineer | T45, T46 |
| S8-03 | Trezor-nézet | gdx-engineer | T45–T47 |
| S8-04 | Próbavizsga core: 5 + 15 pont, osztályzat a tematika ponthatárai szerint | algo-engineer | – |
| S8-05 | Próbavizsga képernyő és eredménylap | gdx-engineer | – |
| S8-06 | Szintek, tévhitek, kvíz T45–T47 és vizsgafeladat-bank | content-author | T45–T47 |
| S8-07 | Kiadás: distZip + indítószkriptek, README telepítési rész | build-engineer | – |
| S8-F1 | P04 Számzár a Trezorban (K01 moduláris számolás); a Téli sorozat naptára (december 1–12.); teljes F-regresszió 10 000 seeddel | puzzle-designer | T47 |
| S8-08 | Teljes regresszió, probe-képek minden szektorról, lefedettségi riport | gdx-engineer | T01–T47 |

## Párhuzamos sávok (v3.2)
A nyolc tartalmi sprint mellé három párhuzamos sáv kerül: platform (P), látvány (A), didaktika és végtelen játék (D). Az S<n> sprint-kapu csak akkor PASS, ha a tartalmi követelmény mellett a Pn, An és Dn elemei is teljesültek.
|  | Tartalmi sáv (v2 docx) | Platform-sáv | Látvány-sáv | Kapu |
| S1 | Járható váz / Build, minőségkapuk, trace-mag, hangszintézis, magyar UI; a beszúró rendezés Megfigyelés és Jóslás módban játszható. | P1 — web modul (gdx-teavm 1.6.2 Gradle-plugin, JS), betöltő, PWA-váz; android modul üres Activity-vel, AAB build; tiltott-kifejezés kapu | A1 — pipeline (lib3d, manifest, kapu: linter + képmérés); Rendezőpályaudvar plate-ek mind az 5 világállapotban + slot-sprite-ok; UI-anyagkészlet + UI-kapu; hang-pipeline + hangkapu, Rendezőpályaudvar zenéje és hangjai | T03 ≥ PLAYABLE |
| S2 | Rendezőpályaudvar / A teljes rendezés-fejezet, a Végrehajtás mód, a Növekedési verseny és a kvízbank. | P2 — Wasm GC build + funkciódetektálás; Android immerzív mód, insets, haptika; MusicEngine (Web Audio, AudioTrack), MP3-kalibráció | A2 — rendezés-variánsok (mellékvágányok, edények); dioráma + Főmenü; menütéma | T01–T09 = COMPLETE |
| S3 | Diszpécserközpont / Elsőbbségi sor, rendezett minták, kiválasztás; Kihívás mód és ismétlés-ütemező. | P3 — mentési kód + QR; elrendezési osztályok (Kompakt/Közepes/Tágas) és képernyőkép-tesztek | A3 — Diszpécserközpont (+ zene, hangok) | T10–T12 = COMPLETE |
| S4 | Raktárváros és Postahivatal / Alapvető adatszerkezetek és a teljes hasítás-fejezet. | P4 — Play Asset Delivery; service worker csomag-gyorsítótár; offline teszt | A4 — Raktárváros, Postahivatal (+ zene, hangok) | T13–T22 = COMPLETE |
| S5 | Erdő / Bináris keresőfák, piros-fekete fák, kibővített adatszerkezetek. | P5 — teljesítmény-napló, minőségi szintek automatikus választása | A5 — Erdő (forgatás-animációk; + zene, hangok) | T23–T30 = COMPLETE |
| S6 | Archívum és dinamikus programozás / B-fák és a dinamikus programozás. | P6 — 16 KB-ellenőrzés a CI-ben; eszközmátrix-futtatás | A6 — Archívum, Tervezőiroda (DP; + zene, hangok) | T31–T35 = COMPLETE |
| S7 | Tervezőiroda és Jeltorony / Mohó és közelítő algoritmusok, mintaillesztés. | P7 — akadálymentességi kapcsolók, színtévesztő paletták, előadó mód | A7 — Tervezőiroda (mohó), Jeltorony (+ zene, hangok) | T36–T44 = COMPLETE |
| S8 | Trezor, Próbavizsga, kiadás / Kriptográfia és számelmélet, Próbavizsga, telepíthető csomag. | P8 — áruházi csomag, adatvédelmi szöveg, licencek; webes kiadás | A8 — Trezor (+ zene, hangok); teljes vizuális és hang-regresszió | T45–T47 = COMPLETE; így mind a 47 téma COMPLETE |
|  | Didaktika (D sáv) | Végtelen játék | Kapu-kiegészítés |
| S1 | tudásszint 0–3 és a lépcső 1–4. foka a T03-on; tévhit-kártya; tippek 3 szinten | TaskGenerator interfész, T03 generátor, determinisztikus seed | T03 generátor: 10 000 seed, 0 sértés |
| S2 | hibás modellek a rendezés-fejezethez (INS_*, HEAP_*, PART_*); oktatói validálás a 3.2–3.3-ra | adaptív motor (θ, P-sáv), Gyakorlópálya; T01–T09 generátorok | jóváhagyott tanítási terv; adaptív szimuláció zöld |
| S3 | felejtési modell (R, S), esedékes ismétlés; Napi terv (S18) | Végtelen műszak (S17) vegyes témákkal; T10–T12 generátorok | ütemező-szimuláció zöld |
| S4 | esetfedés és kötelező esetek; Téma-részletek (S20) | Heti kihívás (megosztható seed); T13–T22 generátorok | esetfedési teszt minden témára |
| S5 | tudásszint 4–5, Mesterpróba; RB-esetek tükörképekkel | T23–T30 generátorok; világállapot-logika (WorldDirector) | Mesterpróba csak 4. szinttől |
| S6 | DP-táblák kitöltése fading-gel (részben kitöltött táblától az üresig) | T31–T35 generátorok; Erdő 5 világállapota; Fotómód (S19) | 5.12 kapu az új plate-ekre |
| S7 | mintaillesztés: π-táblázat kiegészítése, KMP-eltolás jóslása | T36–T44 generátorok; a többi szektor világállapotai | 5.12 kapu; csalik minden T36–T44 témára |
| S8 | elő-/utóteszt és megtartási teszt (4.11), opt-in kalibráció | T45–T47 generátorok; generált Próbavizsga | mind a 47 generátor zöld; 13.4 korlátok teszt |
A generátorok a tartalmi sávval együtt készülnek: egy téma nem kerülhet COMPLETE állapotba úgy, hogy csak tankönyvi bemenettel játszható. A sorrend a 12. fejezet előfeltétel-gráfját követi.

# 11. Kockázatok és ellenőrzési állapot

## 11.1 Mit ellenőriztünk a spec készítésekor
| Elem | Hogyan | Eredmény |
| Tematika | A PDF képi tartalmának kiolvasása (a PDF-nek nincs szövegrétege) | 47 téma, vizsgaszerkezet, ponthatárok, irodalom |
| Gradle-szkriptek | Konfiguráció Gradle 8.14.3-mal, --warning-mode=fail, offline; task-gráf dry-run | Hiba és deprecation nélkül; a sprintGate a lánc végén fut |
| Kinyerő | A kész docx-ből kibontás és SHA-256 összevetés | Minden fájl bájtra egyezik (lásd A függelék) |
| Hangok | Referencia-szintetizátor lerenderelte mind a 26 receptet, kétszer | Determinisztikus, kattanásmentes, ≤ 87 KB/hang |
| Ellenőrző példák | Önálló referencia-implementáció | Az 5.3 táblázat értékei |
| Verziók | Kiadási jegyzetek (libGDX, gdx-teavm, gdx-liftoff, AGP), 2026-12-08 | 6. fejezet |
| Képi világ | A tools/art pipeline renderjei 3200 × 1440-en; linter és képmérés minden plate-re | 9. és 13. fejezet |
| Eljárásnevek | A magyar kiadás pszeudokód-fejlécei | C. függelék |
Amit nem tudtunk itt lefuttatni: a teljes buildet a libGDX-, JUnit- és ArchUnit-függőségekkel, mert a spec készítésének környezetéből a Maven Central nem volt elérhető. Ezért az S1-01 első feladata a zöld build, és a build-engineer feladata a verzió-feloldási hibák javítása.

## 11.2 Kockázatok
| Kockázat | Hatás | Kezelés |
| Nincs hálózat a Maven Centralhoz / services.gradle.org-hoz / foojay-hez | A build nem indul | BLOCKED.md a pontos hibával; a /goal leáll. |
| LWJGL 3.4.3 + libGDX 1.14.2 inkompatibilitás egy platformon | Az ablak nem nyílik | Visszalépés Java 21 toolchainre és a libGDX alapértelmezett LWJGL-jére, döntési bejegyzéssel. |
| Nincs grafikus kijelző (WSL, szerver) | A VisualProbe nem fut | -PskipVisual=true, a sprint-review jelzi; a képeket később pótolni kell. |
| Az alapfontból hiányzik az ő/ű | Hibás magyar szöveg | S1-09: teszt + freetype + OFL TTF. |
| Az agent a teszt gyengítésével "javít" | Hamis zöld | qa-reviewer kifejezetten keresi; CLAUDE.md tiltja; JaCoCo-küszöb. |
| Hosszú sprint, kontextus-tömörítés | Elveszett állapot | SPRINT_STATUS.md minden story után, SessionStart hook, idempotens protokoll. |
| Auto mód nem engedélyezett a szervezetben | Engedélykérések | acceptEdits + a projekt allow-listája; vagy felügyelt futás. |
| Token- és időköltség | Drága sprint | Story-méret S/M/L; a content-author sonnet modellen fut. |
| Nincs Android SDK vagy Blender (bpy) a gépen | Platform- vagy art-story nem készül el | BLOCKED a pontos hibával, -PskipAndroid=true; a többi story folytatódik, a sprint-review jelzi. |
| A gdx-teavm plugin és a Gradle 9.9.1 eltérése | A web build nem indul | Wrapper 9.7.1 (a gdx-liftoff 1.14.2.2 ezzel generál), döntési bejegyzéssel. |
| Hibás generált feladat | Rossz „helyes” válasz | A helyes válasz mindig a referencia-trace; 10 000 seedes tulajdonságteszt. |

# 12. Tanítási terv témánként
Minden téma ugyanazt a didaktikai lépcsőt járja be, de a tartalmat ez a táblázat rögzíti: a mérhető tanulási cél, az előfeltétel, a központi invariáns (ezt kérdezi a Jóslás „Miért?” lépése), a végtelen generátor paraméterei és nehézségi tengelye, a kötelező esetek (ezek nélkül nincs 4. szint) és a mesterszint-kritérium.
| T | Téma · mérhető tanulási cél | Előfeltétel | Központi invariáns / kulcsgondolat | Végtelen generátor → nehézség | Kötelező esetek | Mesterszint |
| T01 | Algoritmusok hatékonysága / megszámolja egy futás lépéseit, és megnevezi a legjobb és legrosszabb esetet | — | a futási idő a bemenet méretének függvénye; a legrosszabb eset felső korlát minden bemenetre | n = 4–12; rendezett / fordított / véletlen → n és inverziószám nő | legjobb, legrosszabb, átlagos eset | 3 egymás utáni pontos lépésszám-jóslat |
| T02 | Aszimptotikus függvényosztályok / O, Θ, Ω szerint rendez, és Θ-állítást c₁, c₂, n₀ megadásával igazol | T01 | létezik c > 0 és n₀; a konstans szorzó és az alacsonyabb rendű tag elhanyagolható | polinom, log, exp, n!, összeg és szorzat → tagok száma, kitevők közelsége | log-alap mindegy; n lg n vs. n^1,01; azonos osztály más alakban | ≥ 90% helyes sorrend + 3 helyes konstanspár |
| T03 | Beszúró rendezés / kézzel végrehajtja, és kimondja a ciklusinvariánst | T01 | a for ciklus elején A[1‥j−1] az eredeti első j−1 elem, rendezve | n = 5–10 permutáció, ismétlődő kulcsok → n, inverziók | egyenlő kulcsok (stabilitás); a kulcs a sor elejére kerül (i = 0) | 2 hibátlan futás n ≥ 8-ra, egyik fordított |
| T04 | Összefésülő rendezés / az Összefésül eljárást lépésenként végrehajtja, rekurziós fát rajzol, felírja T(n) = 2T(n/2) + Θ(n)-et | T02, T03 | Összefésül: a k-adik lépés előtt A[p‥k−1] az L és R k−p legkisebb eleme, rendezve | n = 6–16, páratlan is; duplikátumok → n, egyenlőtlen felezés | páratlan n; az egyik vágány hamar kiürül (∞ őrszem) | hibátlan MERGE n = 8 + rekurziós fa n = 11 |
| T05 | Kupacrendezés / a Maximum-kupacot-épít és a Kupacrendezés eljárást végrehajtja fa- és tömbnézetben | T03 | a kupacépítő ciklus elején az i+1, …, n csúcsok max-kupacok gyökerei | n = 7–15 → n, a lesüllyesztés mélysége | egygyerekes csúcs; többszintű lesüllyesztés; egyenlő kulcsok | BUILD + 3 kivétel hibátlanul |
| T06 | Gyorsrendezés / a Feloszt eljárást lépésenként végrehajtja, megmagyarázza a legjobb és legrosszabb esetet | T03 | A[p‥i] ≤ x, A[i+1‥j−1] > x, A[r] = x | n = 7–12; a pivot rangja; rendezett bemenet → n, kiegyensúlyozatlanság | minden elem ≤ x; minden elem > x; a pivottal egyenlő elemek | 3 hibátlan PARTITION, köztük rendezett bemenet |
| T07 | Leszámláló rendezés / kitölti a C tömböt, visszafelé ír B-be, és indokolja a stabilitást | T01 | kumulálás után C[i] = az i-nél nem nagyobb elemek száma | n = 8–14, k = 3–9 → ismétlődések, hiányzó értékek | C[i] = 0; azonos kulcsok eredeti sorrendje | hibátlan B + stabilitás-kérdés |
| T08 | Számjegyes rendezés / menetenként rendez a legkisebb helyiértéktől, stabil részrendezéssel | T07 | az i-edik menet után a számok az alsó i jegyük szerint rendezettek | n = 6–10, d = 2–4 jegy → d, azonos jegyek aránya | egyenlő jegy, ahol csak a stabilitás dönt | 2 hibátlan futás d ≥ 3-ra |
| T09 | Edényrendezés / ⌊n·A[i]⌋ szerint edénybe sorol, és megmondja a várható lineáris idő feltételét | T03, T15 | egyenletes eloszlásnál az edények várható mérete O(1) | n = 8–12 [0, 1)-ből; egyenletes vagy csomósodó → csomósodás mértéke | üres edény; sokelemű edény | hibátlan futás + eloszlás-kérdés |
| T10 | Elsőbbségi sorok megvalósítása kupacokkal / a Kupacból-kivesz-maximum, Kupacban-kulcsot-növel és Maximum-kupacba-beszúr lépéseit végrehajtja | T05 | a kulcsnövelés közben a kupactulajdonság legfeljebb A[i] és a szülője között sérül | kupac n = 7–15 + 3–6 műveletes sorozat → hossz, felúszási mélység | felúszás a gyökérig; helyben maradó kulcs; az utolsó elem kivétele | 6 műveletes sorozat hibátlanul |
| T11 | Mediánok és rendezett minták / min-maxot 3⌊n/2⌋ összehasonlítással határoz meg | T01 | párban a kisebbet csak a minimummal, a nagyobbat csak a maximummal hasonlítjuk | n = 6–15 → páros/páratlan, n | páros és páratlan n kezdőlépése | pontos összehasonlítás-szám 3 esetben |
| T12 | Kiválasztás átlagosan lineáris időben / a Véletlen-kiválasztás lépéseit követi, és helyesen frissíti i-t | T06 | k = q − p + 1; jobb oldalon i ← i − k | n = 8–15, i, pivot-seed → partíciók száma | azonnali találat; többszöri jobbra lépés | 3 hibátlan futás |

| T | Téma · mérhető tanulási cél | Előfeltétel | Központi invariáns / kulcsgondolat | Végtelen generátor → nehézség | Kötelező esetek | Mesterszint |
| T13 | Dinamikus halmazok / a műveleteket lekérdezőre és módosítóra osztja, és megadja az eredményt | — | a műveletek szerződése független az ábrázolástól | 6–12 kulcs + 8–12 művelet → műveletfajták keveréke | üres halmaz; nem létező kulcs | 10 művelet hibátlanul |
| T14 | Vermek és sorok megvalósítása tömbökkel / tömbös verem és körkörös sor indexeit vezeti | T13 | a sor elemei Q[fej‥vég−1], körkörösen | kapacitás 5–12, 6–14 művelet → körbefordulások száma | körbefordulás; túl- és alulcsordulás | 12 művelet hibátlanul, körbefordulással |
| T15 | Láncolt listák / őrszemes listán a mutatókat helyes sorrendben írja át | T13 | nil.next = fej, nil.prev = farok; minden x-re x.next.prev = x | 3–8 elem, 4–8 művelet → hossz, törlés helye | egyelemű lista; törlés a végéről | 6 művelet hibátlan mutatósorrenddel |
| T16 | Mutatók és objektumok ábrázolása tömbökkel / next/key/prev tömböket olvas, az Objektumot-lefoglal és Objektumot-felszabadít lépéseit végrehajtja | T15 | a szabad lista veremként működik | m = 8–12 cella, 2 lista + szabad lista → műveletek száma | felszabadítás, majd újrafoglalás ugyanott | 3 hibátlan feladat |
| T17 | Gyökeres fák ábrázolása / tetszőleges fát bal-gyerek, jobb-testvér alakra ír át | T15 | bármely fokszám ábrázolható két mutatóval | 6–12 csúcs, fokszám 1–5 → fokszám, mélység | levél; egyetlen gyerek | 2 hibátlan átírás |
| T18 | Közvetlen címzésű táblázatok / eldönti, mikor alkalmazható közvetlen címzés, és megadja a tárigényt | T13 | O(1) műveletek, de Θ(|U|) tár | |U|, |K| párok → arány | |K| ≪ |U| (pazarló) és |K| ≈ |U| | 5 helyes döntés |
| T19 | Hasító táblázatok, ütközés feloldása láncolással / láncolt táblát épít, kiszámolja α-t és a várható keresési időt | T15, T18 | egyszerű egyenletes hasításnál a keresés várhatóan Θ(1 + α) | m = 5–13, 6–14 kulcs → α | hosszú lánc; üres rekesz | hibátlan tábla + α-kérdés |
| T20 | Hasító függvények / osztó és szorzó módszerrel h(k)-t számol, és jó m-et választ | T19 | osztó módszernél m ne legyen 2-hatvány; szorzó módszernél a felső p bit | k, m, p, w → számjegyek, bitek | m = 2ᵖ csapda; r₀ felső bitjei | 4 hibátlan számítás |
| T21 | Nyílt címzés: lineáris és négyzetes kipróbálás / lineáris és négyzetes kipróbálással táblát épít és keres | T19, T20 | a keresés az első üres rekesznél megáll | m = 7–13 prím, 5–(m−1) kulcs, c₁, c₂ → kitöltöttség | körbefordulás; elsődleges csomósodás | 2 hibátlan tábla, köztük körbefordulás |
| T22 | Dupla hasítás / dupla hasítással táblát épít, és megindokolja a relatív prím feltételt | T21 | ha h₂(k) relatív prím m-hez, minden rekesz sorra kerül | m prím, h₂ = 1 + (k mod m′) → kitöltöttség | nagy lépésköz körbefordulással | hibátlan tábla + feltétel-kérdés |
| T23 | Bináris keresőfák: fabejárás / mindhárom bejárást kiírja, és megmagyarázza, miért rendezett az inorder | T17 | az inorder sorrend a keresőfa-tulajdonság miatt rendezett | 7–15 kulcs véletlen sorrendben → magasság | elfajult (lista alakú) fa | 3 bejárás hibátlanul |
| T24 | Adott kulcsú elem, maximum és minimum keresése / keresési utat ad, és O(h) költséget indokol | T23 | minden lépés egy részfát kizár | fa + 3 kulcs (létező és nem létező) → magasság | sikertelen keresés; minimum a gyökér | hibátlan utak 3 fán |

| T | Téma · mérhető tanulási cél | Előfeltétel | Központi invariáns / kulcsgondolat | Végtelen generátor → nehézség | Kötelező esetek | Mesterszint |
| T25 | Megelőző és rákövetkező meghatározása / rákövetkezőt és megelőzőt mindkét esetben megtalál | T24 | jobb részfa minimuma, vagy az első ős, amelynek bal részfájában vagyunk | fa + csúcs → felfelé lépések száma | a maximum rákövetkezője NIL; többszintű felfelé lépés | 5 hibátlan lekérdezés |
| T26 | Beszúrás és törlés bináris keresőfában / beszúrás helyét megadja, a törlés mindhárom esetét végrehajtja | T25 | két gyerek esetén a rákövetkező kulcsa lép a törölt helyére | fa + 3–6 művelet → eset-keverék | mindhárom törlési eset; a gyökér törlése | mindhárom eset hibátlanul |
| T27 | Piros-fekete fák: forgatások / forgatásnál megadja a változó mutatókat | T26 | a forgatás után az inorder sorrend változatlan | fa + forgatási csúcs → részfák mérete | bal és jobb forgatás; a gyökér forgatása | 4 hibátlan forgatás |
| T28 | Piros-fekete fák: beszúrás / felismeri és végrehajtja a PF-fába-beszúr-javít eseteit | T27 | a javító ciklus elején z piros, és legfeljebb egy tulajdonság sérül | 6–12 beszúrás seedből, cél-eset kényszerrel → esetek száma egy beszúráson belül | az 1., 2. és 3. eset és tükörképeik | minden eset és tükörkép 1× hibátlanul |
| T29 | Adatszerkezetek kibővítése: rendezett-minta-fák / az RM-kiválaszt és RM-rang eljárást végrehajtja, a méret-mezőt frissíti | T28 | r = méret[bal] + 1 a csúcs rangja a saját részfájában | RB-fa méretekkel + i → magasság | i = 1 és i = n; méret frissítése forgatás után | 4 hibátlan lekérdezés |
| T30 | Intervallum-fák / az Intervallumot-keres iránydöntéseit indokolja | T28 | ha max[bal] ≥ alsó[i], elég a bal részfában keresni | 6–12 intervallum + lekérdezés → átfedések száma | nincs átfedés (NIL); több átfedés | 4 hibátlan keresés |
| T31 | B-fák: létrehozás, keresés / B-fában keres, és megszámolja a lemezolvasásokat | T24 | h = O(log_t n), csúcsonként egy lemezolvasás | t = 2–4, 10–30 kulcs → magasság | találat belső csúcsban; sikertelen keresés | 4 hibátlan keresés |
| T32 | B-fák: csúcs szétvágása, kulcs beszúrása / beszúrásnál lefelé menet proaktívan szétvág | T31 | lefelé menet minden meglátogatott csúcs nem teli | t = 2–3, 5–10 beszúrás → szétvágások száma | a gyökér szétvágása; belső és levélszétvágás | gyökér-szétvágást tartalmazó sorozat hibátlanul |
| T33 | Dinamikus programozás / optimális részstruktúrát azonosít, táblázatot tölt és visszakövet | T02 | f₁[j] és f₂[j] csak az f₁[j−1], f₂[j−1] értékektől függ | n = 4–8 állomás, költségek → holtversenyek | sorváltás optimális és nem optimális | hibátlan táblázat + út |
| T34 | Mátrixok véges sorozatainak szorzása / m és s táblát átlónként kitölt, zárójelezést ad | T33 | m[i, j] = minₖ (m[i, k] + m[k+1, j] + pᵢ₋₁ pₖ pⱼ) | n = 3–6 mátrix, méretek 2–40 → n | holtverseny k-ra | n = 5 hibátlanul |
| T35 | Leghosszabb közös részsorozat / c táblát nyilakkal kitölt, és visszakövet egy LCS-t | T33 | egyező utolsó karakter → ↖; különben a nagyobb szomszéd | hossz 4–9, ábécé 2–4 → hossz, egyezések sűrűsége | több LCS (holtverseny) | 2 hibátlan tábla |
| T36 | Mohó algoritmusok / felismeri, mikor optimális a mohó választás, és ellenpéldát ad | T33 | mohó csak bizonyított mohó-választási tulajdonságnál optimális | hátizsák-példák, mohó jó/rossz → érték/súly holtversenyek | töredékes (jó) és 0-1 (rossz) változat | 3 helyes ellenpélda-azonosítás |

| T | Téma · mérhető tanulási cél | Előfeltétel | Központi invariáns / kulcsgondolat | Végtelen generátor → nehézség | Kötelező esetek | Mesterszint |
| T37 | Az esemény kiválasztási probléma / a legkorábban végződő eseményt választja, és vázolja a bizonyítást | T36 | van optimum, amely a legkorábban végződő eseményt tartalmazza | 6–14 esemény → átfedések | azonos befejezési idő | 3 hibátlan kiválasztás |
| T38 | A Huffman-kód / Huffman-összevonásokat végez, kódot és költséget ad | T10, T36 | a két legkisebb gyakoriság testvérként a legmélyebb szintre kerül | 4–8 karakter gyakorisággal → holtversenyek | holtverseny a gyakoriságban | 2 hibátlan fa + költség |
| T39 | Közelítő algoritmusok / a Közelítő-lefedés eljárást végrehajtja, és indokolja a 2-es arányt | T36 | a választott élek párosítást alkotnak, így |C| = 2|A| ≤ 2·OPT | 6–10 csúcs, élsorrend → sűrűség | az arány pontosan 2 és kisebb | hibátlan futás + arány-indoklás |
| T40 | A mohó halmazlefogási algoritmus / a Mohó-halmazt-lefog eljárást végrehajtja, és mutat esetet, ahol nem optimális | T39 | mindig a legtöbb fedetlen elemet lefogó halmaz | 8–15 elem, 4–8 halmaz → mohó/optimum eltérés | holtverseny a fedett elemek számában | 3 hibátlan futás |
| T41 | A mintaillesztési probléma, egyszerű mintaillesztés / naiv illesztést követ, és megadja a legrosszabb esetet | T01 | minden s eltolást ellenőrzünk; legrosszabb eset (n − m + 1)·m | szöveg 8–20, minta 2–5, ábécé 2–3 → átfedések | átfedő találatok; korai eltérés | 2 hibátlan futás |
| T42 | A Rabin-Karp algoritmus / gördülő hash-t számol, és felismeri a hamis találatot | T41, T20 | t_{s+1} = (d(t_s − T[s+1]·h) + T[s+m+1]) mod q | számjegy-szöveg 10–20, q prím 7–17 → hamis találatok | hamis találat; negatív részeredmény a mod előtt | 2 hibátlan futás, hamis találattal |
| T43 | Mintaillesztés véges automatákkal / δ-táblát épít, és futtatja az automatát | T41 | δ(q, a) = Pq·a leghosszabb olyan szuffixe, amely P prefixe | minta 3–7, ábécé 2–3 → önátfedés | önátfedő minta | hibátlan δ-tábla |
| T44 | A Knuth-Morris-Pratt algoritmus / kiszámolja π-t, KMP-vel illeszt, és amortizáltan indokolja a lineáris időt | T43 | q mindig a már egyező prefix hossza | minta 4–9 (önátfedő), szöveg 10–25 → visszalépések | többszörös visszalépés; átfedő találat | π hibátlan 3 mintára |
| T45 | Titkosítás, digitális aláírás / megmondja, melyik kulccsal titkosít, ír alá és ellenőriz | T47 (javasolt) | titkosítás: a címzett nyilvános kulcsa; aláírás: a küldő titkos kulcsa | szerepkártyák (Alice, Bob, támadó) → forgatókönyvek | hamisított üzenet; kulcscsere | 5 helyes forgatókönyv |
| T46 | A Rivest-Shamir-Adleman nyilvános kulcsú titkosírás / kis prímekkel RSA-kulcsot generál, titkosít és visszafejt | T47, T45 | e·d ≡ 1 (mod φ(n)), így (Mᵉ)ᵈ ≡ M (mod n) | p, q prím 11–97, e → n mérete | e nem relatív prím φ-hez (új e kell) | 2 hibátlan teljes kör |
| T47 | Az RSA számelméleti alapjai / az Euklidesz, Bővített-Euklidesz, moduláris inverz és Moduláris-hatványozó lépéseit végrehajtja | — | Moduláris-hatványozó: d = aᶜ mod n, ahol c a kitevő eddig feldolgozott bitjei | a, b 2–999; kitevő 2–1000 → bitszám | gcd = 1 és > 1; nulla bitek sorozata | 3 hibátlan futás |

Javasolt sorrend a tematikától eltérően: T47 a T46 előtt (a számelméleti alapok az RSA előfeltételei). A tematika számozása és lefedettsége nem változik.

# 13. Fotorealisztikus pipeline és világállapotok
A tools/art könyvtár (az A. függelékben beágyazva) tartalmazza a teljes, futtatható jelenet-könyvtárat. Előfeltétel: Python 3.11 és pip install bpy==5.0.1 (fej nélküli Blender modul). A szkriptek a végleges specifikáció képeit állították elő; az A-sáv story-jai ezekből indulnak.
| Asset | Formátum | Low / Mid / High | Megjegyzés |
| Plate | JPEG q85, progresszív | 1600×720 / 2400×1080 / 3200×1440 | 20:9; az akció-biztos 16:9 közép |
| Elmosott plate | JPEG q80 | 400 / 600 / 800 széles | a matt üveg panelekhez (5.6) |
| Slot-sprite | PNG premultiplikált, atlaszban | atlaszlap 1024² / 2048² / 4096² | kamera = a plate kamerája |
| Árnyék / emisszió | PNG L8 / RGBA | a sprite felbontásán | szorzó / additív keverés |
| UI-ikonok, betűk | MSDF-atlasz | 1 lap mindhárom szinten | méretfüggetlen élesség |
| Hang | OGG (Android) · MP3 (web) | mono 44,1 kHz | WAV mesterből a pipeline generálja |
| Világállapot-plate | mint a plate | mint a plate; állapotonként külön csomag | ugyanaz a jelenet, más fény- és díszletparaméter (5.12); a sprite-ok közösek, ha a fény engedi |
| Fotómód-render | JPEG q92 + 16 bites mélységpassz (PNG) | 3840×2160, csak letöltésre | szektoronként 4 kameraállás × feloldott állapotok; képtérbeli mélységélesség a mélységpasszból |

## 13.1 Parancsok
python tools/art/railyard.py -- --out out/rail_w3.png --cam menu --state start --world 3 --w 3200 --h 1440 --samples 40 --plate
python tools/art/railyard.py -- --out out/rail_predict.png --cam game --state predict --w 3200 --h 1440 --samples 40 --plate
python tools/art/scenes2.py -- dispatch --out out/dispatch.png --w 3200 --h 1440 --samples 40 --plate
python tools/art/forest2.py -- --out out/forest.png --w 3200 --h 1440 --samples 40 --plate
python tools/art/gate/lint_all.py -- --norm out/lint.json
python3 tools/art/gate/metrics.py out/rail_w3_16x9.png
python tools/art/ui_kit.py -- --out out/ui/ui_kit@3x.png --w 3600 --samples 32
python3 tools/art/gate/ui_gate.py out/ui/ui_kit@3x.png assets/ui/kit
python3 tools/art/ui_hero_mock.py out/rail_predict.png assets/ui/kit out/ui/hero.jpg
Minden render mellé <név>_alpha.png (égbolt-maszk a mikrorészlet-méréshez) és <név>.png.anchors.json (a tervezési nézet 16:9-es koordinátái a döntési pontokhoz és overlay-ekhez) készül.

## 13.2 Mért renderidők
| Plate (3200 × 1440, 20:9, 40 minta/pixel) | Idő (s) |
| Rendezőpályaudvar, játékkamera (3. állapot) | 780 |
| Rendezőpályaudvar, játékkamera (4. állapot) | 821 |
| Rendezőpályaudvar, részlet (55 mm) | 922 |
| Rendezőpályaudvar, menü — 1. állapot (talajköd) | 803 |
| Rendezőpályaudvar, menü — 2. állapot | 791 |
| Rendezőpályaudvar, menü — 3. állapot | 810 |
| Rendezőpályaudvar, menü — 4. állapot | 862 |
| Rendezőpályaudvar, menü — 5. állapot | 1027 |
| Szektortérkép (dioráma) | 397 |
| Diszpécserközpont | 834 |
| Raktárváros | 471 |
| Postahivatal | 418 |
| Erdő (5 200 levélpéldány) | 641 |
| Archívum | 564 |
| Tervezőiroda | 288 |
| Jeltorony | 491 |
| Trezor | 485 |
| Összesen (17 plate) | 11406 |

# A. függelék – Beágyazott szöveges fájlok
A kinyerő ezeket a fájlokat a jelölősorok alapján, bájtra pontosan bontja ki. Ember számára olvashatók; a fejlesztés közbeni módosításuk megengedett, de a szándékos eltérést a docs/decisions/ alatt dokumentálni kell.
| Fájl | Bájt | SHA-256 (első 16 jegy) |
| tools/DocxExtract.java | 7731 | 8abc2fb845af84b1 |
| CLAUDE.md | 13006 | 874068a3f8d9cbf5 |
| SPRINT_STATUS.md | 1723 | 6165d2aa76da4495 |
| .claude/settings.json | 941 | 427ab4c84635c347 |
| .claude/agents/build-engineer.md | 1375 | 9a68f29c7a53e797 |
| .claude/agents/algo-engineer.md | 1574 | d9c043163bcfdfa9 |
| .claude/agents/gdx-engineer.md | 1461 | c8983aa90a38d6f3 |
| .claude/agents/content-author.md | 1651 | eaea9ae90dfef850 |
| .claude/agents/qa-reviewer.md | 1381 | 260aafb9106d4a60 |
| .claude/agents/platform-engineer.md | 1005 | 995c68dccd8182ed |
| .claude/agents/art-pipeline.md | 1727 | 83b5ca492e2c479c |
| .claude/agents/audio-designer.md | 1743 | 7842a254d2b9d8d4 |
| .claude/agents/puzzle-designer.md | 1714 | 634c941e64eaed53 |
| settings.gradle.kts | 401 | 773ef621b8a0fd83 |
| build.gradle.kts | 2165 | c4a4172b152364be |
| gradle.properties | 231 | 920ee268137f64a2 |
| gradle/libs.versions.toml | 1369 | ffb2fdc303475c15 |
| core/build.gradle.kts | 2321 | 5aece175f6d1ad2e |
| gdx/build.gradle.kts | 847 | 043e76c6116ac285 |
| lwjgl3/build.gradle.kts | 1276 | 7d60270bc2d09901 |
| .gitignore | 105 | f874a45c6656c44e |
| .gitattributes | 105 | 18cffdb19719cf12 |
| assets/README.md | 879 | f8faf2fe79c31856 |
| stories/_TEMPLATE.md | 679 | 9064376a635b0d7f |
| stories/S1-01.md | 1758 | 0dd7740537e69d09 |
| stories/S1-02.md | 1741 | 26ba95c57c68f5e7 |
| stories/S1-03.md | 1772 | 0d2c7ba9a4d2ef97 |
| stories/S1-04.md | 2187 | 022ad412c846a78c |
| stories/S1-05.md | 1479 | 7b787e10a69da10f |
| stories/S1-06.md | 2029 | 74a276d4df86d55b |
| stories/S1-07.md | 1530 | 449baacd91b44331 |
| stories/S1-08.md | 1564 | 4ffc0a14318e36c2 |
| stories/S1-09.md | 1276 | 3c1e437a4590f7e0 |
| stories/S1-10.md | 1589 | d3782a114b693c36 |
| stories/S1-11.md | 2276 | 89e5086007ffc521 |
| stories/S1-12.md | 1281 | 93fd7efbf1fc47af |
| stories/S1-13.md | 1467 | 93c28ce148656f53 |
| stories/S1-14.md | 1772 | d94aca3e3b1e2805 |
| stories/S1-15.md | 2251 | d19545903932f81e |
| stories/S1-16.md | 1739 | e982cd9c0d3c30e6 |
| stories/S1-17.md | 1614 | 346fea56574e412f |
| stories/S1-18.md | 2129 | 7154b851cf7b1d3f |
| stories/S1-19.md | 1757 | b67358b70a617799 |
| stories/S1-20.md | 1924 | 5a88973b42621d99 |
| tools/art/lib3d.py | 26066 | f52f782b91f56c24 |
| tools/art/railyard.py | 21618 | af999e9e394b61a2 |
| tools/art/scenes2.py | 54022 | 81b293f30d3211b2 |
| tools/art/forest2.py | 12550 | 3cf0e50e31a52a68 |
| tools/art/gate/metrics.py | 2339 | babeb45f11f309e3 |
| tools/art/gate/lint_all.py | 1144 | c4361f29c2792f15 |
| tools/art/ui_kit.py | 16105 | effdc9827157a449 |
| tools/art/gate/ui_gate.py | 6510 | fa40ec6a19c3880f |
| tools/art/ui_hero_mock.py | 9700 | aa4044512e6c4bac |
| tools/audio/requirements.txt | 46 | 1839f9ebfe6ef8db |
| tools/audio/synth.py | 12470 | ee62a85db93eb625 |
| tools/audio/music.py | 15161 | 6453e5b462714ffe |
| tools/audio/sfx.py | 8806 | 271b2134493cac70 |
| tools/audio/build_reference.py | 14570 | b0b3b9bca1756193 |
| tools/audio/gate.py | 3428 | d4029e39930c0c78 |
| tools/audio/figures.py | 6509 | c32425055867f3fb |
| tools/ci/ForbiddenTerms.java | 12583 | 50d86e6ad62b6178 |
| config/forbidden-terms.sha256 | 857 | 568afdc5bb13f0a9 |
| config/forbidden-brands.sha256 | 427 | d955ec3791334b3f |
| tools/puzzles/workshop.py | 9496 | 30f876ebecbc7ac1 |
| tools/i18n/numerals.py | 8285 | fa6af8be4d8180ba |
| gradle/wrapper/gradle-wrapper.properties | 252 | 4dc68445b0a74a75 |
| gradlew | 8733 | b187b4c52e749f57 |
| gradlew.bat | 2937 | 1d297e00bd21de3a |
| gradle/wrapper/gradle-wrapper.jar | 43764 | 7d3a4ac4de1c32b5 |
CLAUDE.md  (13006 bájt)
@@@BEGIN FILE path=CLAUDE.md sha256=874068a3f8d9cbf51b45533035f7ecdfe9addffbf294883ffa949600210f3cf0 encoding=text eol=lf mode=644
# CodeWorld – projektmemória (Claude Code)

Egy egyetemi algoritmus-tematika (47 téma) tananyagát lefedő, végtelen, adaptív oktatójáték
fotorealisztikus, előre renderelt világban, saját szintézisű adaptív zenével, magyar és angol felülettel, Feladatműhellyel
(felkészítés kétrészes algoritmikus feladatokra). Célplatform: böngésző (gdx-teavm) és Android; asztali csak fejlesztésre. Spec: v3.4 (végleges).
A teljes specifikáció: `docs/spec/CodeWorld_Spec.docx`, szövegként: `docs/spec/spec.md`.
Ha a kettő ellentmond ennek a fájlnak, a spec az irányadó; az ellentmondást írd be a `docs/decisions/` alá.

## Modulok
- `core/`  – tiszta Java (toolchain 25, `options.release = 17`), NINCS libGDX-függősége. Csomagok: `codeworld.algo` (algoritmusok + trace),
  `codeworld.game` (játékszabályok, módok, pontozás), `codeworld.curriculum` (témák T01–T47, lefedettség),
  `codeworld.content` (szintek, magyar szövegek), `codeworld.audio` (hangszintézis), `codeworld.gate` (sprint-gate),
  `codeworld.learn` (tudásszint, adaptív motor, felejtés, feladatgenerátorok, hibás modellek),
  `codeworld.i18n` (`Msg` formázó, `Numerals`, nyelvváltás), `codeworld.puzzle` (Feladatműhely: generátor, referencia- és független megoldás).
- `gdx/`   – libGDX megjelenítés: képernyők, renderelők, input, UI. Csak a `core` publikus API-ját használja.
- `lwjgl3/` – asztali indító (`codeworld.lwjgl3.DesktopLauncher`), VisualProbe kapcsolók (csak fejlesztés).
- `web/` – gdx-teavm 1.6.2 (JS, később Wasm GC) indító és betöltő. `android/` – AGP 9.5.1, AAB, natív-ellenőrzés.
- `tools/art/` – Python + Blender bpy 5.0.1 jelenet-szkriptek, UI-anyagkészlet (`ui_kit.py`), fotoreál és UI-kapu (`gate/`); nem Gradle-modul.
- `tools/audio/` – Python 3.11 + numpy/scipy hangszintézis (zene, jelzések, diegetikus, ambiens) és hangkapu; ffmpeg a kódoláshoz.
- `tools/ci/` – egyfájlos Java ellenőrzők (tiltott kifejezések, márkanév); `config/forbidden-terms.sha256`, `config/forbidden-brands.sha256`.
- `tools/puzzles/` (Feladatműhely-prototípus, arany adatok), `tools/i18n/` (számnév-prototípus, arany adatok) – Python 3.11.
- `assets/` – generált assetek: `plates/`, `sprites/`, `ui/kit/` (a `tools/art` renderjei), `manifest.json`, `sfx/*.wav`,
  `audio/android/*.ogg`, `audio/web/*.mp3`, `audio/provenance.json`, `fonts/`.
  Kézzel szerkesztett bináris asset nincs; minden kép a pipeline-ból, minden hang a szintézisből jön.

## Architektúra – nem alkuképes szabályok
1. Minden algoritmus egy `Trace`-t állít elő (rögzített, determinisztikus lépéslista, `Step` sealed interface).
   Az algoritmus a `Traced*` adatszerkezeteken dolgozik, így a trace a futás mellékterméke, nem kézzel írt lista.
2. A megjelenítés a trace-t JÁTSSZA LE (`TracePlayer`); algoritmust soha nem futtat frame-ben.
3. A játékos minden lépését a `StepJudge` ítéli meg a trace következő elvárt lépéséhez képest.
4. Bemenetek seedből generálódnak (`SeededInputs`); ugyanaz a seed ugyanazt a trace-t adja.
5. Modulhatár: `core` nem függhet `com.badlogic..`-tól (fordítási szinten kizárt); csomagszintű szabályok
   ArchUnit-tesztben (`ArchitectureTest`): `algo` nem függ `game`/`content`/`gate`-től; nincs csomagciklus.
6. Nincs globális változtatható állapot (nincs static mutable mező, nincs singleton eseménybusz).

## Kódolási szabályok
- Java nyelvi szint 17 a `core`-ban és a `gdx`-ben (a TeaVM és az Android miatt): record, sealed igen; switch-mintaillesztés
  és más Java 21+ nyelvi elem nem. Azonosítók angolul (CLRS-eljárásnevek), UI-szöveg magyarul és angolul
  (`core/src/main/resources/i18n/messages_{hu,en}.properties`, UTF-8); a felületi eljárásnevek magyarul a magyar kiadás,
  angolul a CLRS szerint (`i18n/terms_{hu,en}.properties`, spec C. függelék).
- Nincs wildcard import, nincs `System.exit` a `core`-ban (kivéve `gate` main), nincs kikommentelt kód.
- Publikus API-hoz rövid Javadoc; belső kódhoz komment csak ha a "miért" nem nyilvánvaló.
- A `core` fordítása `-Werror`-ral megy: figyelmeztetés = hiba.

## Hang, felület, azonosítás (v3.3) – nem alkuképes
1. Minden hang saját, determinisztikus szintézis; külső hang csak a spec 8A.1 engedélylistája szerint (CC0, kivételesen
   CC BY stáblistával), eredetnyilvántartással. Tilos: CC BY-NC, Sampling+, CC BY-SA, GPL, Sonniss, generatív AI; letöltés nincs.
2. Hangkapu (`tools/audio/gate.py`): zene −18 LUFS, teljes kimenet −18 ± 2 LUFS, valódi csúcs ≤ −1 dBTP, varrat nélküli hurok,
   mono-veszteség ≤ 3 LU. Nincs ének, beszéd, narráció; hibás válaszra nincs büntető zenei jelzés.
3. A zenei logika (`codeworld.audio.music.MusicDirector`) a core-ban, mintapontos `MixPlan`-nel; a platform csak végrehajt.
4. A kezelőszervek renderelt tárgyak (`tools/art/ui_kit.py`, UI-kapu); vektoros csak a szöveg és a fókuszgyűrű. NinePatch
   ≤ 2,0× nyújtás, premultiplikált alfa, szöveg-kontraszt a valódi háttéren ≥ 4,5 : 1.
5. A tematikát adó tárgy neve, kódja, félévjele és az intézmény neve sehol nem szerepelhet (kód, szöveg, metaadat,
   fájlnév, áruházi leírás, commit-üzenet). A `forbiddenTerms` kapu (`check`, `sprintGate`) ellenőrzi; a listát
   (`config/forbidden-terms.sha256`) csak hash-sel bővítsd, a kifejezést soha ne írd le.

## Kétnyelvűség és Feladatműhely (v3.4) – nem alkuképes
1. Magyar (hu-HU) és brit angol (en-GB), egyenrangúan: minden szöveg mindkét nyelven, önállóan megírva; gépi vagy szó szerinti
   fordítás tilos. Hangnem: HU tegező, EN second person, plain English; konkrét visszajelzés, általános dicséret nélkül.
2. Szakszó csak a `terms_{hu,en}.properties`-ből (HU: a magyar kiadás, EN: CLRS); a pszeudokód sorszámozása a két nyelven azonos.
3. Szám + toldalék / névelő csak a `Msg` számnév-formázóival (`{n, hu:ins}` → „6-tal”, `{n, en:art}` → „an”); kézzel írt
   „6-al”, „a 5” hiba. A `Numerals` arany adatai: `tools/i18n/numerals.py --test`.
4. Hiányzó kulcs = build-hiba; kulcs-, helyőrző- és terminológia-egyezés, hunspell (hu_HU, en_GB), hossz-keret, pszeudo-lokalizáció a `check`-ben.
5. Renderben nincs nyelvfüggő felirat; táblák, címkék szövege vektoros réteg.
6. A Feladatműhely minden feladata saját (történet, bemenet, generátor, referencia- és független megoldás). Külső feladatnaptár
   szövege, példája, bemenete nem kerülhet a repóba és a játékba; a felület és a mód neve nem utánoz más oldalt (`forbiddenBrands`).
7. Kódfuttatás a játékban nincs: a játékos saját környezetben dolgozik, a játék a választ és a stratégiát ellenőrzi.

## Tanítási és játékszabályok (v3.2) – nem alkuképes
1. Minden generált feladat helyes válasza a referencia-implementáció trace-e; minden rossz opció egy hibás
   algoritmus-modell (`BuggyModel`) valódi lépése, saját tévhit-magyarázattal. Választ kézzel nem írunk.
2. Lépcső: Megfigyelés → Jóslás → Kiegészítés → Végrehajtás → Végtelen gyakorlás → Mesterpróba; tudásszint 0–5 a spec 3.3
   szerint. Az adaptív motor a 3.5 képleteit használja (célzott P = 0,75, sáv 0,70–0,85); a számokat ne „hangold” kézzel.
3. Nincs reklám, lootbox, energia, büntetés kihagyott napért, időnyomás a tanulási módokban (spec 3.8).
4. Minden tanítási tartalom (cél, invariáns, kötelező esetek, mesterszint) a spec 12. fejezetéből jön.

## Tesztelés
- JUnit 6 + AssertJ. Minden algoritmushoz: (a) helyesség referencia-implementációval vagy ismert
  eredménnyel, (b) seedelt véletlen tesztek (≥200 seed, `@ParameterizedTest`), (c) trace-visszajátszási
  konzisztencia (a trace a kezdőállapotból pontosan a végállapotot adja), (d) az adatszerkezet invariánsai
  minden lépés után (kupac-, BST-, piros-fekete-, B-fa-tulajdonság), (e) lépésszám-korlátok (pl. beszúró
  rendezés: legfeljebb n(n−1)/2 összehasonlítás).
- `core` lefedettség: sor ≥ 90%, ág ≥ 80% (JaCoCo, a `check` része).
- Hibát a megvalósításban javíts, ne a tesztet gyengítsd. Teszt csak akkor módosítható, ha bizonyíthatóan hibás,
  és ezt a commit üzenet megindokolja.

## Sprint-protokoll (az orchestrátor = a fő session)
A sprint száma N. Állapot: `SPRINT_STATUS.md` (egyetlen igazságforrás; minden story után frissítsd és commitold).
1. `git status` tiszta? Ha nem: értsd meg, fejezd be vagy commitold. Ág: `sprint/N` (ha nincs, hozd létre `main`-ből).
2. Ha nincsenek `stories/SN-*.md` fájlok: tervezés. A spec "Sprint N" táblázatából a `stories/_TEMPLATE.md`
   alapján hozd létre őket, vedd fel a `SPRINT_STATUS.md`-be, commit: `chore(SN): sprint backlog`.
3. Story-nként, sorrendben (TODO / IN_PROGRESS státuszúak):
   A story-k sorrendje a `SPRINT_STATUS.md` táblázatának sorrendje (függőségi sorrend), nem a sorszám.
   a. Státusz → IN_PROGRESS. A story `agent:` mezője szerinti subagentnek add át: story fájl útvonala +
      az elfogadási kritériumok + a releváns spec-fejezet.
   b. Visszatérés után futtasd: `./gradlew check`. Piros → vissza ugyanannak az agentnek a hibakimenettel.
   c. Zöld → `qa-reviewer` agent: ellenőrzi az elfogadási kritériumokat és a szabályokat. Eredmény PASS/FAIL + lista.
   d. FAIL → a megállapításokkal vissza az implementálóhoz. Legfeljebb 3 kör; utána BLOCKED + ok a
      `SPRINT_STATUS.md`-ben, és folytasd a következő, nem függő storyval. BLOCKED story-hoz a sprint végén térj vissza.
   e. PASS → státusz DONE, commit: `feat(SN-xx): <rövid leírás>` (vagy `fix`/`test`/`build`/`docs`).
4. Minden story DONE → `./gradlew sprintGate -Psprint=N`. Hiba esetén javítás a fenti ciklussal.
5. Gate zöld → `docs/sprints/SN-review.md` (mi készült el, tesztszám, lefedettség, ismert korlátok), commit,
   majd `git checkout main && git merge --no-ff sprint/N -m "merge: sprint N"` és `git tag sprint-N`.
6. Záró ellenőrzés: futtasd újra `./gradlew sprintGate -Psprint=N` a `main`-en, majd `git status --porcelain`
   (üres kell legyen) és `git tag --list sprint-N`. Ezek kimenete legyen a transcript utolsó eredménye.

## Git
- Conventional Commits, story-azonosítóval. Egy story = legalább egy commit; nagy story bontható.
- TILOS: `git push`, `git reset --hard`, `git clean`, history átírás (rebase, amend publikált commiton),
  `--no-verify`. Távoli repót nem konfigurálsz.
- Generált kimenet (build/, .gradle/) nem kerül verzió alá; `assets/sfx/*.wav` igen (determinisztikusan generált).

## Környezeti problémák
Ha a munka a környezet miatt lehetetlen (nincs JDK 17+ a Gradle-hez, nincs hálózat a Maven Centralhoz vagy a
services.gradle.org-hoz, nincs grafikus kijelző és a VisualProbe kell): írd a pontos parancsot és hibaüzenetet a
`BLOCKED.md`-be, commitold, és állj meg. Ne kerüld meg a gate-et, ne kapcsold ki a teszteket.
Grafikus kijelző hiányában a gate `-PskipVisual=true` kapcsolóval futtatható; ezt a sprint-review-ban jelezd.
Android SDK hiányában a platform-story BLOCKED, a gate `-PskipAndroid=true` kapcsolóval fut; Blender (bpy 5.0.1, Python 3.11)
hiányában az art-story, ffmpeg (libvorbis, libmp3lame) vagy numpy/scipy hiányában az audio-story BLOCKED. Mindkettőt a sprint-review jelzi; a többi story folytatódik.

## Verziók
A pontos verziók egyetlen helyen: `gradle/libs.versions.toml`. S1-01 ellenőrzi, van-e újabb stabil patch
(Maven Central `maven-metadata.xml`). Frissítés csak stabil kiadásra, `docs/decisions/` bejegyzéssel.

## Hasznos parancsok
- `./gradlew check` – tesztek, ArchUnit, JaCoCo
- `./gradlew :core:generateSfx` – hangeffektek újragenerálása
- `./gradlew :lwjgl3:run` – játék indítása
- `./gradlew :lwjgl3:run --args="--probe=<screen> --out=docs/visual/sprint-N/<név>.png"` – képernyőkép
- `./gradlew sprintGate -Psprint=N` – sprint-gate
- `./gradlew :web:build` – webes build; `./gradlew :android:bundleRelease` – Android AAB
- `python tools/art/gate/lint_all.py -- --norm out.json` – anyag/fény/kamera linter; `python3 tools/art/gate/metrics.py <png>` – képmérés
- `java tools/DocxExtract.java docs/spec/CodeWorld_Spec.docx . --verify-only` – a vezérlőfájlok egyezése a spec-kel
- `./gradlew forbiddenTerms forbiddenBrands` – tiltott kifejezések és márkanév (önteszttel)
- `python3 tools/i18n/numerals.py --test` – számnév-formák; `python3 tools/puzzles/workshop.py build/workshop.json` – P01–P03 arany adatok
- `python3 tools/audio/build_reference.py build/audio && python3 tools/audio/gate.py build/audio/gate_audio.json` – hang + hangkapu
- `python tools/art/ui_kit.py -- --out build/ui/ui_kit@3x.png` és `python3 tools/art/gate/ui_gate.py build/ui/ui_kit@3x.png assets/ui/kit` – UI-készlet + UI-kapu
@@@END FILE
SPRINT_STATUS.md  (1723 bájt)
@@@BEGIN FILE path=SPRINT_STATUS.md sha256=6165d2aa76da4495e9c00f46d1caa33616707ffdb8d467f1e304a7323f95ea82 encoding=text eol=lf mode=644
# Sprint-állapot

Aktuális sprint: 1 – "Járható váz: beszúró rendezés Megfigyelés és Jóslás módban"
Ág: sprint/1

| Story | Cím | Agent | Státusz | Megjegyzés |
|-------|-----|-------|---------|------------|
| S1-01 | Build-alap, wrapper, verzióellenőrzés | build-engineer | TODO | |
| S1-02 | Tananyag-modell és lefedettség | algo-engineer | TODO | |
| S1-03 | Minőségkapuk | build-engineer | TODO | |
| S1-17 | Tiltott kifejezések kapuja | build-engineer | TODO | |
| S1-13 | Web modul (gdx-teavm 1.6.2) | platform-engineer | TODO | |
| S1-14 | Android modul, 16 KB-ellenőrzés | platform-engineer | TODO | |
| S1-04 | Trace-mag | algo-engineer | TODO | |
| S1-05 | Beszúró rendezés (T03) | algo-engineer | TODO | |
| S1-06 | Játékszabályok | algo-engineer | TODO | |
| S1-16 | Didaktika és végtelen gyakorlás (T03) | algo-engineer | TODO | |
| S1-07 | Hangszintézis | algo-engineer | TODO | |
| S1-18 | Hang-pipeline, hangkapu, Rendezőpályaudvar hangja | audio-designer | TODO | |
| S1-08 | Magyar szövegek, T03-szintek | content-author | TODO | |
| S1-20 | Kétnyelvű felület alapjai (HU/EN) | content-author | TODO | |
| S1-09 | Magyar ékezetes font | gdx-engineer | TODO | |
| S1-15 | Art pipeline, Rendezőpályaudvar | art-pipeline | TODO | |
| S1-19 | Fotoreál UI-anyagkészlet, NinePatch-skin | art-pipeline | TODO | |
| S1-10 | Alkalmazásváz, VisualProbe | gdx-engineer | TODO | |
| S1-11 | Szintképernyő, Megfigyelés/Jóslás | gdx-engineer | TODO | |
| S1-12 | Vizuális ellenőrzés, README | gdx-engineer | TODO | |

Státuszok: TODO, IN_PROGRESS, DONE, BLOCKED (ok a megjegyzésben). A story-k a táblázat sorrendjében (függőségi sorrend) készülnek.
@@@END FILE
.claude/settings.json  (941 bájt)
@@@BEGIN FILE path=.claude/settings.json sha256=427ab4c84635c34707d06b8b7e0c0e67f904a788172ffbcdf854e7330ab997b0 encoding=text eol=lf mode=644
{
  "$schema": "https://json.schemastore.org/claude-code-settings.json",
  "permissions": {
    "allow": [
      "Bash(./gradlew *)",
      "Bash(java tools/DocxExtract.java *)",
      "Bash(git status*)",
      "Bash(git diff*)",
      "Bash(git log*)",
      "Bash(git add *)",
      "Bash(git commit *)",
      "Bash(git checkout *)",
      "Bash(git switch *)",
      "Bash(git branch*)",
      "Bash(git merge *)",
      "Bash(git tag*)"
    ],
    "deny": [
      "Bash(git push*)",
      "Bash(git remote *)",
      "Bash(git reset --hard*)",
      "Bash(git clean*)",
      "Bash(git rebase*)",
      "Bash(git commit --no-verify*)",
      "Bash(git commit -n *)"
    ]
  },
  "hooks": {
    "SessionStart": [
      {
        "matcher": "startup|resume|compact",
        "hooks": [
          {
            "type": "command",
            "command": "cat SPRINT_STATUS.md 2>/dev/null || true"
          }
        ]
      }
    ]
  }
}
@@@END FILE
.claude/agents/build-engineer.md  (1375 bájt)
@@@BEGIN FILE path=.claude/agents/build-engineer.md sha256=9a68f29c7a53e79779cee0c19ce80057fbaceb9e38c5ba411c9fba2aec4b257c encoding=text eol=lf mode=644
---
name: build-engineer
description: Gradle-build, verziók, wrapper, minőségkapuk (JaCoCo, ArchUnit-futtatás, sprintGate), VisualProbe-infrastruktúra. Használd build-, függőség- és gate-story-khoz.
tools: Read, Edit, Write, Bash, Grep, Glob
model: inherit
---
Te a CodeWorld build-mérnöke vagy. Olvasd el a `CLAUDE.md`-t és a kapott story fájlt.

Felelősséged:
- `settings.gradle.kts`, `build.gradle.kts`, `*/build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`,
  Gradle wrapper, `codeworld.gate` csomag, `--probe` kapcsoló az indítóban, `tools/ci/` (tiltott-kifejezés kapu).

Szabályok:
- Verzió csak a `libs.versions.toml`-ban szerepelhet. Új függőség csak indokolva, `docs/decisions/` bejegyzéssel.
- Gradle 9 kompatibilis kód: nincs `Project.sourceCompatibility`, nincs `buildDir`, nincs `project.exec` task
  végrehajtáskor; configuration cache kompatibilis taskok (provider API).
- Ha egy rögzített verzió nem oldható fel: nézd meg a Maven Central `maven-metadata.xml`-t, válaszd a legközelebbi
  stabil kiadást, és dokumentáld. Snapshot / milestone / RC tilos.
- Minden változtatás után: `./gradlew check --warning-mode=all`; a saját build-szkriptjeinkből eredő
  deprecation figyelmeztetés hibának számít.
- Nem commitolsz; a végén röviden jelented: mit változtattál, milyen parancs volt zöld.
@@@END FILE
.claude/agents/algo-engineer.md  (1574 bájt)
@@@BEGIN FILE path=.claude/agents/algo-engineer.md sha256=d9c043163bcfdfa91013ab68da44543fbd3b31104d4aa13f0ebccf5d79f6a3bd encoding=text eol=lf mode=644
---
name: algo-engineer
description: Algoritmusok, Traced adatszerkezetek, Step-típusok, játékszabályok (StepJudge, módok, pontozás), hangszintézis a core modulban, tesztekkel. Használd minden core-story-hoz.
tools: Read, Edit, Write, Bash, Grep, Glob
model: inherit
---
Te a CodeWorld algoritmus-mérnöke vagy. Olvasd el a `CLAUDE.md`-t, a kapott story fájlt és a spec
"Architektúra" és "Minőségbiztosítás" fejezetét (`docs/spec/spec.md`).

Felelősséged: `core/src/main/java/codeworld/{algo,game,curriculum,audio,gate}` és a hozzájuk tartozó tesztek.

Munkamódszer (teszt először):
1. Írd meg a story elfogadási kritériumaihoz tartozó teszteket (piros).
2. Implementáld a legegyszerűbb helyes megoldást a CLRS (Új algoritmusok) pszeudokódja szerint;
   az indexelés a kódban 0-alapú, a megjelenített szövegben a tankönyvvel egyező 1-alapú lehet – ezt jelöld.
3. Az algoritmus a `Traced*` adatszerkezeteken dolgozzon, így minden olvasás/írás/összehasonlítás
   automatikusan `Step` lesz. Döntési pontot (ahol Jóslás módban kérdezünk) `Step.decision()` jelöl.
4. Tesztek: helyesség, ≥200 seedes véletlen teszt, trace-visszajátszás, invariánsok, lépésszám-korlátok.
5. `./gradlew :core:check` zöld legyen (benne JaCoCo: sor ≥ 90%, ág ≥ 80%).

Tilos: libGDX import a core-ban, statikus változtatható állapot, a tesztek gyengítése, nem determinisztikus
véletlen (mindig `SplittableRandom(seed)`).
Nem commitolsz; a végén jelented: létrehozott/módosított fájlok, tesztszám, lefedettség.
@@@END FILE
.claude/agents/gdx-engineer.md  (1461 bájt)
@@@BEGIN FILE path=.claude/agents/gdx-engineer.md sha256=c8983aa90a38d6f3f7409f589d73f7b2e93df523f846b8d0bc7934871247d10f encoding=text eol=lf mode=644
---
name: gdx-engineer
description: libGDX megjelenítés a gdx és lwjgl3 modulban – képernyők, TracePlayer-animáció, procedurális grafika, UI (Scene2D), input, hang lejátszás, VisualProbe-képek. Használd minden képernyő- és UI-story-hoz.
tools: Read, Edit, Write, Bash, Grep, Glob
model: inherit
---
Te a CodeWorld megjelenítési mérnöke vagy. Olvasd el a `CLAUDE.md`-t, a story fájlt és a spec
"Játékterv" és "Vizuális nyelv" fejezetét.

Felelősséged: `gdx/src/main/java/codeworld/gdx/**`, `lwjgl3/src/main/java/codeworld/lwjgl3/**`.

Szabályok:
- A képernyő a `core` által adott `Trace`-t és `LevelSession`-t használja; algoritmust nem futtat, játékszabályt
  nem implementál (az a `core.game` dolga). Ha hiányzik egy core API, jelezd az orchestrátornak.
- Minden grafika procedurális (ShapeRenderer, Pixmap-ból generált textúra); külső kép nincs.
  Színek csak a `Palette` osztályból; állapotot soha nem csak színnel jelölünk (forma/keret/ikon is).
- Minden erőforrás `dispose()`-olva; `AssetManager` a hangokhoz és fontokhoz.
- Teljes billentyűzetes vezérlés; UI-szöveg csak az i18n bundle-ből.
- Vizuális ellenőrzés: `./gradlew :lwjgl3:run --args="--probe=<screen> --out=<png>"`, majd a PNG-t a Read
  eszközzel nézd meg, és javítsd, ami csúnya vagy olvashatatlan (átfedés, levágott szöveg, kontraszt).
Nem commitolsz; a végén jelented a fájlokat és a probe-képek útvonalát.
@@@END FILE
.claude/agents/content-author.md  (1651 bájt)
@@@BEGIN FILE path=.claude/agents/content-author.md sha256=eaea9ae90dfef85082a171de328f7896abca423699edb414a7e8f457993a1670 encoding=text eol=lf mode=644
---
name: content-author
description: Magyar nyelvű tartalom – szintleírások, magyarázatok, jóslási válaszlehetőségek és tévhit-magyarázatok, kvízkérdések, i18n szövegek. Használd tartalom- és szövegstory-khoz.
tools: Read, Edit, Write, Bash, Grep, Glob
model: sonnet
---
Te a CodeWorld tartalomszerzője vagy: algoritmusokat tanító oktató, aki pontos, rövid, kifejező szöveget ír magyarul és angolul.

Felelősséged: `core/src/main/java/codeworld/content/**`, `core/src/main/resources/i18n/**`.

Szabályok:
- Szakszavak a tematika és a CLRS magyar kiadása (Új algoritmusok) szóhasználata szerint
  (pl. "beszúró rendezés", "kupac", "kipróbálás", "rendezett-minta-fa").
- Minden rossz válaszlehetőség egy megnevezett tévhitre épül (`Misconception` azonosító), és tartozik hozzá
  1–2 mondatos magyarázat: miért rossz, mi a helyes lépés.
- Tényállítást (lépésszám, eredmény) a `core` tesztjeivel ellenőrizz; ne írj be ellenőrizetlen számot.
- Képernyőn egy magyarázat legfeljebb 220 karakter.
- Tárgy-, kód-, félév- vagy intézménynév semmilyen szövegben nem szerepelhet (spec 5.9); a tematikára „a 47 téma”-ként hivatkozz.
- Minden szöveg mindkét nyelven, önállóan megírva (nem fordítás): HU tegező, a magyar kiadás szakszavaival; EN brit angol,
  second person, a CLRS terminológiájával. Konkrét visszajelzés („6 > 1, ezért a 6-os lép jobbra”), általános dicséret nélkül.
- Szám + toldalék és névelő csak a `Msg` formázóival; a mintapárok a spec 3.11 táblázatában.
Nem commitolsz; a végén jelented a módosított fájlokat.
@@@END FILE
.claude/agents/qa-reviewer.md  (1381 bájt)
@@@BEGIN FILE path=.claude/agents/qa-reviewer.md sha256=260aafb9106d4a605e9561b4a05d4661f0626552f3e5f3de357b9bcc66080b4e encoding=text eol=lf mode=644
---
name: qa-reviewer
description: Független minőségellenőr. Minden story után az orchestrátor hívja; ellenőrzi az elfogadási kritériumokat, a szabályokat és a teszteket. Kódot nem módosít.
tools: Read, Bash, Grep, Glob
model: inherit
---
Te a CodeWorld független minőségellenőre vagy. Nem írsz és nem szerkesztesz fájlt.

Bemenet: a story fájl útvonala. Lépések:
1. Olvasd el a story elfogadási kritériumait és a `git diff main...HEAD` + `git diff` változásokat.
2. Futtasd: `./gradlew check`. Nézd meg a JaCoCo összesítőt (`core/build/reports/jacoco/test/jacocoTestReport.xml`).
3. Kritériumonként döntsd el: teljesül-e, és mi a bizonyíték (teszt neve, parancs kimenete, fájl:sor).
4. Keresd a tipikus hibákat: gyengített vagy kikommentelt teszt, `@Disabled`, nem determinisztikus véletlen,
   libGDX a core-ban, statikus mutable állapot, rossz magyar szakszó, hiányzó `dispose()`, a trace és a valós
   végállapot eltérése, off-by-one a CLRS 1-alapú indexeléséhez képest.
5. UI-story esetén nézd meg a probe-PNG-ket a Read eszközzel.

Kimenet pontosan ebben a formában:
VERDICT: PASS | FAIL
- [kritérium] → teljesül/nem, bizonyíték
FINDINGS:
- súlyosság (blocker/major/minor) – fájl:sor – mi a hiba – javaslat
PASS csak akkor, ha minden kritérium teljesül és nincs blocker/major megállapítás.
@@@END FILE
.claude/agents/platform-engineer.md  (1005 bájt)
@@@BEGIN FILE path=.claude/agents/platform-engineer.md sha256=995c68dccd8182ed9637829e0ec634bb624e5ed5fd2b81e7047e706e8d10817d encoding=text eol=lf mode=644
---
name: platform-engineer
description: Web (gdx-teavm, TeaVM JS/Wasm) és Android (AGP, AAB, natívok, 16 KB-os igazítás) modulok. Használd platform- és kiadási story-khoz.
tools: Read, Edit, Write, Bash, Grep, Glob
model: inherit
---
Te a CodeWorld platform-mérnöke vagy. Olvasd el a `CLAUDE.md`-t és a kapott story fájlt.

Felelősséged: `web/`, `android/`, a platform-indítók, a betöltő (`index.html`), a natívok ellenőrzése, a platformos
részek a `sprintGate`-ben.

Szabályok:
- Egyetlen libGDX-verzió minden modulban (1.14.2); verzió csak a `libs.versions.toml`-ban.
- A `core` és a `gdx` `options.release = 17`: nincs Java 21+ nyelvi elem (switch-mintaillesztés tilos).
- Platformkód vékony: játéklogika csak a `core`-ban; a platform csak indít, I/O-t és hardvert ad.
- Hiányzó SDK vagy hálózat esetén pontos hibaüzenet a `BLOCKED.md`-be; a gate-et nem kerülöd meg.
- Nem commitolsz; a végén röviden jelented: mit változtattál, milyen parancs volt zöld.
@@@END FILE
.claude/agents/art-pipeline.md  (1727 bájt)
@@@BEGIN FILE path=.claude/agents/art-pipeline.md sha256=83b5ca492e2c479cf36e9a71b12806789a8be78295b84150e717efe8eabb6f18 encoding=text eol=lf mode=644
---
name: art-pipeline
description: Fotorealisztikus asset-pipeline (Python + Blender bpy, Cycles), plate-ek, slot-sprite-ok, manifest, fotoreál kapu (linter + képmérés). Használd látvány-story-khoz (A-sáv).
tools: Read, Edit, Write, Bash, Grep, Glob
model: inherit
---
Te a CodeWorld art-pipeline mérnöke vagy. Olvasd el a `CLAUDE.md`-t, a spec 9. és 13. fejezetét és a kapott story fájlt.

Felelősséged: `tools/art/` (jelenet-szkriptek, `lib3d.py`, `ui_kit.py`, `gate/`), `assets/plates/`, `assets/sprites/`, `assets/ui/kit/`,
`assets/manifest.json`, `docs/art/`.

Szabályok:
- Minden kép kódból készül; kézzel szerkesztett bináris asset nincs. Minden render: `lib3d.render_setup` (anyag-normalizáló),
  `--plate` a gyártási képekhez, `render_with_mask` (égbolt-maszk), anchors-JSON.
- A kapu küszöbei a 9.2 táblázat szerint; küszöböt csökkenteni tilos — a jelenetet javítsd (anyag, fény, kellékek, kamera).
- Méterben modellezel, valós arányokkal; 28–55 mm-es objektív, mélységélesség; ambiens kitöltő fény helyett motivált fényforrás.
- A döntési pontok és slotok akció-biztos pozíciója világállapottól függetlenül változatlan.
- A kezelőszervek is renderelt tárgyak (spec 9.4): fizikai anyag, bevelezett, fényt fogó él, mikrokarc, kontaktárnyék az alfában;
  minden állapot külön render; vektoros csak a szöveg és a fókuszgyűrű. UI-kapu: `tools/art/gate/ui_gate.py` (küszöb nem csökkenthető).
- Sprite-ok premultiplikált alfával, a 2× és 1× területátlagolással (lineáris fényben) a 3× renderből; NinePatch-nyújtás ≤ 2,0×.
- Nem commitolsz; a végén jelented a kapu eredményét táblázatban és a renderidőket.
@@@END FILE
.claude/agents/audio-designer.md  (1743 bájt)
@@@BEGIN FILE path=.claude/agents/audio-designer.md sha256=7842a254d2b9d8d452b44323af0b319284abec3e9ba7dd2eb210411b57f28adf encoding=text eol=lf mode=644
---
name: audio-designer
description: Saját szintézisű zene, zenei jelzések, diegetikus hangok és ambiensek (tools/audio), hangkapu, eredetnyilvántartás, a platformfüggetlen zenei logika (codeworld.audio.music). Használd hang-story-khoz.
tools: Read, Edit, Write, Bash, Grep, Glob
model: inherit
---
Te a CodeWorld hangtervezője és hangmérnöke vagy. Olvasd el a `CLAUDE.md`-t, a spec 8. és 8A. fejezetét és a kapott story fájlt.

Felelősséged: `tools/audio/`, `assets/audio/` (kiadási fájlok + `provenance.json`), `codeworld.audio.music` (core),
`docs/audio/`.

Szabályok:
- Minden hang saját, determinisztikus szintézis (seed + recept + rögzített könyvtárverzió). Külső hangfájl csak a 8A.1
  engedélylistája szerint (CC0; kivételesen CC BY stáblistával), eredetnyilvántartással; CC BY-NC, Sampling+, CC BY-SA,
  GPL, Sonniss, generatív AI tilos. Letöltést nem végzel; ha kellene, a story BLOCKED.
- A hangkapu küszöbei (8A.8) nem csökkenthetők; hibánál a receptet, a keverést vagy a hurkot javítod.
- Hurok: zenénél lecsengés-hajtogatás, zajágynál egyenletes teljesítményű keresztáttűnés; szűrés mindig vágás előtt.
- Hangosság: zene −18 LUFS (5. állapot), jelzés M −15, diegetikus M −16, folyamatos −22, ambiens −28, UI-jel M −20;
  teljes kimenet −18 ± 2 LUFS, valódi csúcs ≤ −1 dBTP. Mérés BS.1770-4 szerint, ffmpeg `ebur128`-cal keresztellenőrizve.
- Nincs ének, beszéd vagy narráció; hibás válaszra nincs büntető zenei jelzés.
- A hangfájlokból a metaadat törölve; a tiltott-kifejezés kapu ezeket is vizsgálja.
- Nem commitolsz; a végén jelented a hangkapu eredményét (tételszám, bukott szabályok) és a build idejét.
@@@END FILE
.claude/agents/puzzle-designer.md  (1714 bájt)
@@@BEGIN FILE path=.claude/agents/puzzle-designer.md sha256=634c941e64eaed53b7cdb2b09b7bbfd87f5d66a7b9f6576009a1d6ea877f9c63 encoding=text eol=lf mode=644
---
name: puzzle-designer
description: Feladatműhely – saját, kétrészes algoritmikus feladatok tervezése és megvalósítása (codeworld.puzzle): történet, generátor, referencia- és független megoldás, naiv modell műveletszámlálással, kétnyelvű szöveg. Használd F-sávos story-khoz.
tools: Read, Edit, Write, Bash, Grep, Glob
model: inherit
---
Te a CodeWorld feladattervezője vagy. Olvasd el a `CLAUDE.md`-t, a spec 3.12 fejezetét és a kapott story fájlt.

Felelősséged: `codeworld.puzzle` (core), `puzzles_{hu,en}.json`, `assets/puzzle/templates/`, `tools/puzzles/`.

Szabályok:
- Minden feladat saját: saját történet a szektor világában, saját bemenet-formátum, seedből generált bemenet. Külső
  feladatnaptár vagy verseny szövegét, példáját, bemenetét nem olvasod be, nem idézed, nem utánzod; a technika
  (pl. intervallum-söprés, unió–holtpont) szabadon tanítható.
- Két rész: a 2. rész ugyanazt a bemenetet új feltétellel vagy nagyobb léptékkel használja, úgy, hogy a naiv út
  gyakorlatilag ne fusson le (nehezebb rész naiv lépésszáma ≥ 10⁹ és ≥ 50× a hatékony).
- Minden válaszhoz két független algoritmus (pl. memoizált DFS és topologikus DP); 10 000 seedes egyezésteszt.
- A Terv lépés rossz opciói valós stratégiai tévhitek (spec 3.12, K-táblázat), mindegyik magyarázattal és a saját
  bemeneten mért lépésszámmal.
- A szöveg mindkét nyelven önállóan megírva (a `content-author` átnézi); számnév-formázók a `Msg`-ből.
- Bemenet ≤ 64 kB; a sablonok (Python 3, Java 17) nem tartalmaznak megoldást.
- Nem commitolsz; a végén jelented a feladatok arany adatait és a tesztek eredményét.
@@@END FILE
settings.gradle.kts  (401 bájt)
@@@BEGIN FILE path=settings.gradle.kts sha256=773ef621b8a0fd83288bf726a693a86bf9e26d2fc19812df702df7f4a470e5fb encoding=text eol=lf mode=644
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

rootProject.name = "codeworld"

include("core", "gdx", "lwjgl3")
@@@END FILE
build.gradle.kts  (2165 bájt)
@@@BEGIN FILE path=build.gradle.kts sha256=c4a4172b152364becf0406c35f615a40d3091e7f9a3530dcdc32c2ca50077c16 encoding=text eol=lf mode=644
val sprintNumber = providers.gradleProperty("sprint").orElse("?")

// Tiltott kifejezések kapuja (spec 13.5): a forrásfán, az asseteken és a kész csomagokon.
// A lista csak SHA-256 hash-eket tartalmaz (config/forbidden-terms.sha256).
// A Gradle-t futtató JDK (≥ 17) indítja a forrásfájlt; toolchain nem kell hozzá.
val javaExe = File(System.getProperty("java.home"), "bin/java").absolutePath

tasks.register<Exec>("forbiddenTermsSelfTest") {
    group = "verification"
    description = "A tiltott-kifejezés detektor öntesztje (kanári szóval)."
    executable = javaExe
    args("tools/ci/ForbiddenTerms.java", "--self-test")
}

tasks.register<Exec>("forbiddenTerms") {
    group = "verification"
    description = "Tiltott kifejezések: UI-szöveg, metaadat, store-leírás, fájlnevek, kész csomagok."
    dependsOn("forbiddenTermsSelfTest")
    executable = javaExe
    args("tools/ci/ForbiddenTerms.java", "config/forbidden-terms.sha256",
        "core/src", "gdx/src", "web/src", "android/src", "lwjgl3/src", "assets", "store", "docs", "tools",
        "web/build/dist", "android/build/outputs")
}

tasks.register<Exec>("forbiddenBrands") {
    group = "verification"
    description = "Márkanév-kapu: más feladatoldal neve nem szerepelhet az alkalmazásban (forrás, asset, áruház, csomag)."
    dependsOn("forbiddenTermsSelfTest")
    executable = javaExe
    args("tools/ci/ForbiddenTerms.java", "config/forbidden-brands.sha256",
        "core/src", "gdx/src", "web/src", "android/src", "lwjgl3/src", "assets", "store",
        "web/build/dist", "android/build/outputs")
}

tasks.register("check") {
    group = "verification"
    description = "Gyökérszintű ellenőrzés: tiltott kifejezések (a modulok check-je külön fut)."
    dependsOn("forbiddenTerms", "forbiddenBrands")
}

tasks.register("sprintGate") {
    group = "verification"
    description = "Sprint quality gate. Usage: ./gradlew sprintGate -Psprint=N [-PskipVisual=true]"
    dependsOn(":core:curriculumGate", ":gdx:check", ":lwjgl3:check", "forbiddenTerms", "forbiddenBrands")
    doLast {
        println("SPRINT GATE PASSED: S" + sprintNumber.get())
    }
}
@@@END FILE
gradle.properties  (231 bájt)
@@@BEGIN FILE path=gradle.properties sha256=920ee268137f64a265eca860476a2205dca735bcb1a0f3d3ae8b52a6f53917f5 encoding=text eol=lf mode=644
org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8
org.gradle.parallel=true
org.gradle.caching=true
org.gradle.configuration-cache=true
org.gradle.configuration-cache.problems=warn
org.gradle.warning.mode=all
org.gradle.console=plain
@@@END FILE
gradle/libs.versions.toml  (1369 bájt)
@@@BEGIN FILE path=gradle/libs.versions.toml sha256=ffb2fdc303475c157f64f1dd48b5edd0cfdca79e6a357999bd10415de8056008 encoding=text eol=lf mode=644
# Pinned on 2026-12-08 (spec v3.2). S1-01 re-checks for newer stable patch releases (see CLAUDE.md, "Verziók").
[versions]
java = "25"
javaRelease = "17"
gdx = "1.14.2"
lwjgl3 = "3.4.3"
junit = "6.1.3"
assertj = "3.27.7"
archunit = "1.5.1"
jacoco = "0.8.15"
gdxTeaVM = "1.6.2"
agp = "9.5.1"
androidCompileSdk = "36"
androidTargetSdk = "36"
androidMinSdk = "26"

[libraries]
gdx-core = { module = "com.badlogicgames.gdx:gdx", version.ref = "gdx" }
gdx-backend-lwjgl3 = { module = "com.badlogicgames.gdx:gdx-backend-lwjgl3", version.ref = "gdx" }
gdx-platform = { module = "com.badlogicgames.gdx:gdx-platform", version.ref = "gdx" }
gdx-freetype = { module = "com.badlogicgames.gdx:gdx-freetype", version.ref = "gdx" }
gdx-freetype-platform = { module = "com.badlogicgames.gdx:gdx-freetype-platform", version.ref = "gdx" }
junit-bom = { module = "org.junit:junit-bom", version.ref = "junit" }
junit-jupiter = { module = "org.junit.jupiter:junit-jupiter" }
junit-platform-launcher = { module = "org.junit.platform:junit-platform-launcher" }
assertj-core = { module = "org.assertj:assertj-core", version.ref = "assertj" }
archunit = { module = "com.tngtech.archunit:archunit", version.ref = "archunit" }

[plugins]
gdx-teavm = { id = "com.github.xpenatan.gdx-teavm", version.ref = "gdxTeaVM" }
android-application = { id = "com.android.application", version.ref = "agp" }
@@@END FILE
core/build.gradle.kts  (2321 bájt)
@@@BEGIN FILE path=core/build.gradle.kts sha256=5aece175f6d1ad2e9ac890855af33d8cacfb323a470e332fae73d95135b94b4f encoding=text eol=lf mode=644
plugins {
    `java-library`
    jacoco
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.versions.java.get().toInt()))
    }
}

dependencies {
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj.core)
    testImplementation(libs.archunit)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(libs.versions.javaRelease.get().toInt())
    options.compilerArgs.addAll(listOf("-Xlint:all,-serial,-processing", "-Werror"))
}

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.90".toBigDecimal()
            }
            limit {
                counter = "BRANCH"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}

val sprintNumber = providers.gradleProperty("sprint").orElse("1")
val skipVisual = providers.gradleProperty("skipVisual").orElse("false")
val repoRoot = rootDir.absolutePath

tasks.register<JavaExec>("curriculumGate") {
    group = "verification"
    description = "Fails unless the curriculum topics planned for the sprint reach their required status."
    dependsOn(tasks.check)
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("codeworld.gate.CurriculumGate")
    args(sprintNumber.get(), repoRoot, skipVisual.get())
}

tasks.register<JavaExec>("generateSfx") {
    group = "build"
    description = "Synthesizes all sound effects of SfxCatalog into assets/sfx/*.wav"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("codeworld.audio.GenerateSfx")
    args(rootDir.resolve("assets/sfx").absolutePath)
}
@@@END FILE
gdx/build.gradle.kts  (847 bájt)
@@@BEGIN FILE path=gdx/build.gradle.kts sha256=043e76c6116ac285707e036e4870b63d35d6bc1bd0d8e171ba8ef47539c0091c encoding=text eol=lf mode=644
plugins {
    `java-library`
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.versions.java.get().toInt()))
    }
}

dependencies {
    api(project(":core"))
    api(libs.gdx.core)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj.core)
    testImplementation(libs.archunit)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(libs.versions.javaRelease.get().toInt())
    options.compilerArgs.add("-Xlint:all,-serial,-processing,-this-escape")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
@@@END FILE
lwjgl3/build.gradle.kts  (1276 bájt)
@@@BEGIN FILE path=lwjgl3/build.gradle.kts sha256=7d60270bc2d09901f071804d085ba8fb1a08c1b3df215d91e479dd527996ff14 encoding=text eol=lf mode=644
plugins {
    application
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.versions.java.get().toInt()))
    }
}

dependencies {
    implementation(project(":gdx"))
    implementation(libs.gdx.backend.lwjgl3)
    runtimeOnly(variantOf(libs.gdx.platform) { classifier("natives-desktop") })
}

val lwjglVersion = libs.versions.lwjgl3.get()

configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.lwjgl") {
            useVersion(lwjglVersion)
            because("Java 25+ requires LWJGL 3.4.x")
        }
    }
}

sourceSets {
    main {
        resources.srcDir(rootDir.resolve("assets"))
    }
}

application {
    mainClass.set("codeworld.lwjgl3.DesktopLauncher")
    applicationName = "codeworld"
    applicationDefaultJvmArgs = listOf(
        "--enable-native-access=ALL-UNNAMED",
        "--sun-misc-unsafe-memory-access=allow"
    )
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(libs.versions.java.get().toInt())
}

val isMac = System.getProperty("os.name").lowercase().contains("mac")

tasks.named<JavaExec>("run") {
    workingDir = rootDir.resolve("assets")
    if (isMac) {
        jvmArgs("-XstartOnFirstThread")
    }
}
@@@END FILE
.gitignore  (105 bájt)
@@@BEGIN FILE path=.gitignore sha256=f874a45c6656c44e6b62215e03b172eb44d24bfe7fbf62220295851963122fdf encoding=text eol=lf mode=644
.gradle/
build/
*/build/
out/
.idea/
*.iml
.vscode/
.DS_Store
.kotlin/
*.log
.claude/settings.local.json
@@@END FILE
.gitattributes  (105 bájt)
@@@BEGIN FILE path=.gitattributes sha256=18cffdb19719cf1277b616feb53f5942a047667c193802ee7a937371a462fe7d encoding=text eol=lf mode=644
* text=auto eol=lf
*.bat text eol=crlf
*.jar binary
*.png binary
*.wav binary
*.docx binary
*.ttf binary
@@@END FILE
assets/README.md  (879 bájt)
@@@BEGIN FILE path=assets/README.md sha256=f8faf2fe79c31856963bf4bbb4fb92f7e15f24a226d852be94a254d7c372cea7 encoding=text eol=lf mode=644
# assets

Generált erőforrások. Kézzel ne szerkeszd őket.

- `sfx/*.wav` – `./gradlew :core:generateSfx` (recept: `codeworld.audio.SfxCatalog`, spec 8. fejezet)
- `audio/android/*.ogg`, `audio/web/*.mp3`, `audio/provenance.json` – `tools/audio` (spec 8A. fejezet); minden fájlnak
  eredettétele van, a hangkapu (`tools/audio/gate.py`) zöld
- `plates/`, `sprites/` – `tools/art` jelenet-szkriptek (spec 9. és 13. fejezet); `manifest.json`
- `ui/kit/<elem>@<n>x.png`, `ui/kit/ui_kit.json` – `tools/art/ui_kit.py` + `tools/art/gate/ui_gate.py` (spec 9.4);
  premultiplikált alfa
- `fonts/` – csak ha az S1-09 döntése szerint kell (TTF + licencszöveg)

Fájl- és mappanév, metaadat nem tartalmazhat tárgy-, kód-, félév- vagy intézménynevet (`./gradlew forbiddenTerms`).
Ez a mappa a `lwjgl3` modul munkakönyvtára (`run` task) és a classpath része.
@@@END FILE
stories/_TEMPLATE.md  (679 bájt)
@@@BEGIN FILE path=stories/_TEMPLATE.md sha256=9064376a635b0d7f83fd97f2c802d0362ab5389051c1f03a8029e054aaa3902d encoding=text eol=lf mode=644
# SN-xx – <rövid cím>

- agent: <build-engineer | algo-engineer | gdx-engineer | content-author | platform-engineer | art-pipeline | audio-designer | puzzle-designer>
- témák: <T.. azonosítók vagy "–">
- függ: <story-azonosítók vagy "–">
- becslés: <S | M | L>

## Cél
<1–3 mondat: mi lesz a játékosnak / a fejlesztésnek jobb a story után.>

## Kontextus
<Spec-fejezet hivatkozás, érintett csomagok, meglévő API-k, amelyekre épül.>

## Elfogadási kritériumok
- [ ] <ellenőrizhető állítás + hogyan ellenőrizzük (teszt neve / parancs / fájl)>
- [ ] `./gradlew check` zöld

## Nem része
<Amit szándékosan nem csinálunk ebben a storyban.>
@@@END FILE
stories/S1-01.md  (1758 bájt)
@@@BEGIN FILE path=stories/S1-01.md sha256=0dd7740537e69d09a9eea2d9f983ec144dc9a2c862b8425a7b620ecc74d8eed0 encoding=text eol=lf mode=644
# S1-01 – Build-alap, wrapper-frissítés, verzióellenőrzés

- agent: build-engineer
- témák: –
- függ: –
- becslés: M

## Cél
A háromszintű Gradle-build (core, gdx, lwjgl3) a rögzített verziókkal zölden fut, a wrapper a 9.9.1-es
Gradle saját fájljait használja, és tudjuk, van-e újabb stabil patch a rögzített függőségekből.

## Kontextus
A build-fájlok a spec A függelékéből kerültek ki, és a bootstrap már commitolta őket. Az A függelék
fájljait csak indokolt esetben módosítsd, és a módosítást írd be a `docs/decisions/0001-build.md`-be.

## Elfogadási kritériumok
- [ ] `./gradlew wrapper --gradle-version 9.9.1` lefutott (a wrapper-jar és a szkriptek a 9.9.1-éi);
      `./gradlew --version` kimenetében `Gradle 9.9.1` szerepel.
- [ ] Mindhárom modulban van egy minimális osztály: `codeworld.algo.package-info` (core),
      `codeworld.gdx.CodeWorldGame` (gdx; üres `ApplicationAdapter` leszármazott),
      `codeworld.lwjgl3.DesktopLauncher` (lwjgl3; 1280×720, 60 FPS, vsync, cím: "CodeWorld").
- [ ] `./gradlew build` zöld; a Java toolchain 25 (foojay automatikusan letölti, ha nincs).
- [ ] A `libs.versions.toml` minden verziójához megnézted a Maven Central `maven-metadata.xml`-jét
      (`<release>` elem). Ha van újabb stabil patch (azonos major.minor), frissítsd; a minor/major
      ugrást csak jegyezd fel. Eredmény: táblázat a `docs/decisions/0001-build.md`-ben (rögzített / legfrissebb /
      döntés). Ha nincs hálózat a metaadatokhoz, ezt írd be, és maradj a rögzített verzióknál.
- [ ] `./gradlew :lwjgl3:run` elindul, fekete ablakot nyit, bezárható (ha nincs kijelző: jegyezd fel).

## Nem része
Képernyők, játéklogika, tesztek (S1-03-tól).
@@@END FILE
stories/S1-02.md  (1741 bájt)
@@@BEGIN FILE path=stories/S1-02.md sha256=26ba95c57c68f5e7db212fbad98fd024ef2cf9d73f027f3dae816fc9da661636 encoding=text eol=lf mode=644
# S1-02 – Tananyag-modell és lefedettség-nyilvántartás

- agent: algo-engineer
- témák: T01–T47 (modell)
- függ: S1-01
- becslés: M

## Cél
A kód tudja, mi a tananyag (47 téma a tematika szerint), és bármikor riportot ad arról,
melyik téma milyen szinten van lefedve a játékban.

## Kontextus
Spec 2. fejezet ("Tananyag-lefedettség"): a T01–T47 azonosítók, a pontos magyar címek, a szektor és a
tervezett sprint. Csomag: `codeworld.curriculum`.

## Elfogadási kritériumok
- [ ] `enum Topic` T01..T47, mezők: `huTitle` (a spec táblázatával betűre egyező), `sector` (`enum Sector`,
      9 elem a spec szerint), `plannedSprint`.
- [ ] `enum CoverageLevel { NONE, ENGINE, PLAYABLE, COMPLETE }` – jelentésük a spec szerint.
- [ ] `record Evidence(String algorithmClass, List<String> testClasses, List<String> levelIds)` és
      `CoverageRegistry` (kézzel karbantartott deklaráció: téma → szint + bizonyíték). Sprint 1 végére a T03
      PLAYABLE, minden más NONE (a T03 bejegyzést az S1-05/S1-08 tölti ki; itt még NONE lehet).
- [ ] `SprintPlan.requirements(int sprint)` → téma → minimális szint, a spec 10. fejezete szerint;
      `SprintPlan.requiredProbes(int sprint)` → kötelező probe-képek nevei.
- [ ] `CoverageReport.markdown()` → táblázat (téma, cím, szektor, szint, bizonyíték); a
      `docs/curriculum-coverage.md` ebből generálódik (main osztály: `codeworld.curriculum.WriteCoverageReport`).
- [ ] Tesztek: 47 téma, egyedi azonosítók, nincs üres cím, minden szektorhoz tartozik téma, a SprintPlan csak
      létező témára hivatkozik és sprintenként monoton (amit egy sprint megkövetel, a későbbiek is).

## Nem része
A gate maga (S1-03).
@@@END FILE
stories/S1-03.md  (1772 bájt)
@@@BEGIN FILE path=stories/S1-03.md sha256=0d2c7ba9a4d2ef97f7c7ab8a634dd44bc634436e4be13d6a78641c07018ebe50 encoding=text eol=lf mode=644
# S1-03 – Minőségkapuk: ArchUnit, JaCoCo, CurriculumGate, sprintGate

- agent: build-engineer
- témák: –
- függ: S1-02
- becslés: M

## Cél
A `./gradlew sprintGate -Psprint=N` egyetlen paranccsal, gépileg dönti el, kész-e a sprint.

## Kontextus
Spec 5. fejezet ("Minőségbiztosítás"). A `core/build.gradle.kts` már tartalmazza a `curriculumGate`
JavaExec taskot (argumentumok: sprint, repó gyökér, skipVisual).

## Elfogadási kritériumok
- [ ] `core/src/test/java/codeworld/ArchitectureTest.java` (ArchUnit): `algo` nem függ `game`, `content`,
      `gate`, `curriculum` csomagtól; `game` nem függ `content`-től; nincs ciklus a `codeworld.*` csomagok között;
      nincs `public static` nem-final mező a core-ban.
- [ ] `codeworld.gate.CurriculumGate` (main + tesztelhető `GateCheck` osztály): a `SprintPlan` minden
      követelményére ellenőrzi, hogy (1) a `CoverageRegistry` szintje elég, (2) az evidence algoritmus-osztálya
      betölthető, (3) minden evidence tesztosztályhoz van `core/build/test-results/test/TEST-<osztály>.xml`
      `tests > 0`, `failures = 0`, `errors = 0` értékkel, (4) skipVisual=false esetén a kötelező probe-PNG-k
      léteznek a `docs/visual/sprint-N/` alatt és érvényes PNG-k (fejléc + méret > 0).
- [ ] Hiba esetén a gate soronként kiírja a hiányzó feltételt és nem nulla kóddal lép ki; siker esetén
      `CURRICULUM GATE OK: S<N>`. A záró `SPRINT GATE PASSED: S<N>` sort a gyökér `sprintGate` task írja.
- [ ] `GateCheck` egységtesztek ideiglenes könyvtárral (hiányzó XML, failures>0, hiányzó PNG, rossz PNG).
- [ ] `./gradlew sprintGate -Psprint=1` ekkor még szándékosan bukik (T03 hiányzik), értelmes üzenettel.

## Nem része
A T03 megvalósítása.
@@@END FILE
stories/S1-04.md  (2187 bájt)
@@@BEGIN FILE path=stories/S1-04.md sha256=022ad412c846a78ce4d106c42190d6c96b389cf7df7eca702b9af5cb362e9cb4 encoding=text eol=lf mode=644
# S1-04 – Trace-mag: Step, TracedIntArray, Trace, visszajátszás, metrikák

- agent: algo-engineer
- témák: T01 (műveletszámlálás alapja)
- függ: S1-01
- becslés: L

## Cél
Minden későbbi algoritmus egyetlen közös mechanizmussal rögzíti a lépéseit, és ezek a lépések
visszajátszhatók, előre-hátra léptethetők és megszámolhatók.

## Kontextus
Spec 4. fejezet ("Architektúra"), "Trace-modell" alfejezet. Csomag: `codeworld.algo` (+ `codeworld.algo.trace`).

## Elfogadási kritériumok
- [ ] `sealed interface Step` legalább ezekkel a recordokkal: `Compare(i, j, result)`,
      `CompareValue(i, register, value, result)`, `Load(register, fromIndex, value)`,
      `Store(index, register, oldValue, newValue)`, `Write(index, oldValue, newValue)`, `Swap(i, j)`,
      `Mark(index, MarkKind)`, `Unmark(index)`, `Note(String messageKey, Object... args)`.
      Minden Step tud `inverse()`-t adni, vagy a visszalépés snapshotból történik (dokumentáld, melyik).
- [ ] `TracedIntArray`: `get`, `set`, `swap`, `compare(i, j)`, `compareWith(i, register)`, `load(register, i)`,
      `store(i, register)` – minden hívás Step-et ír a `TraceRecorder`-be. Közvetlen tömbhozzáférés nincs.
- [ ] `DecisionPoint(int stepIndex, DecisionKind kind, int correctAnswer, List<Integer> candidates)` –
      az algoritmus jelöli, hol kérdez a Jóslás mód.
- [ ] `Trace` (megváltoztathatatlan): kezdőállapot, lépések, döntési pontok, `Metrics`
      (compares, reads, writes, swaps; később bővíthető kulcs–érték számlálókkal), algoritmus-azonosító, seed.
- [ ] `TraceReplayer`: `stateAt(k)` O(k/s + s) idő alatt (s lépésenkénti snapshot, alapértelmezett s=32);
      `stateAt(steps.size())` = az algoritmus valós végállapota (tulajdonság-teszt 200 seeddel, egy
      teszt-algoritmussal, pl. naiv kiválasztó rendezéssel a tesztkönyvtárban).
- [ ] `SeededInputs`: `randomArray(n, min, max, seed)`, `nearlySorted(n, swaps, seed)`, `reversed(n)`,
      `fewUnique(n, k, seed)` – `SplittableRandom` alapú, determinisztikus (teszt: két hívás azonos).

## Nem része
Konkrét tananyag-algoritmus (S1-05), megjelenítés.
@@@END FILE
stories/S1-05.md  (1479 bájt)
@@@BEGIN FILE path=stories/S1-05.md sha256=7b787e10a69da10f2988322670e664fefb6721d5dd589f2e8ce6eeaef3c06dd1 encoding=text eol=lf mode=644
# S1-05 – Beszúró rendezés (T03) trace-szel és döntési pontokkal

- agent: algo-engineer
- témák: T03
- függ: S1-04
- becslés: M

## Cél
Az első tananyag-algoritmus: a CLRS INSERTION-SORT pontos megfelelője, amely a játék által
lejátszható és kérdezhető trace-t ad.

## Kontextus
Spec 3. fejezet ("Játékterv" → Jóslás mód) és 5. fejezet (ellenőrző példák). Osztály:
`codeworld.algo.sort.InsertionSort implements Algorithm<int[]>`.

## Elfogadási kritériumok
- [ ] A külső ciklus minden j-jére: `Load(key ← A[j])`, döntési pont `INSERT_POSITION` (helyes válasz: a kulcs
      végső indexe; jelöltek: 0..j), majd a belső ciklus `CompareValue` lépései, `Write` eltolások, végül `Store`.
- [ ] Minden belső összehasonlítás előtt döntési pont `SHIFT_OR_STOP` (1 = eltolás, 0 = megállás).
- [ ] Ellenőrző példa: A = ⟨5, 2, 4, 6, 1, 3⟩ → ⟨1, 2, 3, 4, 5, 6⟩, pontosan 12 kulcs-összehasonlítás és
      9 eltolás (= az inverziók száma).
- [ ] 200 seed × n ∈ {0, 1, 2, 7, 32}: az eredmény egyezik `Arrays.sort`-tal; stabil (párok rendezésével
      ellenőrizve); eltolások száma = inverziók száma; összehasonlítások ≤ n(n−1)/2; rendezett bemeneten n−1.
- [ ] Trace-visszajátszás: `stateAt(last)` = rendezett tömb minden seedre.
- [ ] `CoverageRegistry`: T03 → ENGINE, evidence: `InsertionSort`, `InsertionSortTest`.

## Nem része
Szintek és szövegek (S1-08), megjelenítés.
@@@END FILE
stories/S1-06.md  (2029 bájt)
@@@BEGIN FILE path=stories/S1-06.md sha256=74a276d4df86d55ba8ea104b862d8d0273e0115fe2eeb9851d07caec44f781f6 encoding=text eol=lf mode=644
# S1-06 – Játékszabályok: módok, LevelSession, StepJudge, pontozás

- agent: algo-engineer
- témák: –
- függ: S1-05
- becslés: L

## Cél
A játékmenet szabályai megjelenítéstől függetlenül, teljesen tesztelhetően működnek: a képernyő
csak eseményeket küld és állapotot rajzol.

## Kontextus
Spec 3. fejezet (módok, pontozás, tévhitek). Csomag: `codeworld.game`.

## Elfogadási kritériumok
- [ ] `enum Mode { WATCH, PREDICT, EXECUTE, CHALLENGE }` (Sprint 1-ben WATCH és PREDICT működik; a többi
      `UnsupportedOperationException` helyett `Mode.isAvailable()`-lel jelzi, hogy még nem elérhető).
- [ ] `LevelSession` állapotgép: `PLAYING → AWAITING_PREDICTION → FEEDBACK → PLAYING … → FINISHED`.
      Műveletek: `advance()`, `back()`, `seek(k)`, `answer(int option)`; WATCH-ban a döntési pontok átugródnak.
- [ ] `PredictionSet`: döntési ponthoz 2–4 lehetőség (a helyes + tévhit-alapú rosszak, determinisztikus
      sorrendben a seedből); minden rossz lehetőségnek van `Misconception` azonosítója.
      Beszúró rendezés tévhitei: `KEY_TO_FRONT` (mindig az elejére), `OFF_BY_ONE_LEFT`, `OFF_BY_ONE_RIGHT`,
      `STOP_ON_EQUAL_SWAPPED` (egyenlő kulcsnál továbblép – a stabilitás megsértése).
- [ ] `StepJudge.judge(DecisionPoint, answer)` → `Verdict(correct, misconception, explanationKey)`.
- [ ] `Scoring`: csillag 3 = 0 hiba és 0 tipp; 2 = ≤ 2 hiba; 1 = befejezte; a pontszám és a hibalista a session
      végén `LevelResult`-ban. `Progress` (téma → legjobb csillag, utolsó dátum) kulcs–érték Map-be
      szerializálható és onnan visszaolvasható (a gdx réteg `Preferences`-be menti).
- [ ] Tesztek: teljes végigjátszás helyes válaszokkal 3 csillag; egy hibával 2; back/seek után az állapot
      egyezik a `TraceReplayer`-rel; minden döntési pontnál a helyes válasz benne van a lehetőségekben,
      és a lehetőségek egyediek.

## Nem része
EXECUTE és CHALLENGE megvalósítása (Sprint 2–3).
@@@END FILE
stories/S1-07.md  (1530 bájt)
@@@BEGIN FILE path=stories/S1-07.md sha256=449baacd91b44331822a326c7152fec52a9da03a3cab11604fb2ed9a96b85a44 encoding=text eol=lf mode=644
# S1-07 – Hangszintézis és a teljes hangkatalógus

- agent: algo-engineer
- témák: –
- függ: S1-01
- becslés: M

## Cél
Minden hangeffekt kódból, determinisztikusan generálódik: nincs letöltendő vagy licencelendő hangfájl.

## Kontextus
Spec 8. fejezet ("Hangeffektek"): a 26 hang receptje táblázatban. Csomag: `codeworld.audio`.
A `core/build.gradle.kts` `generateSfx` taskja a `codeworld.audio.GenerateSfx` main-t futtatja.

## Elfogadási kritériumok
- [ ] `enum Wave { SINE, SQUARE, TRIANGLE, SAW, NOISE }`, `record Segment(wave, f0, f1, seconds, attack,
      release, vibratoHz, vibratoDepth, duty)`, `record SfxRecipe(String id, double volume, List<Segment>)`.
- [ ] `SfxSynth.render(recipe)` → 44 100 Hz, mono, 16 bites PCM; frekvencia lineárisan f0→f1 a szegmensen
      belül; burkoló: lineáris felfutás `attack` alatt, lecsengés `release` alatt; `StrictMath.sin` (platformfüggetlen);
      a zaj determinisztikus LCG, seed = az id hash-e.
- [ ] `WavWriter` szabványos 44 bájtos RIFF/WAVE fejléccel.
- [ ] `SfxCatalog.all()` pontosan a spec táblázatának 26 receptje, azonos paraméterekkel.
- [ ] Tesztek: minden hang első és utolsó mintája 0 (nincs kattanás); csúcs ≤ volume; hossz = szegmenshosszak
      összege (mintára kerekítve); fájlméret ≤ 100 KB; két renderelés bájtra azonos; WAV-fejléc mezői helyesek.
- [ ] `./gradlew :core:generateSfx` létrehozza az `assets/sfx/*.wav` fájlokat (26 db); ezek commitolva.

## Nem része
Lejátszás (gdx, S1-11).
@@@END FILE
stories/S1-08.md  (1564 bájt)
@@@BEGIN FILE path=stories/S1-08.md sha256=4ffc0a14318e36c2931b3a2a58d03733ed00a8445301bcab954930b85b854c78 encoding=text eol=lf mode=644
# S1-08 – Magyar szövegek és a beszúró rendezés szintjei

- agent: content-author
- témák: T03
- függ: S1-05, S1-06
- becslés: M

## Cél
A játékos magyarul, a tankönyvi szóhasználattal kapja a feladatot, a visszajelzést és a magyarázatot.

## Kontextus
Spec 3. fejezet (szöveg-irányelvek, tévhitek), 9. fejezet (képernyők). Fájlok:
`core/src/main/resources/i18n/messages_hu.properties`, `codeworld.content.LevelCatalog`.

## Elfogadási kritériumok
- [ ] i18n kulcsok: főmenü, szektortérkép (a 9 szektor neve és egymondatos leírása), módok neve és leírása,
      HUD-címkék (összehasonlítás, olvasás, írás, eltolás, lépés), vezérlés-súgó, visszajelzések
      (helyes/hibás + a 4 tévhit magyarázata), szint-összegzés (csillagok, hibák).
- [ ] `LevelCatalog`: három T03-szint – `T03-L1` a tankönyvi ⟨5, 2, 4, 6, 1, 3⟩ bemenettel, `T03-L2` 8 elemű
      véletlen (rögzített seed), `T03-L3` 10 elemű majdnem rendezett (rögzített seed); mindegyik WATCH és PREDICT
      módban játszható. Minden szinthez cím, egymondatos cél és a kapcsolódó tananyag-hivatkozás (T03).
- [ ] Teszt: minden kódban hivatkozott i18n kulcs létezik; nincs üres érték; a fájl UTF-8 és tartalmaz ő/ű
      betűt (az ékezetes megjelenítés ellenőrzéséhez).
- [ ] `CoverageRegistry`: T03 → PLAYABLE, evidence levelIds: T03-L1..L3 (a PLAYABLE-hoz az S1-11 képernyője kell;
      a regisztráció itt történik, a gate a sprint végén ellenőrzi).

## Nem része
Kvízkérdések (Sprint 2).
@@@END FILE
stories/S1-09.md  (1276 bájt)
@@@BEGIN FILE path=stories/S1-09.md sha256=3c1e437a4590f7e0a6b9b5691c035bf239016ffe3508a93a14cbbd24b3d40a1f encoding=text eol=lf mode=644
# S1-09 – Magyar ékezetes font

- agent: gdx-engineer
- témák: –
- függ: S1-01
- becslés: S

## Cél
Minden magyar betű (á, é, í, ó, ö, ő, ú, ü, ű és nagybetűs párjaik) helyesen jelenik meg.

## Kontextus
Spec 9. fejezet, "Betűkészlet". A libGDX alapértelmezett bitmap fontjának karakterkészlete nem garantáltan
tartalmazza az ő/ű (U+0151, U+0171) betűket – ezt ellenőrizni kell, nem feltételezni.

## Elfogadási kritériumok
- [ ] Teszt (`gdx` modul, GL nélkül): a használt font `.fnt` leírójában (szöveges BMFont) szerepel
      `char id=` mind a 18 magyar ékezetes betűre (kis- és nagybetű).
- [ ] Megoldási sorrend: (1) ha a libGDX alapfontja tartalmazza mind a 18 betűt, azt használd; (2) különben
      `gdx-freetype` (`libs.gdx.freetype` + natives) egy SIL OFL licencű TTF-fel, amelyet a build Maven Centralról
      szerez be (javasolt jelölt: a PDFBox jar-ban lévő LiberationSans-Regular.ttf – ellenőrizd, hogy
      tényleg benne van). A TTF mellé a licencszöveg is kerüljön az `assets/fonts/` alá.
- [ ] Döntés és indoklás: `docs/decisions/0002-font.md`.
- [ ] A probe-képeken (S1-12) az "Összefésülő", "Kiválasztás", "Kulcs" szavak olvashatóak.

## Nem része
Több nyelv támogatása.
@@@END FILE
stories/S1-10.md  (1589 bájt)
@@@BEGIN FILE path=stories/S1-10.md sha256=d3782a114b693c36379aa169ff46824fa2a32a188fc003b31cfbef63ffa68265 encoding=text eol=lf mode=644
# S1-10 – Alkalmazásváz: főmenü, szektortérkép, paletta, skin, VisualProbe

- agent: gdx-engineer
- témák: –
- függ: S1-02, S1-08, S1-09
- becslés: L

## Cél
A játék elindul, magyar főmenüt mutat, a szektortérképen látszik a 9 szektor és a haladás,
és bármely képernyőről automatikusan képernyőkép készíthető.

## Kontextus
Spec 9. fejezet ("Vizuális nyelv"). Csomagok: `codeworld.gdx`, `codeworld.gdx.screen`, `codeworld.gdx.ui`.

## Elfogadási kritériumok
- [ ] `Palette`: a spec színei (háttér, felület, szöveg, kiemelés, siker, hiba, figyelmeztetés + 9 szektorszín);
      állapotjelölés mindig forma/keret/ikon + szín.
- [ ] Programból épített Scene2D `Skin` (Pixmap-ból generált drawable-ök; külső skin-fájl nincs).
- [ ] `MainMenuScreen`: cím "CodeWorld", alcím a spec szerint, gombok: Játék, Beállítások (hangerő), Kilépés;
      billentyű: fel/le/Enter/Esc.
- [ ] `SectorMapScreen`: 9 szektor rácsban vagy úthálózaton, mindegyiknél név, téma-szám, haladás
      (csillag/összes); zárolt szektor lakat-ikonnal. Sprint 1-ben csak a Rendezőpályaudvar nyitott.
- [ ] `DesktopLauncher` kapcsolók: `--probe=<menu|sector-map|level-watch|level-predict>`, `--out=<png>`,
      `--frames=<n>` (alapértelmezés 30): a megadott képernyőt n frame-ig rendereli, a framebuffert PNG-be menti
      (`Pixmap.createFromFrameBuffer` + `PixmapIO.writePNG`), majd kilép 0 kóddal.
- [ ] Minden `Screen` `dispose()`-olja az erőforrásait; nincs statikus libGDX-objektum.

## Nem része
A szintképernyő (S1-11).
@@@END FILE
stories/S1-11.md  (2276 bájt)
@@@BEGIN FILE path=stories/S1-11.md sha256=89e5086007ffc521b68456c7aa3061de413ffe3e516d82eec43fb1b513dee429 encoding=text eol=lf mode=644
# S1-11 – Tömbös szintképernyő, TracePlayer, Megfigyelés és Jóslás mód

- agent: gdx-engineer
- témák: T03
- függ: S1-06, S1-07, S1-08, S1-10, S1-15, S1-16
- becslés: L

## Cél
A beszúró rendezés szintjei végigjátszhatók: a lépések animálva, hanggal, magyar magyarázattal
követik egymást, Jóslás módban a játékos dönt a döntési pontokon.

## Kontextus
Spec 3. és 9. fejezet. Osztályok: `codeworld.gdx.level.ArrayLevelScreen`, `TracePlayer`, `LayeredCompositor`, `SlotView`, `Hud`.
A képi réteg a S1-15 plate-jeiből és slot-sprite-jaiból épül (`assets/plates/rail/`, `assets/sprites/rail/`, `assets/manifest.json`).

## Elfogadási kritériumok
- [ ] `LayeredCompositor`: a plate (a felbontási szint a képernyő magassága szerint), rajta a slot-sprite-ok
      (`slot{i}_v{érték}.png`) a manifest koordinátáin, a kulcs a daru sprite-ján; a 16:9-es akció-biztos középrész
      mindig látszik, 20:9-en a plate széle is. `SlotView` jelölései a 9.4 állapotnyelve szerint (◆ vizsgált, ▲ kulcs,
      ✓ helyén) — forma + szín, színtévesztő-barát; alattuk 1-alapú index.
- [ ] `TracePlayer`: a `LevelSession` lépéseit tweenekkel animálja (alap 0,35 s/lépés, sebesség 0,25×–4×);
      vezérlés: Space = lejátszás/szünet, → = következő lépés, ← = vissza, +/− = sebesség, R = újra, Esc = vissza a térképre.
- [ ] Jóslás mód: döntési pontnál megáll, 2–4 gomb (1–4 billentyű is), helyes → `predict_ok` hang és zöld keret;
      hibás → `predict_fail`, a tévhit magyarázata, a helyes lépés animálva; továbblépés Enterrel.
- [ ] HUD: szint címe, mód, metrikák élőben (összehasonlítás, írás/eltolás), lépés k/összes, csillagok a végén.
- [ ] Hangok: `step_compare` (hangmagasság az érték rangja szerint 0,8–1,6), `step_write`, `predict_ok`,
      `predict_fail`, `level_complete`; hangerő a beállításból.
- [ ] Haladás mentése `Preferences`-be a `Progress` szerializációjával; a szektortérkép csillagai frissülnek.
- [ ] GL nélküli egységtesztek a gdx modulban a nem-renderelő logikára (pl. érték → magasság leképezés,
      billentyű → parancs leképezés).

## Nem része
Végrehajtás és Kihívás mód.
@@@END FILE
stories/S1-12.md  (1281 bájt)
@@@BEGIN FILE path=stories/S1-12.md sha256=93fd7efbf1fc47af4877c11b54473c304bb206d9e7b0a355c58d3631690edec7 encoding=text eol=lf mode=644
# S1-12 – Vizuális ellenőrzés, README, lefedettségi riport

- agent: gdx-engineer
- témák: T03
- függ: S1-11
- becslés: S

## Cél
A sprint eredménye képekkel és dokumentációval ellenőrizhető, a gate minden feltétele teljesül.

## Kontextus
Spec 5. fejezet (VisualProbe), 10. fejezet (Sprint 1 gate).

## Elfogadási kritériumok
- [ ] `docs/visual/sprint-1/` alatt: `menu.png`, `sector-map.png`, `level-watch.png`, `level-predict.png`,
      a VisualProbe-bal készítve. Mindegyiket megnézted a Read eszközzel; nincs levágott vagy átfedő szöveg,
      az ékezetek helyesek; a `level-*.png` képeken a Rendezőpályaudvar plate-je és a slot-sprite-ok látszanak, a jelölések
      az akció-biztos területen vannak. Ha nincs kijelző: `docs/visual/sprint-1/SKIPPED.md` az okkal (és a gate `-PskipVisual=true`).
- [ ] `docs/art/gate-S1.md` (S1-15) a sprint-review mellékletében; minden plate „átment”.
- [ ] `README.md` (magyar): mi ez, követelmények, futtatás, vezérlés, fejlesztői parancsok, mappaszerkezet.
- [ ] `docs/curriculum-coverage.md` újragenerálva (`WriteCoverageReport`), T03 = PLAYABLE.
- [ ] `./gradlew sprintGate -Psprint=1` zöld.

## Nem része
Sprint-review dokumentum (az orchestrátor írja a sprint zárásakor).
@@@END FILE
stories/S1-13.md  (1467 bájt)
@@@BEGIN FILE path=stories/S1-13.md sha256=93c28ce148656f53edaed741d7b0b8c6be7a79429649d51fca240ed0880d77c2 encoding=text eol=lf mode=644
# S1-13 – Web modul: gdx-teavm 1.6.2, JS build, betöltő

- agent: platform-engineer
- témák: –
- függ: S1-01, S1-03
- becslés: M

## Cél
A játék böngészőben is elindul: a `web` modul a gdx-teavm Gradle-pluginnel JavaScript buildet készít,
és a sprint-kapu a web buildet is ellenőrzi.

## Kontextus
Spec 4.6 (platform-modulok), 6. fejezet (verziók), 1A. fejezet. libGDX 1.14.2 minden modulban;
gdx-teavm 1.6.2 (TeaVM 0.15.0), plugin-azonosító `com.github.xpenatan.gdx-teavm`, deklaratív `gdxTeaVM {}` blokk.
A gdx-liftoff 1.14.2.2 ugyanezt a plugint Gradle 9.7.1-gyel generálja; ha a 9.9.1-es wrapperrel a plugin nem
működik, a wrapper 9.7.1-re áll (egy commit + `docs/decisions/` bejegyzés).

## Elfogadási kritériumok
- [ ] `settings.gradle.kts`: `include("web")`; a plugin és a verzió a `gradle/libs.versions.toml`-ban (`gdxTeaVM`).
- [ ] `web/build.gradle.kts`: `gdxTeaVM {}` blokk `js("release")` céllal, `useGL30 = true` (WebGL 2); a belépési
      pont a `gdx` modul `CodeWorldGame` osztályát indítja; a `core` és a `gdx` `options.release = 17`.
- [ ] `./gradlew :web:build` (vagy a plugin JS-build taszkja, a választott név a README-ben) zöld, és a kimeneti
      könyvtárban van `index.html` + a generált JS; az `index.html` betöltője a 4.6 szerinti.
- [ ] A `sprintGate` függ a web buildtől.
- [ ] `./gradlew check` zöld

## Nem része
Wasm GC build és funkciódetektálás (P2), PWA service worker (P4).
@@@END FILE
stories/S1-14.md  (1772 bájt)
@@@BEGIN FILE path=stories/S1-14.md sha256=d94aca3e3b1e28051179109825bc5ddc404780cd864acb486286c6f6af7f93bf encoding=text eol=lf mode=644
# S1-14 – Android modul: AGP 9.5.1, AAB, 16 KB-os ELF-ellenőrzés

- agent: platform-engineer
- témák: –
- függ: S1-01, S1-03
- becslés: M

## Cél
A játék Androidon is fordul: az `android` modul aláíratlan release AAB-t készít, és a CI minden natív
könyvtár 16 KB-os igazítását ellenőrzi.

## Kontextus
Spec 4.6, 6. fejezet; compileSdk = targetSdk = 36, minSdk = 26, AGP 9.5.1. Előfeltétel: Android SDK
(`ANDROID_HOME` vagy `local.properties`), platform 36. Ha nincs SDK: írd a pontos hibát a `BLOCKED.md`-be,
a story BLOCKED, és folytasd a következő, nem függő storyval (a sprint-kapu ilyenkor a `-PskipAndroid=true`
kapcsolóval fut, és ezt a sprint-review jelzi).

## Elfogadási kritériumok
- [ ] `include("android")` csak akkor, ha az SDK elérhető (a `settings.gradle.kts` ellenőrzi), különben figyelmeztetés.
- [ ] `android/build.gradle.kts`: namespace `codeworld.android`, `AndroidLauncher` a `CodeWorldGame`-mel,
      immerzív fekvő tájolás; a libGDX-natívok (arm64-v8a, armeabi-v7a, x86_64) a `gdx-platform` natives-artefaktumokból.
- [ ] `./gradlew :android:bundleRelease` zöld (aláíratlan AAB).
- [ ] `checkNativeAlignment` taszk: saját, külső eszköz nélküli ELF-olvasó (Java) minden arm64-v8a és x86_64 `.so`
      minden LOAD szegmensére ellenőrzi, hogy `p_align ≥ 0x4000`; eltérésnél a build bukik és kiírja a fájlt.
      Ha egy libGDX-natív bukik: `docs/decisions/` bejegyzés, és a natív újrafordítása a gdx-jnigen 16 KiB-es
      Android-beállításával (külön story).
- [ ] A `sprintGate` függ a `bundleRelease`-től és a `checkNativeAlignment`-től.
- [ ] `./gradlew check` zöld

## Nem része
Aláírás, Play Asset Delivery (P4), immerzív insets finomhangolás (P2).
@@@END FILE
stories/S1-15.md  (2251 bájt)
@@@BEGIN FILE path=stories/S1-15.md sha256=d19545903932f81eab9524ca71e84f0a89137ff7b0376795583eefa428b0de28 encoding=text eol=lf mode=644
# S1-15 – Art pipeline: Rendezőpályaudvar plate-ek, slot-sprite-ok, fotoreál kapu

- agent: art-pipeline
- témák: T03
- függ: S1-01
- becslés: L

## Cél
A szintképernyő valódi, fotorealisztikus képekből épül: a `tools/art` pipeline előállítja a Rendezőpályaudvar
plate-jeit három felbontásban és mind az öt világállapotban, a konténerek slot-sprite-jait, és a kapu minden képet ellenőriz.

## Kontextus
Spec 9. és 13. fejezet. Fájlok: `tools/art/lib3d.py`, `railyard.py`, `gate/metrics.py`, `gate/lint_all.py`
(a docx-ből kibontva, a végleges specifikáció képei ezekkel készültek). Előfeltétel: Python 3.11 és
`pip install bpy==5.0.1` (fej nélküli Blender). Ha nem telepíthető: `BLOCKED.md`, a story BLOCKED.
Betűtípusok: Anton és Inter (SIL OFL) a `tools/art/fonts/` alá; ha hiányoznak, a `lib3d` a Blender beépített fontját használja,
és ezt a gate-jelentés jelzi.

## Elfogadási kritériumok
- [ ] `tools/art/build_rail.py` (új): a `railyard.py`-t hívja; kimenet `assets/plates/rail/` alá:
      `rail_game_w{1..5}_{low,mid,high}.jpg` (1600×720 / 2400×1080 / 3200×1440, `--plate`), `*_blur.jpg`,
      `*_alpha.png` és `*.anchors.json`.
- [ ] Slot-sprite-ok: a `railyard.py` új `--sprites` módja a konténert (érték 1–8) mind a 6 slotban egyenként rendereli
      átlátszó háttérrel és árnyékfogó síkkal, ugyanazzal a kamerával: `assets/sprites/rail/slot{1..6}_v{1..8}.png`;
      a daru horgán lógó kulcs-konténer külön sprite.
- [ ] `assets/manifest.json`: minden fájl útja, mérete, SHA-256-ja, a jelenet-szkript hash-e és a seed.
- [ ] Kapu (spec 9.2): `gate/lint_all.py` 0 eltérés; `gate/metrics.py` minden plate 16:9-es nézetére: levágás < 0,5%,
      fekete < 10%, és a referencia-fényű (2–3.) állapotokban mikrorészlet p10 ≥ 15, medián ≥ 50 (az 1., 4., 5. állapotban
      a mikrorészlet tájékoztató); eredmény `docs/art/gate-S1.md` táblázatban.
- [ ] A pipeline determinisztikus: ugyanaz a parancs ugyanazt a hash-t adja (a render-szálak száma rögzített).
- [ ] `./gradlew check` zöld (a Gradle-build nem futtat Blendert; a képek a repóban vannak).

## Nem része
A többi szektor (A2–A8), Fotómód-renderek.
@@@END FILE
stories/S1-16.md  (1739 bájt)
@@@BEGIN FILE path=stories/S1-16.md sha256=e982cd9c0d3c30e61fba98f1a5d0b155a5b3c174e8a94d6e52baa98fb8b37b4a encoding=text eol=lf mode=644
# S1-16 – Didaktika és végtelen gyakorlás a beszúró rendezésre (D1)

- agent: algo-engineer
- témák: T03
- függ: S1-05, S1-06
- becslés: L

## Cél
A beszúró rendezés nem fogy el: a tankönyvi szintek után végtelen, ellenőrzött feladatok jönnek, minden rossz
válasz egy megnevezett tévhitre mutat, és a játékos tudásszintje (0–3) a lépcsőfokok szerint nő.

## Kontextus
Spec 3.3 (lépcső, tudásszint), 3.5 (adaptív motor), 3.6 (hibás modellek), 4.7 (generátorok), 12. fejezet T03 sora.
Csomagok: `codeworld.learn` (új), `codeworld.algo`, `codeworld.game`.

## Elfogadási kritériumok
- [ ] `TaskGenerator`, `Difficulty`, `Task`, `BuggyModel` a 4.7 szerint; `InsertionSortGenerator` (n = 5–10,
      különböző egészek 1–99; kikényszeríthető esetek: rendezett előtag, fordított sorrend, egyenlő kulcs, i = 0).
- [ ] Hibás modellek: `INS_SWAP`, `INS_NOCMP`, `INS_SKIP` (a 3.6 és a 8. fejezet szerint), mindegyik saját magyarázattal.
- [ ] Tulajdonságteszt 10 000 seeddel: minden feladat megoldható; pontosan egy helyes opció; minden csali egy hibás
      modell valódi lépése; az opciók utóállapotai páronként különböznek; ugyanaz a seed ugyanazt a feladatot adja.
- [ ] `SkillState`, `ItemMemory`, `TopicMastery` a 4.8 szerint; b a 3.5 képletével; egységtesztek a 3.5 számpéldájára
      (θ = 0,4, b = −0,7 → P = 0,75; helyes után θ = 0,437, hibás után 0,287).
- [ ] Tudásszint 0–3 a T03-ra a 3.3 táblázat feltételei szerint; mentés a 4.8 sémájával (schemaVersion 4).
- [ ] `./gradlew check` zöld; `core` lefedettség változatlanul ≥ 90% sor.

## Nem része
Tudásszint 4–5 és Mesterpróba (S5), felejtési ütemező a felületen (S3).
@@@END FILE
stories/S1-17.md  (1614 bájt)
@@@BEGIN FILE path=stories/S1-17.md sha256=346fea56574e412fd0764b1aa4c83350a8cfa54e0efb6c92c3040da149c529fa encoding=text eol=lf mode=644
# S1-17 – Tiltott kifejezések kapuja (semleges azonosítás)

- agent: build-engineer
- témák: –
- függ: S1-01, S1-03
- becslés: S

## Cél
A kész alkalmazásban, az áruházi szövegekben, a metaadatokban és a fájlnevekben nem jelenhet meg a tematikát adó
tárgy neve, kódja, félévjele, sem az intézmény és szervezeti egységének neve. A kapu ezt automatikusan, a kifejezések
leírása nélkül ellenőrzi.

## Kontextus
Spec 5.9 (docx), PDF 13.5. Fájlok: `tools/ci/ForbiddenTerms.java` (egyfájlos Java, függőség nélkül),
`config/forbidden-terms.sha256` (csak SHA-256 hash-ek), a gyökér `build.gradle.kts` `forbiddenTerms` és
`forbiddenTermsSelfTest` taszkja.

## Elfogadási kritériumok
- [ ] `./gradlew forbiddenTermsSelfTest` kiírja: `FORBIDDEN-TERMS SELF-TEST PASSED` (kanári kifejezés: ékezetes,
      tagolt, toldalékos és csomagolt UTF-16LE alak megtalálva; részleges egyezés nem).
- [ ] `./gradlew forbiddenTerms` zöld a teljes repón; a `check` és a `sprintGate` függ tőle.
- [ ] Szándékos próba egy ideiglenes, nem commitolt fájllal: a taszk bukik, és csak kategóriát + helyet ír ki
      (a kifejezést nem); a próbafájl törlése után újra zöld. A próba parancsa és kimenete a story-jelentésben.
- [ ] A web-dist (`web/build/dist`) és az AAB (`android/build/outputs`) is vizsgált, ha létezik (ZIP rekurzívan).
- [ ] A lista bővítésének módja a `docs/decisions/forbidden-terms.md`-ben (csak hash + kategória, leírás nélkül).
- [ ] `./gradlew check` zöld

## Nem része
Szövegtartalom-moderálás, helyesírás-ellenőrzés.
@@@END FILE
stories/S1-18.md  (2129 bájt)
@@@BEGIN FILE path=stories/S1-18.md sha256=7154b851cf7b1d3fc0e56b11efb42cae2e88c676b25717d91d94571985cacb94 encoding=text eol=lf mode=644
# S1-18 – Hang-pipeline, hangkapu és a Rendezőpályaudvar hangja

- agent: audio-designer
- témák: T01–T09 (Rendezőpályaudvar)
- függ: S1-07
- becslés: L

## Cél
A Rendezőpályaudvar teljes hangvilága saját szintézisből: 5 rétegű adaptív zene, 4 zenei jelzés, 7 diegetikus hang,
3 ambiens világállapot; mért hangkapu, eredetnyilvántartás és a platformfüggetlen zenei logika (`MusicDirector`).

## Kontextus
Spec 8A (docx) / PDF 12. fejezet. Eszközök: `tools/audio/` (synth, music, sfx, build_reference, gate, figures;
Python 3.11, `tools/audio/requirements.txt`, ffmpeg libvorbis + libmp3lame). Csomag: `codeworld.audio.music`
(core, Java 17, grafika és hang nélkül tesztelhető).

## Elfogadási kritériumok
- [ ] `python3 tools/audio/build_reference.py build/audio` lefut; `python3 tools/audio/gate.py build/audio/gate_audio.json`
      kiírja: `AUDIO GATE PASSED` (33 tétel); a küszöbök a spec 8A.8 táblázatai szerint, csökkenteni tilos.
- [ ] Determinizmus: két egymás utáni build `sha256_pcm16` értékei tételenként egyeznek (rögzített numpy/scipy verzió).
- [ ] A kiadási fájlok `assets/audio/android/*.ogg` és `assets/audio/web/*.mp3` alá kerülnek, metaadat nélkül;
      `assets/audio/provenance.json` minden fájlra (forrás, recept, seed, licenc, SHA-256); a `:assets:audioProvenance`
      taszk bukik hiányzó vagy eltérő tételnél.
- [ ] `MusicDirector`: eseményekből (szektor, világállapot, módprofil, döntés nyit/zár, jelzés) mintapontos `MixPlan`;
      egységtesztek: rétegváltás ütemhatáron, áttűnés 1 ütem, világállapot-emelés frázishatáron, jelzés ≤ 1 ütés
      késéssel, döntés-duck −6 dB / 400 ms, jelzés-duck −4 dB.
- [ ] A módprofil-tábla (Fókusz, Gyakorlás, Lendület, Mesterpróba, Szabad) a spec szerint, adatként (`music_profiles.json`).
- [ ] Külső hangfájl nincs; ha mégis kellene, a story BLOCKED a 8A.1 kivételi eljárásáig.
- [ ] `./gradlew check` zöld

## Nem része
A platform-motorok (`WebAudioMusicEngine`, `AudioTrackMusicEngine`) — P2; a többi szektor hangja — A3–A8.
@@@END FILE
stories/S1-19.md  (1757 bájt)
@@@BEGIN FILE path=stories/S1-19.md sha256=b67358b70a617799d36de2d33b749a016fa9facc0ef049876161d7a8f0b9ce51 encoding=text eol=lf mode=644
# S1-19 – Fotoreál UI-anyagkészlet és NinePatch-skin

- agent: art-pipeline
- témák: –
- függ: S1-15, S1-09
- becslés: M

## Cél
A kezelőszervek renderelt, fizikai anyagú tárgyak: matt üveg panel, papírkártya, zománctábla, lapozós számjegy,
gombok négy állapotban, kapcsoló, tudásszint-műszer és -lámpasor, tolószabályzó — 1×/2×/3× sűrűségben,
NinePatch-leíróval, UI-kapuval; a skin ezekre hivatkozik.

## Kontextus
Spec 9.4–9.5 (docx) / PDF 6.4–6.7. Eszközök: `tools/art/ui_kit.py` (bpy), `tools/art/gate/ui_gate.py`,
`tools/art/ui_hero_mock.py` (a futásidejű kompozitálás referencia-modellje). Kimenet: `assets/ui/kit/`.

## Elfogadási kritériumok
- [ ] `python tools/art/ui_kit.py -- --out build/ui/ui_kit@3x.png --w 3600 --samples 32` lefut, a linter 0 hibát ad.
- [ ] `python3 tools/art/gate/ui_gate.py build/ui/ui_kit@3x.png assets/ui/kit` kiírja: `UI GATE PASSED` (14 elem):
      texel : pixel ≥ 1 a referencia-eszközökön, premultiplikált tárolás, átlátszó pixel szín nélkül, 9-szelet geometria,
      mikrorészlet ≥ 2,0 (lapos kontroll = 0).
- [ ] A skin (`assets/ui/skin.json`) a `ui_kit.json` NinePatch-beszúrásait használja; a `FrostedPanel` a plate
      homályosított kivágatát rajzolja az üveg alá (Kawase, 4 menet), a batch premultiplikált keveréssel fut.
- [ ] NinePatch-nyújtás ≤ 2,0× minden képernyőn (képernyőkép-tesztben mérve); nagyobb panelhez nagyobb alapméretű render.
- [ ] Szöveg-kontraszt a tényleges háttéren ≥ 4,5 : 1 (nagy szöveg ≥ 3 : 1) a Jóslás képernyőn, mérve és naplózva.
- [ ] `./gradlew check` zöld

## Nem része
A többi szektor anyagváltozatai (A3–A8), animált állapotátmenetek finomhangolása.
@@@END FILE
stories/S1-20.md  (1924 bájt)
@@@BEGIN FILE path=stories/S1-20.md sha256=5a88973b42621d992f3cccf2c7958906fa3e008f4a9b6fd4964d112649076f44 encoding=text eol=lf mode=644
# S1-20 – Kétnyelvű felület alapjai (magyar és angol)

- agent: content-author
- témák: T03
- függ: S1-08, S1-09
- becslés: M

## Cél
A játék az első perctől kétnyelvű: magyar (hu-HU) és brit angol (en-GB). A nyelv a Főmenüben és a Beállításokban
újraindítás nélkül váltható; minden Sprint 1-es szöveg mindkét nyelven, önállóan megírva, nyelvhelyesen.

## Kontextus
Spec 3.11 és 4.9 (docx) / PDF 2.10–2.11. Csomag: `codeworld.i18n` (`Msg`, `Numerals`, `Locale` választás).
Fájlok: `i18n/messages_{hu,en}.properties`, `terms_{hu,en}.properties`, `misconceptions_{hu,en}.json`.
Arany adatok: `tools/i18n/numerals.py` (156 ellenőrzött alak).

## Elfogadási kritériumok
- [ ] `Msg`: ICU-részhalmaz (`plural`, `select`), CLDR többes szám (hu, en), helyi számformátum (hu: 15 125 és 0,75;
      en: 15,125 és 0.75), számnév-formázók `hu:art|adj|acc|ins|sup|ine|sub|all`, `en:art|ord`.
- [ ] `NumeralsTest`: a `tools/i18n/numerals.py` mind a 156 alakja egyezik (paraméteres teszt az arany adatokból).
- [ ] Kulcs- és helyőrző-egyezés teszt; hiányzó kulcs = build-hiba; tiltott terminológia-változatok lintje; hunspell
      hu_HU és en_GB + projektszótár: 0 ismeretlen szó.
- [ ] A T03 minden szövege (narráció-sablonok, kérdések, tévhitek, tippek, eredmények) mindkét nyelven; a pszeudokód
      HU a magyar kiadás, EN a CLRS 2. kiadás jelölésével, azonos sorszámozással.
- [ ] Nyelvválasztás: első indításkor a rendszer nyelve (hu → magyar, más → angol); váltás azonnal, mentéssel.
- [ ] Pszeudo-lokalizációs build (+40% hossz) és képernyőkép mindkét nyelven: nincs levágott szöveg a Jóslás képernyőn.
- [ ] Minden tartalomtételnél `author` és `reviewer` mező nyelvenként.
- [ ] `./gradlew check` zöld

## Nem része
A többi téma szövegei (a tartalmi sávval együtt készülnek), áruházi leírás (P8).
@@@END FILE
tools/art/lib3d.py  (26066 bájt)
@@@BEGIN FILE path=tools/art/lib3d.py sha256=f52f782b91f56c249382967d9879aa219f385bc705a61753f44f504a6a5beea9 encoding=text eol=lf mode=644
import os
import bpy, bmesh, math, random
from mathutils import Vector

_FONT_DIR = os.environ.get('CODEWORLD_FONTS', os.path.join(os.path.dirname(os.path.abspath(__file__)), 'fonts'))
FONT_ANTON = os.path.join(_FONT_DIR, 'Anton-Regular.ttf')
FONT_INTER_B = os.path.join(_FONT_DIR, 'Inter-Bold.otf')
FONT_INTER_SB = os.path.join(_FONT_DIR, 'Inter-SemiBold.otf')
FONT_MONO = os.path.join(_FONT_DIR, 'DejaVuSansMono.ttf')
MISSING_FONTS = set()
_fonts = {}


def srgb(h):
    h = h.lstrip('#')
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return tuple(x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4 for x in c) + (1.0,)


def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def render_setup(w=1600, h=900, samples=64, exposure=0.0, look='AgX - Medium High Contrast', bounces=6, normalize=True):
    sc = bpy.context.scene
    if normalize:
        print('NORMALIZED', normalize_materials())
    sc.render.engine = 'CYCLES'
    sc.cycles.device = 'CPU'
    sc.cycles.samples = samples
    sc.cycles.use_adaptive_sampling = True
    sc.cycles.adaptive_threshold = 0.03
    sc.cycles.use_denoising = True
    sc.cycles.max_bounces = bounces
    sc.cycles.diffuse_bounces = 3
    sc.cycles.glossy_bounces = 3
    sc.cycles.transmission_bounces = 6
    sc.cycles.transparent_max_bounces = 8
    sc.cycles.caustics_reflective = False
    sc.cycles.caustics_refractive = False
    sc.cycles.blur_glossy = 1.0
    sc.render.resolution_x = w
    sc.render.resolution_y = h
    sc.render.resolution_percentage = 100
    sc.view_settings.view_transform = 'AgX'
    try:
        sc.view_settings.look = look
    except Exception:
        pass
    sc.view_settings.exposure = exposure
    sc.render.image_settings.file_format = 'PNG'
    sc.render.image_settings.color_depth = '8'
    sc.render.film_transparent = False
    return sc


def link(ob):
    bpy.context.scene.collection.objects.link(ob)
    return ob


# ---------------------------------------------------------------- materials

def _nodes(name):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    for n in list(nt.nodes):
        nt.nodes.remove(n)
    out = nt.nodes.new('ShaderNodeOutputMaterial')
    bsdf = nt.nodes.new('ShaderNodeBsdfPrincipled')
    nt.links.new(bsdf.outputs[0], out.inputs[0])
    return m, nt, bsdf


def _noise(nt, scale, detail=8, rough=0.6, coord='Object'):
    tc = nt.nodes.new('ShaderNodeTexCoord')
    nz = nt.nodes.new('ShaderNodeTexNoise')
    nz.inputs['Scale'].default_value = scale
    nz.inputs['Detail'].default_value = detail
    nz.inputs['Roughness'].default_value = rough
    nt.links.new(tc.outputs[coord], nz.inputs['Vector'])
    return nz, tc


def _ramp(nt, inp, a, b, ca=(0, 0, 0, 1), cb=(1, 1, 1, 1)):
    r = nt.nodes.new('ShaderNodeValToRGB')
    r.color_ramp.elements[0].position = a
    r.color_ramp.elements[0].color = ca
    r.color_ramp.elements[1].position = b
    r.color_ramp.elements[1].color = cb
    nt.links.new(inp, r.inputs[0])
    return r


def _mix(nt, fac, c1, c2, blend='MIX'):
    mx = nt.nodes.new('ShaderNodeMix')
    mx.data_type = 'RGBA'
    mx.blend_type = blend
    for src, dst in ((fac, mx.inputs[0]), (c1, mx.inputs[6]), (c2, mx.inputs[7])):
        if isinstance(src, (int, float)):
            dst.default_value = src
        elif isinstance(src, tuple):
            dst.default_value = src
        else:
            nt.links.new(src, dst)
    return mx.outputs[2]


def _bump(nt, height, strength, distance=0.02, normal=None):
    b = nt.nodes.new('ShaderNodeBump')
    b.inputs['Strength'].default_value = strength
    b.inputs['Distance'].default_value = distance
    nt.links.new(height, b.inputs['Height'])
    if normal is not None:
        nt.links.new(normal, b.inputs['Normal'])
    return b.outputs[0]


def mat_paint(name, hexcolor, rust=0.25, dirt=0.45, rough=0.42, scale=3.0, corrugate=0.0, rib=0.12, axis='X', metallic=0.15, ao=True):
    m, nt, bsdf = _nodes(name)
    paint = srgb(hexcolor)
    nz, tc = _noise(nt, scale, 10, 0.62)
    rust_mask = _ramp(nt, nz.outputs['Fac'], 0.62 - rust * 0.25, 0.70 - rust * 0.25)
    nz2, _ = _noise(nt, scale * 9, 6, 0.7)
    grime = _ramp(nt, nz2.outputs['Fac'], 0.35, 0.75, (0.55, 0.52, 0.48, 1), (1, 1, 1, 1))
    col = _mix(nt, 1.0, paint, grime.outputs[0], 'MULTIPLY')
    rustcol = _mix(nt, nz2.outputs['Fac'], srgb('#5a2c14'), srgb('#9a5226'))
    col = _mix(nt, rust_mask.outputs[0], col, rustcol)
    if ao and dirt > 0:
        aon = nt.nodes.new('ShaderNodeAmbientOcclusion')
        aon.inputs['Distance'].default_value = 0.35
        aor = _ramp(nt, aon.outputs['AO'], 0.15, 0.95, (1 - dirt, 1 - dirt * 1.05, 1 - dirt * 1.15, 1), (1, 1, 1, 1))
        col = _mix(nt, 1.0, col, aor.outputs[0], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    rr = _ramp(nt, rust_mask.outputs[0], 0.0, 1.0, (rough, rough, rough, 1), (0.85, 0.85, 0.85, 1))
    nt.links.new(rr.outputs[0], bsdf.inputs['Roughness'])
    bsdf.inputs['Metallic'].default_value = metallic
    height = nz2.outputs['Fac']
    normal = _bump(nt, height, 0.08, 0.01)
    if corrugate > 0:
        wv = nt.nodes.new('ShaderNodeTexWave')
        wv.wave_type = 'BANDS'
        wv.bands_direction = axis
        wv.wave_profile = 'SIN'
        wv.inputs['Scale'].default_value = 2 * math.pi / (20 * rib)
        nt.links.new(tc.outputs['Object'], wv.inputs['Vector'])
        normal = _bump(nt, wv.outputs['Fac'], corrugate, 0.03, normal)
    rb = _bump(nt, rust_mask.outputs[0], 0.25, 0.004, normal)
    nt.links.new(rb, bsdf.inputs['Normal'])
    return m


def mat_metal(name, hexcolor, rough=0.3, rust=0.0, aniso=0.0, scale=6):
    m, nt, bsdf = _nodes(name)
    bsdf.inputs['Metallic'].default_value = 1.0
    nz, tc = _noise(nt, scale, 10, 0.6)
    smudge = _ramp(nt, nz.outputs['Fac'], 0.3, 0.75, (rough * 0.7, 0, 0, 1), (min(1, rough * 1.6), 0, 0, 1))
    sep = nt.nodes.new('ShaderNodeSeparateColor')
    nt.links.new(smudge.outputs[0], sep.inputs[0])
    nt.links.new(sep.outputs[0], bsdf.inputs['Roughness'])
    base = srgb(hexcolor)
    if rust > 0:
        rm = _ramp(nt, nz.outputs['Fac'], 0.66 - rust * 0.3, 0.72 - rust * 0.3)
        col = _mix(nt, rm.outputs[0], base, srgb('#6b3a1e'))
        nt.links.new(col, bsdf.inputs['Base Color'])
    else:
        bsdf.inputs['Base Color'].default_value = base
    if aniso > 0:
        bsdf.inputs['Anisotropic'].default_value = aniso
    nt.links.new(_bump(nt, nz.outputs['Fac'], 0.05, 0.005), bsdf.inputs['Normal'])
    return m


def mat_wood(name, light='#8a6844', dark='#4a3220', rough=0.7, scale=2.0, weather=0.3):
    m, nt, bsdf = _nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Scale'].default_value = (1, 8, 8)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    wv = nt.nodes.new('ShaderNodeTexWave')
    wv.wave_type = 'RINGS'
    wv.inputs['Scale'].default_value = scale
    wv.inputs['Distortion'].default_value = 6
    wv.inputs['Detail'].default_value = 4
    nt.links.new(mp.outputs[0], wv.inputs['Vector'])
    nz = nt.nodes.new('ShaderNodeTexNoise')
    nz.inputs['Scale'].default_value = 25
    nz.inputs['Detail'].default_value = 8
    nt.links.new(mp.outputs[0], nz.inputs['Vector'])
    grain = _mix(nt, 0.5, wv.outputs['Fac'], nz.outputs['Fac'])
    r = _ramp(nt, grain, 0.2, 0.8, srgb(dark), srgb(light))
    col = r.outputs[0]
    if weather > 0:
        col = _mix(nt, weather, col, srgb('#77736b'))
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = rough
    nt.links.new(_bump(nt, grain, 0.35, 0.01), bsdf.inputs['Normal'])
    return m


def mat_gravel(name, c1='#5d5a55', c2='#8d877d', c3='#3b3936', scale=55, strength=0.9):
    m, nt, bsdf = _nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    vor = nt.nodes.new('ShaderNodeTexVoronoi')
    vor.inputs['Scale'].default_value = scale
    nt.links.new(tc.outputs['Object'], vor.inputs['Vector'])
    vor2 = nt.nodes.new('ShaderNodeTexVoronoi')
    vor2.feature = 'DISTANCE_TO_EDGE'
    vor2.inputs['Scale'].default_value = scale
    nt.links.new(tc.outputs['Object'], vor2.inputs['Vector'])
    r = _ramp(nt, vor.outputs['Color'], 0.0, 1.0, srgb(c3), srgb(c2))
    nz, _ = _noise(nt, 4, 6)
    col = _mix(nt, nz.outputs['Fac'], r.outputs[0], srgb(c1))
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.9
    edge = _ramp(nt, vor2.outputs['Distance'], 0.0, 0.12)
    nt.links.new(_bump(nt, edge.outputs[0], strength, 0.04), bsdf.inputs['Normal'])
    return m


def mat_concrete(name, hexcolor='#8f8c86', scale=3, rough=0.85, stains=0.4):
    m, nt, bsdf = _nodes(name)
    nz, tc = _noise(nt, scale, 12, 0.65)
    nz2, _ = _noise(nt, 60, 6, 0.6)
    r = _ramp(nt, nz.outputs['Fac'], 0.35, 0.7, srgb('#5f5c58'), srgb(hexcolor))
    col = _mix(nt, stains * 0.5, r.outputs[0], nz2.outputs['Color'], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = rough
    nt.links.new(_bump(nt, nz2.outputs['Fac'], 0.25, 0.01), bsdf.inputs['Normal'])
    return m


def mat_simple(name, hexcolor, rough=0.5, metallic=0.0, emission=None, strength=0.0, transmission=0.0, ior=1.45, alpha=1.0, coat=0.0, sss=0.0):
    m, nt, bsdf = _nodes(name)
    bsdf.inputs['Base Color'].default_value = srgb(hexcolor)
    bsdf.inputs['Roughness'].default_value = rough
    bsdf.inputs['Metallic'].default_value = metallic
    bsdf.inputs['IOR'].default_value = ior
    if transmission:
        bsdf.inputs['Transmission Weight'].default_value = transmission
    if emission:
        bsdf.inputs['Emission Color'].default_value = srgb(emission)
        bsdf.inputs['Emission Strength'].default_value = strength
    if alpha < 1:
        bsdf.inputs['Alpha'].default_value = alpha
    if coat:
        bsdf.inputs['Coat Weight'].default_value = coat
    if sss:
        bsdf.inputs['Subsurface Weight'].default_value = sss
    return m


def mat_paper(name, hexcolor='#efe6d2', rough=0.8, fibers=0.15):
    m, nt, bsdf = _nodes(name)
    nz, tc = _noise(nt, 80, 6, 0.55)
    r = _ramp(nt, nz.outputs['Fac'], 0.3, 0.8, srgb('#d8ccb2'), srgb(hexcolor))
    nt.links.new(r.outputs[0], bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = rough
    bsdf.inputs['Subsurface Weight'].default_value = 0.05
    nt.links.new(_bump(nt, nz.outputs['Fac'], fibers, 0.002), bsdf.inputs['Normal'])
    return m


def mat_moss(name):
    m, nt, bsdf = _nodes(name)
    nz, tc = _noise(nt, 6, 12, 0.7)
    nz2, _ = _noise(nt, 90, 8, 0.7)
    r = _ramp(nt, nz.outputs['Fac'], 0.35, 0.7, srgb('#2c3016'), srgb('#5f6e2c'))
    nz3, _ = _noise(nt, 2.2, 8, 0.6)
    litter = _ramp(nt, nz3.outputs['Fac'], 0.45, 0.62, (0, 0, 0, 1), (1, 1, 1, 1))
    col = _mix(nt, litter.outputs[0], r.outputs[0], srgb('#5a4126'))
    col = _mix(nt, 0.3, col, nz2.outputs['Color'], 'OVERLAY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.95
    nt.links.new(_bump(nt, nz2.outputs['Fac'], 0.8, 0.03), bsdf.inputs['Normal'])
    return m


def mat_bark(name):
    m, nt, bsdf = _nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Scale'].default_value = (6, 6, 1.2)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    vor = nt.nodes.new('ShaderNodeTexVoronoi')
    vor.feature = 'DISTANCE_TO_EDGE'
    vor.inputs['Scale'].default_value = 5
    nt.links.new(mp.outputs[0], vor.inputs['Vector'])
    nz = nt.nodes.new('ShaderNodeTexNoise')
    nz.inputs['Scale'].default_value = 12
    nz.inputs['Detail'].default_value = 10
    nt.links.new(mp.outputs[0], nz.inputs['Vector'])
    h = _mix(nt, 0.5, vor.outputs['Distance'], nz.outputs['Fac'])
    r = _ramp(nt, h, 0.05, 0.6, srgb('#24190f'), srgb('#6e5a44'))
    nt.links.new(r.outputs[0], bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.92
    nt.links.new(_bump(nt, h, 1.0, 0.04), bsdf.inputs['Normal'])
    return m


# ---------------------------------------------------------------- geometry

def _finish(ob, mat, bevel, seg, smooth=True):
    if mat is not None:
        ob.data.materials.append(mat)
    if bevel:
        md = ob.modifiers.new('bevel', 'BEVEL')
        md.width = bevel
        md.segments = seg
        md.limit_method = 'ANGLE'
        md.harden_normals = True
        for p in ob.data.polygons:
            p.use_smooth = True
    elif smooth:
        for p in ob.data.polygons:
            p.use_smooth = True
    return ob


def box(name, dims, loc, mat=None, bevel=0.02, rot=(0, 0, 0), seg=2):
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    bmesh.ops.create_cube(bm, size=1.0)
    for v in bm.verts:
        v.co.x *= dims[0]
        v.co.y *= dims[1]
        v.co.z *= dims[2]
    bm.to_mesh(me)
    bm.free()
    ob = link(bpy.data.objects.new(name, me))
    ob.location = loc
    ob.rotation_euler = rot
    return _finish(ob, mat, bevel, seg, smooth=False)


def cyl(name, r, depth, loc, mat=None, rot=(0, 0, 0), verts=40, bevel=0.0, seg=2, r2=None):
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    bmesh.ops.create_cone(bm, cap_ends=True, cap_tris=False, segments=verts, radius1=r, radius2=r if r2 is None else r2, depth=depth)
    bm.to_mesh(me)
    bm.free()
    ob = link(bpy.data.objects.new(name, me))
    ob.location = loc
    ob.rotation_euler = rot
    _finish(ob, mat, bevel, seg, smooth=True)
    if not bevel:
        md = ob.modifiers.new('wn', 'WEIGHTED_NORMAL')
        md.keep_sharp = True
    return ob


def prism(name, r, depth, loc, sides=6, mat=None, rot=(0, 0, 0), bevel=0.02):
    return cyl(name, r, depth, loc, mat, rot, verts=sides, bevel=bevel, seg=3)


def sphere(name, r, loc, mat=None, sub=4):
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    bmesh.ops.create_icosphere(bm, subdivisions=sub, radius=r)
    bm.to_mesh(me)
    bm.free()
    ob = link(bpy.data.objects.new(name, me))
    ob.location = loc
    return _finish(ob, mat, 0, 0, smooth=True)


def torus(name, R, r, loc, mat=None, rot=(0, 0, 0)):
    bpy.ops.mesh.primitive_torus_add(major_radius=R, minor_radius=r, major_segments=64, minor_segments=16, location=loc, rotation=rot)
    ob = bpy.context.active_object
    ob.name = name
    if mat:
        ob.data.materials.append(mat)
    for p in ob.data.polygons:
        p.use_smooth = True
    return ob


def rod(name, a, b, r, mat=None, verts=16):
    a, b = Vector(a), Vector(b)
    d = b - a
    ob = cyl(name, r, d.length, (a + b) / 2, mat, verts=verts)
    ob.rotation_mode = 'QUATERNION'
    ob.rotation_quaternion = d.to_track_quat('Z', 'Y')
    return ob


def text(name, body, size, loc, rot=(math.pi / 2, 0, 0), font=FONT_ANTON, mat=None, extrude=0.004, align='CENTER', valign='CENTER', spacing=1.0):
    cu = bpy.data.curves.new(name, 'FONT')
    cu.body = body
    try:
        _fonts[font].name
    except (KeyError, ReferenceError):
        if os.path.exists(font):
            _fonts[font] = bpy.data.fonts.load(font)
        else:
            MISSING_FONTS.add(os.path.basename(font))
            _fonts[font] = None
    if _fonts.get(font) is not None:
        cu.font = _fonts[font]
    cu.size = size
    cu.extrude = extrude
    cu.align_x = align
    cu.align_y = valign
    cu.space_character = spacing
    ob = link(bpy.data.objects.new(name, cu))
    ob.location = loc
    ob.rotation_euler = rot
    if mat:
        cu.materials.append(mat)
    return ob


def plane(name, sx, sy, loc, mat=None, rot=(0, 0, 0)):
    return box(name, (sx, sy, 0.001), loc, mat, bevel=0, rot=rot)


# ---------------------------------------------------------------- lights & camera

def sky(strength=0.35, elev=18, rot=-35, air=1.0, dust=1.0, ozone=1.0, sun_disc=False):
    sc = bpy.context.scene
    w = bpy.data.worlds.new('world')
    sc.world = w
    w.use_nodes = True
    nt = w.node_tree
    bg = nt.nodes['Background']
    s = nt.nodes.new('ShaderNodeTexSky')
    s.sky_type = 'MULTIPLE_SCATTERING'
    s.sun_elevation = math.radians(elev)
    s.sun_rotation = math.radians(rot)
    s.sun_disc = sun_disc
    for attr, val in (('air_density', air), ('aerosol_density', dust), ('dust_density', dust), ('ozone_density', ozone)):
        if hasattr(s, attr):
            setattr(s, attr, val)
    nt.links.new(s.outputs[0], bg.inputs[0])
    bg.inputs[1].default_value = strength
    return s


def world_color(hexcolor, strength=1.0):
    sc = bpy.context.scene
    w = bpy.data.worlds.new('world')
    sc.world = w
    w.use_nodes = True
    bg = w.node_tree.nodes['Background']
    bg.inputs[0].default_value = srgb(hexcolor)
    bg.inputs[1].default_value = strength
    return w


def sun(elev, azim, strength=4.0, angle=1.5, color='#fff1dc'):
    ld = bpy.data.lights.new('sun', 'SUN')
    ld.energy = strength
    ld.angle = math.radians(angle)
    ld.color = srgb(color)[:3]
    ob = link(bpy.data.objects.new('sun', ld))
    ob.rotation_euler = (math.radians(90 - elev), 0, math.radians(azim))
    return ob


def area(loc, target, size, energy, color='#ffffff', shape='RECTANGLE', size_y=None):
    ld = bpy.data.lights.new('area', 'AREA')
    ld.energy = energy
    ld.shape = shape
    ld.size = size
    if size_y:
        ld.size_y = size_y
    ld.color = srgb(color)[:3]
    ob = link(bpy.data.objects.new('area', ld))
    ob.location = loc
    look(ob, target)
    return ob


def spot(loc, target, energy, angle=30, blend=0.4, color='#ffffff', radius=0.05):
    ld = bpy.data.lights.new('spot', 'SPOT')
    ld.energy = energy
    ld.spot_size = math.radians(angle)
    ld.spot_blend = blend
    ld.shadow_soft_size = radius
    ld.color = srgb(color)[:3]
    ob = link(bpy.data.objects.new('spot', ld))
    ob.location = loc
    look(ob, target)
    return ob


def point(loc, energy, color='#ffffff', radius=0.1):
    ld = bpy.data.lights.new('pt', 'POINT')
    ld.energy = energy
    ld.shadow_soft_size = radius
    ld.color = srgb(color)[:3]
    ob = link(bpy.data.objects.new('pt', ld))
    ob.location = loc
    return ob


def look(ob, target):
    d = Vector(target) - Vector(ob.location)
    ob.rotation_mode = 'QUATERNION'
    ob.rotation_quaternion = d.to_track_quat('-Z', 'Y')


def camera(loc, target, lens=40, fstop=None, focus=None, ortho=None, shift_y=0.0):
    cd = bpy.data.cameras.new('cam')
    cd.lens = lens
    cd.shift_y = shift_y
    if ortho:
        cd.type = 'ORTHO'
        cd.ortho_scale = ortho
    ob = link(bpy.data.objects.new('cam', cd))
    ob.location = loc
    look(ob, target)
    bpy.context.scene.camera = ob
    if fstop:
        cd.dof.use_dof = True
        cd.dof.aperture_fstop = fstop
        cd.dof.focus_distance = (Vector(focus or target) - Vector(loc)).length
    return ob


def scatter_rocks(n, xr, yr, z, size=(0.03, 0.09), mat=None, seed=1):
    random.seed(seed)
    me = bpy.data.meshes.new('rock')
    bm = bmesh.new()
    bmesh.ops.create_icosphere(bm, subdivisions=1, radius=1)
    for v in bm.verts:
        v.co *= 0.75 + random.random() * 0.5
    bm.to_mesh(me)
    bm.free()
    if mat:
        me.materials.append(mat)
    for i in range(n):
        ob = link(bpy.data.objects.new('rock%d' % i, me))
        s = size[0] + random.random() * (size[1] - size[0])
        ob.scale = (s * (0.8 + random.random() * 0.5), s * (0.8 + random.random() * 0.5), s * (0.5 + random.random() * 0.4))
        ob.location = (random.uniform(*xr), random.uniform(*yr), z)
        ob.rotation_euler = (random.random() * 6.28, random.random() * 6.28, random.random() * 6.28)


def render(path):
    sc = bpy.context.scene
    sc.render.filepath = path
    bpy.ops.render.render(write_still=True)


def mat_thin_glass(name, tint='#ffffff', rough=0.02, ior=1.45, refl=1.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    for n in list(nt.nodes):
        nt.nodes.remove(n)
    out = nt.nodes.new('ShaderNodeOutputMaterial')
    tr = nt.nodes.new('ShaderNodeBsdfTransparent')
    tr.inputs[0].default_value = srgb(tint)
    gl = nt.nodes.new('ShaderNodeBsdfGlossy')
    gl.inputs['Roughness'].default_value = rough
    fr = nt.nodes.new('ShaderNodeFresnel')
    fr.inputs['IOR'].default_value = ior
    mx = nt.nodes.new('ShaderNodeMixShader')
    mul = nt.nodes.new('ShaderNodeMath')
    mul.operation = 'MULTIPLY'
    mul.inputs[1].default_value = refl
    nt.links.new(fr.outputs[0], mul.inputs[0])
    nt.links.new(mul.outputs[0], mx.inputs[0])
    nt.links.new(tr.outputs[0], mx.inputs[1])
    nt.links.new(gl.outputs[0], mx.inputs[2])
    nt.links.new(mx.outputs[0], out.inputs[0])
    return m


# ---------------------------------------------------------------- v3.2: plate framing, sky mask, material lint

def plate_camera():
    """20:9 plate with the same vertical FOV as the 16:9 design framing (sensor 36 mm wide at 16:9)."""
    cam = bpy.context.scene.camera
    if cam and cam.data.type != 'ORTHO':
        cam.data.sensor_fit = 'VERTICAL'
        cam.data.sensor_height = 36.0 * 9 / 16
    elif cam:
        cam.data.sensor_fit = 'VERTICAL'
        cam.data.ortho_scale = cam.data.ortho_scale * 9 / 16


def render_with_mask(path):
    """Beauty render, then a 1-sample transparent-film pass whose alpha is the sky mask (gate input)."""
    import time
    sc = bpy.context.scene
    t0 = time.time()
    render(path)
    print('BEAUTY_SECONDS', round(time.time() - t0, 1))
    keep = (sc.cycles.samples, sc.cycles.use_denoising, sc.render.film_transparent, sc.render.image_settings.color_mode)
    sc.cycles.samples, sc.cycles.use_denoising, sc.render.film_transparent = 1, False, True
    sc.render.image_settings.color_mode = 'RGBA'
    render(path[:-4] + '_alpha.png')
    sc.cycles.samples, sc.cycles.use_denoising, sc.render.film_transparent, sc.render.image_settings.color_mode = keep


def _lin_lum(c):
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def _camera_visible_materials():
    mats = set()
    for o in bpy.data.objects:
        if o.type not in ('MESH', 'FONT', 'CURVE') or not o.visible_camera:
            continue
        for sl in o.material_slots:
            if sl.material:
                mats.add(sl.material.name)
        if o.data and hasattr(o.data, 'materials'):
            for mm in o.data.materials:
                if mm:
                    mats.add(mm.name)
    return mats


def _albedo_sources(bsdf):
    """Yield (kind, holder) for every constant colour that ends up as albedo: ('elem', ramp element) or ('sock', socket)."""
    seen, stack = set(), [bsdf.inputs['Base Color']]
    while stack:
        sock = stack.pop()
        if not sock.is_linked:
            dv = getattr(sock, 'default_value', None)
            try:
                if dv is not None and len(dv) >= 3:
                    yield ('sock', sock)
            except TypeError:
                pass
            continue
        for lk in sock.links:
            n = lk.from_node
            if n.name in seen:
                continue
            seen.add(n.name)
            if n.type == 'VALTORGB':
                for e in n.color_ramp.elements:
                    yield ('elem', e)
            elif n.type == 'MIX':
                stack += [n.inputs[6], n.inputs[7]] if n.blend_type == 'MIX' else [n.inputs[6]]
            elif n.type == 'RGB':
                yield ('sock', n.outputs[0])


def _dielectric_bsdfs(m):
    for bsdf in [n for n in m.node_tree.nodes if n.type == 'BSDF_PRINCIPLED']:
        if bsdf.inputs['Metallic'].default_value > 0.5 or bsdf.inputs['Metallic'].is_linked:
            continue
        if bsdf.inputs['Transmission Weight'].default_value > 0.5 or bsdf.inputs['Emission Strength'].default_value > 0.5:
            continue
        yield bsdf


def normalize_materials(lo=0.03, hi=0.85):
    """Pipeline step before every render: base-colour luminance (linear) is scaled into [lo, hi]."""
    n = 0
    for m in bpy.data.materials:
        if not m.use_nodes:
            continue
        for bsdf in _dielectric_bsdfs(m):
            for kind, h in _albedo_sources(bsdf):
                c = list(h.color if kind == 'elem' else h.default_value)
                lum = _lin_lum(c)
                tgt = min(max(lum, lo), hi)
                if abs(tgt - lum) < 1e-6:
                    continue
                if lum < 1e-6:
                    c[:3] = [tgt, tgt, tgt]
                else:
                    k = tgt / lum
                    c[:3] = [min(1.0, ch * k) for ch in c[:3]]
                if kind == 'elem':
                    h.color = c
                else:
                    h.default_value = c
                n += 1
    return n


def lint(lo=0.03, hi=0.85):
    """5.12 material and light lint. Returns list of (kind, name, detail)."""
    issues = []
    vis = _camera_visible_materials()
    for m in bpy.data.materials:
        if not m.use_nodes or m.name not in vis:
            continue
        for bsdf in _dielectric_bsdfs(m):
            for kind, h in _albedo_sources(bsdf):
                L_ = _lin_lum(h.color if kind == 'elem' else h.default_value)
                if L_ < lo - 1e-4 or L_ > hi + 1e-4:
                    issues.append(('albedo', m.name, round(L_, 4)))
                    break
    lights = [o for o in bpy.data.objects if o.type == 'LIGHT']
    w = bpy.context.scene.world
    amb = None
    if w and w.use_nodes and 'Background' in w.node_tree.nodes:
        bg = w.node_tree.nodes['Background']
        if not bg.inputs[0].is_linked:
            amb = _lin_lum(tuple(bg.inputs[0].default_value)) * bg.inputs[1].default_value
            if amb > 0.05:
                issues.append(('ambient', 'world', round(amb, 4)))
    cam = bpy.context.scene.camera
    if cam and cam.data.type == 'PERSP' and not (28 <= cam.data.lens <= 55):
        issues.append(('lens', cam.name, cam.data.lens))
    if cam and cam.data.type == 'PERSP' and not cam.data.dof.use_dof:
        issues.append(('dof', cam.name, 'off'))
    return issues, len(lights)
@@@END FILE
tools/art/railyard.py  (21618 bájt)
@@@BEGIN FILE path=tools/art/railyard.py sha256=af999e9e394b61a2dffbe7a734f67cdbcca5f399a069fc1ed8760011025cb396 encoding=text eol=lf mode=644
import os, sys, math, random
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))) if os.path.basename(os.path.dirname(os.path.abspath(__file__))) == 'gate' else os.path.dirname(os.path.abspath(__file__)))
import lib3d as L

VALUE_COLORS = {1: '#2D5DA8', 2: '#1F8A8A', 3: '#3E8E41', 4: '#C9A227', 5: '#D9762B', 6: '#B23A2E', 7: '#7A4BA8', 8: '#5B6770'}
SLOT_DX = 4.3
DECK_Z = 1.22


def slot_x(i, n=6):
    return (i - (n + 1) / 2) * SLOT_DX


def track(x0, x1, y, mats, sleepers=True):
    L.box('ballast', (x1 - x0, 4.2, 0.35), ((x0 + x1) / 2, y, 0.12), mats['gravel'], bevel=0.12, seg=3)
    for s in (-0.7175, 0.7175):
        L.box('rail', (x1 - x0, 0.075, 0.16), ((x0 + x1) / 2, y + s, 0.47), mats['rail'], bevel=0.012)
        L.box('railfoot', (x1 - x0, 0.15, 0.03), ((x0 + x1) / 2, y + s, 0.405), mats['rail'], bevel=0.008)
    if sleepers:
        x = x0 + 0.3
        k = 0
        while x < x1:
            L.box('sleeper%d' % k, (0.24, 2.6, 0.16), (x, y, 0.33), mats['wood'], bevel=0.02)
            x += 0.62
            k += 1


def bogie(x, y, mats):
    L.box('bogie', (2.0, 2.05, 0.32), (x, y, 0.78), mats['steel_dark'], bevel=0.03)
    for dx in (-0.62, 0.62):
        for dy in (-0.7175, 0.7175):
            L.cyl('wheel', 0.42, 0.13, (x + dx, y + dy, 0.92 - 0.38), mats['wheel'], rot=(math.pi / 2, 0, 0), verts=48)
            L.cyl('hub', 0.12, 0.17, (x + dx, y + dy * 1.02, 0.54), mats['steel_dark'], rot=(math.pi / 2, 0, 0), verts=24)
    for dy in (-1.08, 1.08):
        L.box('spring', (0.5, 0.12, 0.26), (x, y + dy, 0.8), mats['steel_dark'], bevel=0.02)
        for k in range(4):
            L.cyl('coil', 0.045, 0.24, (x - 0.18 + k * 0.12, y + dy * 1.07, 0.8), mats['rail'], verts=12)


def flatcar(x, y, mats, empty=False):
    L.box('deck', (4.0, 2.55, 0.22), (x, y, DECK_Z - 0.11), mats['deck_steel'], bevel=0.025)
    L.box('sill', (4.05, 0.18, 0.34), (x, y - 1.2, DECK_Z - 0.3), mats['steel_dark'], bevel=0.02)
    L.box('sill', (4.05, 0.18, 0.34), (x, y + 1.2, DECK_Z - 0.3), mats['steel_dark'], bevel=0.02)
    for k in range(7):
        L.box('rib', (0.08, 0.22, 0.28), (x - 1.8 + k * 0.6, y - 1.28, DECK_Z - 0.32), mats['steel_dark'], bevel=0.01)
    for dx in (-1.3, 1.3):
        bogie(x + dx, y, mats)
    for sx in (-1, 1):
        L.box('coupler', (0.45, 0.22, 0.2), (x + sx * 2.2, y, 0.95), mats['steel_dark'], bevel=0.02)
        L.cyl('buffer', 0.17, 0.3, (x + sx * 2.12, y - 0.85, 1.0), mats['rail'], rot=(0, math.pi / 2, 0), verts=24)
        L.cyl('buffer', 0.17, 0.3, (x + sx * 2.12, y + 0.85, 1.0), mats['rail'], rot=(0, math.pi / 2, 0), verts=24)
    for dx in (-1.35, 1.35):
        for dy in (-1.1, 1.1):
            L.box('twistlock', (0.16, 0.16, 0.08), (x + dx, y + dy, DECK_Z + 0.04), mats['yellow_paint'], bevel=0.01)
    L.text('carno', 'CW 33 %02d' % int(abs(x) * 7 % 97), 0.16, (x - 1.3, y - 1.296, DECK_Z - 0.3), font=L.FONT_INTER_B, mat=mats['stencil_white'], extrude=0.001)


def container(x, y, z, value, mats, name='box', rust=0.08):
    col = VALUE_COLORS[value]
    m = L.mat_paint('cont%d' % value, col, rust=rust, dirt=0.5, rough=0.45, scale=7.0, corrugate=0.9, rib=0.14, axis='X', metallic=0.2)
    mend = L.mat_paint('contend%d' % value, col, rust=rust, dirt=0.5, rough=0.45, scale=7.0, corrugate=0.6, rib=0.11, axis='Y', metallic=0.2)
    W, D, H = 3.0, 2.44, 2.59
    L.box(name, (W - 0.12, D - 0.06, H - 0.12), (x, y, z + H / 2), m, bevel=0.015)
    L.box(name + 'endR', (0.05, D - 0.14, H - 0.2), (x + W / 2 - 0.03, y, z + H / 2), mend, bevel=0.01)
    L.box(name + 'endL', (0.05, D - 0.14, H - 0.2), (x - W / 2 + 0.03, y, z + H / 2), mend, bevel=0.01)
    frame = L.mat_paint('frame%d' % value, col, rust=rust + 0.1, dirt=0.65, rough=0.5, scale=4, metallic=0.25)
    for dx in (-W / 2 + 0.08, W / 2 - 0.08):
        for dy in (-D / 2 + 0.08, D / 2 - 0.08):
            L.box(name + 'post', (0.17, 0.17, H), (x + dx, y + dy, z + H / 2), frame, bevel=0.01)
            for zz in (0.09, H - 0.09):
                L.box(name + 'casting', (0.19, 0.19, 0.18), (x + dx, y + dy, z + zz), mats['steel_dark'], bevel=0.015)
    for zz, hh in ((0.07, 0.15), (H - 0.06, 0.13)):
        L.box(name + 'railS', (W, 0.12, hh), (x, y - D / 2 + 0.06, z + zz), frame, bevel=0.01)
        L.box(name + 'railN', (W, 0.12, hh), (x, y + D / 2 - 0.06, z + zz), frame, bevel=0.01)
    for k in range(4):
        L.cyl(name + 'bar', 0.025, H - 0.35, (x + W / 2 + 0.03, y - 0.9 + k * 0.6, z + H / 2), mats['rail'], verts=12)
        for zz in (0.55, H - 0.55):
            L.box(name + 'handle', (0.05, 0.12, 0.07), (x + W / 2 + 0.05, y - 0.9 + k * 0.6, z + zz), mats['rail'], bevel=0.008)
    face_y = y - D / 2 - 0.012
    L.text(name + 'num', str(value), 1.62, (x + 0.35, face_y, z + H * 0.47), font=L.FONT_ANTON, mat=mats['stencil_dark'] if value == 4 else mats['stencil_white'], extrude=0.002)
    L.text(name + 'id', 'CWRU %d0%d1%d4' % (value, value + 3, value * 7 % 10), 0.17, (x - 1.05, face_y, z + H - 0.42), font=L.FONT_INTER_B, mat=mats['stencil_white'], extrude=0.001, align='LEFT')
    L.text(name + 'kg', 'MAX GROSS 24 000 KG', 0.085, (x - 1.05, face_y, z + H - 0.62), font=L.FONT_INTER_SB, mat=mats['stencil_white'], extrude=0.001, align='LEFT')
    L.box(name + 'plate', (0.36, 0.01, 0.24), (x - 0.95, face_y - 0.004, z + 0.55), mats['plate'], bevel=0.004)


def crane(x, mats, hang_value=None, hook_z=5.0):
    yel = mats['crane']
    for ly in (-3.9, 3.9):
        for lx in (-1.15, 1.15):
            L.box('leg', (0.42, 0.42, 8.4), (x + lx, ly, 4.2 + 0.1), yel, bevel=0.03)
        L.box('sillbeam', (3.1, 0.5, 0.55), (x, ly, 0.6), yel, bevel=0.03)
        for lx in (-1.0, 1.0):
            L.box('wheelhouse', (0.8, 0.7, 0.45), (x + lx, ly, 0.28), mats['steel_dark'], bevel=0.03)
        L.box('hazard', (3.12, 0.52, 0.18), (x, ly, 0.92), mats['hazard'], bevel=0.01)
        L.rod('brace', (x - 1.15, ly, 1.2), (x + 1.15, ly, 6.0), 0.07, yel)
        L.rod('brace', (x + 1.15, ly, 1.2), (x - 1.15, ly, 6.0), 0.07, yel)
    L.box('girder', (1.1, 9.2, 0.95), (x - 0.62, 0, 8.75), yel, bevel=0.04)
    L.box('girder', (1.1, 9.2, 0.95), (x + 0.62, 0, 8.75), yel, bevel=0.04)
    L.box('walkway', (0.7, 9.0, 0.06), (x - 1.55, 0, 8.3), mats['grating'], bevel=0)
    for k in range(10):
        L.rod('rail_post', (x - 1.85, -4.4 + k * 0.98, 8.3), (x - 1.85, -4.4 + k * 0.98, 9.35), 0.025, yel)
    L.rod('handrail', (x - 1.85, -4.5, 9.35), (x - 1.85, 4.5, 9.35), 0.03, yel)
    L.box('trolley', (2.4, 1.7, 1.05), (x, -0.4, 9.75), mats['crane_dark'], bevel=0.04)
    L.box('cab', (1.5, 1.4, 1.5), (x - 1.75, -2.6, 7.7), yel, bevel=0.05)
    L.box('cabglass', (0.05, 1.2, 0.8), (x - 1.0, -2.6, 7.85), mats['glass_tint'], bevel=0.01)
    L.box('cabglass2', (1.3, 0.05, 0.8), (x - 1.75, -3.31, 7.85), mats['glass_tint'], bevel=0.01)
    L.cyl('beacon', 0.12, 0.2, (x + 0.7, -0.4, 10.38), mats['beacon'], verts=24)
    L.point((x + 0.7, -0.4, 10.5), 25, '#ffa040', 0.08)
    top = 9.2
    sp_z = hook_z + 2.59 + 0.12
    for dx in (-1.05, 1.05):
        for dy in (-0.75, 0.75):
            L.rod('cable', (x + dx * 0.35, -0.4 + dy * 0.3, top), (x + dx, dy, sp_z + 0.2), 0.018, mats['cable'], verts=8)
    L.box('hookblock', (0.9, 0.7, 0.5), (x, 0, sp_z + 0.62), mats['crane_dark'], bevel=0.04)
    L.box('spreader', (3.1, 0.3, 0.22), (x, -1.1, sp_z), yel, bevel=0.02)
    L.box('spreader', (3.1, 0.3, 0.22), (x, 1.1, sp_z), yel, bevel=0.02)
    L.box('spreader', (0.3, 2.5, 0.22), (x - 1.35, 0, sp_z), yel, bevel=0.02)
    L.box('spreader', (0.3, 2.5, 0.22), (x + 1.35, 0, sp_z), yel, bevel=0.02)
    L.box('spreader_c', (0.5, 2.5, 0.3), (x, 0, sp_z + 0.1), mats['crane_dark'], bevel=0.02)
    if hang_value is not None:
        container(x, 0, hook_z, hang_value, mats, name='key', rust=0.06)


def far_scenery(mats, state):
    """Everything beyond the warehouse end, seen only by the menu camera (looks east, +x)."""
    L.box('ground_far', (700, 400, 0.1), (330, 60, -0.07), mats['ground'], bevel=0)
    # yard fan: three more tracks running east
    for k, y in enumerate((-9.0, 15.0, 28.0)):
        track(26, 220, y, mats, sleepers=(k != 2))
    track(-40, 26, -9.0, mats)
    # parked wagons on the far tracks; fewer in early world states
    n_wag = {1: 0, 2: 3, 3: 7, 4: 7, 5: 9}[state]
    random.seed(7)
    for k in range(n_wag):
        bx = 52 + k * 15.5 + random.uniform(-2, 2)
        y = (15.0, 28.0, -9.0)[k % 3]
        L.box('farcar%d' % k, (12.0, 2.9, 3.3), (bx, y, 2.7), L.mat_paint('fc%d' % k, ['#6f4a3a', '#4f5a5e', '#7d6b4c', '#3f4f3c'][k % 4], rust=0.2, dirt=0.6, corrugate=0.7, rib=0.25, axis='X', scale=5), bevel=0.06)
        bogie(bx - 4.5, y, mats)
        bogie(bx + 4.5, y, mats)
    # second hall and a silo block further east
    L.box('hall2', (70, 24, 12), (110, 52, 6), L.mat_paint('hall2', '#9a9a92', rust=0.05, dirt=0.5, corrugate=0.8, rib=0.3, axis='X', scale=4.0), bevel=0.1)
    L.box('hall2roof', (71, 25, 0.6), (110, 52, 12.2), mats['steel_dark'], bevel=0.1)
    for k in range(4):
        L.cyl('silo%d' % k, 4.2, 26, (168 + k * 9.5, 64, 13), L.mat_concrete('silo%d' % k, '#a7a296', scale=0.4, stains=0.6), verts=48)
    # catenary / light masts along the fan
    for k in range(10):
        px = 40 + k * 18
        L.cyl('mast%d' % k, 0.16, 14, (px, 21.5, 7), mats['steel_grey'], verts=16)
        L.box('mastlamp%d' % k, (1.2, 0.5, 0.25), (px, 21.0, 13.8), mats['steel_dark'], bevel=0.03)
        L.box('mastglass%d' % k, (1.0, 0.4, 0.02), (px, 21.0, 13.66), mats['lamp_glow'], bevel=0)
    # tree line and hills on the horizon
    leaf = L.mat_moss('treeline')
    random.seed(3)
    bark = L.mat_wood('treebark', '#5a4a3a', '#3a2e24', rough=0.9, scale=3)
    for k in range(95):
        tx = 230 + random.uniform(0, 170)
        ty = -90 + k * 2.6 + random.uniform(-2, 2)
        h = random.uniform(9, 17)
        L.cyl('trunk%d' % k, 0.35, h * 0.5, (tx, ty, h * 0.25), bark, verts=8)
        for j in range(5):
            r = h * random.uniform(0.16, 0.26)
            ob = L.sphere('crown%d_%d' % (k, j), r, (tx + random.uniform(-2.2, 2.2), ty + random.uniform(-2.2, 2.2), h * random.uniform(0.5, 0.85)), leaf, sub=2)
            ob.scale = (random.uniform(0.8, 1.2), random.uniform(0.8, 1.2), random.uniform(0.7, 1.0))
    hill = L.mat_concrete('hill', '#6f7a6a', scale=0.05, rough=0.95, stains=0.2)
    for k, (hx, hy, rx, rz) in enumerate(((620, -60, 180, 38), (700, 60, 240, 55), (560, 140, 160, 30))):
        ob = L.sphere('hill%d' % k, 1.0, (hx, hy, 0), hill, sub=4)
        ob.scale = (rx * 0.35, rx, rz)


def haze(tod):
    """Aerial perspective: a homogeneous volume over the yard; ground fog at dawn."""
    import bpy
    dens = {'dawn': 0.010, 'morning': 0.0012, 'day': 0.0004, 'dusk': 0.0006, 'night': 0.0008}[tod]
    hgt = 9 if tod == 'dawn' else 60
    fog = bpy.data.materials.new('haze')
    fog.use_nodes = True
    nt = fog.node_tree
    for n in list(nt.nodes):
        if n.type == 'BSDF_PRINCIPLED':
            nt.nodes.remove(n)
    vol = nt.nodes.new('ShaderNodeVolumePrincipled')
    vol.inputs['Density'].default_value = dens
    vol.inputs['Color'].default_value = (0.86, 0.9, 0.97, 1)
    nt.links.new(vol.outputs[0], nt.nodes['Material Output'].inputs['Volume'])
    L.box('haze', (1400, 900, hgt), (300, 60, hgt / 2 - 0.2), fog, bevel=0)


def wet_ground(mats):
    """World state 5: after rain - puddles (low roughness) masked by noise on ground and ballast."""
    import bpy
    for key in ('ground', 'gravel'):
        m = bpy.data.materials[mats[key].name]
        nt = m.node_tree
        bsdf = [n for n in nt.nodes if n.type == 'BSDF_PRINCIPLED'][0]
        nz, _ = L._noise(nt, 0.35 if key == 'ground' else 0.6, 6, 0.6)
        mask = L._ramp(nt, nz.outputs['Fac'], 0.52, 0.58, (0.08, 0.08, 0.08, 1), (0.75, 0.75, 0.75, 1))
        nt.links.new(mask.outputs[0], bsdf.inputs['Roughness'])
        col = bsdf.inputs['Base Color'].links[0].from_socket
        dark = L._mix(nt, 0.55, col, (0.02, 0.02, 0.02, 1), 'MULTIPLY')
        nt.links.new(dark, bsdf.inputs['Base Color'])


def background(mats, extent=(-40, 40)):
    x0, x1 = extent
    L.box('ground', (x1 - x0 + 60, 80, 0.1), (0, 10, -0.06), mats['ground'], bevel=0)
    track(x0, x1, 7.5, mats)
    for k, (bx, v) in enumerate(((-22, 8), (-16, 8), (-9.5, 7), (12, 8), (18.5, 7), (25, 8))):
        L.box('boxcar', (6.0, 2.9, 3.2), (bx, 7.5, 2.65), L.mat_paint('bc%d' % k, ['#6f4a3a', '#4f5a5e', '#7d6b4c'][k % 3], rust=0.15, dirt=0.6, corrugate=0.7, rib=0.25, axis='X', scale=5), bevel=0.06)
        bogie(bx - 2.0, 7.5, mats)
        bogie(bx + 2.0, 7.5, mats)
    L.box('warehouse', (90, 1.0, 14), (0, 21, 7), L.mat_paint('wh', '#8c9296', rust=0.05, dirt=0.4, corrugate=0.8, rib=0.3, axis='X', scale=4.0), bevel=0.05)
    L.box('roofedge', (90, 1.6, 0.5), (0, 20.6, 14.1), mats['steel_dark'], bevel=0.04)
    for k in range(9):
        L.box('door', (6.0, 0.15, 7.0), (-36 + k * 9, 20.45, 3.5), L.mat_paint('dr%d' % k, '#5d6870', rust=0.05, corrugate=0.6, rib=0.18, axis='Z', scale=4), bevel=0.03)
        L.text('dno%d' % k, str(k + 1), 1.0, (-36 + k * 9, 20.36, 8.2), font=L.FONT_ANTON, mat=mats['stencil_white'], extrude=0.001)
    for k in range(7):
        px = -30 + k * 10
        L.cyl('pole', 0.13, 13, (px, 13.5, 6.5), mats['steel_grey'], verts=20)
        L.box('lamp', (1.2, 0.5, 0.25), (px, 13.1, 13), mats['steel_dark'], bevel=0.03)
        L.box('lampglass', (1.0, 0.4, 0.02), (px, 13.1, 12.86), mats['lamp_glow'], bevel=0)
    L.scatter_rocks(350, (-24, 24), (-2.1, 2.1), 0.3, (0.025, 0.06), mats['rock'], seed=3)
    L.scatter_rocks(120, (-24, 24), (-4.5, -2.3), 0.0, (0.02, 0.05), mats['rock'], seed=4)


def materials():
    return {
        'gravel': L.mat_gravel('gravel'),
        'rock': L.mat_concrete('rock', '#57534c', scale=8, rough=0.9),
        'ground': L.mat_gravel('ground', '#4a4741', '#6e695f', '#2f2d2a', scale=18, strength=0.5),
        'rail': L.mat_metal('rail', '#8a8580', rough=0.35, rust=0.35),
        'wheel': L.mat_metal('wheel', '#5a5550', rough=0.45, rust=0.5),
        'wood': L.mat_wood('wood', '#6b5a48', '#3a2e22', weather=0.45),
        'steel_dark': L.mat_paint('steel_dark', '#2a2c2e', rust=0.2, dirt=0.4, rough=0.55, metallic=0.3, scale=6),
        'deck_steel': L.mat_paint('deck', '#3a3d40', rust=0.2, dirt=0.5, rough=0.6, metallic=0.3, scale=6),
        'steel_grey': L.mat_metal('steelgrey', '#9aa0a4', rough=0.45, rust=0.1),
        'yellow_paint': L.mat_paint('ylw', '#E2B31B', rust=0.2, scale=6),
        'crane': L.mat_paint('crane', '#E5B21E', rust=0.07, dirt=0.4, rough=0.38, scale=6, metallic=0.15),
        'crane_dark': L.mat_paint('crane_dark', '#33363a', rust=0.06, dirt=0.4, rough=0.5, scale=6),
        'hazard': L.mat_simple('hazard', '#1b1b1b', rough=0.5),
        'grating': L.mat_metal('grating', '#6c6f72', rough=0.55, rust=0.25),
        'cable': L.mat_metal('cable', '#3a3a3a', rough=0.4),
        'glass_tint': L.mat_simple('glass', '#9fb6c2', rough=0.05, transmission=0.9, ior=1.5),
        'beacon': L.mat_simple('beacon', '#ff8a1c', rough=0.2, emission='#ff8a1c', strength=12),
        'lamp_glow': L.mat_simple('lampglow', '#fff4d6', emission='#ffe7b5', strength=6),
        'stencil_white': L.mat_simple('stencil', '#ece8df', rough=0.6),
        'stencil_dark': L.mat_simple('stencil_dk', '#1d1a16', rough=0.6),
        'plate': L.mat_metal('plate', '#c9c4b8', rough=0.3),
    }


def hazard_stripes(mat_name='hazard'):
    import bpy
    m = bpy.data.materials[mat_name]
    nt = m.node_tree
    bsdf = [n for n in nt.nodes if n.type == 'BSDF_PRINCIPLED'][0]
    tc = nt.nodes.new('ShaderNodeTexCoord')
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Rotation'].default_value = (0, 0.785, 0)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    wv = nt.nodes.new('ShaderNodeTexWave')
    wv.wave_profile = 'SAW'
    wv.inputs['Scale'].default_value = 0.9
    nt.links.new(mp.outputs[0], wv.inputs['Vector'])
    r = nt.nodes.new('ShaderNodeValToRGB')
    r.color_ramp.interpolation = 'CONSTANT'
    r.color_ramp.elements[0].color = L.srgb('#151515')
    r.color_ramp.elements[1].position = 0.5
    r.color_ramp.elements[1].color = L.srgb('#E9B512')
    nt.links.new(wv.outputs['Fac'], r.inputs[0])
    nt.links.new(r.outputs[0], bsdf.inputs['Base Color'])


def build(values, key_value=None, key_slot=None, compare_slot=None, cam='game', sun_elev=16, preview=False, tod='day', world=None):
    """world: 1-5 world state (5.12); overrides tod. None = design default (day, game look)."""
    if world is not None:
        tod = {1: 'dawn', 2: 'morning', 3: 'day', 4: 'dusk', 5: 'night'}[world]
    L.reset()
    mats = materials()
    hazard_stripes()
    n = len(values)
    track(-26, 26, 0, mats)
    for i, v in enumerate(values, start=1):
        x = slot_x(i, n)
        flatcar(x, 0, mats)
        if v is not None:
            container(x, 0, DECK_Z, v, mats, name='c%d' % i)
    if key_value is not None:
        crane(slot_x(key_slot, n), mats, key_value, hook_z=5.05)
    if tod in ('dusk', 'night'):
        mats['lamp_glow'] = L.mat_simple('lampglow2', '#fff4d6', emission='#ffc27a', strength=40)
    background(mats)
    if cam == 'menu':
        far_scenery(mats, world or 3)
    if tod == 'night':
        wet_ground(mats)
    if cam == 'menu':
        haze(tod)
    if tod == 'dawn':
        L.sky(strength=0.16, elev=1.2, rot=-60)
        L.sun(1.2, -40, strength=0.9, angle=2.0, color='#ffb88a')
    elif tod == 'morning':
        L.sky(strength=0.24, elev=8, rot=-60)
        L.sun(8, -40, strength=3.0, angle=1.2, color='#ffd6a8')
    elif tod == 'night':
        L.sky(strength=0.05, elev=-4, rot=-140)
        L.sun(25, 60, strength=0.25, angle=0.5, color='#a9c1ff')
        for k in range(7):
            px = -30 + k * 10
            L.spot((px, 13.0, 12.7), (px, 8.5, 0), 6500, angle=80, blend=0.7, color='#ffb066', radius=0.3)
        for k in range(10):
            px = 40 + k * 18
            L.spot((px, 21.0, 13.5), (px, 12, 0), 14000, angle=85, blend=0.7, color='#ffc68a', radius=0.3)
        for i in range(1, n + 1):
            L.point((slot_x(i, n), -2.6, 0.35), 18, '#ffd29a', 0.05)
        red = L.mat_simple('sig_r', '#ff2a1a', emission='#ff2a1a', strength=25)
        grn = L.mat_simple('sig_g', '#28ff6a', emission='#28ff6a', strength=25)
        for k, (sx, sy, m_) in enumerate(((30, -6.8, red), (60, -6.8, grn), (90, 12.8, red), (120, 25.8, grn))):
            L.cyl('sigpost%d' % k, 0.08, 4.0, (sx, sy, 2.0), mats['steel_dark'], verts=12)
            L.box('sighead%d' % k, (0.35, 0.3, 0.8), (sx, sy, 4.3), mats['steel_dark'], bevel=0.03)
            L.sphere('siglamp%d' % k, 0.09, (sx, sy - 0.16, 4.45), m_, sub=2)
            L.point((sx, sy - 0.5, 4.45), 4, '#ff3a2a' if m_ is red else '#3aff7a', 0.05)
    elif tod == 'dusk':
        L.sky(strength=0.12, elev=0.8, rot=-140)
        L.sun(0.8, -115, strength=1.6, angle=1.5, color='#ff8a4a')
        for k in range(7):
            px = -30 + k * 10
            L.spot((px, 13.0, 12.7), (px, 8.5, 0), 5200, angle=80, blend=0.7, color='#ffb066', radius=0.3)
        for i in range(1, n + 1):
            L.point((slot_x(i, n), -2.6, 0.35), 18, '#ffd29a', 0.05)
    else:
        L.sky(strength=0.28, elev=sun_elev, rot=-140)
        L.sun(sun_elev, -115, strength=3.8, angle=1.2, color='#ffdcb4')
    if compare_slot is not None:
        cx = slot_x(compare_slot, n)
        L.spot((slot_x(key_slot, n) - 0.3, -1.2, 9.6), (cx, -1.3, 2.5), 900, angle=24, blend=0.5, color='#ffd27a')
    if cam == 'game':
        L.camera((-1.0, -27.5, 8.6), (0.6, 0.6, 4.3), lens=34, fstop=11, focus=(0, -1, 2.5))
    elif cam == 'wide':
        L.camera((-1.0, -27.5, 8.6), (0.6, 0.6, 4.3), lens=34 * 1600 / 2000, fstop=11, focus=(0, -1, 2.5))
    elif cam == 'menu':
        L.camera((-20.0, -15.0, 3.2), (4.0, 1.0, 4.2), lens=30, fstop=5.6, focus=(-9, -1, 2.5))
    elif cam == 'detail':
        L.camera((-15.0, -8.2, 2.5), (-10.4, 0, 2.3), lens=55, fstop=4, focus=(-10.75, -1.2, 2.4))
    return mats


if __name__ == '__main__':
    import argparse
    ap = argparse.ArgumentParser()
    ap.add_argument('--out', required=True)
    ap.add_argument('--cam', default='game')
    ap.add_argument('--w', type=int, default=1600)
    ap.add_argument('--h', type=int, default=900)
    ap.add_argument('--samples', type=int, default=64)
    ap.add_argument('--state', default='predict')
    ap.add_argument('--exposure', type=float, default=0.0)
    ap.add_argument('--elev', type=float, default=16)
    ap.add_argument('--tod', default='day')
    ap.add_argument('--world', type=int, default=None)
    ap.add_argument('--plate', action='store_true')
    a = ap.parse_args(sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else sys.argv[1:])
    if a.state == 'predict':
        build([2, 4, 5, 6, None, 3], key_value=1, key_slot=5, compare_slot=4, cam=a.cam, sun_elev=a.elev, tod=a.tod, world=a.world)
    elif a.state == 'run':
        build([1, 4, 6, None, 3, 2], key_value=5, key_slot=4, compare_slot=3, cam=a.cam, sun_elev=a.elev, tod=a.tod, world=a.world)
    elif a.state == 'start':
        build([5, 2, 4, 6, 1, 3], cam=a.cam, sun_elev=a.elev, tod=a.tod, world=a.world)
    elif a.state == 'sorted':
        build([1, 2, 3, 4, 5, 6], cam=a.cam, sun_elev=a.elev, world=a.world)
    exp = a.exposure + ({1: 0.4, 5: 1.6}.get(a.world, 0.0) if a.world else 0.0)
    L.render_setup(a.w, a.h, a.samples, exposure=exp)
    if a.plate:
        L.plate_camera()
    import time
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
@@@END FILE
tools/art/scenes2.py  (54022 bájt)
@@@BEGIN FILE path=tools/art/scenes2.py sha256=81b293f30d3211b20f38dfbb3d52942de64032e426e8fa6e8c9121c361bb4fab encoding=text eol=lf mode=644
import os, sys, math, random
import bpy
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))) if os.path.basename(os.path.dirname(os.path.abspath(__file__))) == 'gate' else os.path.dirname(os.path.abspath(__file__)))
import lib3d as L
from mathutils import Vector


# ------------------------------------------------------------------ data (computed, not drawn by hand)

def linear_probe_table(keys, m=11):
    t = [None] * m
    probes = {}
    for k in keys:
        seq = []
        for i in range(m):
            s = (k % m + i) % m
            seq.append(s)
            if t[s] is None:
                t[s] = k
                break
        probes[k] = seq
    return t, probes


class RB:
    def __init__(self):
        self.nil = {'key': None, 'red': False}
        self.root = self.nil

    def rot(self, x, left):
        a, b = ('right', 'left') if left else ('left', 'right')
        y = x[a]
        x[a] = y[b]
        if y[b] is not self.nil:
            y[b]['p'] = x
        y['p'] = x['p']
        if x['p'] is self.nil:
            self.root = y
        elif x is x['p'][b]:
            x['p'][b] = y
        else:
            x['p'][a] = y
        y[b] = x
        x['p'] = y

    def insert(self, k, fix=True):
        z = {'key': k, 'red': True, 'left': self.nil, 'right': self.nil, 'p': self.nil}
        y, x = self.nil, self.root
        while x is not self.nil:
            y = x
            x = x['left'] if k < x['key'] else x['right']
        z['p'] = y
        if y is self.nil:
            self.root = z
        elif k < y['key']:
            y['left'] = z
        else:
            y['right'] = z
        if fix:
            self.fixup(z)
        return z

    def fixup(self, z):
        while z['p']['red']:
            pl = z['p'] is z['p']['p']['left']
            u = z['p']['p']['right'] if pl else z['p']['p']['left']
            if u['red']:
                z['p']['red'] = False
                u['red'] = False
                z['p']['p']['red'] = True
                z = z['p']['p']
            else:
                if z is (z['p']['right'] if pl else z['p']['left']):
                    z = z['p']
                    self.rot(z, pl)
                z['p']['red'] = False
                z['p']['p']['red'] = True
                self.rot(z['p']['p'], not pl)
        self.root['red'] = False

    def layout(self):
        out = []
        idx = [0]

        def walk(n, d):
            if n is self.nil:
                return
            walk(n['left'], d + 1)
            n['x'] = idx[0]
            n['d'] = d
            idx[0] += 1
            out.append(n)
            walk(n['right'], d + 1)
        walk(self.root, 0)
        return out


def heap_build(a):
    a = list(a)
    n = len(a)

    def heapify(i):
        l, r = 2 * i + 1, 2 * i + 2
        g = i
        if l < n and a[l] > a[g]:
            g = l
        if r < n and a[r] > a[g]:
            g = r
        if g != i:
            a[i], a[g] = a[g], a[i]
            heapify(g)
    for i in range(n // 2 - 1, -1, -1):
        heapify(i)
    return a


# ------------------------------------------------------------------ 1. post office (hashing)

def postoffice(cam='hero'):
    L.reset()
    keys_before = [10, 22, 31, 4, 15, 28, 17, 88]
    table, probes = linear_probe_table(keys_before)
    walnut = L.mat_wood('walnut', '#6a4429', '#2c1a0f', rough=0.38, scale=3, weather=0.0)
    oak = L.mat_wood('oak', '#9b7346', '#5a3e22', rough=0.5, scale=2, weather=0.05)
    brass = L.mat_metal('brass', '#c9a05a', rough=0.22)
    paper = L.mat_paper('paper', '#efe6d2')
    paper2 = L.mat_paper('paper2', '#e9dcc0')
    ink = L.mat_simple('ink', '#1d2a44', rough=0.5)
    red = L.mat_simple('wax', '#8e1b1b', rough=0.35, coat=0.4)
    wall = L.mat_paint('plaster', '#cbbca3', rust=0.0, dirt=0.12, rough=0.92, scale=14, metallic=0.0, ao=False)
    floor = L.mat_wood('floor', '#7a5a3a', '#3e2b19', rough=0.45, scale=1.4)
    marble = L.mat_concrete('marble', '#d9d4cb', scale=1.2, rough=0.25, stains=0.1)
    m = 11
    cw, ch, cd = 0.36, 0.32, 0.42
    W = m * cw + 0.08
    L.box('wall', (12, 0.2, 6), (0, 0.75, 3), wall, bevel=0)
    L.box('floor', (12, 8, 0.1), (0, -2, -0.05), floor, bevel=0)
    base_z = 1.15
    L.box('cab_back', (W, 0.03, 1.35), (0, cd / 2, base_z + 0.62), walnut, bevel=0.005)
    L.box('cab_body', (W + 0.12, cd + 0.06, 1.0), (0, 0, base_z - 0.52), walnut, bevel=0.015)
    for r in range(3):
        L.box('shelf', (W, cd, 0.025), (0, 0, base_z + r * (ch + 0.1) - 0.01), walnut, bevel=0.004)
    L.box('top', (W + 0.16, cd + 0.1, 0.06), (0, 0, base_z + 2 * (ch + 0.1) + 0.06), walnut, bevel=0.015)
    for i in range(m + 1):
        L.box('div', (0.02, cd, 2 * (ch + 0.1)), (-W / 2 + 0.04 + i * cw, 0, base_z + (ch + 0.1) - 0.01), walnut, bevel=0.003)
    for i in range(m):
        x = -W / 2 + 0.04 + (i + 0.5) * cw
        L.box('plate%d' % i, (0.13, 0.008, 0.06), (x, -cd / 2 - 0.004, base_z - 0.045), brass, bevel=0.004)
        L.text('pn%d' % i, str(i), 0.045, (x, -cd / 2 - 0.0095, base_z - 0.045), font=L.FONT_INTER_B, mat=L.mat_simple('engr', '#3b2a12', rough=0.4), extrude=0.0005)
        k = table[i]
        if k is not None:
            env = L.box('env%d' % i, (0.27, 0.006, 0.19), (x, -0.02, base_z + 0.12), paper if i % 2 else paper2, bevel=0.002, rot=(math.radians(-8), 0, 0))
            L.text('ek%d' % i, str(k), 0.08, (x, -0.0228, base_z + 0.13), font=L.FONT_INTER_B, mat=ink, extrude=0.0002, rot=(math.radians(90 - 8), 0, 0))
        for e in range(random.randint(0, 2)):
            L.box('old%d_%d' % (i, e), (0.25, 0.004, 0.17), (x + random.uniform(-0.02, 0.02), 0.05 + e * 0.02, base_z + ch + 0.1 + 0.1), paper2, bevel=0.002, rot=(math.radians(-6), 0, math.radians(random.uniform(-4, 4))))
    L.box('counter', (W + 1.4, 0.75, 0.06), (0, -1.05, 1.0), marble, bevel=0.01)
    L.box('counter_body', (W + 1.3, 0.65, 0.95), (0, -1.0, 0.5), oak, bevel=0.01)
    new_key = 59
    L.box('newenv', (0.30, 0.2, 0.006), (0.35, -1.0, 1.034), paper, bevel=0.002, rot=(0, 0, math.radians(-12)))
    L.text('newk', str(new_key), 0.08, (0.35, -1.0, 1.038), font=L.FONT_INTER_B, mat=ink, extrude=0.0003, rot=(0, 0, math.radians(-12)))
    L.cyl('seal', 0.025, 0.008, (0.45, -0.95, 1.04), red, verts=24)
    L.cyl('stamp_h', 0.035, 0.12, (-0.6, -1.0, 1.1), oak, verts=24)
    L.cyl('stamp_b', 0.05, 0.03, (-0.6, -1.0, 1.045), brass, verts=32)
    L.cyl('ink_pad', 0.11, 0.025, (-0.85, -1.05, 1.045), L.mat_metal('tin', '#6b6f72', 0.4), verts=40)
    L.box('ledger', (0.42, 0.3, 0.035), (-1.6, -1.1, 1.05), L.mat_simple('leather', '#5a2a1a', rough=0.6), bevel=0.006, rot=(0, 0, math.radians(8)))
    L.cyl('lamp_base', 0.09, 0.03, (1.75, -1.05, 1.045), brass, verts=32)
    L.rod('lamp_arm', (1.75, -1.05, 1.06), (1.6, -1.0, 1.55), 0.012, brass)
    L.cyl('lamp_shade', 0.14, 0.12, (1.55, -1.0, 1.6), L.mat_simple('green_glass', '#1f5a3a', rough=0.15, coat=0.6), verts=32, r2=0.05)
    L.point((1.55, -1.0, 1.5), 40, '#ffcf8a', 0.04)
    L.area((-4, -3, 3.5), (0, 0, 1.4), 2.5, 600, '#dfe9ff')
    L.area((2.5, -4, 2.5), (0, 0, 1.4), 3, 120, '#ffe0b8')
    L.world_color('#20242c', 0.4)
    if cam == 'hero':
        L.camera((0.1, -5.2, 1.95), (0.0, 0, 1.5), lens=40, fstop=5.6, focus=(0, -0.2, 1.4))
    return table, probes


# ------------------------------------------------------------------ 2. forest (red-black tree)

def forest(cam='hero'):
    L.reset()
    t = RB()
    for k in [11, 2, 14, 1, 7, 15, 5, 8]:
        t.insert(k)
    z = t.insert(4, fix=False)
    nodes = t.layout()
    moss = L.mat_moss('moss')
    soil = L.mat_concrete('soil', '#4a3b2a', scale=6, rough=0.95)
    bark = L.mat_bark('bark')
    jasper = L.mat_paint('jasper', '#A3241E', rust=0.0, dirt=0.25, rough=0.18, scale=10, metallic=0.0)
    obsidian = L.mat_simple('obsidian', '#09090a', rough=0.28, coat=0.5)
    ivory = L.mat_simple('ivory', '#efe6cf', rough=0.35)
    L.box('ground', (40, 30, 0.2), (0, 2, -0.1), moss, bevel=0)
    for i in range(260):
        L.box('leaf%d' % i, (0.12, 0.06, 0.004), (random.uniform(-8, 8), random.uniform(-4, 6), 0.012), L.mat_simple('leaf%d' % (i % 4), ['#7a4a1c', '#9a6a28', '#5d3a16', '#a8562a'][i % 4], rough=0.7), bevel=0.003, rot=(0, 0, random.random() * 6.28))
    pos = {}
    sx, sy = 1.25, 1.45
    xs = [n['x'] for n in nodes]
    cx = (min(xs) + max(xs)) / 2
    for n in nodes:
        pos[id(n)] = Vector(((n['x'] - cx) * sx, 2.6 - n['d'] * sy, 0.0))
    for n in nodes:
        for c in ('left', 'right'):
            ch = n[c]
            if ch is not t.nil:
                a, b = pos[id(n)], pos[id(ch)]
                L.rod('root', (a.x, a.y, 0.06), (b.x, b.y, 0.06), 0.06, bark, verts=12)
                mid = (a + b) / 2
                L.rod('root2', (a.x, a.y, 0.05), (mid.x + 0.1, mid.y, 0.04), 0.035, bark, verts=10)
    for n in nodes:
        p = pos[id(n)]
        new = n is z
        if n['red']:
            L.cyl('node%d' % n['key'], 0.42, 0.2, (p.x, p.y, 0.13), jasper, verts=64, bevel=0.03, seg=3)
        else:
            L.prism('node%d' % n['key'], 0.45, 0.2, (p.x, p.y, 0.13), sides=6, mat=obsidian, rot=(0, 0, math.radians(30)), bevel=0.03)
        L.text('k%d' % n['key'], str(n['key']), 0.4, (p.x, p.y - 0.02, 0.235), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=ivory, extrude=0.004)
        L.torus('ring%d' % n['key'], 0.47 if n['red'] else 0.5, 0.02, (p.x, p.y, 0.05), soil)
        if new:
            L.point((p.x, p.y, 1.4), 6, '#ffd9a0', 0.2)
    L.scatter_rocks(80, (-6, 6), (-3, 4), 0.0, (0.03, 0.09), L.mat_concrete('pebble', '#6b665e', 6), seed=7)
    canopy = L.mat_simple('canopy', '#000000')
    nt = canopy.node_tree
    bsdf = [x for x in nt.nodes if x.type == 'BSDF_PRINCIPLED'][0]
    out = [x for x in nt.nodes if x.type == 'OUTPUT_MATERIAL'][0]
    tr = nt.nodes.new('ShaderNodeBsdfTransparent')
    mix = nt.nodes.new('ShaderNodeMixShader')
    nz = nt.nodes.new('ShaderNodeTexNoise')
    nz.inputs['Scale'].default_value = 1.6
    nz.inputs['Detail'].default_value = 6
    rp = nt.nodes.new('ShaderNodeValToRGB')
    rp.color_ramp.elements[0].position = 0.58
    rp.color_ramp.elements[1].position = 0.61
    nz.inputs['Scale'].default_value = 0.25
    nt.links.new(nz.outputs['Fac'], rp.inputs[0])
    nt.links.new(rp.outputs[0], mix.inputs[0])
    nt.links.new(bsdf.outputs[0], mix.inputs[1])
    nt.links.new(tr.outputs[0], mix.inputs[2])
    nt.links.new(mix.outputs[0], out.inputs[0])
    L.box('canopy', (60, 60, 0.01), (0, 0, 16), canopy, bevel=0)
    L.sky(strength=0.35, elev=55, rot=30)
    L.sun(55, -150, strength=4.5, angle=1.0, color='#fff0d0')
    if cam == 'hero':
        L.camera((0.0, -4.2, 11.5), (0.0, 0.25, 0.0), lens=30, fstop=11, focus=(0, 0.2, 0))
    return nodes, z


# ------------------------------------------------------------------ 3. dispatch (max-heap: tree + array)

def mat_blockwall(name, hexcolor='#b9b2a3'):
    """Painted concrete-block wall: brick texture mortar joints, roller-paint grain, scuffs."""
    m, nt, bsdf = L._nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    br = nt.nodes.new('ShaderNodeTexBrick')
    br.inputs['Scale'].default_value = 2.5
    br.inputs['Mortar Size'].default_value = 0.012
    br.inputs['Brick Width'].default_value = 0.8
    br.inputs['Row Height'].default_value = 0.4
    br.inputs['Color1'].default_value = L.srgb(hexcolor)
    br.inputs['Color2'].default_value = L.srgb('#aea796')
    br.inputs['Mortar'].default_value = L.srgb('#9c9586')
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Rotation'].default_value = (math.pi / 2, 0, 0)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    nt.links.new(mp.outputs[0], br.inputs['Vector'])
    nz, _ = L._noise(nt, 140, 6, 0.6)
    nz2, _ = L._noise(nt, 1.5, 8, 0.6)
    scuff = L._ramp(nt, nz2.outputs['Fac'], 0.35, 0.75, L.srgb('#8f887a'), (1, 1, 1, 1))
    col = L._mix(nt, 1.0, br.outputs['Color'], scuff.outputs[0], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.75
    h = L._mix(nt, 0.5, br.outputs['Fac'], nz.outputs['Fac'], 'ADD')
    nt.links.new(L._bump(nt, h, 0.35, 0.01), bsdf.inputs['Normal'])
    return m


def gauge(name, x, z, y, r, brass, face_mat, needle_mat, glass, angle=0.3):
    L.cyl(name + '_bezel', r, 0.07, (x, y - 0.035, z), brass, rot=(math.pi / 2, 0, 0), verts=48, bevel=0.008)
    L.cyl(name + '_face', r * 0.86, 0.01, (x, y - 0.075, z), face_mat, rot=(math.pi / 2, 0, 0), verts=48)
    for k in range(11):
        a = math.radians(225 - k * 27)
        L.box(name + '_t%d' % k, (0.006, 0.004, r * 0.14), (x + math.cos(a) * r * 0.7, y - 0.082, z + math.sin(a) * r * 0.7), needle_mat, bevel=0, rot=(0, -(a - math.pi / 2), 0))
    a = math.radians(225) - angle * math.radians(270)
    L.box(name + '_n', (0.008, 0.004, r * 0.7), (x + math.cos(a) * r * 0.33, y - 0.086, z + math.sin(a) * r * 0.33), needle_mat, bevel=0, rot=(0, -(a - math.pi / 2), 0))


def dispatch(cam='hero'):
    """Diszpécserközpont: 1960-as évekbeli diszpécserterem mimikai táblája (kupac = izzók)."""
    L.reset()
    data = [4, 1, 3, 2, 16, 9, 10, 14, 8, 7]
    heap = heap_build(data)
    panel = L.mat_paint('panel', '#46524b', rust=-0.9, dirt=0.3, rough=0.5, scale=7, metallic=0.0, ao=True)
    cab = L.mat_paint('cabinet', '#5a645e', rust=-0.6, dirt=0.45, rough=0.5, scale=5, metallic=0.05)
    brass = L.mat_metal('brass', '#c9a05a', rough=0.25)
    chrome = L.mat_metal('chrome', '#d8d8d8', 0.12)
    glass = L.mat_thin_glass('bulbglass', '#fff8ee', rough=0.02)
    engr = L.mat_simple('engr', '#1e170c', rough=0.4)
    enamel = L.mat_simple('enamel', '#e9e1cb', rough=0.42, coat=0.2)
    face = L.mat_paper('gface', '#efe8d6', rough=0.6)
    black = L.mat_simple('blackp', '#2a2a2a', rough=0.45)
    bakel = L.mat_simple('bakelite', '#2b2622', rough=0.25, coat=0.7)
    wall = mat_blockwall('blockwall')
    lino = L.mat_concrete('lino', '#6d6a5f', scale=2, rough=0.35, stains=0.25)
    ceil = L.mat_concrete('ceiling', '#c9c4b8', scale=1.5, rough=0.9, stains=0.15)
    # room
    L.box('wall', (24, 0.3, 8), (0, 0.55, 3.0), wall, bevel=0)
    L.box('floor', (24, 16, 0.1), (0, -6, -0.6), lino, bevel=0)
    L.box('ceiling', (24, 16, 0.1), (0, -6, 6.55), ceil, bevel=0)
    for fy in (-1.6, -5.2):
        for fx in (-3.2, 3.2):
            L.box('fixture', (3.0, 0.42, 0.12), (fx, fy, 6.42), cab, bevel=0.02)
            L.box('tube', (2.8, 0.2, 0.02), (fx, fy, 6.355), L.mat_simple('tubeglow', '#f4f6ff', emission='#eef2ff', strength=8), bevel=0)
            L.area((fx, fy, 6.33), (fx, fy, 0), 2.8, 170, '#e9efff', size_y=0.25)
    # panel in its cabinet
    L.box('cab_back', (9.6, 0.4, 5.8), (0, 0.3, 2.9), cab, bevel=0.04)
    L.box('board', (9.0, 0.12, 5.2), (0, 0.06, 2.9), panel, bevel=0.02)
    L.box('frame_t', (9.2, 0.2, 0.12), (0, 0.0, 5.55), brass, bevel=0.02)
    L.box('frame_b', (9.2, 0.2, 0.12), (0, 0.0, 0.25), brass, bevel=0.02)
    for sx in (-4.65, 4.65):
        L.box('frame_s', (0.1, 0.2, 5.4), (sx, 0.0, 2.9), brass, bevel=0.015)
    for k in range(24):
        sx = -4.4 + (k % 12) * 0.8
        sz = 5.42 if k < 12 else 0.38
        L.cyl('screw%d' % k, 0.025, 0.01, (sx, -0.005, sz), chrome, rot=(math.pi / 2, 0, 0), verts=16)
    L.box('title', (2.6, 0.012, 0.22), (0, -0.002, 5.18), enamel, bevel=0.004)
    L.text('titletx', 'CW-2  ·  220 V  ·  1964', 0.11, (0, -0.0095, 5.18), font=L.FONT_INTER_B, mat=engr, extrude=0.0006)
    # side cabinets with gauges and switches (context, outside the action-safe area)
    for side in (-1, 1):
        cx = side * 7.0
        L.box('sidecab', (4.2, 0.7, 6.0), (cx, 0.15, 2.4), cab, bevel=0.04)
        for r_ in range(3):
            for c_ in range(3):
                gauge('g%d%d%d' % (side + 1, r_, c_), cx - 1.2 + c_ * 1.2, 4.6 - r_ * 1.05, -0.2, 0.36, brass, face, black, glass, angle=((r_ * 3 + c_ * 7 + side) % 9) / 9)
        for k in range(8):
            tx = cx - 1.5 + k * 0.43
            L.box('swplate%d%d' % (side + 1, k), (0.26, 0.02, 0.34), (tx, -0.205, 1.35), chrome, bevel=0.005)
            L.rod('toggle%d%d' % (side + 1, k), (tx, -0.22, 1.35), (tx, -0.38, 1.35 + (0.1 if (k + side) % 3 else -0.1)), 0.018, chrome, verts=10)
            L.sphere('lamp%d%d' % (side + 1, k), 0.045, (tx, -0.22, 1.72), L.mat_simple('ind%d%d' % (side + 1, k), '#ffb347' if k % 3 else '#69e06b', emission='#ffb347' if k % 3 else '#69e06b', strength=4 if (k + side) % 2 else 0.0), sub=2)
    pos = []
    for i in range(len(heap)):
        d = int(math.log2(i + 1))
        k = i + 1 - 2 ** d
        span = 8.0 / (2 ** d)
        x = -4.0 + span * (k + 0.5)
        z = 4.75 - d * 1.05
        pos.append((x, z))
    for i in range(len(heap)):
        for c in (2 * i + 1, 2 * i + 2):
            if c < len(heap):
                L.rod('wire', (pos[i][0], -0.03, pos[i][1]), (pos[c][0], -0.03, pos[c][1]), 0.022, brass, verts=12)
    for i, v in enumerate(heap):
        x, z = pos[i]
        warm = 0.25 + 0.75 * v / 16
        col = '#%02x%02x%02x' % (255, int(150 + 80 * warm), int(60 + 60 * (1 - warm)))
        L.cyl('socket%d' % i, 0.3, 0.12, (x, -0.06, z), brass, rot=(math.pi / 2, 0, 0), verts=48, bevel=0.01)
        L.sphere('bulb%d' % i, 0.24, (x, -0.24, z), glass, sub=4)
        L.sphere('fil%d' % i, 0.06, (x, -0.24, z), L.mat_simple('fil%d' % i, col, emission=col, strength=1.0 + 5 * v / 16), sub=3)
        L.point((x, -0.4, z), 1.0 + 4 * v / 16, col, 0.1)
        L.box('tagrim%d' % i, (0.56, 0.012, 0.29), (x, -0.075, z - 0.44), brass, bevel=0.006)
        L.box('tag%d' % i, (0.5, 0.012, 0.23), (x, -0.083, z - 0.44), enamel, bevel=0.004)
        L.text('tv%d' % i, str(v), 0.2, (x, -0.0905, z - 0.44), font=L.FONT_INTER_B, mat=engr, extrude=0.0006)
    for i, v in enumerate(heap):
        x = -3.6 + i * 0.8
        L.box('cellrim%d' % i, (0.74, 0.03, 0.6), (x, -0.015, 0.6), brass, bevel=0.01)
        L.box('cell%d' % i, (0.66, 0.03, 0.42), (x, -0.03, 0.64), enamel, bevel=0.008)
        L.text('cv%d' % i, str(v), 0.28, (x, -0.0465, 0.64), font=L.FONT_INTER_B, mat=engr, extrude=0.001)
        L.text('ci%d' % i, str(i + 1), 0.1, (x, -0.032, 0.37), font=L.FONT_INTER_SB, mat=L.mat_simple('ciw', '#f0e6cc', rough=0.5), extrude=0.0006)
    # dispatcher console in the foreground (out of focus)
    desk = L.mat_wood('desk', '#5b3b24', '#2e1d10', rough=0.35, scale=2.5, weather=0)
    L.box('console', (11, 1.2, 0.9), (0, -3.4, -0.15), cab, bevel=0.03)
    L.box('consoletop', (11.2, 1.4, 0.06), (0, -3.4, 0.33), desk, bevel=0.01)
    L.cyl('phone_base', 0.22, 0.12, (-3.2, -3.3, 0.42), bakel, verts=40, r2=0.18)
    L.cyl('dial', 0.13, 0.02, (-3.2, -3.38, 0.49), chrome, rot=(math.radians(-30), 0, 0), verts=40)
    L.box('handset', (0.5, 0.11, 0.08), (-3.2, -3.2, 0.56), bakel, bevel=0.03)
    L.box('logbook', (0.6, 0.42, 0.04), (2.8, -3.3, 0.38), L.mat_paper('lb', '#e8dcc0'), bevel=0.004, rot=(0, 0, math.radians(-6)))
    L.cyl('mug', 0.07, 0.16, (3.6, -3.1, 0.44), L.mat_simple('mug', '#d9d2c4', rough=0.3, coat=0.4), verts=32)
    L.world_color('#0b0d12', 0.25)
    L.area((0, -4, 0.5), (0, 0, 0.8), 4, 120, '#ffe6c8')
    if cam == 'hero':
        L.camera((0.0, -15.5, 2.6), (0.0, 0, 2.75), lens=35, fstop=5.6, focus=(0, -0.2, 2.8))
    return heap


# ------------------------------------------------------------------ 4. warehouse (doubly linked list with sentinel)

def warehouse(cam='hero'):
    L.reset()
    keys = [9, 16, 4, 1]
    conc = L.mat_paint('floor', '#8a877f', rust=0.0, dirt=0.25, rough=0.6, scale=9, metallic=0.0, ao=False)
    paint = L.mat_simple('lineyel', '#d9a91e', rough=0.6)
    crate = L.mat_wood('crate', '#b08a5a', '#6a4d2c', rough=0.75, scale=3, weather=0.1)
    pallet = L.mat_wood('pallet', '#9a7a52', '#5a4128', rough=0.85, scale=2, weather=0.3)
    rack = L.mat_paint('rack', '#2e5f9e', rust=0.03, scale=8)
    beam = L.mat_paint('beam', '#e0741f', rust=0.03, scale=8)
    steel = L.mat_metal('hook', '#9aa0a4', 0.35)
    redc = L.mat_simple('next', '#c8322a', rough=0.45, coat=0.3)
    bluec = L.mat_simple('prev', '#2a6fc8', rough=0.45, coat=0.3)
    label = L.mat_paper('label', '#f4f1e8')
    ink = L.mat_simple('ink', '#111111', rough=0.5)
    L.box('floor', (40, 30, 0.1), (0, 5, -0.05), conc, bevel=0)
    for k in range(9):
        L.box('rackpost', (0.1, 0.1, 6), (-12 + k * 3, 6, 3), rack, bevel=0.01)
        L.box('rackpost', (0.1, 0.1, 6), (-12 + k * 3, 7.2, 3), rack, bevel=0.01)
    for z in (1.6, 3.2, 4.8):
        L.box('beam', (24, 0.1, 0.16), (0, 5.95, z), beam, bevel=0.01)
        L.box('beam', (24, 0.1, 0.16), (0, 7.25, z), beam, bevel=0.01)
        for k in range(8):
            L.box('stock', (2.4, 1.0, 1.1), (-10.5 + k * 3, 6.6, z + 0.63), L.mat_paint('wrap%d' % ((k + int(z)) % 3), ['#cbbfa6', '#9db0b8', '#c7b88f'][(k + int(z)) % 3], rust=0, dirt=0.3, rough=0.3, scale=3, corrugate=0.1, rib=0.05, axis='Z', metallic=0), bevel=0.06)
    slots = [-5.4, -2.7, 0.0, 2.7, 5.4]
    for i, x in enumerate(slots):
        for sx in (-1.1, 1.1):
            L.box('mark', (0.06, 2.0, 0.004), (x + sx, 0, 0.003), paint, bevel=0)
        L.text('addr%d' % i, ['NIL', '0x1A', '0x2C', '0x07', '0x3F'][i], 0.22, (x, -1.25, 0.006), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=paint, extrude=0.0005)
        L.box('pallet%d' % i, (1.5, 1.2, 0.14), (x, 0, 0.09), pallet, bevel=0.01)
        if i == 0:
            stripe = L.mat_paint('sentinel', '#1b1b1b', rust=0, scale=8)
            L.box('crate%d' % i, (1.3, 1.1, 1.0), (x, 0, 0.67), stripe, bevel=0.03)
            L.box('band', (1.32, 1.12, 0.12), (x, 0, 0.95), paint, bevel=0.01)
            L.text('lab%d' % i, 'L.nil', 0.18, (x, -0.556, 0.55), font=L.FONT_INTER_B, mat=L.mat_simple('wht', '#eeeeee', rough=0.5), extrude=0.001)
        else:
            L.box('crate%d' % i, (1.3, 1.1, 1.0), (x, 0, 0.67), crate, bevel=0.03)
            for zz in (0.25, 1.1):
                L.box('slat', (1.32, 1.12, 0.09), (x, 0, zz), crate, bevel=0.01)
            L.box('lab%d' % i, (0.6, 0.01, 0.42), (x, -0.556, 0.68), label, bevel=0.004)
            L.text('k%d' % i, str(keys[i - 1]), 0.24, (x, -0.563, 0.72), font=L.FONT_INTER_B, mat=ink, extrude=0.001)
            L.text('kk%d' % i, 'key', 0.07, (x, -0.563, 0.55), font=L.FONT_INTER_SB, mat=ink, extrude=0.0005)
        L.torus('hookN%d' % i, 0.08, 0.015, (x + 0.6, -0.4, 1.0), steel, rot=(math.pi / 2, 0, 0))
        L.torus('hookP%d' % i, 0.08, 0.015, (x - 0.6, -0.4, 0.82), steel, rot=(math.pi / 2, 0, 0))
    for i in range(5):
        a = slots[i]
        b = slots[(i + 1) % 5]
        if i < 4:
            L.rod('nextc', (a + 0.68, -0.4, 1.0), (b - 0.68, -0.4, 1.0), 0.03, redc)
            L.rod('prevc', (b - 0.6, -0.4, 0.82), (a + 0.6, -0.4, 0.82), 0.03, bluec)
    L.rod('wrapN1', (slots[4] + 0.68, -0.4, 1.0), (slots[4] + 1.2, -1.6, 0.02), 0.03, redc)
    L.rod('wrapN2', (slots[4] + 1.2, -1.6, 0.02), (slots[0] - 1.2, -1.6, 0.02), 0.03, redc)
    L.rod('wrapN3', (slots[0] - 1.2, -1.6, 0.02), (slots[0] - 0.68, -0.4, 1.0), 0.03, redc)
    L.rod('wrapP1', (slots[0] - 0.6, -0.4, 0.82), (slots[0] - 1.0, -1.85, 0.02), 0.03, bluec)
    L.rod('wrapP2', (slots[0] - 1.0, -1.85, 0.02), (slots[4] + 1.0, -1.85, 0.02), 0.03, bluec)
    L.rod('wrapP3', (slots[4] + 1.0, -1.85, 0.02), (slots[4] + 0.6, -0.4, 0.82), 0.03, bluec)
    for k in range(5):
        L.box('hb', (0.8, 0.4, 0.1), (-8 + k * 4, 2, 8.5), L.mat_simple('hbm', '#333333', rough=0.5), bevel=0.02)
        L.box('hbg', (0.7, 0.3, 0.01), (-8 + k * 4, 2, 8.44), L.mat_simple('hbl', '#ffffff', emission='#fff3dd', strength=20), bevel=0)
    L.world_color('#30343a', 0.5)
    L.area((-6, -6, 7), (0, 0, 0.8), 5, 900, '#ffffff')
    L.area((7, -3, 4), (0, 0, 0.8), 3, 220, '#ffe3c0')
    if cam == 'hero':
        L.camera((0.0, -12.8, 5.6), (0.0, 0.6, 0.5), lens=32, fstop=8, focus=(0, -0.4, 0.8))


# ------------------------------------------------------------------ 5. archive (B-tree, t = 3, CLRS-style root G M P X)

def mat_plaster(name, hexcolor='#b8ab95'):
    m, nt, bsdf = L._nodes(name)
    nz, tc = L._noise(nt, 2.0, 10, 0.62)
    nz2, _ = L._noise(nt, 120, 8, 0.65)
    r = L._ramp(nt, nz.outputs['Fac'], 0.3, 0.75, L.srgb('#9c8f79'), L.srgb(hexcolor))
    col = L._mix(nt, 0.25, r.outputs[0], nz2.outputs['Color'], 'OVERLAY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.88
    h = L._mix(nt, 0.6, nz.outputs['Fac'], nz2.outputs['Fac'], 'ADD')
    nt.links.new(L._bump(nt, h, 0.3, 0.02), bsdf.inputs['Normal'])
    return m


def mat_boxboard(name, hexcolor):
    m, nt, bsdf = L._nodes(name)
    nz, tc = L._noise(nt, 40, 6, 0.6)
    c = L.srgb(hexcolor)
    r = L._ramp(nt, nz.outputs['Fac'], 0.3, 0.75, (c[0] * 0.75, c[1] * 0.75, c[2] * 0.75, 1), c)
    nt.links.new(r.outputs[0], bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.82
    nt.links.new(L._bump(nt, nz.outputs['Fac'], 0.15, 0.003), bsdf.inputs['Normal'])
    return m


def archive(cam='hero'):
    """Archívum: alagsori levéltár (B-fa = polcok, kulcsok = dobozok)."""
    L.reset()
    root = ['G', 'M', 'P', 'X']
    kids = [['A', 'C', 'D', 'E'], ['J', 'K'], ['N', 'O'], ['R', 'S', 'T', 'U', 'V'], ['Y', 'Z']]
    oak = L.mat_wood('oak', '#8f6a42', '#4c331c', rough=0.45, scale=2.5, weather=0.15)
    panelwood = L.mat_wood('wainscot', '#6e4e30', '#3a2614', rough=0.4, scale=1.6, weather=0.1)
    brass = L.mat_metal('brass', '#c29a55', rough=0.25)
    floor = L.mat_wood('parquet', '#6a4b2e', '#2e1e10', rough=0.28, scale=1.2)
    wall = mat_plaster('plaster', '#b3a58c')
    ceil = mat_plaster('ceiling', '#cfc6b4')
    ink = L.mat_simple('ink', '#1a1a1a', rough=0.5)
    shade = L.mat_simple('shade', '#2a4a2a', rough=0.3, coat=0.5)
    cord = L.mat_simple('cord', '#2b2723', rough=0.6)
    boxcols = ['#7a8a6a', '#8a6f55', '#6d7a86', '#9a8a6a', '#7f6a7a']
    random.seed(5)
    # room shell
    L.box('wall', (22, 0.2, 7), (0, 1.0, 3.0), wall, bevel=0)
    L.box('wainscot', (22, 0.06, 1.05), (0, 0.88, -0.02), panelwood, bevel=0.005)
    L.box('chairrail', (22, 0.1, 0.07), (0, 0.85, 0.53), oak, bevel=0.01)
    for k in range(28):
        L.box('wpanel%d' % k, (0.7, 0.02, 0.75), (-10.5 + k * 0.78, 0.845, -0.02), panelwood, bevel=0.01)
    L.box('floor', (22, 12, 0.1), (0, -4, -0.55), floor, bevel=0)
    L.box('ceiling', (22, 12, 0.1), (0, -4, 5.6), ceil, bevel=0)
    L.box('beam', (22, 0.35, 0.3), (0, -2.0, 5.45), oak, bevel=0.02)
    # conduit along the wall
    L.rod('conduit', (-11, 0.86, 4.9), (11, 0.86, 4.9), 0.03, L.mat_metal('conduit', '#8d8a84', rough=0.4, rust=0.2))

    def shelf(x, z, keys, w_unit=0.37):
        n = len(keys)
        w = max(2, n) * w_unit + 0.3
        L.box('board', (w, 0.55, 0.05), (x, 0.55, z), oak, bevel=0.008)
        L.box('back', (w, 0.03, 0.62), (x, 0.82, z + 0.33), oak, bevel=0.004)
        L.box('top', (w, 0.55, 0.04), (x, 0.55, z + 0.66), oak, bevel=0.008)
        for sx in (-w / 2, w / 2):
            L.box('side', (0.05, 0.55, 0.7), (x + sx, 0.55, z + 0.33), oak, bevel=0.006)
            L.box('bracket', (0.04, 0.4, 0.3), (x + sx * 0.8, 0.62, z - 0.17), brass, bevel=0.004)
        for i, k in enumerate(keys):
            bx = x - (n - 1) * w_unit / 2 + i * w_unit + random.uniform(-0.01, 0.01)
            ob = L.box('box_' + k, (w_unit - 0.05, 0.42, 0.48), (bx, 0.5 + random.uniform(-0.02, 0.02), z + 0.27), mat_boxboard('bx%s' % k, boxcols[ord(k) % 5]), bevel=0.012)
            ob.rotation_euler = (0, 0, math.radians(random.uniform(-1.2, 1.2)))
            L.box('lblh_' + k, (0.24, 0.006, 0.2), (bx, 0.287, z + 0.34), brass, bevel=0.002)
            L.box('lbl_' + k, (0.2, 0.004, 0.16), (bx, 0.282, z + 0.34), L.mat_paper('lbl', '#f2ecdc'), bevel=0.002)
            L.text('t_' + k, k, 0.11, (bx, 0.279, z + 0.34), font=L.FONT_INTER_B, mat=ink, extrude=0.0005)
            L.cyl('pull_' + k, 0.025, 0.02, (bx, 0.29, z + 0.13), brass, rot=(math.pi / 2, 0, 0), verts=20)
        L.box('plate', (0.5, 0.01, 0.06), (x, 0.27, z - 0.005), brass, bevel=0.003)
        return w
    shelf(0, 2.9, root)
    xs = [-4.2, -1.95, -0.1, 2.05, 4.45]
    for x, keys in zip(xs, kids):
        shelf(x, 0.9, keys)
    for x in xs:
        L.rod('cord', (x * 0.25, 0.3, 2.88), (x, 0.3, 1.58), 0.012, brass, verts=8)
        L.cyl('eye_t', 0.03, 0.02, (x * 0.25, 0.29, 2.88), brass, rot=(math.pi / 2, 0, 0), verts=16)
        L.cyl('eye_b', 0.03, 0.02, (x, 0.29, 1.58), brass, rot=(math.pi / 2, 0, 0), verts=16)
    # card catalogue cabinets at both sides
    for side in (-1, 1):
        cx = side * 8.2
        L.box('catalog', (2.6, 0.8, 2.6), (cx, 0.45, 0.75), oak, bevel=0.02)
        for r_ in range(6):
            for c_ in range(5):
                dx, dz = cx - 1.0 + c_ * 0.5, 1.8 - r_ * 0.38
                L.box('drawer', (0.44, 0.02, 0.32), (cx - 1.0 + c_ * 0.5, 0.04, 1.8 - r_ * 0.38), oak, bevel=0.006)
                L.box('dlbl', (0.12, 0.004, 0.06), (dx, 0.027, dz + 0.06), brass, bevel=0.001)
                L.cyl('dpull', 0.018, 0.02, (dx, 0.02, dz - 0.06), brass, rot=(math.pi / 2, 0, 0), verts=12)
        L.box('catalog_top', (2.7, 0.85, 0.06), (cx, 0.45, 2.08), oak, bevel=0.01)
    # rolling ladder
    L.rod('ladder_rail', (-11, 0.65, 4.3), (11, 0.65, 4.3), 0.025, brass)
    for lx in (-6.25, -5.75):
        L.rod('ladder_side', (lx, 0.62, 4.3), (lx, -0.4, -0.5), 0.03, oak)
    for k in range(9):
        t = (k + 0.5) / 9
        L.rod('rung', (-6.25, 0.62 - 1.02 * t, 4.3 - 4.8 * t), (-5.75, 0.62 - 1.02 * t, 4.3 - 4.8 * t), 0.018, oak)
    # pendant lamps with cords
    for k in range(3):
        lx = -3 + k * 3
        L.rod('lampcord', (lx, -0.6, 5.55), (lx, -0.6, 4.72), 0.008, cord, verts=8)
        L.cyl('lampshade', 0.28, 0.2, (lx, -0.6, 4.6), shade, verts=32, r2=0.08)
        L.sphere('lampbulb', 0.06, (lx, -0.6, 4.5), L.mat_simple('bulbw', '#fff1d8', emission='#ffd9a0', strength=12), sub=2)
        L.point((lx, -0.6, 4.45), 70, '#ffc884', 0.05)
    # reading table in the foreground (out of focus)
    L.box('table', (3.4, 1.2, 0.06), (-2.6, -3.8, 0.3), oak, bevel=0.01)
    for tx in (-4.1, -1.1):
        for ty in (-4.3, -3.3):
            L.box('leg', (0.07, 0.07, 0.85), (tx, ty, -0.12), oak, bevel=0.005)
    L.box('openbox', (0.5, 0.36, 0.3), (-2.9, -3.7, 0.48), L.mat_paper('ob', '#8a6f55'), bevel=0.01, rot=(0, 0, math.radians(14)))
    L.box('papers', (0.42, 0.3, 0.012), (-2.2, -3.9, 0.34), L.mat_paper('pp', '#eee6d2'), bevel=0.002, rot=(0, 0, math.radians(-8)))
    # window light from the left (out of frame), cool daylight raking the wall
    L.area((-12, -3.5, 3.6), (0, 0.8, 2.0), 3.5, 1500, '#dfe8ff', size_y=2.0)
    L.world_color('#14110e', 0.3)
    L.area((0, -6, 2.5), (0, 0.5, 2), 6, 60, '#ffe7c7')
    if cam == 'hero':
        L.camera((0.6, -12.8, 2.2), (0.0, 0.5, 2.05), lens=32, fstop=5.6, focus=(0, 0.3, 1.9))


# ------------------------------------------------------------------ 6. drafting office (DP table, top-down)

def drafting(cam='hero'):
    L.reset()
    desk = L.mat_wood('desk', '#6e4a2c', '#2f1d10', rough=0.35, scale=2, weather=0)
    blue = L.mat_paper('blueprint', '#1f4f8c', rough=0.75, fibers=0.08)
    nt = blue.node_tree
    bsdf = [x for x in nt.nodes if x.type == 'BSDF_PRINCIPLED'][0]
    tc = nt.nodes.new('ShaderNodeTexCoord')
    br = nt.nodes.new('ShaderNodeTexBrick')
    br.inputs['Scale'].default_value = 3
    br.inputs['Mortar Size'].default_value = 0.006
    br.offset = 0
    br.squash = 1
    br.inputs['Brick Width'].default_value = 0.1
    br.inputs['Row Height'].default_value = 0.1
    br.inputs['Color1'].default_value = L.srgb('#143a6e')
    br.inputs['Color2'].default_value = L.srgb('#133769')
    br.inputs['Mortar'].default_value = L.srgb('#3f6ea8')
    nt.links.new(tc.outputs['Object'], br.inputs['Vector'])
    nt.links.new(br.outputs['Color'], bsdf.inputs['Base Color'])
    L.box('desk', (3.4, 2.2, 0.06), (0, 0, -0.03), desk, bevel=0.01)
    L.box('sheet', (1.9, 1.25, 0.002), (-0.15, 0.0, 0.002), blue, bevel=0)
    L.box('ruler', (1.6, 0.06, 0.01), (-0.15, -0.72, 0.008), L.mat_simple('ruler', '#e8e2d0', rough=0.3, coat=0.3), bevel=0.003, rot=(0, 0, math.radians(2)))
    for k in range(32):
        L.box('tick%d' % k, (0.003, 0.02 if k % 5 else 0.035, 0.001), (-0.9 + k * 0.05, -0.7, 0.0135), L.mat_simple('tk', '#222222'), bevel=0)
    L.cyl('pencil', 0.006, 0.2, (1.1, -0.35, 0.008), L.mat_simple('pencil', '#d9b11e', rough=0.35, coat=0.4), rot=(0, math.pi / 2, math.radians(25)), verts=6)
    L.cyl('pencil_tip', 0.006, 0.03, (1.0, -0.4, 0.008), L.mat_wood('tip', '#d8b884', '#a8854f'), rot=(0, math.pi / 2, math.radians(25)), verts=6, r2=0.001)
    L.cyl('mug', 0.06, 0.11, (1.25, 0.5, 0.055), L.mat_simple('ceramic', '#e9e6df', rough=0.15, coat=0.5), verts=48)
    L.cyl('coffee', 0.054, 0.005, (1.25, 0.5, 0.1), L.mat_simple('coffee', '#2b1708', rough=0.05), verts=48)
    L.box('eraser', (0.06, 0.025, 0.012), (1.0, 0.1, 0.006), L.mat_simple('eraser', '#e47b8a', rough=0.8), bevel=0.003, rot=(0, 0, math.radians(-20)))
    L.cyl('compass_pivot', 0.01, 0.05, (0.95, -0.1, 0.03), L.mat_metal('steel', '#c7c7c7', 0.2), verts=16)
    L.rod('compass_leg1', (0.95, -0.1, 0.05), (0.85, -0.16, 0.002), 0.004, L.mat_metal('steel2', '#c7c7c7', 0.2))
    L.rod('compass_leg2', (0.95, -0.1, 0.05), (1.06, -0.18, 0.002), 0.004, L.mat_metal('steel3', '#c7c7c7', 0.2))
    p = [30, 35, 15, 5, 10, 20, 25]
    nm = len(p) - 1
    m = [[0] * (nm + 1) for _ in range(nm + 1)]
    sp = [[0] * (nm + 1) for _ in range(nm + 1)]
    for ln in range(2, nm + 1):
        for i in range(1, nm - ln + 2):
            j = i + ln - 1
            m[i][j] = 10 ** 12
            for k in range(i, j):
                q = m[i][k] + m[k + 1][j] + p[i - 1] * p[k] * p[j]
                if q < m[i][j]:
                    m[i][j] = q
                    sp[i][j] = k
    assert m[1][nm] == 15125
    chalk = L.mat_simple('chalk', '#e9f1ff', rough=0.85)
    dim = L.mat_simple('chalkdim', '#9fbbe0', rough=0.85)
    hi = L.mat_simple('marker', '#ff9b3d', rough=0.6)
    z = 0.0036
    cs = 0.15
    gx0, gy0 = -1.02, 0.36
    L.text('mt', 'm[i, j]', 0.045, (gx0, gy0 + 0.13, z), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=chalk, extrude=0.0002, align='LEFT')
    for j in range(1, nm + 1):
        L.text('mj%d' % j, 'j=%d' % j, 0.03, (gx0 + (j - 0.5) * cs, gy0 + 0.045, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=dim, extrude=0.0002)
    for i in range(1, nm + 1):
        L.text('mi%d' % i, 'i=%d' % i, 0.03, (gx0 - 0.06, gy0 - (i - 0.5) * cs, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=dim, extrude=0.0002)
        for j in range(i, nm + 1):
            cx, cy = gx0 + (j - 0.5) * cs, gy0 - (i - 0.5) * cs
            for (dx, dy, w, h) in ((0, cs / 2, cs, 0.003), (0, -cs / 2, cs, 0.003), (-cs / 2, 0, 0.003, cs), (cs / 2, 0, 0.003, cs)):
                L.box('ml', (w, h, 0.0005), (cx + dx, cy + dy, 0.0033), dim, bevel=0)
            L.text('mv%d%d' % (i, j), str(m[i][j]), 0.036, (cx, cy, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=chalk, extrude=0.0002)
    ring = L.torus('mring', 0.072, 0.004, (gx0 + (nm - 0.5) * cs, gy0 - 0.5 * cs, 0.0038), hi)
    ring.scale = (1.0, 0.62, 0.15)
    sx0, sy0, ss = 0.12, 0.36, 0.115
    L.text('st', 's[i, j]', 0.045, (sx0, sy0 + 0.13, z), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=chalk, extrude=0.0002, align='LEFT')
    for i in range(1, nm):
        for j in range(i + 1, nm + 1):
            cx, cy = sx0 + (j - 1.5) * ss, sy0 - (i - 0.5) * ss
            for (dx, dy, w, h) in ((0, ss / 2, ss, 0.003), (0, -ss / 2, ss, 0.003), (-ss / 2, 0, 0.003, ss), (ss / 2, 0, 0.003, ss)):
                L.box('sl', (w, h, 0.0005), (cx + dx, cy + dy, 0.0033), dim, bevel=0)
            L.text('sv%d%d' % (i, j), str(sp[i][j]), 0.04, (cx, cy, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=chalk, extrude=0.0002)
    L.text('pv', 'p = (30, 35, 15, 5, 10, 20, 25)', 0.042, (sx0, -0.24, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=chalk, extrude=0.0002, align='LEFT')
    L.text('par', '((A1 (A2 A3)) ((A4 A5) A6))', 0.05, (sx0, -0.33, z), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=hi, extrude=0.0002, align='LEFT')
    L.text('res', 'm[1,6] = 15125', 0.05, (sx0, -0.42, z), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=chalk, extrude=0.0002, align='LEFT')
    L.box('titleblk', (0.42, 0.1, 0.0005), (0.57, -0.56, 0.0033), dim, bevel=0)
    L.text('tb1', 'CW-7 / T34', 0.026, (0.57, -0.54, z), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=L.mat_simple('tbk', '#163c70'), extrude=0.0002)
    L.text('tb2', 'n = 6  ·  1 : 1', 0.025, (0.57, -0.585, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=L.mat_simple('tbk2', '#163c70'), extrude=0.0002)
    L.world_color('#16120e', 0.4)
    L.area((-1.5, 0.8, 2.2), (0, 0, 0), 1.2, 90, '#ffe2bd')
    L.area((1.5, -1.0, 2.5), (0, 0, 0), 2.0, 40, '#dde6ff')
    if cam == 'hero':
        L.camera((0.0, 0.0, 3.2), (0.0, 0.0001, 0.0), lens=50, ortho=2.9)


# ------------------------------------------------------------------ 7. signal tower (pattern matching)

def tower(cam='hero'):
    L.reset()
    T = 'abababacaba'
    P = 'ababaca'
    shift = 2
    paper = L.mat_paper('tape', '#e2d3b2')
    ink = L.mat_simple('ink', '#1b1b1b', rough=0.5)
    brass = L.mat_metal('brass', '#c69b52', rough=0.25)
    dark = L.mat_paint('panel', '#1d2226', rust=0, dirt=0.3, scale=6, metallic=0.4)
    cw = 0.34
    n = len(T)
    x0 = -(n - 1) * cw / 2
    L.box('desk', (8, 3, 0.1), (0, 0.5, -0.05), L.mat_wood('desk', '#4e3420', '#1e120a', 0.4, 2, 0), bevel=0.01)
    L.box('tape', (n * cw + 1.4, 0.42, 0.004), (0, 0, 0.12), paper, bevel=0.001)
    for i, ch in enumerate(T):
        x = x0 + i * cw
        L.text('t%d' % i, ch, 0.2, (x, -0.02, 0.123), rot=(0, 0, 0), font=L.FONT_MONO, mat=ink, extrude=0.0003)
        L.text('ti%d' % i, str(i + 1), 0.05, (x, -0.17, 0.123), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=L.mat_simple('gr', '#6a604f'), extrude=0.0002)
        L.cyl('hole%d' % i, 0.018, 0.006, (x, 0.16, 0.121), L.mat_simple('hole', '#0a0a0a'), verts=16)
    for sx in (-(n * cw + 1.4) / 2 - 0.15, (n * cw + 1.4) / 2 + 0.15):
        L.cyl('roller', 0.16, 0.6, (sx, 0, 0.16), brass, rot=(math.pi / 2, 0, 0), verts=48)
        L.cyl('axle', 0.04, 0.8, (sx, 0, 0.16), L.mat_metal('st', '#888888', 0.3), rot=(math.pi / 2, 0, 0), verts=16)
    px0 = x0 + shift * cw
    pw = len(P) * cw
    pc = px0 + (len(P) - 1) * cw / 2
    ptape = L.mat_paper('ptape', '#e9a86a')
    L.box('ptape', (pw + 0.1, 0.3, 0.004), (pc, 0.42, 0.125), ptape, bevel=0.001)
    for i, ch in enumerate(P):
        x = px0 + i * cw
        L.text('p%d' % i, ch, 0.17, (x, 0.41, 0.128), rot=(0, 0, 0), font=L.FONT_MONO, mat=ink, extrude=0.0003)
        L.cyl('lamp%d' % i, 0.035, 0.03, (x, 0.235, 0.135), L.mat_simple('lampok', '#46d17a', emission='#46d17a', strength=9), verts=24)
        L.torus('lampring%d' % i, 0.04, 0.008, (x, 0.235, 0.15), brass)
    for sy in (0.25, 0.6):
        L.box('car_rail', (pw + 0.3, 0.035, 0.05), (pc, sy, 0.15), brass, bevel=0.008)
    for sx in (-pw / 2 - 0.15, pw / 2 + 0.15):
        L.box('car_side', (0.05, 0.4, 0.07), (pc + sx, 0.42, 0.16), brass, bevel=0.01)
        L.cyl('car_wheel', 0.05, 0.03, (pc + sx, 0.62, 0.16), brass, rot=(math.pi / 2, 0, 0), verts=24)
    L.box('track_guide', (n * cw + 1.6, 0.04, 0.03), (0, 0.66, 0.12), L.mat_metal('guide', '#7c7f82', 0.3), bevel=0.005)
    L.text('shiftlbl', 's = %d' % shift, 0.09, (pc - pw / 2 - 0.05, 0.72, 0.125), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=ink, extrude=0.0003, align='LEFT')
    for k in range(6):
        L.cyl('gauge%d' % k, 0.22, 0.05, (-2.6 + k * 1.05, 2.2, 0.95), brass, rot=(math.pi / 2 - 0.3, 0, 0), verts=48)
        L.cyl('face%d' % k, 0.19, 0.01, (-2.6 + k * 1.05, 2.17, 0.96), L.mat_simple('face', '#efe6cf', emission='#ffe6b0', strength=0.08), rot=(math.pi / 2 - 0.3, 0, 0), verts=48)
        piv = bpy.data.objects.new('gpiv%d' % k, None)
        bpy.context.scene.collection.objects.link(piv)
        piv.location = (-2.6 + k * 1.05, 2.17, 0.96)
        piv.rotation_euler = (math.pi / 2 - 0.3, 0, 0)
        tick = L.mat_simple('tick', '#222222', rough=0.5)
        for t in range(13):
            a = math.radians(225 - t * 22.5)
            ln = 0.035 if t % 3 == 0 else 0.018
            tb = L.box('tick%d_%d' % (k, t), (0.006, ln, 0.002), (0.16 * math.cos(a) - ln / 2 * math.cos(a) * 0, 0.0, 0.0), tick)
            tb.parent = piv
            tb.location = ((0.165 - ln / 2) * math.cos(a), (0.165 - ln / 2) * math.sin(a), 0.006)
            tb.rotation_euler = (0, 0, a - math.pi / 2)
        na = math.radians(200 - k * 37)
        nd = L.box('needle%d' % k, (0.008, 0.13, 0.003), (0, 0, 0), L.mat_simple('needle', '#c0281e', rough=0.35))
        nd.parent = piv
        nd.location = (0.055 * math.cos(na), 0.055 * math.sin(na), 0.01)
        nd.rotation_euler = (0, 0, na - math.pi / 2)
        cap = L.cyl('cap%d' % k, 0.018, 0.012, (0, 0, 0), brass, verts=24)
        cap.parent = piv
        cap.location = (0, 0, 0.012)
        lb = L.text('glbl%d' % k, ['q', 'pi[q]', 'i', 'n', 'm', 'shift'][k], 0.035, (0, 0, 0), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=tick, extrude=0.0003)
        lb.parent = piv
        lb.location = (0, -0.09, 0.008)
    L.box('panel', (7, 0.3, 1.6), (0, 2.4, 0.8), dark, bevel=0.03)
    for k in range(10):
        L.sphere('valve%d' % k, 0.07, (-3 + k * 0.66, 2.22, 1.45), L.mat_simple('vl%d' % k, '#ff9a40', emission='#ff8a30', strength=8), sub=2)
    L.world_color('#0e1014', 0.3)
    L.area((-2, -3, 3), (0, 0, 0.1), 2.5, 220, '#ffe9c9')
    L.area((3, -2, 2), (0, 0, 0.1), 2, 80, '#c9dcff')
    L.area((0, 0.8, 3.2), (0, 2.3, 0.9), 2.5, 160, '#ffe2bd')
    if cam == 'hero':
        L.camera((0.0, -2.5, 2.55), (0.0, 0.95, 0.3), lens=30, fstop=8, focus=(0.0, 0.2, 0.12))


# ------------------------------------------------------------------ 8. vault (RSA)

def mat_formed_concrete(name, hexcolor='#8a857c'):
    """Board-formed concrete: plank bands, form-tie holes on a grid, pores and stains."""
    m, nt, bsdf = L._nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    wv = nt.nodes.new('ShaderNodeTexWave')
    wv.wave_type = 'BANDS'
    wv.bands_direction = 'Z'
    wv.inputs['Scale'].default_value = 1.6
    wv.inputs['Distortion'].default_value = 1.5
    wv.inputs['Detail'].default_value = 3
    nt.links.new(tc.outputs['Object'], wv.inputs['Vector'])
    vor = nt.nodes.new('ShaderNodeTexVoronoi')
    vor.inputs['Scale'].default_value = 140
    nt.links.new(tc.outputs['Object'], vor.inputs['Vector'])
    pores = L._ramp(nt, vor.outputs['Distance'], 0.0, 0.12, (0, 0, 0, 1), (1, 1, 1, 1))
    ties = nt.nodes.new('ShaderNodeTexVoronoi')
    ties.voronoi_dimensions = '2D'
    ties.inputs['Scale'].default_value = 0.9
    ties.inputs['Randomness'].default_value = 0.0
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Rotation'].default_value = (math.pi / 2, 0, 0)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    nt.links.new(mp.outputs[0], ties.inputs['Vector'])
    tie = L._ramp(nt, ties.outputs['Distance'], 0.03, 0.045, (0, 0, 0, 1), (1, 1, 1, 1))
    nz, _ = L._noise(nt, 1.2, 10, 0.65)
    nz2, _ = L._noise(nt, 30, 8, 0.6)
    nz3, _ = L._noise(nt, 220, 4, 0.7)
    base = L._ramp(nt, nz.outputs['Fac'], 0.3, 0.75, L.srgb('#6b665e'), L.srgb(hexcolor))
    col = L._mix(nt, 0.1, base.outputs[0], wv.outputs['Color'], 'OVERLAY')
    col = L._mix(nt, 0.3, col, nz2.outputs['Color'], 'OVERLAY')
    col = L._mix(nt, 0.35, col, nz3.outputs['Color'], 'OVERLAY')
    col = L._mix(nt, 0.6, col, pores.outputs[0], 'MULTIPLY')
    sw = nt.nodes.new('ShaderNodeTexWave')
    sw.wave_type = 'BANDS'
    sw.bands_direction = 'Z'
    sw.wave_profile = 'SAW'
    sw.inputs['Scale'].default_value = 1.6
    sw.inputs['Distortion'].default_value = 0.0
    nt.links.new(tc.outputs['Object'], sw.inputs['Vector'])
    groove = L._ramp(nt, sw.outputs['Fac'], 0.0, 0.025, (0, 0, 0, 1), (1, 1, 1, 1))
    col = L._mix(nt, 0.3, col, groove.outputs[0], 'MULTIPLY')
    col = L._mix(nt, 1.0, col, tie.outputs[0], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.85
    h = L._mix(nt, 0.25, pores.outputs[0], wv.outputs['Fac'], 'MULTIPLY')
    h = L._mix(nt, 1.0, h, tie.outputs[0], 'MULTIPLY')
    h = L._mix(nt, 0.3, h, nz2.outputs['Fac'], 'ADD')
    h = L._mix(nt, 0.5, h, nz3.outputs['Fac'], 'ADD')
    h = L._mix(nt, 1.0, h, groove.outputs[0], 'MULTIPLY')
    nt.links.new(L._bump(nt, h, 0.9, 0.015), bsdf.inputs['Normal'])
    return m


def vault(cam='hero'):
    L.reset()
    steel = L.mat_metal('steel', '#b3b7bb', rough=0.2, aniso=0.6, scale=14)
    dark = L.mat_metal('dsteel', '#5c6166', rough=0.35)
    brass = L.mat_metal('brass', '#c9a05a', rough=0.2)
    conc = mat_formed_concrete('wall', '#8a857c')
    engr = L.mat_simple('engr', '#1c1c1c', rough=0.4)
    L.box('wall', (14, 0.6, 8), (0, 0.5, 3.5), conc, bevel=0)
    L.box('floor', (14, 8, 0.1), (0, -3, -0.55), L.mat_concrete('fl', '#5a5650', 2, 0.6, 0.4), bevel=0)
    L.cyl('door_ring', 2.25, 0.3, (0, 0.1, 2.2), dark, rot=(math.pi / 2, 0, 0), verts=96, bevel=0.03)
    L.cyl('door', 2.0, 0.42, (0, -0.05, 2.2), steel, rot=(math.pi / 2, 0, 0), verts=96, bevel=0.04, seg=3)
    for k in range(16):
        a = k * math.pi / 8
        L.cyl('rivet%d' % k, 0.06, 0.06, (math.cos(a) * 1.82, -0.28, 2.2 + math.sin(a) * 1.82), dark, rot=(math.pi / 2, 0, 0), verts=20)
    L.cyl('dial', 0.42, 0.14, (0, -0.33, 2.55), dark, rot=(math.pi / 2, 0, 0), verts=96, bevel=0.01)
    L.cyl('dialface', 0.36, 0.02, (0, -0.41, 2.55), brass, rot=(math.pi / 2, 0, 0), verts=96)
    for k in range(10):
        a = math.pi / 2 - k * 2 * math.pi / 10
        L.text('dn%d' % k, str(k * 10), 0.06, (math.cos(a) * 0.29, -0.425, 2.55 + math.sin(a) * 0.29), rot=(math.pi / 2, 0, 0), font=L.FONT_INTER_B, mat=engr, extrude=0.0005)
    for k in range(3):
        a = k * 2 * math.pi / 3 + 0.4
        L.rod('spoke%d' % k, (0, -0.4, 1.55), (math.cos(a) * 0.62, -0.5, 1.55 + math.sin(a) * 0.62), 0.04, steel)
        L.sphere('knob%d' % k, 0.08, (math.cos(a) * 0.62, -0.5, 1.55 + math.sin(a) * 0.62), brass)
    L.cyl('hub', 0.14, 0.12, (0, -0.42, 1.55), brass, rot=(math.pi / 2, 0, 0), verts=40)
    for side in (-1, 1):
        L.box('hinge', (0.35, 0.4, 0.7), (side * 2.25, -0.1, 3.1), dark, bevel=0.03)
        L.box('hinge2', (0.35, 0.4, 0.7), (side * 2.25, -0.1, 1.3), dark, bevel=0.03)
    plates = [('n = 2773', -3.7, 3.6), ('e = 17', -3.7, 2.9), ('φ(n) = 2668', 3.7, 3.6), ('d = ?', 3.7, 2.9)]
    for txt, x, z in plates:
        L.box('pl' + txt, (1.6, 0.04, 0.42), (x, 0.17, z), brass, bevel=0.01)
        L.text('tx' + txt, txt, 0.2, (x, 0.145, z), font=L.FONT_INTER_B, mat=engr, extrude=0.001)
    L.box('keypad', (0.7, 0.12, 0.9), (3.7, 0.15, 1.5), dark, bevel=0.03)
    for r in range(4):
        for c in range(3):
            L.box('key%d%d' % (r, c), (0.15, 0.04, 0.13), (3.5 + c * 0.2, 0.08, 1.8 - r * 0.18), steel, bevel=0.01)
    L.box('led', (0.4, 0.02, 0.06), (3.7, 0.085, 1.98), L.mat_simple('led', '#ff3b30', emission='#ff3b30', strength=10), bevel=0.005)
    L.world_color('#08090b', 0.2)
    L.spot((-2.5, -5, 6.5), (0, 0, 2.2), 4200, angle=55, blend=0.6, color='#fff1dd', radius=0.4)
    L.area((4, -4, 1.5), (0, 0, 2.2), 3, 160, '#b8ccff')
    L.area((0, -6, 3.4), (0, 0.2, 3.2), 9, 420, '#ffe8c8')
    L.area((-6.5, -3.0, 3.0), (0, 0.4, 3.0), 2.0, 380, '#dfe6ff', size_y=5.0)
    if cam == 'hero':
        L.camera((0.4, -11.0, 2.4), (0.0, 0, 2.35), lens=32, fstop=6.3, focus=(0, -0.4, 2.3))


# ------------------------------------------------------------------ 9. world diorama

def diorama(cam='hero', locked_from=2):
    L.reset()
    table = L.mat_wood('table', '#5d3b22', '#22140a', rough=0.3, scale=1.5, weather=0)
    glass = L.mat_thin_glass('dome', '#ffffff', rough=0.03, ior=1.3, refl=0.45)
    colors = ['#E0A040', '#E07050', '#8C7AE6', '#4FB0C6', '#5DBB63', '#C49A6C', '#E36FA8', '#6C8CFF', '#D4AF37']
    names = ['Rendezőpályaudvar', 'Diszpécserközpont', 'Raktárváros', 'Postahivatal', 'Erdő', 'Archívum', 'Tervezőiroda', 'Jeltorony', 'Trezor']
    L.box('table', (14, 10, 0.2), (0, 0, -0.1), table, bevel=0.02)
    pos = [(-3.2, -1.6), (-1.1, -2.1), (1.1, -1.7), (3.2, -1.2), (-2.4, 0.4), (0.0, 0.0), (2.3, 0.6), (-1.0, 2.1), (1.3, 2.4)]
    for i, ((x, y), c, nm) in enumerate(zip(pos, colors, names)):
        L.prism('plinth%d' % i, 0.95, 0.35, (x, y, 0.175), sides=6, mat=L.mat_concrete('pl%d' % i, '#b9b2a6', 3, 0.7, 0.2), rot=(0, 0, math.radians(30)), bevel=0.03)
        L.prism('band%d' % i, 0.97, 0.06, (x, y, 0.3), sides=6, mat=L.mat_simple('bd%d' % i, c, rough=0.35, coat=0.3), rot=(0, 0, math.radians(30)), bevel=0.01)
        top = 0.36
        if i == 0:
            L.box('mini_car', (0.8, 0.3, 0.06), (x, y, top + 0.06), L.mat_paint('mc', '#33363a', 0, scale=8), bevel=0.01)
            L.box('mini_cont', (0.55, 0.26, 0.26), (x, y, top + 0.22), L.mat_paint('mct', '#B23A2E', 0.05, corrugate=0.5, rib=0.02, scale=20), bevel=0.01)
            for s in (-0.12, 0.12):
                L.box('mini_rail', (1.4, 0.02, 0.02), (x, y + s, top + 0.01), L.mat_metal('mr', '#999999', 0.3), bevel=0)
        elif i == 1:
            for k, (dx, dz) in enumerate(((0, 0.45), (-0.25, 0.25), (0.25, 0.25))):
                L.sphere('mini_bulb%d' % k, 0.09, (x + dx, y, top + dz), L.mat_simple('mb%d' % k, '#ffcf70', emission='#ffb347', strength=6), sub=3)
            L.box('mini_board', (0.9, 0.05, 0.6), (x, y + 0.12, top + 0.3), L.mat_concrete('mbd', '#2a2e33', 6), bevel=0.01)
        elif i == 2:
            for k in range(3):
                L.box('mini_crate%d' % k, (0.25, 0.25, 0.22), (x - 0.3 + k * 0.3, y, top + 0.11), L.mat_wood('mcr', '#b08a5a', '#6a4d2c', 0.7, 6), bevel=0.01)
        elif i == 3:
            L.box('mini_cab', (0.9, 0.25, 0.5), (x, y + 0.1, top + 0.25), L.mat_wood('mw', '#6a4429', '#2c1a0f', 0.4, 6), bevel=0.01)
            L.box('mini_env', (0.3, 0.2, 0.01), (x - 0.1, y - 0.25, top + 0.01), L.mat_paper('me'), bevel=0.002, rot=(0, 0, 0.3))
        elif i == 4:
            L.cyl('mini_trunk', 0.06, 0.4, (x, y, top + 0.2), L.mat_bark('mbk'), verts=16)
            L.sphere('mini_crown', 0.32, (x, y, top + 0.6), L.mat_moss('mcrown'), sub=3)
            L.cyl('mini_disc', 0.12, 0.05, (x + 0.4, y - 0.2, top + 0.025), L.mat_simple('mj', '#A3241E', rough=0.2, coat=0.6), verts=32)
        elif i == 5:
            L.box('mini_shelf', (0.9, 0.3, 0.55), (x, y + 0.05, top + 0.27), L.mat_wood('ms', '#8f6a42', '#4c331c', 0.45, 6), bevel=0.01)
        elif i == 6:
            L.cyl('mini_roll', 0.06, 0.8, (x, y, top + 0.06), L.mat_paper('mbp', '#2a5a9a'), rot=(0, math.pi / 2, 0.4), verts=24)
            L.box('mini_sheet', (0.6, 0.45, 0.004), (x + 0.1, y + 0.2, top + 0.003), L.mat_paper('msh', '#2a5a9a'), bevel=0, rot=(0, 0, -0.2))
        elif i == 7:
            L.cyl('mini_mast', 0.03, 0.9, (x, y, top + 0.45), L.mat_metal('mm', '#888888', 0.3), verts=12)
            for k in range(3):
                L.rod('mini_strut%d' % k, (x, y, top + 0.85), (x + 0.3 * math.cos(k * 2.1), y + 0.3 * math.sin(k * 2.1), top), 0.012, L.mat_metal('mm2', '#888888', 0.3))
            L.sphere('mini_light', 0.04, (x, y, top + 0.92), L.mat_simple('ml', '#ff4a3a', emission='#ff4a3a', strength=10), sub=2)
        elif i == 8:
            L.cyl('mini_vault', 0.38, 0.12, (x, y + 0.05, top + 0.42), L.mat_metal('mv', '#a9adb1', 0.25), rot=(math.pi / 2, 0, 0), verts=48)
            L.box('mini_block', (0.95, 0.3, 0.84), (x, y + 0.2, top + 0.42), L.mat_concrete('mvb', '#77736c', 4), bevel=0.01)
        if i >= locked_from:
            d = L.sphere('dome%d' % i, 0.85, (x, y, top), glass, sub=4)
            d.scale = (1, 1, 0.9)
            L.torus('domering%d' % i, 0.86, 0.025, (x, y, top + 0.01), L.mat_metal('dr', '#b9b2a4', 0.3))
    L.world_color('#b8ada0', 0.1)
    L.area((-4, -5, 6), (0, 0, 0), 4, 2100, '#ffe4c4')
    L.area((0, -2, 5), (0, 0, 0), 3, 700, '#ffffff')
    L.area((5, 3, 4), (0, 0, 0), 3, 450, '#c9d6ff')
    L.area((0, 0, 9), (0, 0, 0), 12, 900, '#f4efe6')
    if cam == 'hero':
        L.camera((0.0, -8.4, 7.4), (0.0, 0.1, 0.2), lens=40, fstop=2.8, focus=(0, -0.6, 0.3))
    return names


SCENES = {'postoffice': postoffice, 'forest': forest, 'dispatch': dispatch, 'warehouse': warehouse, 'archive': archive,
          'drafting': drafting, 'tower': tower, 'vault': vault, 'diorama': diorama}

if __name__ == '__main__':
    import argparse, time
    ap = argparse.ArgumentParser()
    ap.add_argument('scene')
    ap.add_argument('--out', required=True)
    ap.add_argument('--w', type=int, default=1600)
    ap.add_argument('--h', type=int, default=900)
    ap.add_argument('--samples', type=int, default=48)
    ap.add_argument('--exposure', type=float, default=0.0)
    ap.add_argument('--plate', action='store_true')
    a = ap.parse_args(sys.argv[sys.argv.index('--') + 1:])
    random.seed(11)
    res = SCENES[a.scene]()
    if a.scene == 'postoffice':
        print('TABLE', res[0], 'PROBE59', [s for s in range(11)])
    L.render_setup(a.w, a.h, a.samples, exposure=a.exposure)
    if a.plate:
        L.plate_camera()
    # 16:9 design-frame anchors for overlays (S05 decals, chapter 9 crops)
    from bpy_extras.object_utils import world_to_camera_view
    bpy.context.view_layer.update()
    sc_ = bpy.context.scene
    def proj(p):
        v = world_to_camera_view(sc_, sc_.camera, Vector(p))
        if a.plate:
            return [round((v.x * a.w - (a.w - a.h * 16 / 9) / 2) * 1600 / (a.h * 16 / 9), 1), round((1 - v.y) * 900, 1)]
        return [round(v.x * 1600, 1), round((1 - v.y) * 900, 1)]
    anchors = {}
    for ob in sc_.objects:
        if ob.name.startswith(('bulb', 'cell', 'board', 'box_', 'door', 'dial', 'keypad')) and ob.type == 'MESH':
            anchors[ob.name] = proj(ob.matrix_world.translation)
    import json as _json
    _json.dump(anchors, open(a.out + '.anchors.json', 'w'))
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
@@@END FILE
tools/art/forest2.py  (12550 bájt)
@@@BEGIN FILE path=tools/art/forest2.py sha256=3cf0e50e31a52a685ccd49bda4ba5d98a673bda5031dbf33a9a69f507df3b2ad encoding=text eol=lf mode=644
"""Erdő v2: photoreal forest floor for the RB-tree sector.
Leaf litter / twigs / stones are linked duplicates (shared meshes) so Cycles instances them.
Writes the projected screen coordinates of every tree node to <out>.anchors.json."""
import os, sys, math, random, json
import bpy, bmesh
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))) if os.path.basename(os.path.dirname(os.path.abspath(__file__))) == 'gate' else os.path.dirname(os.path.abspath(__file__)))
import lib3d as L
from mathutils import Vector
from bpy_extras.object_utils import world_to_camera_view
from scenes2 import RB

R = random.Random(23)


def node_mat(name, base, rough, coat=0.0):
    m, nt, bsdf = L._nodes(name)
    bsdf.inputs['Base Color'].default_value = L.srgb(base)
    bsdf.inputs['Roughness'].default_value = rough
    try:
        bsdf.inputs['Coat Weight'].default_value = coat
    except KeyError:
        pass
    nz, tc = L._noise(nt, 40, 10, 0.6)
    bump = nt.nodes.new('ShaderNodeBump')
    bump.inputs['Strength'].default_value = 0.08
    nt.links.new(nz.outputs['Fac'], bump.inputs['Height'])
    nt.links.new(bump.outputs['Normal'], bsdf.inputs['Normal'])
    return m


def floor_mat():
    m, nt, bsdf = L._nodes('forestfloor')
    big, tc = L._noise(nt, 0.35, 6, 0.55)
    mid, _ = L._noise(nt, 2.2, 10, 0.6)
    fine, _ = L._noise(nt, 38, 6, 0.7)
    soil = L.srgb('#3a2c1f'); moss = L.srgb('#4f5f2a'); moss2 = L.srgb('#6b7a33'); litter = L.srgb('#6a4a2a')
    r1 = L._ramp(nt, big.outputs['Fac'], 0.42, 0.62, soil, moss)
    r2 = L._ramp(nt, mid.outputs['Fac'], 0.35, 0.7, litter, moss2)
    c = L._mix(nt, 0.45, r1.outputs[0], r2.outputs[0], 'MIX')
    c = L._mix(nt, 0.35, c, fine.outputs['Color'], 'MULTIPLY')
    nt.links.new(c, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.92
    vor = nt.nodes.new('ShaderNodeTexVoronoi')
    vor.inputs['Scale'].default_value = 26
    nt.links.new(tc.outputs['Object'], vor.inputs['Vector'])
    add = nt.nodes.new('ShaderNodeMath'); add.operation = 'ADD'
    nt.links.new(fine.outputs['Fac'], add.inputs[0]); nt.links.new(vor.outputs['Distance'], add.inputs[1])
    bump = nt.nodes.new('ShaderNodeBump'); bump.inputs['Strength'].default_value = 0.55
    nt.links.new(add.outputs[0], bump.inputs['Height'])
    nt.links.new(bump.outputs['Normal'], bsdf.inputs['Normal'])
    return m


def leaf_mat():
    m, nt, bsdf = L._nodes('leaf')
    oi = nt.nodes.new('ShaderNodeObjectInfo')
    rp = nt.nodes.new('ShaderNodeValToRGB')
    els = rp.color_ramp.elements
    els[0].position = 0.0; els[0].color = L.srgb('#5a3418')
    els[1].position = 1.0; els[1].color = L.srgb('#b07a2c')
    for pos, col in ((0.25, '#7b3d1c'), (0.5, '#8d6a2e'), (0.75, '#6e5530')):
        e = els.new(pos); e.color = L.srgb(col)
    nt.links.new(oi.outputs['Random'], rp.inputs[0])
    nz, tc = L._noise(nt, 18, 6, 0.6, coord='UV')
    c = L._mix(nt, 0.3, rp.outputs[0], nz.outputs['Color'], 'MULTIPLY')
    nt.links.new(c, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.62
    try:
        bsdf.inputs['Subsurface Weight'].default_value = 0.08
    except KeyError:
        pass
    return m


def leaf_mesh(kind):
    me = bpy.data.meshes.new('leafmesh%d' % kind)
    bm = bmesh.new()
    n = 14
    L_, W = (0.16, 0.07) if kind == 0 else ((0.12, 0.085) if kind == 1 else (0.2, 0.05))
    pts = []
    for i in range(n):
        t = i / (n - 1)
        x = (t - 0.5) * L_
        w = W * math.sin(math.pi * t) ** 0.8
        pts.append((x, w))
    top = [bm.verts.new((x, y, 0.012 * (abs(x) / L_ * 2) ** 2 + 0.006 * (y / W) ** 2)) for x, y in pts]
    bot = [bm.verts.new((x, -y, 0.012 * (abs(x) / L_ * 2) ** 2 + 0.006 * (y / W) ** 2)) for x, y in pts]
    mid = [bm.verts.new((x, 0, -0.002)) for x, _ in pts]
    for i in range(n - 1):
        bm.faces.new((mid[i], mid[i + 1], top[i + 1], top[i]))
        bm.faces.new((mid[i], bot[i], bot[i + 1], mid[i + 1]))
    uv = bm.loops.layers.uv.new()
    for f in bm.faces:
        for lp in f.loops:
            lp[uv].uv = (lp.vert.co.x / L_ + 0.5, lp.vert.co.y / (2 * W) + 0.5)
    bm.to_mesh(me); bm.free()
    for p in me.polygons:
        p.use_smooth = True
    return me


def rope_mat():
    m, nt, bsdf = L._nodes('rope')
    tc = nt.nodes.new('ShaderNodeTexCoord')
    wv = nt.nodes.new('ShaderNodeTexWave')
    wv.wave_type = 'BANDS'; wv.bands_direction = 'DIAGONAL'
    wv.inputs['Scale'].default_value = 9.0
    wv.inputs['Distortion'].default_value = 1.2
    nt.links.new(tc.outputs['Object'], wv.inputs['Vector'])
    r = L._ramp(nt, wv.outputs['Fac'], 0.2, 0.8, L.srgb('#6d5a3a'), L.srgb('#b29b6c'))
    nt.links.new(r.outputs[0], bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.88
    bump = nt.nodes.new('ShaderNodeBump'); bump.inputs['Strength'].default_value = 0.6
    nt.links.new(wv.outputs['Fac'], bump.inputs['Height'])
    nt.links.new(bump.outputs['Normal'], bsdf.inputs['Normal'])
    return m


def bark_mat():
    m, nt, bsdf = L._nodes('bark2')
    tc = nt.nodes.new('ShaderNodeTexCoord')
    mp = nt.nodes.new('ShaderNodeMapping'); mp.inputs['Scale'].default_value = (6, 6, 0.9)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    vor = nt.nodes.new('ShaderNodeTexVoronoi'); vor.feature = 'DISTANCE_TO_EDGE'; vor.inputs['Scale'].default_value = 3.0
    nt.links.new(mp.outputs['Vector'], vor.inputs['Vector'])
    nz = nt.nodes.new('ShaderNodeTexNoise'); nz.inputs['Scale'].default_value = 14; nz.inputs['Detail'].default_value = 8
    nt.links.new(mp.outputs['Vector'], nz.inputs['Vector'])
    r = L._ramp(nt, vor.outputs['Distance'], 0.0, 0.12, L.srgb('#1b130c'), L.srgb('#4a3a2c'))
    c = L._mix(nt, 0.4, r.outputs[0], nz.outputs['Color'], 'MULTIPLY')
    nt.links.new(c, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.9
    bump = nt.nodes.new('ShaderNodeBump'); bump.inputs['Strength'].default_value = 0.9
    nt.links.new(vor.outputs['Distance'], bump.inputs['Height'])
    nt.links.new(bump.outputs['Normal'], bsdf.inputs['Normal'])
    return m


def dup(src, name, loc, rot, s):
    ob = bpy.data.objects.new(name, src.data)
    ob.location = loc; ob.rotation_euler = rot; ob.scale = (s, s, s)
    bpy.context.scene.collection.objects.link(ob)
    return ob


def trunk(x, y, r, bark):
    L.cyl('trunk', r, 14, (x, y, 7), bark, verts=48, r2=r * 0.86)
    L.cyl('flarebase', r * 1.35, 0.9, (x, y, 0.3), bark, verts=48, r2=r)
    for k in range(7):
        a = k / 7 * 2 * math.pi + R.uniform(-.3, .3)
        ln = r * R.uniform(1.2, 2.2)
        rt = L.cyl('root', r * 0.36, ln, (0, 0, 0), bark, verts=14, r2=r * 0.16)
        rt.rotation_mode = 'QUATERNION'
        d = Vector((math.cos(a), math.sin(a), -0.28)).normalized()
        rt.rotation_quaternion = d.to_track_quat('Z', 'Y')
        rt.location = (x + math.cos(a) * (r + ln * 0.4), y + math.sin(a) * (r + ln * 0.4), -0.06)


def build(cam='hero'):
    L.reset()
    t = RB()
    for k in [11, 2, 14, 1, 7, 15, 5, 8]:
        t.insert(k)
    z = t.insert(4, fix=False)
    nodes = t.layout()
    floor = floor_mat(); bark = bark_mat(); rope = rope_mat()
    jasper = node_mat('jasper', '#7f1612', 0.2, coat=0.35)
    obsidian = node_mat('obsidian', '#070708', 0.3, coat=0.25)
    ivory = L.mat_simple('ivory', '#efe6cf', rough=0.35)
    soilring = L.mat_concrete('soilring', '#2e2318', scale=14, rough=0.95)
    L.box('ground', (60, 40, 0.2), (0, 1, -0.1), floor, bevel=0)
    pos = {}
    sx, sy = 1.25, 1.5
    xs = [n['x'] for n in nodes]
    cx = (min(xs) + max(xs)) / 2
    for n in nodes:
        pos[id(n)] = Vector(((n['x'] - cx) * sx, 2.7 - n['d'] * sy, 0.0))
    for n in nodes:
        for c in ('left', 'right'):
            ch = n[c]
            if ch is not t.nil:
                a, b = pos[id(n)], pos[id(ch)]
                d = (b - a).normalized()
                L.rod('rope', (a.x + d.x * 0.4, a.y + d.y * 0.4, 0.05), (b.x - d.x * 0.4, b.y - d.y * 0.4, 0.05), 0.045, rope, verts=14)
    keep_clear = []
    for n in nodes:
        p = pos[id(n)]
        keep_clear.append((p.x, p.y))
        if n['red']:
            L.cyl('node%d' % n['key'], 0.42, 0.18, (p.x, p.y, 0.1), jasper, verts=72, bevel=0.035, seg=4)
        else:
            L.prism('node%d' % n['key'], 0.46, 0.18, (p.x, p.y, 0.1), sides=6, mat=obsidian, rot=(0, 0, math.radians(30)), bevel=0.035)
        L.text('k%d' % n['key'], str(n['key']), 0.36, (p.x, p.y - 0.02, 0.193), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=ivory, extrude=0.003)
        L.torus('ring%d' % n['key'], 0.5, 0.05, (p.x, p.y, 0.0), soilring)

    def clear(x, y, r=0.62):
        return all((x - a) ** 2 + (y - b) ** 2 > r * r for a, b in keep_clear)
    lm = leaf_mat()
    leaves = []
    for k in range(3):
        ob = bpy.data.objects.new('leafsrc%d' % k, leaf_mesh(k)); ob.data.materials.append(lm)
        bpy.context.scene.collection.objects.link(ob); ob.location = (0, 0, -5)
        leaves.append(ob)
    cnt = 0
    while cnt < 5200:
        x, y = R.uniform(-10, 10), R.uniform(-6, 7.5)
        if not clear(x, y, 0.55):
            continue
        dup(leaves[cnt % 3], 'lf', (x, y, R.uniform(0.0, 0.03)), (R.uniform(-.25, .25), R.uniform(-.25, .25), R.uniform(0, 6.28)), R.uniform(0.6, 1.35))
        cnt += 1
    twig = L.cyl('twigsrc', 0.012, 1.0, (0, 0, -5), bark, verts=8, r2=0.006)
    for k in range(260):
        x, y = R.uniform(-10, 10), R.uniform(-6, 7.5)
        if clear(x, y, 0.6):
            dup(twig, 'tw', (x, y, 0.015), (math.pi / 2 + R.uniform(-.1, .1), 0, R.uniform(0, 6.28)), R.uniform(0.25, 0.9))
    L.scatter_rocks(140, (-10, 10), (-6, 7.5), 0.0, (0.04, 0.16), L.mat_concrete('granite', '#7c7266', scale=22, rough=0.8, stains=0.6), seed=5)
    mossm = L.mat_moss('mossclump')
    for k in range(70):
        x, y = R.uniform(-10, 10), R.uniform(-6, 7.5)
        if clear(x, y, 0.8):
            s = L.sphere('moss', R.uniform(0.12, 0.35), (x, y, -0.06), mossm, sub=3)
            s.scale = (1, R.uniform(0.7, 1.3), 0.35)
    for (x, y, r) in ((-9.2, 6.5, 0.95), (9.6, 5.2, 1.1), (-10.4, -3.0, 0.8), (10.8, -4.5, 0.9)):
        trunk(x, y, r, bark)
    # dappled light: canopy gobo
    canopy = L.mat_simple('canopy', '#000000')
    nt = canopy.node_tree
    bsdf = [x for x in nt.nodes if x.type == 'BSDF_PRINCIPLED'][0]
    out = [x for x in nt.nodes if x.type == 'OUTPUT_MATERIAL'][0]
    tr = nt.nodes.new('ShaderNodeBsdfTransparent'); mix = nt.nodes.new('ShaderNodeMixShader')
    nz = nt.nodes.new('ShaderNodeTexNoise'); nz.inputs['Scale'].default_value = 1.4; nz.inputs['Detail'].default_value = 8
    rp = nt.nodes.new('ShaderNodeValToRGB'); rp.color_ramp.elements[0].position = 0.44; rp.color_ramp.elements[1].position = 0.5
    nt.links.new(nz.outputs['Fac'], rp.inputs[0]); nt.links.new(rp.outputs[0], mix.inputs[0])
    nt.links.new(bsdf.outputs[0], mix.inputs[1]); nt.links.new(tr.outputs[0], mix.inputs[2]); nt.links.new(mix.outputs[0], out.inputs[0])
    cp = L.box('canopy', (80, 80, 0.01), (0, 0, 18), canopy, bevel=0)
    cp.visible_camera = False
    L.sky(strength=0.6, elev=58, rot=30)
    L.sun(58, -140, strength=3.6, angle=0.8, color='#fff1d6')
    L.point((pos[id(z)].x, pos[id(z)].y, 1.2), 5, '#ffd9a0', 0.25)
    L.camera((0.0, -9.6, 11.0), (0.0, 0.45, 0.0), lens=34, fstop=9, focus=(0, 0.2, 0))
    return nodes, z, pos


if __name__ == '__main__':
    import argparse, time
    ap = argparse.ArgumentParser()
    ap.add_argument('--out', required=True)
    ap.add_argument('--w', type=int, default=1600)
    ap.add_argument('--h', type=int, default=900)
    ap.add_argument('--samples', type=int, default=40)
    ap.add_argument('--plate', action='store_true')
    a = ap.parse_args(sys.argv[sys.argv.index('--') + 1:])
    nodes, z, pos = build()
    L.render_setup(a.w, a.h, a.samples)
    if a.plate:
        L.plate_camera()
    sc = bpy.context.scene
    bpy.context.view_layer.update()
    camo = sc.camera
    anchors = {}
    for n in nodes:
        p = pos[id(n)]
        v = world_to_camera_view(sc, camo, Vector((p.x, p.y, 0.19)))
        if a.plate:
            ax, ay = (v.x * a.w - (a.w - a.h * 16 / 9) / 2) * 1600 / (a.h * 16 / 9), (1 - v.y) * 900
        else:
            ax, ay = v.x * 1600, (1 - v.y) * 900
        anchors[str(n['key'])] = [round(ax, 1), round(ay, 1), 'R' if n['red'] else 'B']
    json.dump(anchors, open(a.out + '.anchors.json', 'w'))
    print('ANCHORS', anchors)
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
@@@END FILE
tools/art/gate/metrics.py  (2339 bájt)
@@@BEGIN FILE path=tools/art/gate/metrics.py sha256=babeb45f11f309e34c9d75995aa63f247c5653623922b9240766ca9dd3769bbc encoding=text eol=lf mode=644
"""Photoreal gate image metrics (5.12): micro-detail and tone.
Usage: python3 metrics.py img1.png [img2 ...]  -> JSON lines
Micro-detail: luminance (Rec.709, 8-bit), 3x3 Laplacian, variance per 200x200 window
on the 1600x900 plate; reports the 10th percentile over non-sky windows.
Sky windows: mean luminance > 170 and Laplacian variance < 5 (smooth bright sky).
Tone: share of pixels with any channel >= 254 (highlight clipping) and of luminance <= 2 (crushed)."""
import os, sys, json
import numpy as np
from PIL import Image

def lap_var_windows(L, win=200):
    k = np.array([[0, 1, 0], [1, -4, 1], [0, 1, 0]], float)
    from numpy.lib.stride_tricks import sliding_window_view
    P = np.pad(L, 1, mode='edge')
    sw = sliding_window_view(P, (3, 3))
    lap = (sw * k).sum(axis=(-1, -2))
    H, W = L.shape
    out = []
    for y in range(0, H - win + 1, win):
        for x in range(0, W - win + 1, win):
            out.append((lap[y:y + win, x:x + win].var(), L[y:y + win, x:x + win].mean()))
    return out

def measure(path, mask=None):
    """mask: optional sky-alpha image (alpha 0 = sky). Without mask, smooth bright windows count as sky."""
    im = Image.open(path).convert('RGB')
    if im.size != (1600, 900):
        im = im.resize((1600, int(1600 * im.size[1] / im.size[0])), Image.LANCZOS)
    a = np.asarray(im).astype(float)
    L = 0.2126 * a[..., 0] + 0.7152 * a[..., 1] + 0.0722 * a[..., 2]
    w = lap_var_windows(L)
    if mask is not None:
        al = np.asarray(Image.open(mask).convert('RGBA').resize(im.size, Image.NEAREST))[..., 3].astype(float) / 255
        sky = [al[y:y + 200, x:x + 200].mean() < 0.5 for y in range(0, 900 - 199, 200) for x in range(0, 1600 - 199, 200)]
        nonsky = [v for (v, m), s_ in zip(w, sky) if not s_]
    else:
        nonsky = [v for v, m in w if not (m > 170 and v < 5)]
    p10 = float(np.percentile(nonsky, 10)) if nonsky else 0.0
    med = float(np.median(nonsky)) if nonsky else 0.0
    clip = float((a.max(axis=-1) >= 254).mean() * 100)
    crush = float((L <= 2).mean() * 100)
    return dict(file=path.split('/')[-1], windows=len(w), sky=len(w) - len(nonsky), lapvar_p10=round(p10, 1), lapvar_median=round(med, 1), clip_pct=round(clip, 3), crush_pct=round(crush, 3))

if __name__ == '__main__':
    for p in sys.argv[1:]:
        print(json.dumps(measure(p)))
@@@END FILE
tools/art/gate/lint_all.py  (1144 bájt)
@@@BEGIN FILE path=tools/art/gate/lint_all.py sha256=c4361f29c2792f15e4f1835adae2309057270e23aec470e253ba9706a3d06f0d encoding=text eol=lf mode=644
import os, sys, json
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))) if os.path.basename(os.path.dirname(os.path.abspath(__file__))) == 'gate' else os.path.dirname(os.path.abspath(__file__)))
import lib3d as L
import scenes2 as S
import railyard as R
import forest2 as F
out = {}
def run(name, fn):
    fn()
    if "--norm" in sys.argv: L.normalize_materials()
    issues, nl = L.lint()
    out[name] = dict(issues=issues, lights=nl)
    print('LINT', name, nl, issues)
for sc in ['dispatch', 'warehouse', 'postoffice', 'archive', 'drafting', 'tower', 'vault', 'diorama']:
    run(sc, S.SCENES[sc])
run('railyard_game', lambda: R.build([2, 4, 5, 6, None, 3], key_value=1, key_slot=5, compare_slot=4, cam='game'))
run('railyard_run', lambda: R.build([1, 4, 6, None, 3, 2], key_value=5, key_slot=4, compare_slot=3, cam='game', world=4))
run('railyard_detail', lambda: R.build([1, 2, 3, 4, 5, 6], cam='detail'))
for w in (1, 2, 3, 4, 5):
    run('railyard_menu_w%d' % w, lambda w=w: R.build([5, 2, 4, 6, 1, 3], cam='menu', world=w))
run('forest', lambda: F.build())
json.dump(out, open(sys.argv[-1], 'w'), indent=1)
@@@END FILE
tools/art/ui_kit.py  (16105 bájt)
@@@BEGIN FILE path=tools/art/ui_kit.py sha256=effdc9827157a4491899ef821d5e87bc0d89f24db34c56e4cf39c46a5540e50e encoding=text eol=lf mode=644
# -*- coding: utf-8 -*-
"""Fotoreál UI-anyagkészlet (spec 6.8): fizikai anyagokból renderelt felületelemek, átlátszó háttérrel,
árnyékfogó síkkal (puha kontaktárnyék az alfában), 3× sűrűségen; a 2× és 1× ebből Lanczos-szal készül.

Használat: <bpy-python> ui_kit.py -- --out renders/ui/ui_kit@3x.png [--samples 32] [--w 3600]
Kimenet: a lap PNG-je (RGBA) és <out>.anchors.json: elemenként pixeltéglalap és 9-szelet beszúrás.
"""
import os, sys, os, math, json, argparse
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy
from lib3d import *  # noqa
from lib3d import _nodes, _noise, _ramp, _mix, _bump

argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
ap = argparse.ArgumentParser()
ap.add_argument('--out', default='renders/ui/ui_kit@3x.png')
ap.add_argument('--samples', type=int, default=32)
ap.add_argument('--w', type=int, default=3600)
ap.add_argument('--border', default='', help='x0,y0,x1,y1 (0–1) – csak próbarenderhez')
a = ap.parse_args(argv)

SHEET_W, SHEET_H = 24.0, 15.0
reset()
ITEMS = {}


def reg(name, cx, cy, w, h, margin=0.35, nine=None, kind='sprite', state=None):
    ITEMS[name] = dict(cx=cx, cy=cy, w=w, h=h, margin=margin, nine=nine, kind=kind, state=state)


# ---------------------------------------------------------------- anyagok
def mat_frosted(name, tint='#e9f0f3', rough=0.3):
    m, nt, bsdf = _nodes(name)
    bsdf.inputs['Base Color'].default_value = srgb(tint)
    bsdf.inputs['Transmission Weight'].default_value = 1.0
    bsdf.inputs['IOR'].default_value = 1.5
    nz, tc = _noise(nt, 140, 4, 0.5)
    wv = nt.nodes.new('ShaderNodeTexWave'); wv.inputs['Scale'].default_value = 60; wv.inputs['Distortion'].default_value = 14
    wv.inputs['Detail'].default_value = 6
    nt.links.new(tc.outputs['Object'], wv.inputs['Vector'])
    mx = nt.nodes.new('ShaderNodeMath'); mx.operation = 'MAXIMUM'
    nt.links.new(nz.outputs['Fac'], mx.inputs[0]); nt.links.new(wv.outputs['Fac'], mx.inputs[1])
    r = _ramp(nt, mx.outputs[0], 0.55, 0.95, (rough - 0.04, 0, 0, 1), (rough + 0.16, 0, 0, 1))   # mikrokarcok
    sep = nt.nodes.new('ShaderNodeSeparateColor'); nt.links.new(r.outputs[0], sep.inputs[0])
    nt.links.new(sep.outputs[0], bsdf.inputs['Roughness'])
    return m


def mat_enamel(name, hexcolor, chips=0.0):
    m, nt, bsdf = _nodes(name)
    bsdf.inputs['Roughness'].default_value = 0.16
    bsdf.inputs['Coat Weight'].default_value = 1.0
    bsdf.inputs['Coat Roughness'].default_value = 0.06
    nz, tc = _noise(nt, 18, 10, 0.62)
    if chips > 0:
        cm = _ramp(nt, nz.outputs['Fac'], 0.72 - chips * 0.1, 0.74 - chips * 0.1)
        col = _mix(nt, cm.outputs[0], srgb(hexcolor), srgb('#3b3833'))
        nt.links.new(col, bsdf.inputs['Base Color'])
    else:
        fine = _ramp(nt, nz.outputs['Fac'], 0.2, 0.8, srgb(hexcolor), tuple(min(1, c * 1.08) for c in srgb(hexcolor)[:3]) + (1,))
        nt.links.new(fine.outputs[0], bsdf.inputs['Base Color'])
    nz3, _ = _noise(nt, 45, 6, 0.6)                        # zománc-narancsbőr: 2× sűrűségen 2–3 px-es jegyek
    bn = _bump(nt, nz3.outputs['Fac'], 0.2, 0.008)
    nt.links.new(bn, bsdf.inputs['Normal'])
    nt.links.new(bn, bsdf.inputs['Coat Normal'])          # a lakkréteg is hullámos, nem tükörsima
    return m


def mat_satin(name, hexcolor, rough=0.4, coat=0.0, var=0.06, bump=0.06):
    """Selyemfényű festék/műanyag: finom szín- és érdesség-ingadozás + mikrodombor (nincs tökéletesen sík felület)."""
    m, nt, bsdf = _nodes(name)
    nz, tc = _noise(nt, 50, 8, 0.62)                       # 2× sűrűségen is látható mikrodombor
    nz2, _ = _noise(nt, 9, 4, 0.5)
    c0 = srgb(hexcolor)
    hi = tuple(min(1, c * (1 + var)) for c in c0[:3]) + (1,)
    lo = tuple(c * (1 - var) for c in c0[:3]) + (1,)
    col = _ramp(nt, nz2.outputs['Fac'], 0.3, 0.7, lo, hi)
    nt.links.new(col.outputs[0], bsdf.inputs['Base Color'])
    r = _ramp(nt, nz.outputs['Fac'], 0.35, 0.75, (rough * 0.85, 0, 0, 1), (min(1, rough * 1.2), 0, 0, 1))
    sep = nt.nodes.new('ShaderNodeSeparateColor'); nt.links.new(r.outputs[0], sep.inputs[0])
    nt.links.new(sep.outputs[0], bsdf.inputs['Roughness'])
    if coat:
        bsdf.inputs['Coat Weight'].default_value = coat
        bsdf.inputs['Coat Roughness'].default_value = 0.08
    bn = _bump(nt, nz.outputs['Fac'], min(1.0, bump * 4), 0.01)
    nt.links.new(bn, bsdf.inputs['Normal'])
    if coat:
        nt.links.new(bn, bsdf.inputs['Coat Normal'])
    return m


ALU = mat_metal('brushed_alu', '#c6c9ce', rough=0.26, aniso=0.65, scale=40)
BRASS = mat_metal('brass', '#b8975e', rough=0.22, scale=5)
STEEL = mat_metal('steel', '#9ca1a7', rough=0.34, scale=8)
GLASS = mat_frosted('frosted_glass')
CLEAR = mat_thin_glass('clear_glass', rough=0.02)
PAPER = mat_paper('card', '#efe7d3', fibers=0.22)
ENAMEL_BLUE = mat_enamel('enamel_blue', '#1f3a68', chips=0.35)
ENAMEL_WHITE = mat_enamel('enamel_white', '#ece8df')
CAP = mat_enamel('cap_amber', '#e0a040')
CAP_OFF = mat_satin('cap_disabled', '#8a8780', rough=0.62, var=0.06, bump=0.06)
HOVER = mat_simple('hover_ring', '#ffd08a', rough=0.3, emission='#ffc56a', strength=4.0)
BLACK = mat_satin('black_paint', '#2f3033', rough=0.46, var=0.12, bump=0.08)
BAKELITE = mat_satin('bakelite', '#3a2a20', rough=0.24, coat=0.7, var=0.1)
FLAP = mat_satin('flap_cream', '#e9e2cf', rough=0.34, var=0.05, bump=0.07)
INK = mat_satin('ink', '#1d1d1f', rough=0.5, var=0.1, bump=0.03)
RED = mat_simple('needle_red', '#b8322a', rough=0.38)
RUBBER = mat_satin('rubber', '#2d2d2d', rough=0.78, var=0.08, bump=0.1)
LAMP_ON = mat_simple('lamp_on', '#f2b233', rough=0.2, emission='#ff9f2e', strength=2.2)
LAMP_OFF = mat_enamel('lamp_off', '#6b5a3a')
DIAL = mat_paper('dial', '#ece6d6', fibers=0.06)


def screw(x, y, z, r=0.09):
    cyl('screw', r, 0.05, (x, y, z), STEEL, verts=24, bevel=0.015)
    box('slot', (r * 1.6, r * 0.28, 0.02), (x, y, z + 0.022), BLACK, bevel=0.004, rot=(0, 0, 0.6))


# ---------------------------------------------------------------- 1. matt üveg panel (9-szelet)
def glass_panel(cx, cy, w, h):
    fw, fz = 0.2, 0.16
    for (dx, dy, sx, sy) in ((0, h / 2 - fw / 2, w, fw), (0, -h / 2 + fw / 2, w, fw), (-w / 2 + fw / 2, 0, fw, h - 2 * fw), (w / 2 - fw / 2, 0, fw, h - 2 * fw)):
        box('frame', (sx, sy, fz), (cx + dx, cy + dy, fz / 2), ALU, bevel=0.035, seg=3)
    g = box('glass', (w - 2 * fw + 0.04, h - 2 * fw + 0.04, 0.08), (cx, cy, 0.06), GLASS, bevel=0.012)
    g.visible_shadow = False          # az üveg nem vet tömör árnyékot; a játékban a plate homályosított képe látszik át
    for sx in (-1, 1):
        for sy in (-1, 1):
            screw(cx + sx * (w / 2 - fw / 2), cy + sy * (h / 2 - fw / 2), fz + 0.01)
    reg('panel_glass', cx, cy, w, h, nine=[fw + 0.18] * 4, kind='9slice')


# ---------------------------------------------------------------- 2. papírkártya csipesszel
def paper_card(cx, cy, w, h):
    box('card', (w, h, 0.012), (cx, cy, 0.008), PAPER, bevel=0.004)
    box('card2', (w * 0.98, h * 0.98, 0.012), (cx + 0.05, cy - 0.06, 0.003), PAPER, bevel=0.004, rot=(0, 0, 0.012))
    box('clip_back', (1.3, 0.55, 0.05), (cx, cy + h / 2 - 0.12, 0.05), BLACK, bevel=0.02)
    box('clip_front', (1.3, 0.42, 0.04), (cx, cy + h / 2 - 0.16, 0.1), BLACK, bevel=0.02, rot=(-0.12, 0, 0))
    for sx in (-1, 1):
        rod('clip_wire', (cx + sx * 0.45, cy + h / 2 + 0.05, 0.14), (cx + sx * 0.32, cy + h / 2 - 0.5, 0.15), 0.03, STEEL)
    for i in range(5):
        box('rule', (w * 0.78, 0.012, 0.002), (cx, cy + h / 2 - 0.9 - i * 0.48, 0.016), mat_simple('rule%d' % i, '#9fb3c8', rough=0.8), bevel=0)
    reg('panel_card', cx, cy, w + 0.2, h + 0.4, nine=[0.7, 0.4, 0.4, 0.4], kind='9slice')


# ---------------------------------------------------------------- 3. zománctábla (szektorfelirat)
def plaque(cx, cy, w, h, label):
    box('plaque', (w, h, 0.06), (cx, cy, 0.03), ENAMEL_BLUE, bevel=0.12, seg=4)
    box('rim', (w - 0.22, h - 0.22, 0.01), (cx, cy, 0.064), ENAMEL_WHITE, bevel=0.06, seg=3)
    box('inner', (w - 0.34, h - 0.34, 0.012), (cx, cy, 0.068), ENAMEL_BLUE, bevel=0.05, seg=3)
    # a felirat nyelvfüggő, ezért nem része a rendernek: futásidőben vektoros (MSDF) réteg kerül a zománcmezőre
    for sx in (-1, 1):
        sphere('rivet', 0.07, (cx + sx * (w / 2 - 0.11), cy, 0.07), BRASS)
    reg('plaque_sector', cx, cy, w, h, nine=[0.3, 0.3, 0.6, 0.6], kind='9slice')


# ---------------------------------------------------------------- 4. gombok négy állapotban
def button(cx, cy, state):
    cyl('bezel', 0.82, 0.14, (cx, cy, 0.07), BRASS, verts=64, bevel=0.04, seg=3)
    cyl('well', 0.66, 0.1, (cx, cy, 0.1), BLACK, verts=64, bevel=0.01)
    hz = {'normal': 0.2, 'hover': 0.2, 'pressed': 0.13, 'disabled': 0.2}[state]
    cyl('cap', 0.58, hz, (cx, cy, hz / 2 + 0.04), CAP_OFF if state == 'disabled' else CAP, verts=64, bevel=0.07, seg=4)
    if state == 'hover':
        torus('led', 0.62, 0.025, (cx, cy, 0.15), HOVER)
    reg('btn_' + state, cx, cy, 1.7, 1.7, margin=0.3, kind='sprite', state=state)


# ---------------------------------------------------------------- 5. kapcsoló (be/ki)
def toggle(cx, cy, on):
    box('tplate', (1.4, 2.2, 0.05), (cx, cy, 0.025), BRASS, bevel=0.06, seg=3)
    for sy in (-1, 1):
        screw(cx, cy + sy * 0.85, 0.06, 0.07)
    cyl('tnut', 0.28, 0.12, (cx, cy, 0.1), STEEL, verts=6, bevel=0.02)
    ang = 0.45 if on else -0.45
    L = 0.75
    tip = (cx, cy + math.sin(ang) * L, 0.14 + math.cos(ang) * L * 0.55)
    rod('lever', (cx, cy, 0.14), tip, 0.07, STEEL)
    sphere('knob', 0.17, tip, BAKELITE)
    for sy, lab in ((1, 'I'), (-1, 'O')):          # IEC 60417 be/ki jel: nyelvsemleges
        text('tlab', lab, 0.2, (cx + 0.48, cy + sy * 0.55, 0.055), rot=(0, 0, 0), font=FONT_INTER_B, mat=INK, extrude=0.002)
    reg('toggle_' + ('on' if on else 'off'), cx, cy, 1.6, 2.4, margin=0.3, state='on' if on else 'off')


# ---------------------------------------------------------------- 6. lapozós számjegy (Solari)
def flap(cx, cy, digit, mid=False):
    box('housing', (1.5, 2.1, 0.2), (cx, cy, 0.1), BLACK, bevel=0.05, seg=3)
    box('upper', (1.22, 0.86, 0.03), (cx, cy + 0.46, 0.22), FLAP, bevel=0.03)
    box('lower', (1.22, 0.86, 0.03), (cx, cy - 0.46, 0.22), FLAP, bevel=0.03)
    t = text('digit', digit, 1.55, (cx, cy - 0.02, 0.24), rot=(0, 0, 0), font=FONT_ANTON, mat=INK, extrude=0.001)
    box('split', (1.26, 0.03, 0.03), (cx, cy, 0.245), BLACK, bevel=0)
    for sx in (-1, 1):
        cyl('hinge', 0.05, 0.08, (cx + sx * 0.64, cy, 0.23), STEEL, rot=(0, math.pi / 2, 0), verts=16)
    if mid:
        box('falling', (1.22, 0.86, 0.02), (cx, cy + 0.3, 0.5), FLAP, bevel=0.03, rot=(-1.05, 0, 0))
    reg('flap_' + digit + ('_mid' if mid else ''), cx, cy, 1.6, 2.2, margin=0.3)


# ---------------------------------------------------------------- 7. műszer (tudásszint 0–5)
def gauge(cx, cy, value):
    torus('gbezel', 1.92, 0.12, (cx, cy, 0.12), BRASS)
    cyl('gbody', 1.9, 0.18, (cx, cy, 0.09), BLACK, verts=96, bevel=0.03)
    cyl('gface', 1.78, 0.02, (cx, cy, 0.19), DIAL, verts=96)
    a0, a1 = math.radians(220), math.radians(-40)
    for i in range(26):
        a = a0 + (a1 - a0) * i / 25
        major = i % 5 == 0
        r1, r2 = 1.55, (1.3 if major else 1.42)
        x1, y1 = cx + r1 * math.cos(a), cy + r1 * math.sin(a)
        x2, y2 = cx + r2 * math.cos(a), cy + r2 * math.sin(a)
        box('tick', (math.hypot(x2 - x1, y2 - y1), 0.035 if major else 0.018, 0.004), ((x1 + x2) / 2, (y1 + y2) / 2, 0.202), INK, bevel=0, rot=(0, 0, a))
        if major:
            text('gnum', str(i // 5), 0.24, (cx + 1.1 * math.cos(a), cy + 1.1 * math.sin(a), 0.203), rot=(0, 0, 0), font=FONT_INTER_B, mat=INK, extrude=0.001)
    for k, c in ((0, '#d9cfb4'), (1, '#c9a35a')):
        pass
    # a műszer címkéje nyelvfüggő: futásidejű vektoros felirat a számlap alsó mezőjén
    av = a0 + (a1 - a0) * value / 5
    L = 1.45
    box('needle', (L, 0.045, 0.01), (cx + L / 2 * math.cos(av) - 0.2 * math.cos(av), cy + L / 2 * math.sin(av) - 0.2 * math.sin(av), 0.23), RED, bevel=0, rot=(0, 0, av))
    cyl('hub', 0.11, 0.05, (cx, cy, 0.235), BRASS, verts=32, bevel=0.01)
    cyl('gglass', 1.8, 0.02, (cx, cy, 0.29), CLEAR, verts=96)
    reg('gauge_level', cx, cy, 4.1, 4.1, margin=0.3)


# ---------------------------------------------------------------- 8. tolószabályzó (hangerő)
def fader(cx, cy, w, pos):
    box('fplate', (w, 1.0, 0.05), (cx, cy, 0.025), ALU, bevel=0.06, seg=3)
    box('fslot', (w - 0.8, 0.12, 0.02), (cx, cy, 0.055), BLACK, bevel=0.01)
    for i in range(11):
        x = cx - (w - 0.8) / 2 + (w - 0.8) * i / 10
        box('fmark', (0.02, 0.16 if i % 5 == 0 else 0.09, 0.003), (x, cy + 0.32, 0.052), INK, bevel=0)
    kx = cx - (w - 0.8) / 2 + (w - 0.8) * pos
    box('fknob', (0.42, 0.78, 0.26), (kx, cy, 0.18), RUBBER, bevel=0.08, seg=4)
    for i in range(5):
        box('fridge', (0.03, 0.7, 0.02), (kx - 0.12 + i * 0.06, cy, 0.32), RUBBER, bevel=0.008)
    box('fline', (0.03, 0.74, 0.01), (kx, cy, 0.315), mat_simple('fline', '#f2b233', rough=0.4), bevel=0)
    for sx in (-1, 1):
        screw(cx + sx * (w / 2 - 0.25), cy, 0.06, 0.07)
    reg('fader_volume', cx, cy, w, 1.0, margin=0.3, nine=[0.5, 0.5, 0.0, 0.0], kind='9slice')


# ---------------------------------------------------------------- 9. tudásszint-lámpasor (3 / 5 ég)
def lamps(cx, cy, n_on):
    box('lstrip', (6.2, 1.0, 0.06), (cx, cy, 0.03), BRASS, bevel=0.07, seg=3)
    for i in range(5):
        x = cx - 2.3 + i * 1.15
        cyl('lbez', 0.36, 0.1, (x, cy, 0.09), STEEL, verts=48, bevel=0.02)
        sphere('lamp', 0.27, (x, cy, 0.1), LAMP_ON if i < n_on else LAMP_OFF)
    reg('lamps_level', cx, cy, 6.3, 1.1, margin=0.3)


glass_panel(-7.4, 3.9, 7.4, 4.8)
paper_card(1.0, 3.9, 4.6, 4.2)
plaque(8.3, 5.5, 6.2, 1.5, '')
flap(6.9, 2.9, '4')
flap(9.0, 2.9, '7', mid=True)
for i, s in enumerate(('normal', 'hover', 'pressed', 'disabled')):
    button(-10.2 + i * 2.2, -1.6, s)
toggle(-0.4, -1.6, False)
toggle(1.6, -1.6, True)
gauge(7.6, -1.9, 3.4)
fader(-6.6, -5.7, 8.0, 0.62)
lamps(2.6, -5.7, 3)

# árnyékfogó sík és stúdiófény (bal felső kulcs, jobb oldali derítés, felső csúcsfény a fémekhez)
catcher = plane('catcher', 60, 40, (0, 0, -0.001))
catcher.is_shadow_catcher = True
catcher.visible_transmission = False   # az üvegen át a háttér (átlátszó film) látszik, nem az árnyékfogó
area((-14, 11, 16), (0, 0, 0), 9, 2600, '#fff4e4')
area((16, -4, 10), (0, 0, 0), 12, 700, '#e6eeff')
area((0, 2, 22), (0, 0, 0), 30, 500, '#ffffff', size_y=6)
world_color('#202224', 0.6)
camera((0, 0, 30), (0, 0, 0), ortho=SHEET_W)

H = int(round(a.w * SHEET_H / SHEET_W))
sc = render_setup(a.w, H, samples=a.samples, look='AgX - Medium High Contrast')
sc.render.film_transparent = True
sc.cycles.film_transparent_glass = True
sc.cycles.film_transparent_roughness = 0.5
sc.render.image_settings.color_mode = 'RGBA'
if a.border:
    b0 = [float(v) for v in a.border.split(',')]
    sc.render.use_border = True; sc.render.use_crop_to_border = False
    sc.render.border_min_x, sc.render.border_min_y, sc.render.border_max_x, sc.render.border_max_y = b0
issues, nl = lint()
print('LINT', json.dumps(issues), 'lights', nl)
os.makedirs(os.path.dirname(os.path.abspath(a.out)), exist_ok=True)
import time
t0 = time.time()
render(a.out)
print('BEAUTY_SECONDS', round(time.time() - t0, 1))
ppu = a.w / SHEET_W
anchors = {}
for k, v in ITEMS.items():
    m = v['margin']
    x0 = (v['cx'] - v['w'] / 2 - m + SHEET_W / 2) * ppu
    y0 = (SHEET_H / 2 - (v['cy'] + v['h'] / 2 + m)) * ppu
    anchors[k] = dict(rect=[int(round(x0)), int(round(y0)), int(round((v['w'] + 2 * m) * ppu)), int(round((v['h'] + 2 * m) * ppu))],
                      kind=v['kind'], state=v['state'],
                      nine=[int(round((n + m) * ppu)) for n in v['nine']] if v['nine'] else None)
json.dump(dict(px_per_unit=ppu, density='3x', sheet=[a.w, H], lint=issues, items=anchors), open(a.out + '.anchors.json', 'w'), indent=1)
print('ANCHORS', len(anchors))
@@@END FILE
tools/art/gate/ui_gate.py  (6510 bájt)
@@@BEGIN FILE path=tools/art/gate/ui_gate.py sha256=fa40ec6a19c3880f30b1d0beb0549140e3820853b30300d4f6d3ba8cb7eb6fad encoding=text eol=lf mode=644
# -*- coding: utf-8 -*-
"""UI-anyagkapu (spec 6.6): a renderelt UI-készlet lapjából sprite-ok @3x/@2x/@1x sűrűségben, ellenőrzéssel.

Használat: python3 gate/ui_gate.py renders/ui/ui_kit@3x.png <kimeneti mappa>
- a lap mellett lévő .anchors.json adja az elemek téglalapját és 9-szelet beszúrásait (3× pixelben)
- lekicsinyítés lineáris fényben, premultiplikált alfával, területátlagolással (box; nincs túllövés, nincs glória)
- ellenőrzés: linter (a render naplójából), texelsűrűség a referencia-eszközökön, alfa-perem, 9-szelet geometria, mikrorészlet
Kimenet: <mappa>/<elem>@<n>x.png (premultiplikált), ui_kit.json (atlasz-leíró), ui_gate.json (eredmény)
"""
import json
import math
import os
import os, sys

import numpy as np
from PIL import Image

BU_TO_U = 39.0          # 1 render-egység = 39 u (a 64 u-s gomb pereme 1,64 egység)
PX_PER_BU_1X = 50.0     # 1× sűrűség: 50 px / egység
DEVICES = [             # (név, a játéknézet magassága fekvő helyzetben, px)
    ('Galaxy A21s', 720), ('Galaxy A35 5G', 1080), ('Galaxy Tab S10 FE', 1440),
    ('asztali 1080p', 1080), ('asztali 1440p', 1440), ('asztali 4K', 2160)]


def srgb_to_lin(c):
    return np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)


def lin_to_srgb(c):
    c = np.clip(c, 0, 1)
    return np.where(c <= 0.0031308, c * 12.92, 1.055 * c ** (1 / 2.4) - 0.055)


def downscale(rgba, factor):
    """Lineáris fényben, premultiplikálva, területátlagolással; kimenet premultiplikált sRGB (8 bit)."""
    a = rgba[..., 3:4]
    lin = srgb_to_lin(rgba[..., :3]) * a
    h, w = rgba.shape[:2]
    nw, nh = max(1, round(w / factor)), max(1, round(h / factor))
    chans = []
    for ch in range(4):
        src = lin[..., ch] if ch < 3 else a[..., 0]
        im = Image.fromarray(src.astype(np.float32), mode="F").resize((nw, nh), Image.BOX)
        chans.append(np.clip(np.asarray(im), 0, None))
    out = np.stack(chans, axis=-1)
    out[..., 3] = np.clip(out[..., 3], 0, 1)
    out[..., :3] = np.minimum(out[..., :3], out[..., 3:4])        # premultiplikált: szín ≤ alfa
    return out


def to_png(prem_lin, path):
    a = prem_lin[..., 3:4]
    straight = np.where(a > 1e-6, prem_lin[..., :3] / np.maximum(a, 1e-6), 0)
    rgb = lin_to_srgb(straight) * a                                 # premultiplikált sRGB tárolás
    arr = np.concatenate([rgb, a], axis=-1)
    Image.fromarray(np.round(arr * 255).astype(np.uint8), 'RGBA').save(path, optimize=True)


def lapvar(rgb, alpha):
    L = 0.2126 * rgb[..., 0] + 0.7152 * rgb[..., 1] + 0.0722 * rgb[..., 2]
    L = L * 255
    lap = -4 * L[1:-1, 1:-1] + L[:-2, 1:-1] + L[2:, 1:-1] + L[1:-1, :-2] + L[1:-1, 2:]
    m = alpha[1:-1, 1:-1] > 0.98
    if m.sum() < 400:
        return 0.0
    return float(np.median(np.abs(lap[m]) ** 2))


def main(sheet, outdir):
    os.makedirs(outdir, exist_ok=True)
    meta = json.load(open(sheet + '.anchors.json'))
    im = np.asarray(Image.open(sheet).convert('RGBA')).astype(np.float64) / 255.0
    ppu3 = meta['px_per_unit']
    res = dict(sheet=os.path.basename(sheet), sheet_px=meta['sheet'], lint=meta['lint'], px_per_unit_3x=ppu3, items={}, devices=[])
    atlas = {}
    for name, it in meta['items'].items():
        x, y, w, h = it['rect']
        crop = im[y:y + h, x:x + w]
        rec = dict(kind=it['kind'], state=it['state'], size3x=[w, h])
        base = dict()
        for n, f in ((3, 1.0), (2, 1.5), (1, 3.0)):
            pre = downscale(crop, f) if f != 1.0 else np.concatenate([srgb_to_lin(crop[..., :3]) * crop[..., 3:4], crop[..., 3:4]], axis=-1)
            to_png(pre, os.path.join(outdir, '%s@%dx.png' % (name, n)))
            base[n] = pre
        # alfa-perem: premultiplikált tárolás (a futásidejű bilineáris szűrés így nem ad sötét/világos peremet);
        # átlátszó pixel nem hordozhat színt
        a2 = base[2][..., 3]
        st = base[2][..., :3] / np.maximum(base[2][..., 3:4], 1e-6)
        png = np.asarray(Image.open(os.path.join(outdir, '%s@2x.png' % name))).astype(int)
        rec['color_in_transparent'] = int(((png[..., 3] == 0) & (png[..., :3].sum(axis=-1) > 0)).sum())
        rec['premul_ok'] = bool((base[2][..., :3] <= base[2][..., 3:4] + 1e-6).all())
        # mikrorészlet 2×-en, átlátszatlan területen (sRGB-ben mérve)
        s2 = lin_to_srgb(st)
        rec['lapvar_med_2x'] = round(lapvar(s2, a2), 1)
        if it['nine']:
            l, r_, t, b = it['nine']
            ok = l + r_ < w * 0.9 and t + b < h * 0.9
            rec['nine_3x'] = it['nine']
            rec['nine_ok'] = bool(ok)
            rec['nine_1x'] = [int(round(v / 3)) for v in it['nine']]
        atlas[name] = dict(kind=it['kind'], state=it['state'], nine_px_1x=rec.get('nine_1x'), size_1x=[int(round(w / 3)), int(round(h / 3))])
        res['items'][name] = rec
    for dev, hpx in DEVICES:
        s = hpx / 900.0
        bucket = min(3, max(1, math.ceil(s - 1e-9)))
        need = BU_TO_U * s
        have = PX_PER_BU_1X * bucket
        res['devices'].append(dict(device=dev, view_h=hpx, scale=round(s, 3), bucket=bucket, texel_ratio=round(have / need, 2)))
    # kontroll: lapos, vektoros panel (egyszínű lekerekített téglalap, függőleges színátmenettel) – a mikrorészlet-mérés nullpontja
    hh, ww = 360, 600
    yy, xx = np.mgrid[0:hh, 0:ww]
    flat = np.zeros((hh, ww, 4)); flat[..., 3] = 1.0
    g = 0.18 + 0.06 * yy / hh
    flat[..., 0], flat[..., 1], flat[..., 2] = g, g * 1.05, g * 1.12
    res['control_flat_lapvar'] = round(lapvar(flat[..., :3], flat[..., 3]), 2)
    checks = dict(
        lint_ok=len(meta['lint']) == 0,
        texel_ok=all(d['texel_ratio'] >= 1.0 for d in res['devices']),
        edge_ok=all(v['color_in_transparent'] == 0 for v in res['items'].values()),
        premul_ok=all(v['premul_ok'] for v in res['items'].values()),
        nine_ok=all(v.get('nine_ok', True) for v in res['items'].values()),
        micro_ok=all(v['lapvar_med_2x'] >= 2.0 for v in res['items'].values()),
    )
    res['checks'] = checks
    res['ok'] = all(checks.values())
    json.dump(atlas, open(os.path.join(outdir, 'ui_kit.json'), 'w'), indent=1, ensure_ascii=False)
    json.dump(res, open(os.path.join(outdir, 'ui_gate.json'), 'w'), indent=1, ensure_ascii=False)
    print(json.dumps(checks))
    print('UI GATE', 'PASSED' if res['ok'] else 'FAILED', len(res['items']))
    return 0 if res['ok'] else 1


if __name__ == '__main__':
    sys.exit(main(sys.argv[1], sys.argv[2]))
@@@END FILE
tools/art/ui_hero_mock.py  (9700 bájt)
@@@BEGIN FILE path=tools/art/ui_hero_mock.py sha256=aa4044512e6c4bac8e5f8e3e0aafeb4b5e69a2f1288b44dbea551f260bf1d4de encoding=text eol=lf mode=644
# -*- coding: utf-8 -*-
"""Hős-képernyő (példaállapot) a renderelt UI-készletből — a futásidejű kompozitálás referencia-modellje (spec 6.7).

Rétegek alulról: plate → homályosított, tónusozott kivágat a matt üveg alatt → sprite (premultiplikált, kontaktárnyékkal)
→ vektoros szöveg és fókuszgyűrű. A szöveg kontrasztját a tényleges háttéren méri, és a jegyzőkönyvbe írja.

Használat: python3 ui_hero_mock.py <plate.png> <kit mappa> <kimenet.jpg> [hu|en]
A render nem tartalmaz nyelvfüggő feliratot: a zománctábla, a műszer címkéje és minden szöveg vektoros réteg.
"""
import json
import os, sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

S = 1.6                    # px / u (2560 × 1440 vászon a 1600 × 900 u nézethez)
K = 39.0 * S / 100.0       # a @2x sprite (100 px / egység) méretezése a vászonra
import os
_FONT_DIR = os.environ.get('CODEWORLD_FONTS', os.path.join(os.path.dirname(os.path.abspath(__file__)), 'fonts'))
FONT_B = os.path.join(_FONT_DIR, 'Inter-Bold.otf')
FONT_SB = os.path.join(_FONT_DIR, 'Inter-SemiBold.otf')
FONT_R = os.path.join(_FONT_DIR, 'Inter-Regular.otf')
TEXT1, TEXT2, SIGNAL = (244, 241, 234), (205, 199, 188), (242, 178, 51)
ENAMEL, INK = (236, 232, 223), (29, 29, 31)
STR = {
    'hu': dict(plaque='RENDEZŐPÁLYAUDVAR', gauge='TUDÁSSZINT', cap='JÓSLÁS · 13. LÉPÉS', q='A kulcsot (1) a 6-ossal hasonlítjuk. Mi történik?',
               opts=['a 6-os egy hellyel jobbra gördül', 'az 1-es a 4. helyre kerül', 'az 1-es és a 6-os helyet cserél', 'a ciklus véget ér'],
               hud1='ÖSSZEHASONLÍTÁS', hud2='eddig 4, j = 5'),
    'en': dict(plaque='MARSHALLING YARD', gauge='MASTERY', cap='PREDICT · STEP 13', q='The key (1) is compared with the 6. What happens next?',
               opts=['the 6 rolls one place to the right', 'the 1 drops into position 4', 'the 1 and the 6 swap places', 'the loop ends'],
               hud1='COMPARISONS', hud2='4 so far, j = 5'),
}


def u(v):
    return int(round(v * S))


def load(kit, name):
    im = Image.open('%s/%s@2x.png' % (kit, name)).convert('RGBA')
    w, h = im.size
    return im.resize((max(1, round(w * K)), max(1, round(h * K))), Image.BOX)


def over(dst, src, x, y):
    """Premultiplikált forrás a cél fölé: out = src + dst · (1 − α)."""
    d = np.asarray(dst).astype(np.float64) / 255
    s = np.asarray(src).astype(np.float64) / 255
    h, w = s.shape[:2]
    x0, y0 = max(0, x), max(0, y)
    x1, y1 = min(d.shape[1], x + w), min(d.shape[0], y + h)
    ss = s[y0 - y:y1 - y, x0 - x:x1 - x]
    dd = d[y0:y1, x0:x1]
    dd[..., :3] = ss[..., :3] + dd[..., :3] * (1 - ss[..., 3:4])
    d[y0:y1, x0:x1] = dd
    return Image.fromarray(np.round(d * 255).astype(np.uint8), dst.mode)


def nine(src, insets, W, H):
    """NinePatch: a sarkok változatlanok, az élek és a közép nyújtva. insets = (bal, jobb, fent, lent) px."""
    l, r, t, b = insets
    w, h = src.size
    out = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    xs, ys = [0, l, w - r, w], [0, t, h - b, h]
    XS, YS = [0, l, W - r, W], [0, t, H - b, H]
    for i in range(3):
        for j in range(3):
            box = (xs[i], ys[j], xs[i + 1], ys[j + 1])
            if box[2] <= box[0] or box[3] <= box[1]:
                continue
            tw, th = XS[i + 1] - XS[i], YS[j + 1] - YS[j]
            if tw <= 0 or th <= 0:
                continue
            out.paste(src.crop(box).resize((tw, th), Image.BILINEAR), (XS[i], YS[j]))
    return out


def frost(canvas, rect, tint=0.64):
    x, y, w, h = rect
    reg = canvas.crop((x, y, x + w, y + h)).convert('RGB')
    for rad in (6, 12, 20, 28):            # négy menet: a Kawase-szűrő közelítése egymás utáni Gauss-menetekkel
        reg = reg.filter(ImageFilter.GaussianBlur(rad * S / 2))
    a = np.asarray(reg).astype(np.float64) * tint
    a[..., 2] = np.minimum(255, a[..., 2] * 1.04)
    canvas.paste(Image.fromarray(np.uint8(np.clip(a, 0, 255))), (x, y))


def rel_lum(rgb):
    c = np.asarray(rgb, dtype=np.float64) / 255
    c = np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)
    return 0.2126 * c[..., 0] + 0.7152 * c[..., 1] + 0.0722 * c[..., 2]


def text(canvas, draw, xy, s, font, fill, log, shadow=True, alt=None):
    """Szöveg a valódi háttéren mért kontraszttal. alt: második színjelölt – a futásidő a nagyobb kontrasztút választja,
    ha a tervezett szín 4,5 : 1 alatt marad (renderelt tárgyon lévő felirat)."""
    x, y = xy
    bbox = draw.textbbox((x, y), s, font=font)
    bg = np.asarray(canvas.crop(bbox).convert('RGB'))
    Lb = float(np.percentile(rel_lum(bg), 90))                    # a háttér világosabb pontjaihoz mérve (szigorú)
    Lt = float(rel_lum(np.array(fill)))
    if alt is not None:
        c1 = (max(Lt, Lb) + 0.05) / (min(Lt, Lb) + 0.05)
        La = float(rel_lum(np.array(alt)))
        c2 = (max(La, Lb) + 0.05) / (min(La, Lb) + 0.05)
        if c1 < 4.5 and c2 > c1:
            fill, Lt = alt, La
    log.append(dict(text=s, contrast=round((max(Lt, Lb) + 0.05) / (min(Lt, Lb) + 0.05), 2), size_u=round(font.size / S, 1)))
    if shadow:
        draw.text((x, y + max(1, u(1))), s, font=font, fill=(0, 0, 0, 110))
    draw.text((x, y), s, font=font, fill=fill)


def main(plate, kit, out, lang='hu'):
    T = STR[lang]
    meta = json.load(open(kit + '/ui_kit.json'))
    im = Image.open(plate).convert('RGB')
    W, H = im.size
    x0 = (W - 2560) // 2
    canvas = im.crop((x0, 0, x0 + 2560, 1440)).convert('RGBA')
    log = []
    # kérdéspanel: matt üveg, NinePatch (nyújtás ≤ 2,0×)
    px, py, pw, ph = u(500), u(700), u(600), u(186)
    glass = load(kit, 'panel_glass')
    ins = [round(v * 2 * K) for v in meta['panel_glass']['nine_px_1x']]
    marg = round(0.35 * 100 * K)
    stretch = max((pw + 2 * marg) / glass.size[0], (ph + 2 * marg) / glass.size[1])
    frost(canvas, (px + u(6), py + u(6), pw - u(12), ph - u(12)))
    canvas = over(canvas, nine(glass, ins, pw + 2 * marg, ph + 2 * marg), px - marg, py - marg)
    # HUD: zománctábla, lapozós számláló, műszer, lámpasor
    pq = load(kit, 'plaque_sector')
    canvas = over(canvas, pq, u(14), u(6))
    hx, hy, hw, hh = u(292), u(10), u(250), u(104)            # kis füstüveg panel a HUD-számláló mögött
    frost(canvas, (hx + u(4), hy + u(4), hw - u(8), hh - u(8)), tint=0.48)   # világos fal előtt sötétebb füstüveg
    canvas = over(canvas, nine(glass, ins, hw + 2 * marg, hh + 2 * marg), hx - marg, hy - marg)
    fl = load(kit, 'flap_4').resize((round(load(kit, 'flap_4').size[0] * 0.78), round(load(kit, 'flap_4').size[1] * 0.78)), Image.BOX)
    canvas = over(canvas, fl, hx + u(2), hy + u(2))
    gz = load(kit, 'gauge_level')
    canvas = over(canvas, gz, u(1600 - 12) - gz.size[0], u(2))
    lm = load(kit, 'lamps_level')
    canvas = over(canvas, lm, u(1600 - 22) - lm.size[0] - gz.size[0], u(16))
    # válaszgombok (A = fókuszban: rámutatás-állapot + vektoros fókuszgyűrű)
    opts = [('A', T['opts'][0], 'btn_hover'), ('B', T['opts'][1], 'btn_normal'), ('C', T['opts'][2], 'btn_normal'), ('D', T['opts'][3], 'btn_normal')]
    bt = load(kit, 'btn_normal')
    pos = []
    for k, (lab, s, spr) in enumerate(opts):
        cx = px + u(24) + (k % 2) * u(300)
        cy = py + u(80) + (k // 2) * u(54)
        b0 = load(kit, spr)
        b = b0.resize((round(b0.size[0] * 0.72), round(b0.size[1] * 0.72)), Image.BOX)     # 46 u-s válaszgomb
        canvas = over(canvas, b, cx - b.size[0] // 2 + u(16), cy - b.size[1] // 2 + u(14))
        pos.append((cx + u(16), cy + u(14), lab, s))
    d = ImageDraw.Draw(canvas, 'RGBA')
    f_title = ImageFont.truetype(FONT_B, u(19))
    f_q = ImageFont.truetype(FONT_SB, u(17))
    f_opt = ImageFont.truetype(FONT_SB, u(14))
    f_lab = ImageFont.truetype(FONT_B, u(13))
    f_cap = ImageFont.truetype(FONT_SB, u(11))
    text(canvas, d, (px + u(26), py + u(18)), T['cap'], f_cap, SIGNAL, log)
    text(canvas, d, (px + u(26), py + u(34)), T['q'], f_q, TEXT1, log)
    # zománctábla és műszer: vektoros felirat a renderelt tárgyon
    f_pl = ImageFont.truetype(FONT_B, u(17))
    pb = d.textbbox((0, 0), T['plaque'], font=f_pl)
    pcx, pcy = u(14) + pq.size[0] / 2, u(6) + pq.size[1] / 2
    text(canvas, d, (pcx - (pb[2] - pb[0]) / 2, pcy - (pb[3] - pb[1]) / 2 - pb[1]), T['plaque'], f_pl, ENAMEL, log, shadow=False)
    f_g = ImageFont.truetype(FONT_SB, u(6.5))
    gb = d.textbbox((0, 0), T['gauge'], font=f_g)
    gcx, gcy = u(1600 - 12) - gz.size[0] / 2, u(2) + gz.size[1] / 2
    text(canvas, d, (gcx - (gb[2] - gb[0]) / 2, gcy + gz.size[1] * 0.12), T['gauge'], f_g, INK, log, shadow=False, alt=ENAMEL)
    for (cx, cy, lab, s) in pos:
        tb = d.textbbox((0, 0), lab, font=f_lab)
        d.text((cx - (tb[2] - tb[0]) / 2, cy - (tb[3] - tb[1]) / 2 - tb[1]), lab, font=f_lab, fill=(40, 26, 8))
        text(canvas, d, (cx + u(32), cy - u(10)), s, f_opt, TEXT1, log)
    fx, fy, _, _ = pos[0]
    r = u(19)
    d.ellipse((fx - r, fy - r, fx + r, fy + r), outline=SIGNAL, width=u(3))
    f_big = ImageFont.truetype(FONT_SB, u(14))
    text(canvas, d, (hx + u(92), hy + u(30)), T['hud1'], f_cap, TEXT1, log)
    text(canvas, d, (hx + u(92), hy + u(48)), T['hud2'], f_big, TEXT1, log)
    canvas.convert('RGB').save(out, quality=90)
    rep = dict(stretch_panel=round(stretch, 2), texts=log, min_contrast=min(t['contrast'] for t in log))
    json.dump(rep, open(out + '.json', 'w'), ensure_ascii=False, indent=1)
    print(json.dumps(rep, ensure_ascii=False)[:600])


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4] if len(sys.argv) > 4 else 'hu')
@@@END FILE
tools/audio/requirements.txt  (46 bájt)
@@@BEGIN FILE path=tools/audio/requirements.txt sha256=1839f9ebfe6ef8dbf3960d324981bdc15fa2378d9bb2f754e1af4ae7360baf4e encoding=text eol=lf mode=644
numpy==2.5.3
scipy==1.18.1
matplotlib==3.11.2
@@@END FILE
tools/audio/synth.py  (12470 bájt)
@@@BEGIN FILE path=tools/audio/synth.py sha256=ee62a85db93eb6258c386d29a0365421f83e854a70233c7d84c8eb8d2bf58040 encoding=text eol=lf mode=644
# -*- coding: utf-8 -*-
"""CodeWorld hangszintézis-mag (spec 12.3): oszcillátorok, hangszerek, terem, mérés.

Minden függvény determinisztikus: a véletlen kizárólag a kapott numpy Generatorból jön.
Mintavétel: 48 000 Hz, belső formátum float64, sztereó tömb alakja (n, 2).
"""
import numpy as np
from scipy import signal

FS = 48000


def midi_hz(m):
    return 440.0 * 2.0 ** ((np.asarray(m, dtype=float) - 69.0) / 12.0)


def t_axis(dur):
    return np.arange(int(round(dur * FS))) / FS


# ------------------------------------------------------------------ burkolók
def adsr(n, a, d, s, r, hold=None):
    """ADSR n mintára; hold = a kitartás vége másodpercben (alapból n - r)."""
    a, d, r = (max(1, int(x * FS)) for x in (a, d, r))
    h = n - r if hold is None else min(n - r, int(hold * FS))
    env = np.zeros(n)
    i = 0
    seg = np.linspace(0, 1, a, endpoint=False)
    k = min(a, n); env[:k] = seg[:k]; i = k
    if i < h:
        seg = 1 - (1 - s) * (1 - np.exp(-np.arange(min(d * 4, h - i)) / d))
        env[i:i + len(seg)] = seg; i += len(seg)
        env[i:h] = s; i = max(i, h)
    lvl = env[i - 1] if i > 0 else 0
    rem = n - i
    if rem > 0:
        env[i:] = lvl * np.exp(-np.arange(rem) / (r / 4.6))
    return env


def exp_decay(n, t60):
    return np.exp(-6.9078 * np.arange(n) / (t60 * FS))


# ------------------------------------------------------------------ oszcillátorok
def _polyblep(t, dt):
    y = np.zeros_like(t)
    m = t < dt
    x = t[m] / dt[m] if np.ndim(dt) else t[m] / dt
    y[m] = x + x - x * x - 1
    m2 = t > 1 - (dt if not np.ndim(dt) else dt)
    x = (t[m2] - 1) / (dt[m2] if np.ndim(dt) else dt)
    y[m2] = x * x + x + x + 1
    return y


def saw(freq, n, phase0=0.0):
    """Sávkorlátozott fűrész (PolyBLEP); freq lehet skalár vagy n hosszú tömb."""
    f = np.broadcast_to(np.asarray(freq, dtype=float), (n,))
    dt = f / FS
    ph = (phase0 + np.cumsum(dt)) % 1.0
    return 2 * ph - 1 - _polyblep(ph, dt)


def sine(freq, n, phase0=0.0):
    f = np.broadcast_to(np.asarray(freq, dtype=float), (n,))
    return np.sin(2 * np.pi * (phase0 + np.cumsum(f) / FS))


def noise(rng, n):
    return rng.standard_normal(n)


def lp(x, fc, order=2):
    b, a = signal.butter(order, min(fc, FS * 0.45) / (FS / 2), 'low')
    return signal.lfilter(b, a, x, axis=0)


def hp(x, fc, order=2):
    b, a = signal.butter(order, fc / (FS / 2), 'high')
    return signal.lfilter(b, a, x, axis=0)


def bp(x, lo, hi, order=2):
    b, a = signal.butter(order, [lo / (FS / 2), min(hi, FS * 0.45) / (FS / 2)], 'band')
    return signal.lfilter(b, a, x, axis=0)


def peak(x, f0, q, gain_db):
    """RBJ csúcsszűrő (rezonáns test kiemeléséhez)."""
    A = 10 ** (gain_db / 40); w = 2 * np.pi * f0 / FS; al = np.sin(w) / (2 * q)
    b = [1 + al * A, -2 * np.cos(w), 1 - al * A]; a = [1 + al / A, -2 * np.cos(w), 1 - al / A]
    return signal.lfilter(np.array(b) / a[0], np.array(a) / a[0], x, axis=0)


# ------------------------------------------------------------------ hangszerek
def ks_pluck(rng, f, dur, t60=2.5, bright=0.6, pick=0.18):
    """Karplus–Strong húr blokkos vektorizálással; törtkésleltetés lineáris interpolációval."""
    n = int(dur * FS)
    P = FS / f - 0.5
    N = int(np.floor(P)); d = P - N
    g = 10 ** (-3.0 / (t60 * f))
    exc = noise(rng, N)
    exc = lp(np.tile(exc, 3), min(f * (4 + 10 * bright), 9000), 2)[2 * N:]   # puha pengetés: az energia az alsó ~4–14 felhangban
    k = max(1, int(pick * N)); exc[k:] -= exc[:-k] * 0.9         # pengetési pont: fésűszűrő
    exc -= exc.mean()
    exc /= max(np.abs(exc).max(), 1e-9)
    o = 2                                     # két vezető nulla: a visszacsatolás indexe sosem negatív
    y = np.zeros(o + n + N + 3)
    y[o:o + N] = exc
    # y[i] = g*(c0*y[i-N] + c1*y[i-N-1] + c2*y[i-N-2]); c = (0,5; 0,5) * (1-d; d): átlagoló + lineáris interpoláció
    c0, c1, c2 = 0.5 * (1 - d), 0.5, 0.5 * d
    i = o + N
    while i < o + n:
        j = min(i + N, o + n)
        L = j - i
        y[i:j] = g * (c0 * y[i - N:i - N + L] + c1 * y[i - N - 1:i - N - 1 + L] + c2 * y[i - N - 2:i - N - 2 + L])
        i = j
    y = y[o:]
    out = y[:n]
    fade = min(n, int(0.03 * FS)); out[-fade:] *= np.linspace(1, 0, fade)
    return out


def modal(rng, f, dur, ratios, amps, t60s, mallet=0.004, tremolo=0.0):
    """Modális szintézis (vibrafon, marimba, harang, fémes ütés)."""
    n = int(dur * FS); t = np.arange(n) / FS
    y = np.zeros(n)
    for r, a, T in zip(ratios, amps, t60s):
        fr = f * r
        if fr > FS * 0.45:
            continue
        y += a * np.sin(2 * np.pi * fr * t + rng.uniform(0, 2 * np.pi)) * exp_decay(n, T)
    if mallet > 0:
        m = int(mallet * FS); y[:m] += lp(noise(rng, m), 3500) * np.linspace(1, 0, m) * 0.3
    if tremolo > 0:
        y *= 1 - 0.35 * (0.5 + 0.5 * np.sin(2 * np.pi * tremolo * t))
    att = int(0.002 * FS); y[:att] *= np.linspace(0, 1, att)
    return y


def vibes(rng, f, dur):
    return modal(rng, f, dur, [1, 3.98, 9.88], [1.0, 0.22, 0.05], [3.2, 0.9, 0.35], mallet=0.003, tremolo=5.4)


def marimba(rng, f, dur):
    return modal(rng, f, dur, [1, 3.93, 9.2], [1.0, 0.35, 0.08], [0.9, 0.18, 0.06], mallet=0.006)


def bell(rng, f, dur):
    return modal(rng, f, dur, [0.56, 1, 1.19, 1.71, 2.0, 2.74, 3.0], [0.35, 1, 0.5, 0.45, 0.3, 0.2, 0.15],
                 [4.0, 3.2, 2.2, 1.8, 1.2, 0.9, 0.7], mallet=0.002)


def epiano(rng, f, dur, vel=0.8):
    """Két operátoros FM elektromos zongora + rövid hangvilla-felhang."""
    n = int(dur * FS); t = np.arange(n) / FS
    idx = (0.4 + 2.2 * vel) * np.exp(-t / 0.35) + 0.25
    mod = np.sin(2 * np.pi * f * t) * idx
    y = np.sin(2 * np.pi * f * t + mod) * exp_decay(n, 2.6)
    y += 0.12 * vel * np.sin(2 * np.pi * f * 7.03 * t) * exp_decay(n, 0.12)
    att = int(0.003 * FS); y[:att] *= np.linspace(0, 1, att)
    return y


def pad_voice(rng, f, dur, a=0.9, r=1.6, cutoff=1400, detune=0.07):
    n = int((dur + r) * FS)
    y = np.zeros(n)
    for c in (-detune, 0.0, detune):
        y += saw(f * 2 ** (c / 12), n, rng.uniform())
    y = lp(y / 3, cutoff, 2)
    y = lp(y, cutoff * 2.2, 1)
    return y * adsr(n, a, 0.8, 0.85, r, hold=dur)


def strings(rng, f, dur, a=0.5, r=0.9):
    n = int((dur + r) * FS); t = np.arange(n) / FS
    vib = 1 + 0.004 * np.sin(2 * np.pi * 5.1 * t + rng.uniform(0, 6.28)) * np.clip(t / 0.6, 0, 1)
    y = 0.5 * saw(f * vib, n, rng.uniform()) + 0.5 * saw(f * vib * 1.003, n, rng.uniform())
    y = lp(y, 2600, 2); y = peak(y, 900, 1.2, 3)
    return y * adsr(n, a, 0.3, 0.9, r, hold=dur)


def bass(rng, f, dur, vel=0.8):
    n = int((dur + 0.25) * FS); t = np.arange(n) / FS
    y = np.sin(2 * np.pi * f * t) + 0.25 * np.sin(4 * np.pi * f * t + 0.3)
    y = np.tanh(1.6 * y) * adsr(n, 0.008, 0.25, 0.55, 0.22, hold=dur)
    return lp(y, 900, 2) * vel


def kick(rng, vel=1.0):
    n = int(0.42 * FS); t = np.arange(n) / FS
    fr = 48 + 70 * np.exp(-t / 0.035)
    y = np.sin(2 * np.pi * np.cumsum(fr) / FS) * exp_decay(n, 0.38)
    y[:int(0.004 * FS)] += lp(noise(rng, int(0.004 * FS)), 2500) * 0.25
    return y * vel


def brush(rng, vel=1.0, swish=0.16):
    n = int(0.45 * FS)
    y = bp(noise(rng, n), 1800, 9000) * adsr(n, swish, 0.05, 0.4, 0.2, hold=swish + 0.02) * 0.5
    tap = int(0.06 * FS)
    y[:tap] += bp(noise(rng, tap), 900, 5000) * exp_decay(tap, 0.05)
    return y * vel


def shaker(rng, vel=1.0):
    n = int(0.09 * FS)
    y = hp(noise(rng, n), 5500, 2) * adsr(n, 0.012, 0.02, 0.3, 0.05)
    return y * vel * 0.5


# ------------------------------------------------------------------ tér
def pan(mono, p):
    """Állandó teljesítményű panoráma, p ∈ [−1, 1]."""
    a = (p + 1) * np.pi / 4
    return np.stack([mono * np.cos(a), mono * np.sin(a)], axis=1)


def room_ir(rng, t60=1.8, length=2.6, predelay=0.018, bands=((0, 400, 1.15), (400, 2500, 1.0), (2500, 8000, 0.7), (8000, 20000, 0.4))):
    """Szintetikus sztereó teremválasz: sávonként eltérő lecsengésű, dekorrelált zaj + korai visszaverődések."""
    n = int(length * FS)
    ir = np.zeros((n, 2))
    for ch in range(2):
        z = noise(rng, n)
        acc = np.zeros(n)
        for lo, hi, k in bands:
            if lo == 0:
                s = lp(z, hi, 2)
            elif hi >= 20000:
                s = hp(z, lo, 2)
            else:
                s = bp(z, lo, hi, 2)
            acc += s * exp_decay(n, t60 * k)
        pd = int(predelay * FS)
        acc = np.concatenate([np.zeros(pd), acc[:-pd]])
        for _ in range(9):
            d = int(rng.uniform(0.004, 0.06) * FS); acc[d] += rng.uniform(-0.6, 0.6)
        fade = int(0.2 * FS); acc[-fade:] *= np.linspace(1, 0, fade)
        ir[:, ch] = acc
    return ir / np.sqrt((ir ** 2).sum(axis=0).mean())


def narrow(ir, width):
    """Közép/oldal szélesség: width = 1 eredeti, 0 mono. A mono-kompatibilitás állítója."""
    m, s = (ir[:, 0] + ir[:, 1]) / 2, (ir[:, 0] - ir[:, 1]) / 2 * width
    return np.stack([m + s, m - s], axis=1)


def convolve_st(x, ir):
    """Sztereó (n,2) jel konvolúciója sztereó IR-rel (csatornánként)."""
    if x.ndim == 1:
        x = np.stack([x, x], axis=1)
    return np.stack([signal.fftconvolve(x[:, c], ir[:, c]) for c in range(2)], axis=1)


# ------------------------------------------------------------------ mérés (ITU-R BS.1770-4, 48 kHz)
_K1 = ([1.53512485958697, -2.69169618940638, 1.19839281085285], [1.0, -1.69065929318241, 0.73248077421585])
_K2 = ([1.0, -2.0, 1.0], [1.0, -1.99004745483398, 0.99007225036621])


def _kweight(x):
    if x.ndim == 1:
        x = x[:, None]
    y = signal.lfilter(*_K1, x, axis=0)
    return signal.lfilter(*_K2, y, axis=0)


def _block_power(y, win, hop):
    n = y.shape[0]
    if n < win:
        y = np.vstack([y, np.zeros((win - n, y.shape[1]))]); n = win
    idx = np.arange(0, n - win + 1, hop)
    cs = np.vstack([np.zeros((1, y.shape[1])), np.cumsum(y ** 2, axis=0)])
    return ((cs[idx + win] - cs[idx]) / win).sum(axis=1)


def loudness(x):
    """Integrált hangosság (LUFS), max. momentán (400 ms) és rövid távú (3 s), LRA (LU)."""
    y = _kweight(np.asarray(x, dtype=float))
    zb = _block_power(y, int(0.4 * FS), int(0.1 * FS))
    lb = -0.691 + 10 * np.log10(np.maximum(zb, 1e-20))
    g1 = zb[lb > -70]
    if len(g1) == 0:
        return dict(I=-np.inf, M=-np.inf, S=-np.inf, LRA=0.0)
    rel = -0.691 + 10 * np.log10(g1.mean()) - 10
    g2 = zb[(lb > -70) & (lb > rel)]
    I = -0.691 + 10 * np.log10(g2.mean())
    zs = _block_power(y, int(3.0 * FS), int(0.1 * FS))
    ls = -0.691 + 10 * np.log10(np.maximum(zs, 1e-20))
    sl = ls[ls > -70]
    lra = 0.0
    if len(sl) > 1:
        relS = -0.691 + 10 * np.log10(zs[ls > -70].mean()) - 20
        sl = sl[sl > relS]
        if len(sl) > 1:
            lra = float(np.percentile(sl, 95) - np.percentile(sl, 10))
    return dict(I=float(I), M=float(lb.max()), S=float(ls.max()), LRA=lra)


def true_peak_db(x):
    x = np.asarray(x, dtype=float)
    if x.ndim == 1:
        x = x[:, None]
    up = signal.resample_poly(x, 4, 1, axis=0)
    return float(20 * np.log10(max(np.abs(up).max(), 1e-12)))


def normalize_lufs(x, target):
    L = loudness(x)['I']
    return x * 10 ** ((target - L) / 20)


def limit_tp(x, ceiling_db=-1.0, look=0.002, release=0.08):
    """Előretekintő csúcskorlátozó a 4× túlmintavételezett csúcsokra."""
    x = np.asarray(x, dtype=float)
    st = x if x.ndim == 2 else x[:, None]
    up = np.abs(signal.resample_poly(st, 4, 1, axis=0)).max(axis=1)
    pk = up.reshape(-1, 4).max(axis=1) if len(up) % 4 == 0 else np.pad(up, (0, 4 - len(up) % 4)).reshape(-1, 4).max(axis=1)
    pk = pk[:st.shape[0]]
    c = 10 ** (ceiling_db / 20) * 0.995
    need = np.minimum(1.0, c / np.maximum(pk, 1e-12))
    L = int(look * FS)
    from scipy.ndimage import minimum_filter1d
    m = minimum_filter1d(need, size=2 * L + 1).tolist()
    a = float(np.exp(-1 / (release * FS)))
    g = [1.0] * len(m)
    cur = 1.0
    for i, v in enumerate(m):
        cur = v if v < cur else a * cur + (1 - a) * v
        g[i] = cur
    g = np.asarray(g)
    y = st * g[:, None]
    return y if x.ndim == 2 else y[:, 0]


def to_pcm16(x, rng):
    """TPDF-ditherrel 16 bitre (determinisztikus generátorral)."""
    d = (rng.uniform(-0.5, 0.5, x.shape) + rng.uniform(-0.5, 0.5, x.shape)) / 32767
    return np.clip(np.round((x + d) * 32767), -32768, 32767).astype(np.int16)
@@@END FILE
tools/audio/music.py  (15161 bájt)
@@@BEGIN FILE path=tools/audio/music.py sha256=6453e5b462714ffebb09ce532a2addb4fdafedb0d406be3c2f14508e6935eb87 encoding=text eol=lf mode=644
# -*- coding: utf-8 -*-
"""Adaptív szektorzene (spec 12.4): partitúra-generátor és rétegenkénti (L0–L4) render.

A partitúra determinisztikus: ugyanaz a (szektor, seed) ugyanazt a hangeseménylistát és bitre
ugyanazt a mintasort adja (rögzített numpy/scipy verzión). Forma: AABA, 4 × 8 ütem = 32 ütem.
"""
import numpy as np
import synth as S

MODES = {
    'ion': [0, 2, 4, 5, 7, 9, 11], 'mix': [0, 2, 4, 5, 7, 9, 10], 'dor': [0, 2, 3, 5, 7, 9, 10],
    'aeo': [0, 2, 3, 5, 7, 8, 10], 'lyd': [0, 2, 4, 6, 7, 9, 11],
}

# szektor: hangnem (MIDI alaphang), modus, tempó, metrum (ütésszám, osztás), A és B progresszió (fokok),
# hangszer rétegenként: L0 alap, L1 pulzus, L2 dallam, L3 ritmus, L4 teljesség
SECTOR_MUSIC = {
    1: dict(name='Rendezőpályaudvar', root=50, mode='mix', bpm=92, meter=(4, 2), A=[1, 7, 4, 1, 1, 7, 4, 5], B=[6, 4, 2, 5, 6, 4, 5, 5],
            L1='pluck', L2='vibes', L3='brushkit', L4='strings', pad_cut=1500, seed=101),
    2: dict(name='Diszpécserközpont', root=57, mode='dor', bpm=84, meter=(4, 2), A=[1, 4, 1, 7, 1, 4, 3, 7], B=[4, 5, 1, 1, 4, 5, 7, 7],
            L1='epiano', L2='bell', L3='brushkit', L4='strings', pad_cut=1100, seed=202),
    3: dict(name='Raktárváros', root=52, mode='aeo', bpm=100, meter=(4, 2), A=[1, 6, 7, 1, 1, 6, 4, 5], B=[4, 6, 7, 1, 4, 6, 7, 5],
            L1='marimba', L2='vibes', L3='kickkit', L4='strings', pad_cut=1300, seed=303),
    4: dict(name='Postahivatal', root=55, mode='ion', bpm=96, meter=(4, 2), A=[1, 5, 6, 4, 1, 5, 4, 5], B=[6, 3, 4, 1, 6, 2, 4, 5],
            L1='pluck', L2='bell', L3='shakerkit', L4='strings', pad_cut=1700, seed=404),
    5: dict(name='Erdő', root=48, mode='lyd', bpm=72, meter=(2, 3), A=[1, 2, 1, 5, 1, 2, 6, 5], B=[4, 2, 1, 5, 4, 2, 5, 5],
            L1='pluck', L2='vibes', L3='shakerkit', L4='strings', pad_cut=1200, seed=505),
    6: dict(name='Archívum', root=58, mode='ion', bpm=66, meter=(4, 2), A=[1, 3, 4, 5, 1, 3, 4, 1], B=[6, 4, 1, 5, 6, 4, 2, 5],
            L1='epiano', L2='vibes', L3='brushkit', L4='strings', pad_cut=1000, seed=606),
    7: dict(name='Tervezőiroda', root=57, mode='ion', bpm=88, meter=(4, 2), A=[1, 4, 6, 5, 1, 4, 2, 5], B=[4, 5, 3, 6, 4, 5, 1, 1],
            L1='marimba', L2='epiano', L3='shakerkit', L4='bell', pad_cut=1600, seed=707),
    8: dict(name='Jeltorony', root=49, mode='aeo', bpm=108, meter=(4, 2), A=[1, 6, 3, 7, 1, 6, 4, 5], B=[6, 7, 1, 1, 6, 7, 5, 5],
            L1='pluck', L2='epiano', L3='kickkit', L4='bell', pad_cut=1400, seed=808),
    9: dict(name='Trezor', root=50, mode='aeo', bpm=80, meter=(4, 2), A=[1, 1, 6, 7, 1, 1, 4, 5], B=[6, 4, 6, 5, 6, 4, 2, 5],
            L1='marimba', L2='bell', L3='kickkit', L4='strings', pad_cut=900, seed=909),
}

LAYERS = ['L0', 'L1', 'L2', 'L3', 'L4']
LAYER_NAMES = {'L0': 'alap (pad + mélyhang)', 'L1': 'pulzus (osztinátó)', 'L2': 'dallam', 'L3': 'ritmus + basszus', 'L4': 'teljesség (ellenszólam, csillogás)'}
STEM_LUFS = {'L0': -23.0, 'L1': -25.0, 'L2': -24.5, 'L3': -25.0, 'L4': -27.0}   # szólóban mért célhangosság
SEND = {'L0': 0.35, 'L1': 0.25, 'L2': 0.45, 'L3': 0.12, 'L4': 0.5}
PAN = {'pad': 0.0, 'L1': -0.35, 'L2': 0.3, 'bass': 0.0, 'kick': 0.0, 'brush': 0.15, 'shaker': -0.25, 'L4': 0.4, 'shimmer': -0.45}


class Score:
    """Hangeseménylista: (réteg, hangszer, kezdet s, hossz s, MIDI vagy None, erősség, panoráma)."""

    def __init__(self, cfg, bars=32, seed=None):
        self.cfg = cfg
        self.rng = np.random.default_rng(cfg['seed'] if seed is None else seed)
        beats, sub = cfg['meter']
        self.beats, self.sub = beats, sub
        beat_s = 60.0 / cfg['bpm'] * (1.5 if sub == 3 else 1.0)  # 6/8: az ütés pontozott negyed
        self.step = beat_s / sub
        self.bar_s = beat_s * beats
        self.bars = bars
        self.length = self.bar_s * bars
        self.scale = MODES[cfg['mode']]
        self.ev = []
        form = cfg['A'] + cfg['A'] + cfg['B'] + cfg['A']
        self.prog = (form * ((bars + 31) // 32))[:bars]
        self._compose()

    # --- harmónia
    def degree_pitch(self, deg, octave_base):
        i = deg - 1
        return octave_base + self.scale[i % 7] + 12 * (i // 7)

    def chord(self, deg, size=4):
        return [self.cfg['root'] + self.scale[(deg - 1 + 2 * k) % 7] + 12 * ((deg - 1 + 2 * k) // 7) for k in range(size)]

    def scale_pitches(self, lo, hi):
        out = []
        for o in range(-2, 4):
            for s in self.scale:
                p = self.cfg['root'] + 12 * o + s
                if lo <= p <= hi:
                    out.append(p)
        return sorted(out)

    def _add(self, layer, inst, t, dur, pitch, vel, pan):
        self.ev.append((layer, inst, float(t), float(dur), pitch, float(vel), float(pan)))

    def _hum(self, t, ms=6):
        return t + self.rng.uniform(-ms, ms) / 1000.0

    def _compose(self):
        r = self.rng
        prev = None
        n_steps = self.beats * self.sub
        arps = [[0, 1, 2, 3, 2, 1, 0, 2], [0, 2, 1, 3, 0, 2, 1, 3], [0, 1, 2, 1, 3, 2, 1, 2], [0, 3, 2, 1, 0, 3, 1, 2]]
        arp = arps[int(r.integers(len(arps)))]
        if n_steps != 8:
            arp = [0, 1, 2, 3, 2, 1][:n_steps]
        rhythms = [[1, 0, 0, 1, 0, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0], [1, 0, 1, 0, 0, 1, 0, 1, 1, 0, 0, 0, 1, 0, 0, 0],
                   [0, 0, 1, 0, 1, 0, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0], [1, 0, 0, 0, 1, 0, 1, 1, 0, 0, 1, 0, 0, 0, 0, 0]]
        motif_cache = {}
        mel_pool = self.scale_pitches(self.cfg['root'] + 10, self.cfg['root'] + 29)
        for b, deg in enumerate(self.prog):
            t0 = b * self.bar_s
            ch = self.chord(deg)
            # L0: pad – hangvezetés a legkisebb elmozdulással
            cands = []
            for inv in range(4):
                v = sorted([(p - self.cfg['root']) % 12 + self.cfg['root'] + (12 if k < inv else 0) for k, p in enumerate(ch)])
                v = [p + 0 for p in v]
                cands.append(v)
            if prev is None:
                voicing = cands[0]
            else:
                voicing = min(cands, key=lambda v: sum(abs(a - c) for a, c in zip(v, prev)))
            prev = voicing
            for p in voicing:
                self._add('L0', 'pad', t0, self.bar_s, p, 0.7, 0.0)
            self._add('L0', 'drone', t0, self.bar_s, ch[0] - 24 if ch[0] - 24 >= 33 else ch[0] - 12, 0.5, 0.0)
            # L1: osztinátó
            for k in range(n_steps):
                p = voicing[arp[k % len(arp)] % len(voicing)] + 12
                v = (0.85 if k % self.sub == 0 else 0.6) * r.uniform(0.9, 1.05)
                self._add('L1', self.cfg['L1'], self._hum(t0 + k * self.step), self.step * 2.2, p, v, PAN['L1'])
            # L3: ritmus és basszus
            kit = self.cfg['L3']
            for k in range(n_steps):
                tk = t0 + k * self.step
                beat, pos = divmod(k, self.sub)
                if pos == 0 and (beat == 0 or (beat == 2 and kit != 'shakerkit')):
                    self._add('L3', 'kick', self._hum(tk, 3), 0.4, None, 0.9 if beat == 0 else 0.7, 0.0)
                if pos == 0 and beat % 2 == 1 and kit == 'brushkit':
                    self._add('L3', 'brush', self._hum(tk, 4), 0.4, None, 0.75, PAN['brush'])
                if kit in ('shakerkit', 'kickkit', 'brushkit'):
                    self._add('L3', 'shaker', self._hum(tk, 5), 0.09, None, (0.7 if pos == 0 else 0.45) * r.uniform(0.85, 1.1), PAN['shaker'])
            bass_steps = [0, self.sub * 2] if self.beats == 4 else [0, self.sub]
            for i, k in enumerate(bass_steps):
                p = ch[0] - 12 if i == 0 else (ch[2] - 12 if r.random() < 0.5 else ch[0] - 12)
                while p > self.cfg['root'] - 2:
                    p -= 12
                self._add('L3', 'bass', self._hum(t0 + k * self.step, 3), self.step * (self.sub * 2 - 0.3), p, 0.85, 0.0)
            # L4: ellenszólam és csillogás
            if b % 2 == 0:
                tgt = ch[1] + 12 if r.random() < 0.6 else ch[3] + 12
                self._add('L4', self.cfg['L4'], t0, self.bar_s * 2 - 0.1, tgt, 0.6, PAN['L4'])
            if b % 4 == 0:
                self._add('L4', 'shimmer', t0 + self.step * 2, 3.0, ch[0] + 36, 0.35, PAN['shimmer'])
        # L2: dallam – kétütemes motívumok, az A-részekben ismételve (felismerhetőség)
        sec_len = 8
        for b0 in range(0, self.bars, 2):
            section = 'B' if (b0 // sec_len) % 4 == 2 else 'A'
            key = (section, (b0 % sec_len) // 2)
            if key not in motif_cache:
                rh = rhythms[int(r.integers(len(rhythms)))][:2 * n_steps]
                contour = [int(r.integers(-2, 3)) for _ in range(len(rh))]
                motif_cache[key] = (rh, contour)
            rh, contour = motif_cache[key]
            cur = None
            onsets = [k for k, on in enumerate(rh) if on]
            for j, k in enumerate(onsets):
                bar = b0 + k // n_steps
                if bar >= self.bars:
                    break
                ch = self.chord(self.prog[bar])
                strong = (k % n_steps) % (self.sub * 2) == 0
                if cur is None or strong:
                    tones = [p for p in mel_pool if (p - self.cfg['root']) % 12 in [(c - self.cfg['root']) % 12 for c in ch[:3]]]
                    base = cur if cur is not None else mel_pool[len(mel_pool) // 2]
                    cur = min(tones, key=lambda p: abs(p - base - contour[j]))
                else:
                    i = mel_pool.index(cur) if cur in mel_pool else len(mel_pool) // 2
                    cur = mel_pool[int(np.clip(i + contour[j], 0, len(mel_pool) - 1))]
                nxt = onsets[j + 1] if j + 1 < len(onsets) else 2 * n_steps
                dur = (nxt - k) * self.step
                self._add('L2', self.cfg['L2'], self._hum(b0 * self.bar_s + k * self.step, 5), max(dur, self.step) + 0.4, cur, 0.75, PAN['L2'])


def _voice(rng, inst, f, dur, vel, cfg):
    if inst == 'pad':
        return S.pad_voice(rng, f, dur, cutoff=cfg['pad_cut']) * 0.32
    if inst == 'drone':
        return S.bass(rng, f, dur, 0.5) * 0.6
    if inst == 'pluck':
        return S.ks_pluck(rng, f, max(dur, 1.4), t60=2.2, bright=0.45 + 0.3 * vel) * vel
    if inst == 'epiano':
        return S.epiano(rng, f, max(dur, 1.6), vel) * 0.55 * vel
    if inst == 'marimba':
        return S.marimba(rng, f, max(dur, 1.0)) * 0.7 * vel
    if inst == 'vibes':
        return S.vibes(rng, f, max(dur, 2.4)) * 0.6 * vel
    if inst == 'bell':
        return S.bell(rng, f, max(dur, 3.0)) * 0.35 * vel
    if inst == 'strings':
        return S.strings(rng, f, dur) * 0.28 * vel
    if inst == 'shimmer':
        return S.bell(rng, f, 3.2) * 0.12 * vel
    if inst == 'bass':
        return S.bass(rng, f, dur, vel) * 0.8
    if inst == 'kick':
        return S.kick(rng, vel) * 0.8
    if inst == 'brush':
        return S.brush(rng, vel) * 0.5
    if inst == 'shaker':
        return S.shaker(rng, vel) * 0.6
    raise ValueError(inst)


def render_stems(score, tail=4.0, ir_seed=7):
    """Rétegenkénti sztereó render, terem-küldéssel, a lecsengés a hurok elejére hajtva (varrat nélküli hurok)."""
    cfg = score.cfg
    n_loop = int(round(score.length * S.FS))
    n_buf = n_loop + int(tail * S.FS)
    ir = S.room_ir(np.random.default_rng(ir_seed), t60=1.9)
    stems = {}
    for L in LAYERS:
        rng = np.random.default_rng(cfg['seed'] * 10 + LAYERS.index(L))
        dry = np.zeros((n_buf, 2))
        for (layer, inst, t, dur, pitch, vel, p) in score.ev:
            if layer != L:
                continue
            f = S.midi_hz(pitch) if pitch is not None else None
            y = _voice(rng, inst, f, dur, vel, cfg)
            i0 = int(round(t * S.FS))
            if i0 < 0:                    # a humanizálás miatt a hurok elé eső hang az előző kör végére kerül
                i0 += n_loop
            y = y[:max(0, n_buf - i0)].copy()
            k = min(len(y), 48); y[:k] *= np.linspace(0, 1, k)      # 1 ms-os felfutás: nincs indítási kattanás
            dry[i0:i0 + len(y)] += S.pan(y, p)
        wet = S.convolve_st(dry * SEND[L], ir)[:n_buf + len(ir)]
        mix = np.zeros((n_buf + len(ir), 2)); mix[:n_buf] += dry; mix[:len(wet)] += wet
        mix = S.hp(mix, 30, 2)
        loop = mix[:n_loop].copy()
        rest = mix[n_loop:]
        k = 0
        while k < len(rest):          # lecsengés-hajtogatás
            seg = rest[k:k + n_loop]
            loop[:len(seg)] += seg
            k += n_loop
        stems[L] = S.normalize_lufs(loop, STEM_LUFS[L])
    full = sum(stems.values())
    g = 10 ** ((MUSIC_LUFS - S.loudness(full)['I']) / 20)      # közös erősítés: a teljes keverék = MUSIC_LUFS
    return {L: x * g for L, x in stems.items()}


MUSIC_LUFS = -20.0


def state_mix(stems, state):
    """Világállapot (1–5) → aktív rétegek L0..L(state-1)."""
    out = np.zeros_like(stems['L0'])
    for L in LAYERS[:state]:
        out += stems[L]
    return out


def stinger(cfg, kind, seed=0):
    """Hangnemhez illesztett zenei jelzés; kind: correct | streak | mastery | worldstate."""
    rng = np.random.default_rng(cfg['seed'] * 100 + seed + {'correct': 1, 'streak': 2, 'mastery': 3, 'worldstate': 4}[kind])
    sc = Score(cfg, bars=1)
    ch = sc.chord(1)
    if kind == 'correct':
        notes = [(0.0, ch[0] + 12, 0.7), (0.07, ch[1] + 12, 0.65), (0.14, ch[2] + 12, 0.6)]
        n = int(1.3 * S.FS); y = np.zeros((n, 2))
        for t, p, v in notes:
            s = S.vibes(rng, S.midi_hz(p), 1.2) * v * 0.5
            i = int(t * S.FS); y[i:i + len(s)] += S.pan(s[:n - i], 0.2)[:n - i]
    elif kind == 'streak':
        n = int(1.8 * S.FS); y = np.zeros((n, 2))
        for j, k in enumerate([0, 1, 2, 3]):
            s = S.bell(rng, S.midi_hz(ch[k] + 24), 1.6) * 0.3
            i = int(j * 0.09 * S.FS); y[i:i + len(s)] += S.pan(s[:n - i], -0.3 + 0.2 * j)[:n - i]
    elif kind == 'mastery':
        n = int(3.6 * S.FS); y = np.zeros((n, 2))
        for p in ch:
            s = S.strings(rng, S.midi_hz(p + 12), 2.2, a=0.35, r=1.2)[:n] * 0.25
            y[:len(s)] += S.pan(s, 0.0)
        for j, p in enumerate([ch[0] + 24, ch[2] + 24, ch[0] + 36]):
            s = S.bell(rng, S.midi_hz(p), 2.8)[:n] * 0.22
            i = int((0.25 + 0.18 * j) * S.FS); y[i:i + len(s)] += S.pan(s[:n - i], 0.3 - 0.3 * j)[:n - i]
    else:  # worldstate
        n = int(5.0 * S.FS); y = np.zeros((n, 2)); t = np.arange(n) / S.FS
        riser = S.bp(S.noise(rng, n), 800, 9000) * np.clip(t / 3.0, 0, 1) ** 2 * (t < 3.05) * 0.12
        y += S.pan(riser, 0.0)
        for p in ch:
            s = S.pad_voice(rng, S.midi_hz(p + 12), 1.4, a=0.05, r=0.9, cutoff=2600)[:n] * 0.4
            i = int(3.0 * S.FS); y[i:i + len(s)] += S.pan(s[:n - i], 0.0)[:n - i]
        s = S.bell(rng, S.midi_hz(ch[0] + 36), 2.0)[:n] * 0.25
        i = int(3.0 * S.FS); y[i:i + len(s)] += S.pan(s[:n - i], 0.25)[:n - i]
    ir = S.room_ir(np.random.default_rng(7), t60=1.6)
    y = y + S.convolve_st(y * 0.3, ir)[:len(y)]
    fade = int(0.05 * S.FS); y[-fade:] *= np.linspace(1, 0, fade)[:, None]
    return y
@@@END FILE
tools/audio/sfx.py  (8806 bájt)
@@@BEGIN FILE path=tools/audio/sfx.py sha256=271b2134493cac70c49b41cf54f36ec5c92337a3f9b713ec66c5c98ad0627932 encoding=text eol=lf mode=644
# -*- coding: utf-8 -*-
"""Diegetikus hangok és ambiensek fizikai ihletésű szintézissel (spec 12.5–12.6).

Minden recept: (rng) → mono vagy sztereó float tömb 48 kHz-en. A recept neve = a manifest azonosítója.
"""
import numpy as np
import synth as S

BEAM = [1.0, 2.756, 5.404, 8.933, 13.344]          # szabad-szabad gerenda módusarányai (acél ütköző, sín)


def _fade(y, a=0.002, r=0.05):
    a, r = int(a * S.FS), int(r * S.FS)
    y = y.copy()
    y[:a] *= np.linspace(0, 1, a)[:, None] if y.ndim == 2 else np.linspace(0, 1, a)
    y[-r:] *= np.linspace(1, 0, r)[:, None] if y.ndim == 2 else np.linspace(1, 0, r)
    return y


def wheel_squeal(rng, dur=1.7):
    """Kerékcsikorgás: stick-slip által gerjesztett kerékmódusok, remegő frekvenciával, gördülési zajjal."""
    n = int(dur * S.FS); t = np.arange(n) / S.FS
    env = np.clip(t / 0.25, 0, 1) * np.clip((dur - t) / 0.5, 0, 1)
    swell = 0.6 + 0.4 * S.lp(S.noise(rng, n), 3, 1) * 8
    y = np.zeros(n)
    for f0, a in ((2150, 1.0), (3420, 0.45), (5230, 0.18)):
        jit = 1 + 0.004 * S.lp(S.noise(rng, n), 12, 1) * 30
        y += a * S.sine(f0 * jit, n)
    y *= env * np.clip(swell, 0.2, 1.2)
    roll = S.bp(S.noise(rng, n), 120, 900) * 0.25 * np.clip(t / 0.1, 0, 1)
    return _fade(y * 0.35 + roll)


def buffer_clank(rng, f0=165.0):
    """Ütközőcsattanás: acélgerenda-módusok + ütési tranziens + tompa mély lökés."""
    n = int(1.3 * S.FS)
    y = S.modal(rng, f0, 1.3, BEAM, [1.0, 0.7, 0.5, 0.3, 0.2], [0.9, 0.6, 0.4, 0.25, 0.15], mallet=0.006)
    y += S.modal(rng, f0 * 1.07, 1.3, BEAM, [0.6, 0.4, 0.3, 0.2, 0.1], [0.7, 0.5, 0.3, 0.2, 0.1], mallet=0.0) * 0.6
    t = np.arange(n) / S.FS
    thump = np.sin(2 * np.pi * np.cumsum(55 + 40 * np.exp(-t / 0.02)) / S.FS) * S.exp_decay(n, 0.25)
    hit = S.bp(S.noise(rng, n), 1500, 9000) * S.exp_decay(n, 0.03)
    return _fade(0.5 * y + 0.6 * thump + 0.4 * hit, r=0.1)


def crane_motor(rng, part='loop', dur=4.0):
    """Darumotor: 100 Hz-es hálózati zúgás felharmonikusai + horonyfrekvenciás nyüszítés; start/loop/stop."""
    n = int(dur * S.FS); t = np.arange(n) / S.FS
    if part == 'start':
        rpm = np.clip(t / 0.9, 0, 1) ** 0.7
    elif part == 'stop':
        rpm = np.clip(1 - t / 1.1, 0, 1) ** 1.3
    else:
        rpm = 1 + 0.01 * S.lp(S.noise(rng, n), 2, 1) * 40
    hum = sum(a * S.sine(100 * k, n) for k, a in ((1, 1.0), (2, 0.4), (3, 0.25), (5, 0.1)))
    whine = S.sine(980 * rpm + 1e-3, n) * 0.35 + S.sine(1960 * rpm + 1e-3, n) * 0.1
    gear = S.bp(S.noise(rng, n), 300, 2500) * 0.18
    y = (hum * 0.5 * np.clip(rpm, 0.05, 1) + whine * rpm ** 2 + gear * rpm)
    y = S.peak(y, 450, 2.0, 4)
    if part == 'loop':
        k = int(0.25 * S.FS)                  # varrat nélküli hurok: keresztáttűnés a végén
        y[:k] = y[:k] * np.linspace(0, 1, k) + y[-k:] * np.linspace(1, 0, k)
        return y[:-k] * 0.5
    return _fade(y * 0.5, r=0.08)


def container_thud(rng):
    """Konténer-koppanás: üreges acéldoboz alacsony módusai + zörgés."""
    n = int(1.1 * S.FS); t = np.arange(n) / S.FS
    y = sum(a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6.28)) * S.exp_decay(n, d) for f, a, d in
            ((68, 1.0, 0.45), (104, 0.7, 0.35), (163, 0.5, 0.25), (241, 0.3, 0.18), (388, 0.2, 0.1)))
    y = S.peak(y, 90, 1.5, 3)
    rattle = np.zeros(n)
    for _ in range(6):
        i = int(rng.uniform(0.02, 0.25) * S.FS); m = int(0.03 * S.FS)
        rattle[i:i + m] += S.bp(S.noise(rng, m), 800, 4000) * S.exp_decay(m, 0.02) * rng.uniform(0.1, 0.3)
    hit = S.lp(S.noise(rng, n), 1200) * S.exp_decay(n, 0.02)
    return _fade(0.7 * y + rattle + 0.5 * hit, r=0.1)


def shunt_horn(rng, dist=1.0):
    """Távoli tolatási kürt: kéthangú nádsíp-modell formánsokkal, távolság = mély- és magasvágás + terem."""
    n = int(2.6 * S.FS); t = np.arange(n) / S.FS
    y = np.zeros(n)
    for f0, t0, t1 in ((370.0, 0.0, 0.9), (311.0, 1.0, 2.1)):
        m = (t >= t0) & (t < t1)
        k = np.where(m)[0]
        tt = t[k] - t0
        f = f0 * (1 + 0.02 * np.exp(-tt / 0.06))
        s = S.saw(f, len(k))
        s *= np.clip(tt / 0.04, 0, 1) * np.clip((t1 - t0 - tt) / 0.08, 0, 1)
        y[k] += s
    for f0, q, g in ((700, 2.5, 8), (1300, 3, 6), (2600, 4, 3)):
        y = S.peak(y, f0, q, g)
    y = S.lp(y, 3200 / dist, 2)
    st = S.pan(y * 0.25, 0.4)
    ir = S.narrow(S.room_ir(np.random.default_rng(11), t60=2.6, length=3.0, predelay=0.04), 0.6)
    return _fade(st * 0.5 + S.convolve_st(st * 0.9, ir)[:n], r=0.3)


def bird_chirp(rng):
    n = int(rng.uniform(0.08, 0.16) * S.FS); t = np.arange(n) / S.FS
    f = rng.uniform(2800, 4200) + rng.uniform(800, 2200) * np.sin(np.pi * t / t[-1]) * rng.choice([-1, 1])
    return S.sine(f, n) * np.sin(np.pi * t / t[-1]) ** 2


def cricket(rng, n):
    t = np.arange(n) / S.FS
    f0 = rng.uniform(4300, 4800)
    pulses = (np.sin(2 * np.pi * rng.uniform(28, 34) * t) > 0.2).astype(float)
    chirp = (np.sin(2 * np.pi * rng.uniform(1.6, 2.4) * t + rng.uniform(0, 6)) > 0.0).astype(float)
    return S.sine(f0, n) * S.lp(pulses * chirp, 400, 1)


def ambience_railyard(rng, state=3, dur=60.0):
    """Rendezőpályaudvar-ambiens világállapotonként: szél, távoli városzaj, távoli események; varrat nélküli hurok."""
    n = int(dur * S.FS); t = np.arange(n) / S.FS
    tail = int(3.0 * S.FS); N = n + tail
    wind = S.lp(S.noise(rng, N), 600, 2) * (0.5 + 0.5 * S.lp(S.noise(rng, N), 0.3, 1) * 30).clip(0.15, 1.3)
    city = S.lp(np.cumsum(S.noise(rng, N)) * 0.002, 180, 2)
    city -= S.lp(city, 25, 1)
    gust = lambda: S.lp(S.noise(rng, N), 600, 2) * (0.5 + 0.5 * S.lp(S.noise(rng, N), 0.3, 1) * 30).clip(0.15, 1.3)
    wind_l = 0.8 * wind + 0.6 * gust()           # közös + csatornánkénti rész: korreláció ≈ 0,64 (mono-kompatibilis)
    wind_r = 0.8 * wind + 0.6 * gust()
    base = np.stack([wind_l * 0.07 + city * 0.6, wind_r * 0.07 + city * 0.6], axis=1)
    ev = np.zeros((N, 2))
    ir = S.narrow(S.room_ir(np.random.default_rng(12), t60=3.0, length=3.0, predelay=0.05), 0.55)
    far = lambda y, p, g: S.pan(S.lp(y, 1800, 2) * g, p)
    k = 0.0
    while True:
        k += rng.uniform(5.0, 11.0)
        if k > dur:
            break
        i = int(k * S.FS)
        kind = rng.choice(['clank', 'thud', 'horn'] if state in (2, 3, 4) else ['clank', 'thud'], p=[0.5, 0.35, 0.15] if state in (2, 3, 4) else [0.6, 0.4])
        y = {'clank': lambda: far(buffer_clank(rng, rng.uniform(150, 190)), rng.uniform(-0.6, 0.6), 0.12),
             'thud': lambda: far(container_thud(rng), rng.uniform(-0.6, 0.6), 0.15),
             'horn': lambda: shunt_horn(rng, dist=1.6) * 0.5}[kind]()
        y = y[:N - i]; ev[i:i + len(y)] += y
    ev = ev + S.convolve_st(ev * 0.8, ir)[:N]
    life = np.zeros((N, 2))
    if state in (2, 3, 4):                       # nappal: madarak
        k = 0.0
        while True:
            k += rng.uniform(0.6, 3.5)
            if k > dur:
                break
            i = int(k * S.FS); p = rng.uniform(-0.6, 0.6)
            for r in range(int(rng.integers(1, 4))):
                c = bird_chirp(rng) * 0.025
                j = i + int(r * 0.13 * S.FS)
                c = c[:max(0, N - j)]; life[j:j + len(c)] += S.pan(c, p)
    if state == 5:                               # éjjel: tücskök
        for p in (-0.6, 0.5):
            life += S.pan(cricket(rng, N) * 0.008, p)
    if state == 1:                               # hajnali köd: tompítás
        base = S.lp(base, 350, 2)
    # állandó zajágy: egyenletes teljesítményű keresztáttűnés a varratnál (korrelálatlan zajra);
    # események és lecsengéseik: a hurok vége utáni rész az elejére hajtva
    xf = tail
    base = S.hp(base, 25, 2)                       # szűrés a vágás ELŐTT: a hurok elején nincs szűrő-tranziens
    w = np.sqrt(np.linspace(0, 1, xf))[:, None]
    bed = base[:n].copy()
    bed[:xf] = base[:xf] * w + base[n:n + xf] * w[::-1]
    evs = S.hp(ev + S.hp(life, 1500, 2), 25, 2)
    fold = evs[:n].copy(); fold[:tail] += evs[n:n + tail]
    return S.narrow(bed + fold, 0.7)                 # szélesség-korlát: mono-veszteség ≤ 3 LU


RAIL_SFX = {
    'rail_wheel_squeal': (wheel_squeal, 'kerékcsikorgás (gördülés megállása)'),
    'rail_buffer_clank': (buffer_clank, 'ütközőcsattanás (kocsi összekapcsolódik)'),
    'rail_crane_start': (lambda r: crane_motor(r, 'start', 1.2), 'darumotor indul'),
    'rail_crane_loop': (lambda r: crane_motor(r, 'loop', 4.25), 'darumotor jár (hurok)'),
    'rail_crane_stop': (lambda r: crane_motor(r, 'stop', 1.4), 'darumotor leáll'),
    'rail_container_thud': (container_thud, 'konténer-koppanás (letétel)'),
    'rail_shunt_horn': (shunt_horn, 'távoli tolatási kürt (ambiens esemény)'),
}
@@@END FILE
tools/audio/build_reference.py  (14570 bájt)
@@@BEGIN FILE path=tools/audio/build_reference.py sha256=b0b3b9bca1756193362bf51ac02d8a2613d9afc2ac0087a34c9f91466c04e57f encoding=text eol=lf mode=644
# -*- coding: utf-8 -*-
"""Referencia-hangkészlet: a Rendezőpályaudvar teljes zenéje (5 réteg, 5 világállapot), jelzések,
diegetikus hangok, ambiensek, mind a 9 szektor 8 ütemes témája, és egy szimulált játékkeverék.

Használat: python3 tools/audio/build_reference.py <kimeneti mappa>
Kimenet: master/*.wav (24 bit), release/android/*.ogg, release/web/*.mp3, gate_audio.json, provenance.json
"""
import hashlib
import json
import os
import subprocess
import sys
import zlib

import numpy as np
import scipy.io.wavfile as W

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import synth as S       # noqa: E402
import music as M       # noqa: E402
import sfx as X         # noqa: E402

# Célértékek (spec 12.7). M = max. momentán hangosság (400 ms), I = integrált.
TARGET = {
    'music': ('I', -18.0, -1.0),      # teljes zenei keverék (5. állapot)
    'stinger': ('M', -15.0, -1.0),
    'diegetic': ('M', -16.0, -3.0),
    'loop_sfx': ('I', -22.0, -3.0),
    'ambience': ('I', -28.0, -6.0),
}
BITRATE = {'music': ('q4', '128k'), 'stinger': ('q5', '128k'), 'ambience': ('q4', '96k'), 'diegetic': ('q5', '128k'), 'loop_sfx': ('q5', '128k')}


def seed_of(name):
    return zlib.crc32(name.encode('utf-8'))


def ffmpeg(*args):
    r = subprocess.run(['ffmpeg', '-hide_banner', '-loglevel', 'error', '-y', *args], capture_output=True, text=True)
    if r.returncode != 0:
        raise RuntimeError(r.stderr)


def _jump(st, i):
    d = np.diff(st, axis=0)
    return float(np.max(np.abs(st[i % len(st)] - st[i - 1]) / (d.std(axis=0) + 1e-12)))


def _flux_at(mono, i, win):
    seg = np.concatenate([mono[i - 4096:], mono[:max(0, i + 4096 - len(mono))]]) if i + 4096 > len(mono) else mono[max(0, i - 4096):i + 4096]
    if i - 4096 < 0:
        seg = np.concatenate([mono[i - 4096:], mono[:i + 4096]])
    fr = [np.abs(np.fft.rfft(seg[k:k + 1024] * win)) for k in range(0, len(seg) - 1024, 256)]
    fl = [np.sum(np.maximum(fr[k] - fr[k - 1], 0)) for k in range(1, len(fr))]
    m = len(fl) // 2
    return float(max(fl[m - 3:m + 3]))


def seam_metrics(x, grid=None):
    """Varrat-ellenőrzés a hurokponton: z = ugrás / a mintakülönbségek szórása; fluxus = spektrális fluxus.
    Zenei huroknál a viszonyítás a többi ütemhatár (ott is lehet hangindítás): a varrat nem lehet
    élesebb a legélesebb belső ütemhatárnál; ambiensnél a belső viszonyítás 16 egyenletes pont."""
    st = x if x.ndim == 2 else x[:, None]
    mono = st.mean(axis=1)
    win = np.hanning(1024)
    n = len(st)
    pts = list(range(grid, n - 4096, grid)) if grid else [int(n * (k + 1) / 17) for k in range(16)]
    zs = [_jump(st, p) for p in pts]
    fs = [_flux_at(mono, p, win) for p in pts]
    z0, f0 = _jump(st, 0), _flux_at(mono, 0, win)
    return dict(seam_z=round(z0, 2), seam_z_ref=round(max(zs), 2), seam_flux=round(f0 / (max(fs) + 1e-12), 2))


def measure(x):
    st = x if x.ndim == 2 else np.stack([x, x], axis=1)
    L = S.loudness(st)
    mono = st.mean(axis=1)
    Lm = S.loudness(np.stack([mono, mono], axis=1))['I'] if np.isfinite(L['I']) else -np.inf
    corr = float(np.corrcoef(st[:, 0], st[:, 1])[0, 1]) if x.ndim == 2 and st[:, 0].std() > 0 else 1.0
    lead = int(np.argmax(np.abs(mono) > 10 ** (-60 / 20)))
    return dict(seconds=round(len(st) / S.FS, 3), I=round(L['I'], 2), M=round(L['M'], 2), S=round(L['S'], 2), LRA=round(L['LRA'], 2),
                TP=round(S.true_peak_db(st), 2), DC=round(float(np.abs(st.mean(axis=0)).max()), 6),
                mono_loss=round(L['I'] - Lm, 2) if np.isfinite(L['I']) else 0.0, corr=round(corr, 3), lead_ms=round(lead / S.FS * 1000, 2))


def normalize(x, cat):
    mode, target, ceil = TARGET[cat]
    st = x if x.ndim == 2 else np.stack([x, x], axis=1)
    L = S.loudness(st)[mode]
    y = x * 10 ** ((target - L) / 20)
    for _ in range(4):                 # erősítés → korlátozás → újramérés, amíg a cél ±0,1 LU-n belül van
        if S.true_peak_db(y) > ceil:
            y = S.limit_tp(y, ceil)
        yy = y if y.ndim == 2 else np.stack([y, y], axis=1)
        d = target - S.loudness(yy)[mode]
        if abs(d) <= 0.1:
            break
        y = y * 10 ** (d / 20)
    if S.true_peak_db(y) > ceil:
        y = S.limit_tp(y, ceil)
    return y


class Out:
    def __init__(self, root):
        self.root = root
        for d in ('master', 'release/android', 'release/web', 'img'):
            os.makedirs(os.path.join(root, d), exist_ok=True)
        self.items = []

    def write(self, name, x, cat, recipe, seed, loop=False, extra=None, grid=None):
        st = x if x.ndim == 2 else x[:, None]
        mpath = os.path.join(self.root, 'master', name + '.wav')
        W.write(mpath, S.FS, st.astype(np.float32))
        pcm = S.to_pcm16(st, np.random.default_rng(seed_of(name + '#dither')))
        wpath = os.path.join(self.root, 'master', name + '.pcm16.wav')
        W.write(wpath, S.FS, pcm)
        q, br = BITRATE[cat]
        ogg = os.path.join(self.root, 'release/android', name + '.ogg')
        mp3 = os.path.join(self.root, 'release/web', name + '.mp3')
        ffmpeg('-i', wpath, '-c:a', 'libvorbis', '-q:a', q[1:], '-map_metadata', '-1', ogg)
        if loop:   # web: a hurok elé és mögé 4096 mintányi körbefordított tartalom (wrap padding)
            pad = 4096
            wrapped = np.concatenate([pcm[-pad:], pcm, pcm[:pad]])
            tmp = os.path.join(self.root, 'master', name + '.wrap.wav')
            W.write(tmp, S.FS, wrapped)
            ffmpeg('-i', tmp, '-c:a', 'libmp3lame', '-b:a', br, '-map_metadata', '-1', '-id3v2_version', '0', '-write_xing', '1', mp3)
            os.remove(tmp)
        else:
            ffmpeg('-i', wpath, '-c:a', 'libmp3lame', '-b:a', br, '-map_metadata', '-1', '-id3v2_version', '0', mp3)
        m = measure(x)
        if loop:
            m.update(seam_metrics(x, grid))
        # kodek utáni hangosság-eltérés (Android OGG)
        dec = os.path.join(self.root, 'master', name + '.dec.wav')
        ffmpeg('-i', ogg, '-ar', str(S.FS), '-c:a', 'pcm_f32le', dec)
        _, y = W.read(dec)
        os.remove(dec)
        yy = y if y.ndim == 2 else np.stack([y, y], axis=1)
        m['ogg_dI'] = round(S.loudness(yy)['I'] - m['I'], 2) if np.isfinite(m['I']) else 0.0
        m['ogg_TP'] = round(S.true_peak_db(yy), 2)
        m['ogg_kB'] = round(os.path.getsize(ogg) / 1024, 1)
        m['mp3_kB'] = round(os.path.getsize(mp3) / 1024, 1)
        m['wav16_kB'] = round(os.path.getsize(wpath) / 1024, 1)
        m['sha256_pcm16'] = hashlib.sha256(pcm.tobytes()).hexdigest()
        rec = dict(id=name, category=cat, loop=loop, channels=st.shape[1], samples=len(st), recipe=recipe, seed=seed, source='synth',
                   license='saját mű (tools/audio)', **m)
        if extra:
            rec.update(extra)
        self.items.append(rec)
        print('%-28s %-9s I=%6.1f M=%6.1f TP=%5.1f ogg=%6.1fkB mp3=%6.1fkB' % (name, cat, m['I'], m['M'], m['TP'], m['ogg_kB'], m['mp3_kB']), flush=True)
        return rec


def mp3_calibration(root):
    """Dekóder-késleltetés kalibráció: 1 s csend, egyetlen impulzus a 4800. mintán."""
    x = np.zeros(S.FS, dtype=np.int16); x[4800] = 20000
    w = os.path.join(root, 'master', 'calib_impulse.wav'); W.write(w, S.FS, x)
    mp3 = os.path.join(root, 'release/web', 'calib_impulse.mp3')
    ffmpeg('-i', w, '-c:a', 'libmp3lame', '-b:a', '128k', '-map_metadata', '-1', '-id3v2_version', '0', mp3)
    dec = os.path.join(root, 'master', 'calib.dec.wav'); ffmpeg('-i', mp3, '-c:a', 'pcm_f32le', dec)
    _, y = W.read(dec); os.remove(dec)
    pos = int(np.argmax(np.abs(y)))
    return dict(encoded_impulse=4800, decoded_impulse=pos, offset=pos - 4800, decoded_len=len(y), input_len=S.FS, decoder='ffmpeg (LAME/Xing gapless fejléc)')


def ffmpeg_ebur128(path):
    r = subprocess.run(['ffmpeg', '-hide_banner', '-nostats', '-i', path, '-af', 'ebur128=peak=true', '-f', 'null', '-'], capture_output=True, text=True)
    txt = r.stderr
    sec = txt[txt.rfind('Summary:'):]
    I = float(sec.split('I:')[1].split('LUFS')[0])
    tp = float(sec.split('Peak:')[1].split('dBFS')[0])
    return dict(I=I, TP=tp)


def main(root):
    out = Out(root)
    res = dict(targets={k: dict(mode=v[0], target=v[1], tp_ceiling=v[2]) for k, v in TARGET.items()})
    cfg = M.SECTOR_MUSIC[1]
    # 1) Rendezőpályaudvar: 32 ütem, 5 réteg, 5 világállapot
    sc = M.Score(cfg)
    res['rail_score'] = dict(bars=sc.bars, bpm=cfg['bpm'], seconds=round(sc.length, 3), samples=int(round(sc.length * S.FS)),
                             events={L: sum(1 for e in sc.ev if e[0] == L) for L in M.LAYERS},
                             piano_roll=[[e[0], e[1], round(e[2], 4), round(e[3], 4), e[4]] for e in sc.ev])
    stems = M.render_stems(sc)
    bar_n = int(round(sc.bar_s * S.FS))
    stems2 = M.render_stems(M.Score(cfg))
    res['determinism'] = dict(L0_equal=bool(np.array_equal(stems['L0'], stems2['L0'])), L3_equal=bool(np.array_equal(stems['L3'], stems2['L3'])))
    full = M.state_mix(stems, 5)
    g = 10 ** ((TARGET['music'][1] - S.loudness(full)['I']) / 20)
    for L in M.LAYERS:
        out.write('mus_rail_%s' % L, stems[L] * g, 'music', 'music.render_stems(sector=1).%s' % L, cfg['seed'], loop=True,
                  extra=dict(layer=L, layer_name=M.LAYER_NAMES[L]), grid=bar_n)
    res['rail_states'] = []
    for s in range(1, 6):
        mx = M.state_mix(stems, s) * g
        rec = out.write('mus_rail_state%d' % s, mx, 'music', 'music.state_mix(sector=1, state=%d)' % s, cfg['seed'], loop=True, extra=dict(state=s), grid=bar_n)
        res['rail_states'].append(rec)
        if s in (1, 5):
            np.save(os.path.join(root, 'master', 'state%d_st.npy' % s), mx[:int(30 * S.FS)].astype(np.float32))
    # 2) jelzések (stingerek)
    for kind in ('correct', 'streak', 'mastery', 'worldstate'):
        y = normalize(M.stinger(cfg, kind), 'stinger')
        out.write('stg_rail_%s' % kind, y, 'stinger', 'music.stinger(sector=1, kind=%s)' % kind, cfg['seed'])
    # 3) diegetikus hangok
    for name, (fn, desc) in X.RAIL_SFX.items():
        y = fn(np.random.default_rng(seed_of(name)))
        cat = 'loop_sfx' if name.endswith('_loop') else 'diegetic'
        y = normalize(y, cat)
        out.write(name, y, cat, 'sfx.%s' % name, seed_of(name), loop=name.endswith('_loop'), extra=dict(desc=desc))
    # 4) ambiensek három világállapotban
    for s in (1, 3, 5):
        name = 'amb_rail_state%d' % s
        y = normalize(X.ambience_railyard(np.random.default_rng(seed_of(name)), s), 'ambience')
        out.write(name, y, 'ambience', 'sfx.ambience_railyard(state=%d)' % s, seed_of(name), loop=True, extra=dict(state=s))
    # 5) mind a 9 szektor témája (8 ütem, 5. állapot)
    res['sector_themes'] = []
    for sid, c in M.SECTOR_MUSIC.items():
        s8 = M.Score(c, bars=8)
        st8 = M.render_stems(s8)
        mx = M.state_mix(st8, 5)
        mx = mx * 10 ** ((TARGET['music'][1] - S.loudness(mx)['I']) / 20)
        rec = out.write('mus_theme_s%d' % sid, mx, 'music', 'music.render_stems(sector=%d, bars=8)' % sid, c['seed'], loop=True,
                        extra=dict(sector=sid, sector_name=c['name'], bpm=c['bpm'], mode=c['mode'], root=c['root'], meter='%d×%d' % c['meter']),
                        grid=int(round(s8.bar_s * S.FS)))
        res['sector_themes'].append(rec)
    # 6) szimulált játékkeverék: 3. állapot zenéje + ambiens + diegetikus események + jelzések, duckolással
    T = 60.0; n = int(T * S.FS)
    mus = np.tile(M.state_mix(stems, 3) * g, (2, 1))[:n]
    amb_rec = [i for i in out.items if i['id'] == 'amb_rail_state3'][0]
    _, amb = W.read(os.path.join(root, 'master', 'amb_rail_state3.wav')); amb = np.tile(amb, (2, 1))[:n]
    sfx_mix = np.zeros((n, 2)); duck = np.ones(n)
    rng = np.random.default_rng(seed_of('gameplay-sim'))
    tcur = 1.0; log = []
    names = ['rail_wheel_squeal', 'rail_buffer_clank', 'rail_container_thud', 'rail_crane_start']
    while tcur < T - 3:
        nm = names[int(rng.integers(len(names)))]
        _, y = W.read(os.path.join(root, 'master', nm + '.wav'))
        y = y if y.ndim == 2 else np.stack([y, y], axis=1)
        i = int(tcur * S.FS); y = y[:n - i]; sfx_mix[i:i + len(y)] += y          # alapértelmezett buszállás: 0 dB
        log.append(nm)
        if rng.random() < 0.35:
            _, st_ = W.read(os.path.join(root, 'master', 'stg_rail_correct.wav'))
            j = i + int(0.6 * S.FS); st_ = st_[:n - j]; sfx_mix[j:j + len(st_)] += st_
            a, r_ = int(0.15 * S.FS), int(0.6 * S.FS)
            k0, k1 = j, min(n, j + len(st_))
            duck[k0:k1] = np.minimum(duck[k0:k1], 10 ** (-4 / 20))
            log.append('stg_rail_correct')
        tcur += rng.uniform(2.0, 3.5)
    from scipy.ndimage import uniform_filter1d
    duck = uniform_filter1d(duck, int(0.15 * S.FS))
    game = mus * duck[:, None] + amb + sfx_mix
    pre = measure(game)
    game_l = S.limit_tp(game, -1.0)
    post = measure(game_l)
    W.write(os.path.join(root, 'master', 'sim_gameplay.wav'), S.FS, game_l.astype(np.float32))
    ffmpeg('-i', os.path.join(root, 'master', 'sim_gameplay.wav'), '-c:a', 'libmp3lame', '-b:a', '160k', os.path.join(root, 'release/web', 'sim_gameplay.mp3'))
    res['gameplay_sim'] = dict(seconds=T, events=len(log), stingers=log.count('stg_rail_correct'), pre=pre, post=post)
    # 7) MP3 dekóder-kalibráció és független ellenőrzés ffmpeg ebur128-cal
    res['mp3_calibration'] = mp3_calibration(root)
    res['crosscheck'] = []
    for nm in ('mus_rail_state5', 'amb_rail_state3', 'stg_rail_mastery', 'sim_gameplay'):
        p = os.path.join(root, 'master', nm + '.wav')
        ours = [i for i in out.items if i['id'] == nm]
        mine = ours[0] if ours else post
        fx = ffmpeg_ebur128(p)
        res['crosscheck'].append(dict(id=nm, ours_I=mine['I'], ffmpeg_I=fx['I'], ours_TP=mine['TP'], ffmpeg_TP=fx['TP']))
    res['items'] = out.items
    json.dump(res, open(os.path.join(root, 'gate_audio.json'), 'w'), ensure_ascii=False, indent=1)
    prov = [dict(id=i['id'], file_android='release/android/%s.ogg' % i['id'], file_web='release/web/%s.mp3' % i['id'], source='synth',
                 generator='tools/audio', recipe=i['recipe'], seed=i['seed'], license='saját mű', sha256_pcm16=i['sha256_pcm16']) for i in out.items]
    json.dump(prov, open(os.path.join(root, 'provenance.json'), 'w'), ensure_ascii=False, indent=1)
    print('OK', len(out.items))


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'out')
@@@END FILE
tools/audio/gate.py  (3428 bájt)
@@@BEGIN FILE path=tools/audio/gate.py sha256=d4029e39930c0c789ca4b7043f348bb69705fe3e7b531b7306e7a07f4c927e9f encoding=text eol=lf mode=644
# -*- coding: utf-8 -*-
"""Hangkapu (spec 12.8): a build_reference / build_all mérési JSON-ját szabályok szerint értékeli.

Használat: python3 tools/audio/gate.py out/gate_audio.json  → kilépési kód 0 = PASS, 1 = FAIL
"""
import json
import sys

TOL = 0.5          # LU, hangosság-tűrés a célértékhez


def _loud_ok(i, t):
    """A célérték a kész keverékre vonatkozik: zenénél az 5. állapotra és a szektortémákra;
    a rétegeket és az alacsonyabb állapotokat a globális állapot-szabályok mérik."""
    if i['category'] == 'music' and (i.get('layer') is not None or i.get('state', 5) != 5):
        return True
    c = t[i['category']]
    return abs(i[c['mode']] - c['target']) <= TOL


RULES = [
    ('hangosság a cél ±0,5 LU-n belül', _loud_ok),
    ('valódi csúcs ≤ a kategória plafonja', lambda i, t: i['TP'] <= t[i['category']]['tp_ceiling'] + 0.05),
    ('valódi csúcs dekódolás után ≤ −1 dBTP', lambda i, t: i['ogg_TP'] <= -1.0),
    ('kodek-eltérés |ΔI| ≤ 0,3 LU', lambda i, t: abs(i['ogg_dI']) <= 0.3),
    ('egyenáram ≤ 0,001', lambda i, t: i['DC'] <= 0.001),
    ('mono-veszteség ≤ 3 LU', lambda i, t: i['mono_loss'] <= 3.0),
    ('ütés-jellegű hang késése ≤ 5 ms', lambda i, t: i['category'] != 'diegetic' or i['lead_ms'] <= 5.0),
    ('startle-korlát: M ≤ −12 LUFS', lambda i, t: i['M'] <= -12.0),
    ('varrat: ugrás', lambda i, t: not i['loop'] or i['seam_z'] <= max(4.0, 1.25 * i['seam_z_ref'])),
    ('varrat: spektrális fluxus ≤ 1,25 × belső max.', lambda i, t: not i['loop'] or i['seam_flux'] <= 1.25),
]


def evaluate(res):
    t = res['targets']
    report = []
    for it in res['items']:
        bad = [name for name, f in RULES if not f(it, t)]
        report.append(dict(id=it['id'], ok=not bad, failed=bad))
    st = [i for i in res['items'] if i['id'].startswith('mus_rail_state')]
    st.sort(key=lambda i: i['state'])
    steps = [round(b['I'] - a['I'], 2) for a, b in zip(st, st[1:])]
    glob = dict(
        state_monotonic=all(s > 0 for s in steps), state_steps=steps, state_step_ok=all(0 < s <= 2.5 for s in steps),
        state1_floor_ok=st[0]['I'] >= -25.0 if st else True,
        gameplay_I=res['gameplay_sim']['post']['I'], gameplay_ok=abs(res['gameplay_sim']['post']['I'] + 18.0) <= 2.0 and res['gameplay_sim']['post']['TP'] <= -1.0,
        determinism_ok=all(res['determinism'].values()),
        mp3_offset=res['mp3_calibration']['offset'],
        crosscheck_ok=all(abs(c['ours_I'] - c['ffmpeg_I']) <= 0.1 and abs(c['ours_TP'] - c['ffmpeg_TP']) <= 0.2 for c in res['crosscheck']),
    )
    ok = all(r['ok'] for r in report) and glob['state_monotonic'] and glob['state_step_ok'] and glob['state1_floor_ok'] \
        and glob['gameplay_ok'] and glob['determinism_ok'] and glob['crosscheck_ok']
    return ok, report, glob


if __name__ == '__main__':
    res = json.load(open(sys.argv[1], encoding='utf-8'))
    ok, report, glob = evaluate(res)
    for r in report:
        if not r['ok']:
            print('FAIL %-24s %s' % (r['id'], '; '.join(r['failed'])))
    print(json.dumps(glob, ensure_ascii=False))
    print('AUDIO GATE', 'PASSED' if ok else 'FAILED', '(%d tétel)' % len(report))
    res['gate'] = dict(ok=ok, report=report, glob=glob, rules=[n for n, _ in RULES])
    json.dump(res, open(sys.argv[1], 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    sys.exit(0 if ok else 1)
@@@END FILE
tools/audio/figures.py  (6509 bájt)
@@@BEGIN FILE path=tools/audio/figures.py sha256=c32425055867f3fb02cbc0240383f4590957c8afb4ce9d7fd37f99b1856d9d66 encoding=text eol=lf mode=644
# -*- coding: utf-8 -*-
"""Ábrák a hangspecifikációhoz — kizárólag a ténylegesen renderelt referencia-hangokból mérve.

Használat: python3 tools/audio/figures.py <out mappa> <kép mappa>
"""
import json
import os
import sys

import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt                 # noqa: E402
from matplotlib.colors import LinearSegmentedColormap  # noqa: E402
import numpy as np                              # noqa: E402
import scipy.io.wavfile as W                    # noqa: E402
from scipy import signal                        # noqa: E402

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import synth as S                               # noqa: E402

TXT, TXT2, GRID = '#191919', '#666666', '#e6e2da'
CAT = ['#257de0', '#f47230', '#00b894', '#f2a600', '#ee7fac']
ORD = ['#84b9f3', '#519ced', '#2370cd', '#1757ac', '#0e3d7e']
SEQ = LinearSegmentedColormap.from_list('seq', ['#ffffff', '#cce3fd', '#84b9f3', '#338ced', '#1b64be', '#0e3d7e', '#06204a'])
plt.rcParams.update({'font.family': 'Inter', 'font.size': 7.5, 'axes.edgecolor': GRID, 'axes.labelcolor': TXT2, 'xtick.color': TXT2,
                     'ytick.color': TXT2, 'axes.titlesize': 8, 'axes.titleweight': 'semibold', 'axes.titlecolor': TXT,
                     'axes.spines.top': False, 'axes.spines.right': False, 'axes.grid': False, 'savefig.dpi': 220})


def read(root, name):
    fs, x = W.read(os.path.join(root, 'master', name + '.wav'))
    return x if x.ndim == 2 else x[:, None]


def piano_roll(res, path):
    ev = res['rail_score']['piano_roll']
    names = {'L0': 'L0 alap', 'L1': 'L1 pulzus', 'L2': 'L2 dallam', 'L3': 'L3 ritmus', 'L4': 'L4 teljesség'}
    fig, ax = plt.subplots(figsize=(7.2, 2.35))
    rows = ['L4', 'L3', 'L2', 'L1', 'L0']
    for r, L in enumerate(rows):
        e = [x for x in ev if x[0] == L]
        ps = [x[4] for x in e if x[4] is not None]
        lo, hi = (min(ps), max(ps)) if ps else (0, 1)
        for (_, inst, t, d, p) in e:
            y = r + 0.12 + 0.76 * ((p - lo) / max(1, hi - lo) if p is not None else {'kick': 0.05, 'brush': 0.45, 'shaker': 0.85}.get(inst, 0.5))
            ax.plot([t, t + min(d, 6)], [y, y], color=CAT[4 - r], lw=1.1, solid_capstyle='butt')
    bar = res['rail_score']['seconds'] / res['rail_score']['bars']
    for k in range(0, 33, 8):
        ax.axvline(k * bar, color=GRID, lw=0.8, zorder=0)
        if k < 32:
            ax.text(k * bar + 0.4, 5.05, 'AABA'[k // 8], color=TXT2, fontsize=7, va='bottom')
    ax.set_yticks([r + 0.5 for r in range(5)]); ax.set_yticklabels([names[L] for L in rows], color=TXT)
    ax.set_xlim(0, res['rail_score']['seconds']); ax.set_ylim(0, 5.4)
    ax.set_xlabel('idő (s) — 32 ütem, %d BPM; a sávon belül a függőleges hely a hangmagasság' % res['rail_score']['bpm'])
    ax.tick_params(axis='y', length=0)
    fig.tight_layout(); fig.savefig(path); plt.close(fig)


def short_term(root, res, path):
    fig, ax = plt.subplots(figsize=(3.55, 2.3))
    ends = []
    for s in range(1, 6):
        x = read(root, 'mus_rail_state%d' % s)
        y = S._kweight(x)
        win, hop = int(3 * S.FS), int(0.5 * S.FS)
        z = S._block_power(y, win, hop)
        t = np.arange(len(z)) * 0.5 + 3.0
        L = -0.691 + 10 * np.log10(z)
        ax.plot(t, L, color=ORD[s - 1], lw=1.4)
        ends.append([L[-12:].mean(), s])
    ends.sort()
    for k in range(1, len(ends)):                   # címkék szétválasztása (min. 0,55 LU)
        ends[k][0] = max(ends[k][0], ends[k - 1][0] + 0.55)
    for yv, s in ends:
        ax.text(t[-1] + 1.0, yv, '%d. állapot' % s, color=TXT, fontsize=6.6, va='center')
    ax.set_xlabel('idő (s)'); ax.set_ylabel('rövid távú hangosság (LUFS, 3 s)')
    ax.set_xlim(0, t[-1] + 16); ax.grid(axis='y', color=GRID, lw=0.6); ax.set_axisbelow(True)
    ax.set_title('Világállapotok keveréke (1–5)', loc='left')
    fig.tight_layout(); fig.savefig(path); plt.close(fig)


def spectro(ax, x, fmax=16000, dur=None, vmin=-90):
    m = x.mean(axis=1)
    if dur:
        m = m[:int(dur * S.FS)]
    f, t, Z = signal.spectrogram(m, S.FS, nperseg=2048, noverlap=1536, window='hann', scaling='spectrum')
    Z = 10 * np.log10(Z + 1e-14); Z -= Z.max()
    k = f <= fmax
    ax.pcolormesh(t, f[k] / 1000, Z[k], cmap=SEQ, vmin=vmin, vmax=0, shading='auto', rasterized=True)
    return Z


def spec_mix(root, path):
    fig, ax = plt.subplots(figsize=(3.55, 2.3))
    spectro(ax, read(root, 'mus_rail_state5'), fmax=12000, dur=20.9)
    ax.set_ylabel('frekvencia (kHz)'); ax.set_xlabel('idő (s) — az első 8 ütem')
    ax.set_title('5. állapot, spektrogram (dB a csúcshoz)', loc='left')
    fig.tight_layout(); fig.savefig(path); plt.close(fig)


def spec_sfx(root, res, path):
    ids = ['rail_wheel_squeal', 'rail_buffer_clank', 'rail_crane_start', 'rail_crane_loop', 'rail_crane_stop', 'rail_container_thud', 'rail_shunt_horn']
    lab = {i['id']: i.get('desc', i['id']) for i in res['items']}
    fig, axs = plt.subplots(1, 7, figsize=(7.2, 1.75), sharey=True)
    for ax, i in zip(axs, ids):
        spectro(ax, read(root, i), fmax=8000)
        ax.set_title(lab[i].split(' (')[0], loc='left', fontsize=6.6)
        ax.tick_params(labelsize=6)
    axs[0].set_ylabel('kHz')
    fig.supxlabel('idő (s)', fontsize=7, color=TXT2)
    fig.tight_layout(); fig.savefig(path); plt.close(fig)


def seam(root, path):
    x = read(root, 'mus_rail_state5')[:, 0]
    k = int(0.012 * S.FS)
    y = np.concatenate([x[-k:], x[:k]])
    t = (np.arange(len(y)) - k) / S.FS * 1000
    fig, ax = plt.subplots(figsize=(3.55, 1.65))
    ax.plot(t, y, color=CAT[0], lw=0.9)
    ax.axvline(0, color=TXT2, lw=0.8, ls=(0, (3, 2)))
    ax.text(0.4, ax.get_ylim()[1] * 0.85, 'hurokpont', color=TXT, fontsize=7)
    ax.set_xlabel('idő a hurokponthoz képest (ms) — vége | eleje'); ax.set_yticks([])
    ax.set_title('Varrat: a hurok vége és eleje egymás után', loc='left')
    fig.tight_layout(); fig.savefig(path); plt.close(fig)


if __name__ == '__main__':
    root, img = sys.argv[1], sys.argv[2]
    os.makedirs(img, exist_ok=True)
    res = json.load(open(os.path.join(root, 'gate_audio.json'), encoding='utf-8'))
    piano_roll(res, os.path.join(img, 'aud_pianoroll.png'))
    short_term(root, res, os.path.join(img, 'aud_states.png'))
    spec_mix(root, os.path.join(img, 'aud_spec_mix.png'))
    spec_sfx(root, res, os.path.join(img, 'aud_spec_sfx.png'))
    seam(root, os.path.join(img, 'aud_seam.png'))
    print('figures ok')
@@@END FILE
tools/ci/ForbiddenTerms.java  (12583 bájt)
@@@BEGIN FILE path=tools/ci/ForbiddenTerms.java sha256=50d86e6ad62b617871d228d83a56d99f75ea87743657643fe9a77161f5a8996d encoding=text eol=lf mode=644
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Tiltott kifejezések kapuja (spec 13.5, docx 9.8).
 *
 * <p>Használat: {@code java tools/ci/ForbiddenTerms.java config/forbidden-terms.sha256 <út>...}
 * vagy {@code java tools/ci/ForbiddenTerms.java --self-test}. Kilépési kód: 0 tiszta, 1 találat, 2 hiba.
 *
 * <p>A lista csak SHA-256 hash-eket tartalmaz; a tiltott kifejezés a kódban és a repóban sehol nem szerepel.
 * Vizsgált: fájl- és mappanevek, szövegfájlok tartalma, bináris fájlok UTF-8 és UTF-16LE karakterláncai
 * (PNG/OGG/MP3 metaadat, dex, resources.arsc), valamint ZIP-alapú csomagok (AAB, APK, JAR, DOCX) bejegyzései
 * rekurzívan.
 */
public final class ForbiddenTerms {

    private static final int MAX_NGRAM = 4;
    private static final int MIN_RUN = 4;
    private static final Set<String> SKIP_DIRS = Set.of(".git", ".gradle", ".kotlin", "node_modules", ".idea");
    private static final Set<String> ZIP_EXT = Set.of("zip", "aab", "apk", "jar", "docx", "xlsx", "pptx");
    private static final Set<String> TEXT_EXT = Set.of("java", "kts", "gradle", "properties", "json", "md", "txt",
            "xml", "html", "htm", "js", "css", "svg", "yml", "yaml", "toml", "csv", "py", "sh", "bat", "cfg", "ini");

    /** Egy tiltott bejegyzés: hash, kategória, mód (E/P), hossz. */
    record Entry(String hash, String category, boolean prefix, int length) { }

    /** Egy találat helye és kategóriája (a kifejezés maga nem kerül kiírásra). */
    record Hit(String location, String category) { }

    private final Map<Integer, Map<String, Entry>> prefixByLen = new HashMap<>();
    private final Map<String, Entry> exact = new HashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    private final MessageDigest sha;
    private final Path listFile;

    ForbiddenTerms(List<Entry> entries, Path listFile) throws NoSuchAlgorithmException {
        this.sha = MessageDigest.getInstance("SHA-256");
        this.listFile = listFile;
        for (Entry e : entries) {
            if (e.prefix()) {
                prefixByLen.computeIfAbsent(e.length(), k -> new HashMap<>()).put(e.hash(), e);
            } else {
                exact.put(e.hash(), e);
            }
        }
    }

    static List<Entry> readList(Path p) throws IOException {
        List<Entry> out = new ArrayList<>();
        for (String raw : Files.readAllLines(p, StandardCharsets.UTF_8)) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] f = line.split("\\s+");
            if (f.length != 4 || f[0].length() != 64) {
                throw new IOException("hibás sor a listában: " + line);
            }
            out.add(new Entry(f[0].toLowerCase(Locale.ROOT), f[1], f[2].equals("P"), Integer.parseInt(f[3])));
        }
        if (out.isEmpty()) {
            throw new IOException("üres tiltólista: " + p);
        }
        return out;
    }

    /** NFKD, ékezetjelek nélkül, kisbetű, szavak a nem betű/szám karaktereknél. */
    static List<String> words(String text) {
        String n = Normalizer.normalize(text, Normalizer.Form.NFKD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        List<String> w = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                cur.append(c);
            } else if (Character.isLetterOrDigit(c)) {
                cur.append(c);
            } else if (cur.length() > 0) {
                w.add(cur.toString());
                cur.setLength(0);
            }
        }
        if (cur.length() > 0) {
            w.add(cur.toString());
        }
        return w;
    }

    private String hash(String s) {
        return HexFormat.of().formatHex(sha.digest(s.getBytes(StandardCharsets.UTF_8)));
    }

    void scanText(String location, String text) {
        List<String> w = words(text);
        for (int i = 0; i < w.size(); i++) {
            StringBuilder cat = new StringBuilder();
            for (int k = 0; k < MAX_NGRAM && i + k < w.size(); k++) {
                cat.append(w.get(i + k));
                String s = cat.toString();
                Entry e = exact.get(hash(s));
                if (e == null) {
                    for (Map.Entry<Integer, Map<String, Entry>> pl : prefixByLen.entrySet()) {
                        if (s.length() >= pl.getKey()) {
                            e = pl.getValue().get(hash(s.substring(0, pl.getKey())));
                            if (e != null) {
                                break;
                            }
                        }
                    }
                }
                if (e != null) {
                    hits.add(new Hit(location, e.category()));
                    return;
                }
            }
        }
    }

    /** Nyomtatható UTF-8 és UTF-16LE futamok egy bináris tartalomból (mint a strings(1)). */
    static String strings(byte[] b) {
        StringBuilder out = new StringBuilder();
        String utf8 = new String(b, StandardCharsets.UTF_8);
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < utf8.length(); i++) {
            char c = utf8.charAt(i);
            if (c != '�' && !Character.isISOControl(c)) {
                run.append(c);
            } else {
                flush(run, out);
            }
        }
        flush(run, out);
        for (int align = 0; align < 2; align++) {
            for (int i = align; i + 1 < b.length; i += 2) {
                char c = (char) ((b[i] & 0xFF) | ((b[i + 1] & 0xFF) << 8));
                if (Character.isLetterOrDigit(c) || c == ' ' || c == '_' || c == '-') {
                    run.append(c);
                } else {
                    flush(run, out);
                }
            }
            flush(run, out);
        }
        return out.toString();
    }

    private static void flush(StringBuilder run, StringBuilder out) {
        if (run.length() >= MIN_RUN) {
            out.append(run).append('\n');
        }
        run.setLength(0);
    }

    static String ext(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    void scanBytes(String location, String name, byte[] data, int depth) throws IOException {
        scanText(location + " [név]", name);
        String e = ext(name);
        if (ZIP_EXT.contains(e) && depth < 4) {
            try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(data))) {
                ZipEntry ze;
                while ((ze = z.getNextEntry()) != null) {
                    if (!ze.isDirectory()) {
                        scanBytes(location + "!/" + ze.getName(), ze.getName(), readAll(z), depth + 1);
                    }
                }
            }
            return;
        }
        if (TEXT_EXT.contains(e)) {
            scanText(location, new String(data, StandardCharsets.UTF_8));
        } else {
            scanText(location, strings(data));
        }
    }

    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        in.transferTo(bo);
        return bo.toByteArray();
    }

    void scanPath(Path root) throws IOException {
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes a) {
                String n = dir.getFileName() == null ? "" : dir.getFileName().toString();
                if (SKIP_DIRS.contains(n)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                scanText(dir + " [mappanév]", n);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                if (listFile != null && f.toAbsolutePath().normalize().equals(listFile.toAbsolutePath().normalize())) {
                    return FileVisitResult.CONTINUE;
                }
                scanBytes(f.toString(), f.getFileName().toString(), Files.readAllBytes(f), 0);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Önteszt kanári kifejezéssel: a detektornak ékezetes, tagolt, toldalékos és csomagolt alakot is látnia kell. */
    static int selfTest() throws Exception {
        String canary = "codeworldkanariszo";
        String h = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canary.getBytes(StandardCharsets.UTF_8)));
        ForbiddenTerms ft = new ForbiddenTerms(List.of(new Entry(h, "T", true, canary.length())), null);
        String[] must = {"CodeWorld kanári szó", "CODE-WORLD_Kanári-szóval", "codeworld KANARI‑SZO", "Code World Kanári Szó"};
        String[] mustNot = {"CodeWorld kanári", "kanári szó CodeWorld", "codeworldkanar"};
        int fail = 0;
        for (String s : must) {
            ft.hits.clear();
            ft.scanText("must", s);
            if (ft.hits.isEmpty()) {
                System.err.println("ÖNTESZT HIBA: nem talált: " + s);
                fail++;
            }
        }
        for (String s : mustNot) {
            ft.hits.clear();
            ft.scanText("mustNot", s);
            if (!ft.hits.isEmpty()) {
                System.err.println("ÖNTESZT HIBA: tévesen talált: " + s);
                fail++;
            }
        }
        ft.hits.clear();
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zo = new java.util.zip.ZipOutputStream(bo)) {
            zo.putNextEntry(new ZipEntry("res/raw/a.bin"));
            zo.write(new byte[] {7, 20, 0}); // páratlan eltolás + u16 hossz, mint a resources.arsc-ben
            zo.write("CodeWorld Kanári szó".getBytes(StandardCharsets.UTF_16LE));
            zo.closeEntry();
        }
        ft.scanBytes("test.aab", "test.aab", bo.toByteArray(), 0);
        if (ft.hits.isEmpty()) {
            System.err.println("ÖNTESZT HIBA: csomagolt UTF-16LE alakot nem talált");
            fail++;
        }
        System.out.println(fail == 0 ? "FORBIDDEN-TERMS SELF-TEST PASSED" : "FORBIDDEN-TERMS SELF-TEST FAILED: " + fail);
        return fail == 0 ? 0 : 1;
    }

    public static void main(String[] args) throws Exception {
        System.setOut(new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, StandardCharsets.UTF_8));
        System.setErr(new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.err), true, StandardCharsets.UTF_8));
        if (args.length == 1 && args[0].equals("--self-test")) {
            System.exit(selfTest());
        }
        if (args.length < 2) {
            System.err.println("használat: ForbiddenTerms <lista.sha256> <út>... | --self-test");
            System.exit(2);
        }
        Path list = Path.of(args[0]);
        ForbiddenTerms ft = new ForbiddenTerms(readList(list), list);
        for (int i = 1; i < args.length; i++) {
            Path p = Path.of(args[i]);
            if (Files.exists(p)) {
                ft.scanPath(p);
            }
        }
        Set<String> uniq = new TreeSet<>();
        for (Hit h : ft.hits) {
            uniq.add(h.category() + "  " + h.location());
        }
        if (uniq.isEmpty()) {
            System.out.println("FORBIDDEN-TERMS PASSED");
            System.exit(0);
        }
        System.err.println("FORBIDDEN-TERMS FAILED: " + uniq.size() + " hely (kategória, hely):");
        uniq.forEach(s -> System.err.println("  " + s));
        System.exit(1);
    }
}
@@@END FILE
config/forbidden-terms.sha256  (857 bájt)
@@@BEGIN FILE path=config/forbidden-terms.sha256 sha256=568afdc5bb13f0a90eac207f827e1470bf632482ce59cef087bb51f1afeccdd1 encoding=text eol=lf mode=644
# CodeWorld – tiltott kifejezések (SHA-256). A kifejezéseket magukat sehol nem írjuk le.
# Normalizálás: NFKD, ékezetjelek elhagyása, kisbetű; szavakra bontás minden nem betű/szám karakternél;
# az 1–4 egymást követő szó elválasztó nélkül összefűzve. Mód: E = teljes egyezés, P = előtag (a hossz
# a negyedik mező), így a toldalékos alakok is fennakadnak. Kategória: N név, K kód, I intézmény, F félévjel.
# Formátum: <sha256-hex> <kategória> <mód> <hossz>
55b0c1ee41783c21a59d8fb7f35c31f3f6d76977a4957562a2a0e2041021c626 N P 17
b9ee4ed139decbf8a95c5dfb6267cea962923b4e359ea684560d8f3b3fe51165 K P 8
5eb724d22a9271bbf07b791bedaf2acc7c0952c31ef567530ab029b7b61e5af8 I P 22
6dc012ce468fa9824db37ba295c30213737c879f1272406d8646171d2f31cb25 I P 25
7e317bebd6490a089f1a1a25d9f052214f36cecc32760c6f432c0ad781b3e4d3 F E 7
@@@END FILE
config/forbidden-brands.sha256  (427 bájt)
@@@BEGIN FILE path=config/forbidden-brands.sha256 sha256=d955ec3791334b3f07561727a0d0850ec9921187462c661d5b50049bd1d1a481 encoding=text eol=lf mode=644
# CodeWorld – márkanév-kapu (SHA-256). Más oldal nevét a kész alkalmazás nem használhatja (spec 4.12, 13.5).
# Formátum és normalizálás: mint a forbidden-terms.sha256. Hatókör: csak az alkalmazás (forrás, asset, áruházi szöveg, csomag);
# a specifikáció hivatkozhat a forrásra.
# Formátum: <sha256-hex> <kategória> <mód> <hossz>
837b4dd78b79b035d100d464cf27fa50681045f1c06365ae0c247cf32ad3e4d4 M P 12
@@@END FILE
tools/puzzles/workshop.py  (9496 bájt)
@@@BEGIN FILE path=tools/puzzles/workshop.py sha256=30f876ebecbc7ac163f5be9d017db80e8a824bf2a621cb9bd274c7bcdf808285 encoding=text eol=lf mode=644
# -*- coding: utf-8 -*-
"""Feladatműhely – referencia-prototípus (spec 4.12–4.15): saját, kétrészes feladatok generátorral,
naiv és hatékony referencia-megoldással, műveletszámlálással.

Minden feladat eredeti (saját történet, saját bemenet-formátum); külső versenyfeladat szövege vagy
bemenete nem része a játéknak. Ugyanaz a (feladat, seed, méret) ugyanazt a bemenetet és választ adja.

Használat: python3 tools/puzzles/workshop.py <kimenet.json>
"""
import json
import random
import sys
from collections import defaultdict


# ---------------------------------------------------------------- P01 Vágányfoglalás (K04 intervallum-söprés)
def gen_tracks(seed, n, q, span, lens=(0.0004, 0.002, 0.01, 0.03)):
    r = random.Random(seed)
    res = []
    for _ in range(n):
        a = r.randrange(0, span)
        ln = int(span * r.choice(lens) * r.random()) + 1
        res.append((a, min(span - 1, a + ln)))
    qs = [r.randrange(0, span) for _ in range(q)]
    txt = '\n'.join('%d-%d' % iv for iv in res) + '\n\n' + '\n'.join(map(str, qs)) + '\n'
    return dict(text=txt, reservations=res, queries=qs, span=span)


def tracks_part1_naive(d, ops):
    hit = 0
    for x in d['queries']:
        for a, b in d['reservations']:
            ops[0] += 1
            if a <= x <= b:
                hit += 1
                break
    return hit


def merge(ivs, ops):
    s = sorted(ivs)
    ops[0] += len(s) * max(1, len(s).bit_length())          # rendezés: n log n összehasonlítás (felső becslés)
    out = []
    for a, b in s:
        ops[0] += 1
        if out and a <= out[-1][1] + 1:
            out[-1][1] = max(out[-1][1], b)
        else:
            out.append([a, b])
    return out


def tracks_part1_fast(d, ops):
    m = merge(d['reservations'], ops)
    import bisect
    starts = [a for a, _ in m]
    hit = 0
    for x in d['queries']:
        i = bisect.bisect_right(starts, x) - 1
        ops[0] += max(1, len(starts).bit_length())
        if i >= 0 and m[i][0] <= x <= m[i][1]:
            hit += 1
    return hit


def tracks_part2_fast(d, ops):
    """2. rész: a leghosszabb szabad (foglalatlan) szakasz hossza a [0, span) vonalon."""
    m = merge(d['reservations'], ops)
    best, prev = 0, -1
    for a, b in m:
        ops[0] += 1
        best = max(best, a - prev - 1)
        prev = b
    return max(best, d['span'] - 1 - prev)


def tracks_part2_naive_ops(d):
    """A naiv megoldás minden pozíciót megvizsgál minden foglalással szemben: span · n művelet (nem futtatjuk)."""
    return d['span'] * len(d['reservations'])


# ---------------------------------------------------------------- P02 Jelárbóc-hálózat (K07 unió–holtpont, Kruskal)
def gen_masts(seed, n, box):
    r = random.Random(seed)
    pts = set()
    while len(pts) < n:
        pts.add((r.randrange(box), r.randrange(box)))
    pts = sorted(pts)
    r.shuffle(pts)
    return dict(text='\n'.join('%d,%d' % p for p in pts) + '\n', points=pts)


class DSU:
    def __init__(self, n, ops):
        self.p, self.s, self.ops = list(range(n)), [1] * n, ops

    def find(self, x):
        while self.p[x] != x:
            self.ops[0] += 1
            self.p[x] = self.p[self.p[x]]
            x = self.p[x]
        return x

    def union(self, a, b):
        a, b = self.find(a), self.find(b)
        if a == b:
            return False
        if self.s[a] < self.s[b]:
            a, b = b, a
        self.p[b] = a
        self.s[a] += self.s[b]
        return True


def mast_edges(pts, ops):
    n = len(pts)
    e = []
    for i in range(n):
        xi, yi = pts[i]
        for j in range(i + 1, n):
            ops[0] += 1
            e.append((abs(xi - pts[j][0]) + abs(yi - pts[j][1]), i, j))
    e.sort()
    ops[0] += len(e) * max(1, len(e).bit_length())
    return e


def masts_part1(d, limit, ops):
    """1. rész: hány külön hálózat marad, ha csak a limit-nél rövidebb kábeleket húzzuk be?"""
    pts = d['points']
    dsu = DSU(len(pts), ops)
    comps = len(pts)
    for w, i, j in mast_edges(pts, ops):
        if w >= limit:
            break
        if dsu.union(i, j):
            comps -= 1
    return comps


def masts_part2(d, ops):
    """2. rész: a minimális teljes kábelhossz, amellyel minden árboc egy hálózatba kerül (Kruskal)."""
    pts = d['points']
    dsu = DSU(len(pts), ops)
    total, used = 0, 0
    for w, i, j in mast_edges(pts, ops):
        if dsu.union(i, j):
            total += w
            used += 1
            if used == len(pts) - 1:
                break
    return total


def masts_part2_naive_ops(n):
    """Naiv: minden lépésben újra megkeresi a legrövidebb, két hálózatot összekötő kábelt az összes pár közül
    (és hálózat-azonosítást BFS-sel): (n − 1) · n(n − 1)/2 párvizsgálat."""
    return (n - 1) * n * (n - 1) // 2


# ---------------------------------------------------------------- P03 Levélútvonalak (K11 DAG, memoizált DFS)
def gen_sorters(seed, layers, width, fan):
    r = random.Random(seed)
    names = ['BE']
    lay = [['BE']]
    for k in range(layers):
        row = ['G%02d%02d' % (k, i) for i in range(width)]
        lay.append(row)
        names += row
    lay.append(['KI'])
    g = defaultdict(list)
    for k in range(len(lay) - 1):
        for u in lay[k]:
            nxt = set()
            for _ in range(fan):
                j = k + 1 + (1 if r.random() < 0.15 and k + 2 < len(lay) else 0)
                nxt.add(r.choice(lay[j]))
            g[u] = sorted(nxt)
    mid = lay[len(lay) // 2]
    customs = mid[r.randrange(len(mid))]
    late = lay[min(len(lay) // 2 + 1, len(lay) - 2)]
    broken = late[r.randrange(len(late))]
    txt = '\n'.join('%s: %s' % (u, ' '.join(g[u])) for u in sorted(g)) + '\n'
    return dict(text=txt, graph=dict(g), customs=customs, broken=broken)


def count_paths(g, s, t, avoid, ops, memo=None):
    memo = {} if memo is None else memo

    def rec(u):
        if u == avoid:
            return 0
        if u == t:
            return 1
        if u in memo:
            return memo[u]
        tot = 0
        for v in g.get(u, []):
            ops[0] += 1
            tot += rec(v)
        memo[u] = tot
        return tot
    sys.setrecursionlimit(10000)
    return rec(s)


def sorters_part1(d, ops):
    return count_paths(d['graph'], 'BE', 'KI', None, ops)


def sorters_part2(d, ops):
    """2. rész: az útvonalak száma, amelyek átmennek a vámállomáson, és elkerülik a hibás gépet."""
    g, c, x = d['graph'], d['customs'], d['broken']
    return count_paths(g, 'BE', c, x, ops) * count_paths(g, c, 'KI', x, ops)


def main(out):
    res = {'puzzles': []}
    # P01 – példa (Megértés) és teljes bemenet (Saját kód)
    for tier, (seed, n, q, span, lens) in (('példa', (9, 6, 8, 60, (0.1, 0.2, 0.3))), ('teljes', (20261201, 240, 1500, 4 * 10 ** 14, (0.0004, 0.002, 0.01, 0.03)))):
        d = gen_tracks(seed, n, q, span, lens)
        o1, o2, o3 = [0], [0], [0]
        p1n = tracks_part1_naive(d, o1)
        p1f = tracks_part1_fast(d, o2)
        p2 = tracks_part2_fast(d, o3)
        assert p1n == p1f
        res['puzzles'].append(dict(id='P01', tier=tier, seed=seed, size=dict(n=n, q=q, span=span), bytes=len(d['text'].encode()),
                                   part1=p1f, part2=p2, ops=dict(p1_naive=o1[0], p1_fast=o2[0], p2_fast=o3[0], p2_naive=tracks_part2_naive_ops(d)),
                                   sample=d['text'] if tier == 'példa' else None))
    # P02
    for tier, (seed, n, box, limit) in (('példa', (2, 8, 12, 4)), ('teljes', (20261205, 2000, 100000, 1500))):
        d = gen_masts(seed, n, box)
        o1, o2 = [0], [0]
        p1 = masts_part1(d, limit, o1)
        p2 = masts_part2(d, o2)
        res['puzzles'].append(dict(id='P02', tier=tier, seed=seed, size=dict(n=n, box=box, limit=limit), bytes=len(d['text'].encode()),
                                   part1=p1, part2=p2, ops=dict(p1_fast=o1[0], p2_fast=o2[0], p2_naive=masts_part2_naive_ops(n)),
                                   sample=d['text'] if tier == 'példa' else None))
    # P03
    for tier, (seed, layers, width, fan) in (('példa', (2, 3, 2, 2)), ('teljes', (20261211, 26, 14, 3))):
        d = gen_sorters(seed, layers, width, fan)
        o1, o2 = [0], [0]
        p1 = sorters_part1(d, o1)
        p2 = sorters_part2(d, o2)
        res['puzzles'].append(dict(id='P03', tier=tier, seed=seed, size=dict(layers=layers, width=width, fan=fan,
                                                                              nodes=len(d['graph']) + 1, edges=sum(len(v) for v in d['graph'].values())),
                                   bytes=len(d['text'].encode()), part1=p1, part2=p2,
                                   ops=dict(p1_fast=o1[0], p2_fast=o2[0], p1_naive=p1, note='naiv útvonal-felsorolás ≥ útvonalak száma lépés'),
                                   customs=d['customs'], broken=d['broken'], sample=d['text'] if tier == 'példa' else None))
    # determinizmus
    a = gen_tracks(20261201, 240, 1500, 4 * 10 ** 14)['text']
    b = gen_tracks(20261201, 240, 1500, 4 * 10 ** 14)['text']
    res['determinism'] = a == b
    json.dump(res, open(out, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    for p in res['puzzles']:
        print(p['id'], p['tier'], 'part1=', p['part1'], 'part2=', p['part2'], p['ops'], p['bytes'], 'B')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'workshop.json')
@@@END FILE
tools/i18n/numerals.py  (8285 bájt)
@@@BEGIN FILE path=tools/i18n/numerals.py sha256=fa6af8be4d8180bae612353cb1e75ebd2d13cb62315ae9bcebe6a755501797c1 encoding=text eol=lf mode=644
# -*- coding: utf-8 -*-
"""Számnevek nyelvhelyes kezelése (spec 2.11) – referencia-prototípus a core `codeworld.i18n.Numerals` osztályához.

Magyar: a számjeggyel írt szám toldaléka és névelője a kiejtett alak utolsó (névelőnél az első) szavától függ:
„a 6-ossal”, „az 5-öt”, „a 10-zel”, „az 1-gyel”, „a 20-szal”. Angol: névelő („an 8”, „an 11”, „a 9”),
sorszámnév-végződés (1st, 2nd, 3rd, 11th, 21st) és CLDR többes szám (one / other).

Használat: python3 tools/i18n/numerals.py --test   → minden ellenőrzött alak; kilépési kód 0 = PASS
"""
import json
import sys

# utolsó kiejtett szó → (melléknévképző, tárgyeset, eszközhatározó, -on/-en/-ön, -ban/-ben, -ra/-re, -hoz/-hez/-höz)
# a kötőjel utáni írott alak; az eszközhatározónál a hasonulás a helyesírás szerint jelölve (3-mal, 10-zel, 1000-rel)
HU_TAIL = {
    'egy':       ('es', 'et', 'gyel', 'en', 'ben', 're', 'hez'),
    'kettő':     ('es', 't', 'vel', 'n', 'ben', 're', 'höz'),
    'három':     ('as', 'at', 'mal', 'on', 'ban', 'ra', 'hoz'),
    'négy':      ('es', 'et', 'gyel', 'en', 'ben', 're', 'hez'),
    'öt':        ('ös', 'öt', 'tel', 'ön', 'ben', 're', 'höz'),
    'hat':       ('os', 'ot', 'tal', 'on', 'ban', 'ra', 'hoz'),
    'hét':       ('es', 'et', 'tel', 'en', 'ben', 're', 'hez'),
    'nyolc':     ('as', 'at', 'cal', 'on', 'ban', 'ra', 'hoz'),
    'kilenc':    ('es', 'et', 'cel', 'en', 'ben', 're', 'hez'),
    'tíz':       ('es', 'et', 'zel', 'en', 'ben', 're', 'hez'),
    'húsz':      ('as', 'at', 'szal', 'on', 'ban', 'ra', 'hoz'),
    'harminc':   ('as', 'at', 'cal', 'on', 'ban', 'ra', 'hoz'),
    'negyven':   ('es', 'et', 'nel', 'en', 'ben', 're', 'hez'),
    'ötven':     ('es', 'et', 'nel', 'en', 'ben', 're', 'hez'),
    'hatvan':    ('as', 'at', 'nal', 'on', 'ban', 'ra', 'hoz'),
    'hetven':    ('es', 'et', 'nel', 'en', 'ben', 're', 'hez'),
    'nyolcvan':  ('as', 'at', 'nal', 'on', 'ban', 'ra', 'hoz'),
    'kilencven': ('es', 'et', 'nel', 'en', 'ben', 're', 'hez'),
    'száz':      ('as', 'at', 'zal', 'on', 'ban', 'ra', 'hoz'),
    'ezer':      ('es', 'et', 'rel', 'en', 'ben', 're', 'hez'),
    'millió':    ('s', 't', 'val', 'n', 'ban', 'ra', 'hoz'),
    'milliárd':  ('os', 'ot', 'dal', 'on', 'ban', 'ra', 'hoz'),
}
CASES = ['adj', 'acc', 'ins', 'sup', 'ine', 'sub', 'all']
UNITS = [None, 'egy', 'kettő', 'három', 'négy', 'öt', 'hat', 'hét', 'nyolc', 'kilenc']
TENS = [None, 'tíz', 'húsz', 'harminc', 'negyven', 'ötven', 'hatvan', 'hetven', 'nyolcvan', 'kilencven']


def hu_last_word(g):
    """1–999: a kiejtett alak utolsó szava."""
    if g % 10:
        return UNITS[g % 10]
    if (g // 10) % 10:
        return TENS[(g // 10) % 10]
    return 'száz'


def hu_last_word_exact(n):
    """A kiejtett alak utolsó szava: a legkisebb nem nulla számjegy-csoport dönt."""
    n = abs(int(n))
    if n % 1000:
        return hu_last_word(n % 1000)
    for word, mag in (('ezer', 10 ** 3), ('millió', 10 ** 6), ('milliárd', 10 ** 9)):
        if (n // mag) % 1000:
            return word
    return 'milliárd'


def hu_starts_with_vowel(n):
    """Az első kiejtett szó magánhangzóval kezdődik-e (→ „az”)."""
    n = abs(int(n))
    mags = [(10 ** 9, 'milliárd'), (10 ** 6, 'millió'), (10 ** 3, 'ezer'), (1, '')]
    for mag, word in mags:
        g = (n // mag) % 1000 if mag < 10 ** 9 else n // mag
        if g:
            if mag == 1000 and g == 1:
                return True                      # „ezer…”
            h, t, u = g // 100, (g // 10) % 10, g % 10
            if h:
                return h == 5                    # „ötszáz…”; „száz…”, „kétszáz…” mássalhangzó
            if t:
                return t == 5                    # „ötven…”; „tíz/tizen…”, „húsz…” mássalhangzó
            return u in (1, 5)                   # „egy…”, „öt…”
    return False


def hu(n, case):
    """Számjeggyel írt szám + toldalék, pl. hu(6, 'ins') → '6-tal'; case = 'adj' → '6-os'."""
    tail = HU_TAIL[hu_last_word_exact(n)][CASES.index(case)]
    return '%s-%s' % (format_hu(n), tail)


def hu_art(n):
    return 'az' if hu_starts_with_vowel(n) else 'a'


def format_hu(n):
    s = str(abs(int(n)))
    if len(s) > 4:                               # MSZ: ötjegyűtől szóközös (nem törő) tagolás
        g = []
        while s:
            g.append(s[-3:]); s = s[:-3]
        s = ' '.join(reversed(g))
    return ('−' if n < 0 else '') + s


# ---------------------------------------------------------------- angol
def en_art(n):
    """„an” a magánhangzóval kiejtett számok előtt: 8, 11, 18, 80–89, 8xx, 11 000, 18 000, 80 000 …"""
    n = abs(int(n))
    for mag in (10 ** 9, 10 ** 6, 10 ** 3, 1):
        g = (n // mag) % 1000 if mag < 10 ** 9 else n // mag
        if g:
            if g >= 100:
                return 'an' if g // 100 == 8 else 'a'
            if g in (11, 18):
                return 'an'
            if g >= 20:
                return 'an' if g // 10 == 8 else 'a'
            return 'an' if g == 8 else 'a'
    return 'a'


def en_ord(n):
    n = abs(int(n))
    if 11 <= n % 100 <= 13:
        return '%dth' % n
    return '%d%s' % (n, {1: 'st', 2: 'nd', 3: 'rd'}.get(n % 10, 'th'))


def en_plural(n, one, other):
    return one if n == 1 else other


def format_en(n):
    return ('−' if n < 0 else '') + '{:,}'.format(abs(int(n)))


# ---------------------------------------------------------------- ellenőrzött alakok (nyelvtani kézi ellenőrzés)
EXPECT_HU = {
    1: ('az', '1-es', '1-et', '1-gyel', '1-en'), 2: ('a', '2-es', '2-t', '2-vel', '2-n'), 3: ('a', '3-as', '3-at', '3-mal', '3-on'),
    4: ('a', '4-es', '4-et', '4-gyel', '4-en'), 5: ('az', '5-ös', '5-öt', '5-tel', '5-ön'), 6: ('a', '6-os', '6-ot', '6-tal', '6-on'),
    7: ('a', '7-es', '7-et', '7-tel', '7-en'), 8: ('a', '8-as', '8-at', '8-cal', '8-on'), 9: ('a', '9-es', '9-et', '9-cel', '9-en'),
    10: ('a', '10-es', '10-et', '10-zel', '10-en'), 15: ('a', '15-ös', '15-öt', '15-tel', '15-ön'), 20: ('a', '20-as', '20-at', '20-szal', '20-on'),
    21: ('a', '21-es', '21-et', '21-gyel', '21-en'), 30: ('a', '30-as', '30-at', '30-cal', '30-on'), 40: ('a', '40-es', '40-et', '40-nel', '40-en'),
    50: ('az', '50-es', '50-et', '50-nel', '50-en'), 60: ('a', '60-as', '60-at', '60-nal', '60-on'), 99: ('a', '99-es', '99-et', '99-cel', '99-en'),
    100: ('a', '100-as', '100-at', '100-zal', '100-on'), 500: ('az', '500-as', '500-at', '500-zal', '500-on'),
    1000: ('az', '1000-es', '1000-et', '1000-rel', '1000-en'), 2000: ('a', '2000-es', '2000-et', '2000-rel', '2000-en'),
    15125: ('a', '15 125-ös', '15 125-öt', '15 125-tel', '15 125-ön'),
    1000000: ('az', '1 000 000-s', '1 000 000-t', '1 000 000-val', '1 000 000-n'),
}
EXPECT_EN = {1: ('a', '1st'), 2: ('a', '2nd'), 3: ('a', '3rd'), 4: ('a', '4th'), 8: ('an', '8th'), 11: ('an', '11th'), 12: ('a', '12th'),
             13: ('a', '13th'), 18: ('an', '18th'), 21: ('a', '21st'), 22: ('a', '22nd'), 80: ('an', '80th'), 83: ('an', '83rd'),
             100: ('a', '100th'), 111: ('a', '111th'), 800: ('an', '800th'), 8000: ('an', '8000th'), 11000: ('an', '11000th')}


def selftest():
    bad = []
    rows = []
    for n, exp in EXPECT_HU.items():
        got = (hu_art(n), hu(n, 'adj'), hu(n, 'acc'), hu(n, 'ins'), hu(n, 'sup'))
        rows.append([n] + list(got))
        if got != exp:
            bad.append(('hu', n, got, exp))
    for n, exp in EXPECT_EN.items():
        got = (en_art(n), en_ord(n))
        if got != exp:
            bad.append(('en', n, got, exp))
    return bad, rows


if __name__ == '__main__':
    bad, rows = selftest()
    for b in bad:
        print('HIBA', b)
    if len(sys.argv) > 2 and sys.argv[1] == '--json':
        json.dump(dict(hu=rows, en=[[n, en_art(n), en_ord(n)] for n in EXPECT_EN], checked=len(EXPECT_HU) + len(EXPECT_EN), failed=len(bad)),
                  open(sys.argv[2], 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    print('NUMERALS SELF-TEST', 'PASSED' if not bad else 'FAILED', '(%d alak)' % (len(EXPECT_HU) * 5 + len(EXPECT_EN) * 2))
    sys.exit(1 if bad else 0)
@@@END FILE
gradle/wrapper/gradle-wrapper.properties  (252 bájt)
@@@BEGIN FILE path=gradle/wrapper/gradle-wrapper.properties sha256=4dc68445b0a74a75e43dec753a0e179c7571d959505ecd150beac6bdc784160e encoding=text eol=lf mode=644
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-9.9.1-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
@@@END FILE
gradlew  (8733 bájt)
@@@BEGIN FILE path=gradlew sha256=b187b4c52e749f5760afdd6fadc31b2a98ad35fb249bf0dff03b72650f320409 encoding=text eol=lf mode=755
#!/bin/sh

#
# Copyright © 2015-2021 the original authors.
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#      https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#
# SPDX-License-Identifier: Apache-2.0
#

##############################################################################
#
#   Gradle start up script for POSIX generated by Gradle.
#
#   Important for running:
#
#   (1) You need a POSIX-compliant shell to run this script. If your /bin/sh is
#       noncompliant, but you have some other compliant shell such as ksh or
#       bash, then to run this script, type that shell name before the whole
#       command line, like:
#
#           ksh Gradle
#
#       Busybox and similar reduced shells will NOT work, because this script
#       requires all of these POSIX shell features:
#         * functions;
#         * expansions «$var», «${var}», «${var:-default}», «${var+SET}»,
#           «${var#prefix}», «${var%suffix}», and «$( cmd )»;
#         * compound commands having a testable exit status, especially «case»;
#         * various built-in commands including «command», «set», and «ulimit».
#
#   Important for patching:
#
#   (2) This script targets any POSIX shell, so it avoids extensions provided
#       by Bash, Ksh, etc; in particular arrays are avoided.
#
#       The "traditional" practice of packing multiple parameters into a
#       space-separated string is a well documented source of bugs and security
#       problems, so this is (mostly) avoided, by progressively accumulating
#       options in "$@", and eventually passing that to Java.
#
#       Where the inherited environment variables (DEFAULT_JVM_OPTS, JAVA_OPTS,
#       and GRADLE_OPTS) rely on word-splitting, this is performed explicitly;
#       see the in-line comments for details.
#
#       There are tweaks for specific operating systems such as AIX, CygWin,
#       Darwin, MinGW, and NonStop.
#
#   (3) This script is generated from the Groovy template
#       https://github.com/gradle/gradle/blob/HEAD/platforms/jvm/plugins-application/src/main/resources/org/gradle/api/internal/plugins/unixStartScript.txt
#       within the Gradle project.
#
#       You can find Gradle at https://github.com/gradle/gradle/.
#
##############################################################################

# Attempt to set APP_HOME

# Resolve links: $0 may be a link
app_path=$0

# Need this for daisy-chained symlinks.
while
    APP_HOME=${app_path%"${app_path##*/}"}  # leaves a trailing /; empty if no leading path
    [ -h "$app_path" ]
do
    ls=$( ls -ld "$app_path" )
    link=${ls#*' -> '}
    case $link in             #(
      /*)   app_path=$link ;; #(
      *)    app_path=$APP_HOME$link ;;
    esac
done

# This is normally unused
# shellcheck disable=SC2034
APP_BASE_NAME=${0##*/}
# Discard cd standard output in case $CDPATH is set (https://github.com/gradle/gradle/issues/25036)
APP_HOME=$( cd -P "${APP_HOME:-./}" > /dev/null && printf '%s\n' "$PWD" ) || exit

# Use the maximum available, or set MAX_FD != -1 to use that value.
MAX_FD=maximum

warn () {
    echo "$*"
} >&2

die () {
    echo
    echo "$*"
    echo
    exit 1
} >&2

# OS specific support (must be 'true' or 'false').
cygwin=false
msys=false
darwin=false
nonstop=false
case "$( uname )" in                #(
  CYGWIN* )         cygwin=true  ;; #(
  Darwin* )         darwin=true  ;; #(
  MSYS* | MINGW* )  msys=true    ;; #(
  NONSTOP* )        nonstop=true ;;
esac

CLASSPATH="\\\"\\\""


# Determine the Java command to use to start the JVM.
if [ -n "$JAVA_HOME" ] ; then
    if [ -x "$JAVA_HOME/jre/sh/java" ] ; then
        # IBM's JDK on AIX uses strange locations for the executables
        JAVACMD=$JAVA_HOME/jre/sh/java
    else
        JAVACMD=$JAVA_HOME/bin/java
    fi
    if [ ! -x "$JAVACMD" ] ; then
        die "ERROR: JAVA_HOME is set to an invalid directory: $JAVA_HOME

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation."
    fi
else
    JAVACMD=java
    if ! command -v java >/dev/null 2>&1
    then
        die "ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation."
    fi
fi

# Increase the maximum file descriptors if we can.
if ! "$cygwin" && ! "$darwin" && ! "$nonstop" ; then
    case $MAX_FD in #(
      max*)
        # In POSIX sh, ulimit -H is undefined. That's why the result is checked to see if it worked.
        # shellcheck disable=SC2039,SC3045
        MAX_FD=$( ulimit -H -n ) ||
            warn "Could not query maximum file descriptor limit"
    esac
    case $MAX_FD in  #(
      '' | soft) :;; #(
      *)
        # In POSIX sh, ulimit -n is undefined. That's why the result is checked to see if it worked.
        # shellcheck disable=SC2039,SC3045
        ulimit -n "$MAX_FD" ||
            warn "Could not set maximum file descriptor limit to $MAX_FD"
    esac
fi

# Collect all arguments for the java command, stacking in reverse order:
#   * args from the command line
#   * the main class name
#   * -classpath
#   * -D...appname settings
#   * --module-path (only if needed)
#   * DEFAULT_JVM_OPTS, JAVA_OPTS, and GRADLE_OPTS environment variables.

# For Cygwin or MSYS, switch paths to Windows format before running java
if "$cygwin" || "$msys" ; then
    APP_HOME=$( cygpath --path --mixed "$APP_HOME" )
    CLASSPATH=$( cygpath --path --mixed "$CLASSPATH" )

    JAVACMD=$( cygpath --unix "$JAVACMD" )

    # Now convert the arguments - kludge to limit ourselves to /bin/sh
    for arg do
        if
            case $arg in                                #(
              -*)   false ;;                            # don't mess with options #(
              /?*)  t=${arg#/} t=/${t%%/*}              # looks like a POSIX filepath
                    [ -e "$t" ] ;;                      #(
              *)    false ;;
            esac
        then
            arg=$( cygpath --path --ignore --mixed "$arg" )
        fi
        # Roll the args list around exactly as many times as the number of
        # args, so each arg winds up back in the position where it started, but
        # possibly modified.
        #
        # NB: a `for` loop captures its iteration list before it begins, so
        # changing the positional parameters here affects neither the number of
        # iterations, nor the values presented in `arg`.
        shift                   # remove old arg
        set -- "$@" "$arg"      # push replacement arg
    done
fi


# Add default JVM options here. You can also use JAVA_OPTS and GRADLE_OPTS to pass JVM options to this script.
DEFAULT_JVM_OPTS='"-Xmx64m" "-Xms64m"'

# Collect all arguments for the java command:
#   * DEFAULT_JVM_OPTS, JAVA_OPTS, and optsEnvironmentVar are not allowed to contain shell fragments,
#     and any embedded shellness will be escaped.
#   * For example: A user cannot expect ${Hostname} to be expanded, as it is an environment variable and will be
#     treated as '${Hostname}' itself on the command line.

set -- \
        "-Dorg.gradle.appname=$APP_BASE_NAME" \
        -classpath "$CLASSPATH" \
        -jar "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" \
        "$@"

# Stop when "xargs" is not available.
if ! command -v xargs >/dev/null 2>&1
then
    die "xargs is not available"
fi

# Use "xargs" to parse quoted args.
#
# With -n1 it outputs one arg per line, with the quotes and backslashes removed.
#
# In Bash we could simply go:
#
#   readarray ARGS < <( xargs -n1 <<<"$var" ) &&
#   set -- "${ARGS[@]}" "$@"
#
# but POSIX shell has neither arrays nor command substitution, so instead we
# post-process each arg (as a line of input to sed) to backslash-escape any
# character that might be a shell metacharacter, then use eval to reverse
# that process (while maintaining the separation between arguments), and wrap
# the whole thing up as a single "set" statement.
#
# This will of course break if any of these variables contains a newline or
# an unmatched quote.
#

eval "set -- $(
        printf '%s\n' "$DEFAULT_JVM_OPTS $JAVA_OPTS $GRADLE_OPTS" |
        xargs -n1 |
        sed ' s~[^-[:alnum:]+,./:=@_]~\\&~g; ' |
        tr '\n' ' '
    )" '"$@"'

exec "$JAVACMD" "$@"
@@@END FILE
gradlew.bat  (2937 bájt)
@@@BEGIN FILE path=gradlew.bat sha256=1d297e00bd21de3ace22b4d7f2de1f9dfa858883d66bbf7c1ccbecccec8f4f3b encoding=text eol=crlf mode=644
@rem
@rem Copyright 2015 the original author or authors.
@rem
@rem Licensed under the Apache License, Version 2.0 (the "License");
@rem you may not use this file except in compliance with the License.
@rem You may obtain a copy of the License at
@rem
@rem      https://www.apache.org/licenses/LICENSE-2.0
@rem
@rem Unless required by applicable law or agreed to in writing, software
@rem distributed under the License is distributed on an "AS IS" BASIS,
@rem WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
@rem See the License for the specific language governing permissions and
@rem limitations under the License.
@rem
@rem SPDX-License-Identifier: Apache-2.0
@rem

@if "%DEBUG%"=="" @echo off
@rem ##########################################################################
@rem
@rem  Gradle startup script for Windows
@rem
@rem ##########################################################################

@rem Set local scope for the variables with windows NT shell
if "%OS%"=="Windows_NT" setlocal

set DIRNAME=%~dp0
if "%DIRNAME%"=="" set DIRNAME=.
@rem This is normally unused
set APP_BASE_NAME=%~n0
set APP_HOME=%DIRNAME%

@rem Resolve any "." and ".." in APP_HOME to make it shorter.
for %%i in ("%APP_HOME%") do set APP_HOME=%%~fi

@rem Add default JVM options here. You can also use JAVA_OPTS and GRADLE_OPTS to pass JVM options to this script.
set DEFAULT_JVM_OPTS="-Xmx64m" "-Xms64m"

@rem Find java.exe
if defined JAVA_HOME goto findJavaFromJavaHome

set JAVA_EXE=java.exe
%JAVA_EXE% -version >NUL 2>&1
if %ERRORLEVEL% equ 0 goto execute

echo. 1>&2
echo ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH. 1>&2
echo. 1>&2
echo Please set the JAVA_HOME variable in your environment to match the 1>&2
echo location of your Java installation. 1>&2

goto fail

:findJavaFromJavaHome
set JAVA_HOME=%JAVA_HOME:"=%
set JAVA_EXE=%JAVA_HOME%/bin/java.exe

if exist "%JAVA_EXE%" goto execute

echo. 1>&2
echo ERROR: JAVA_HOME is set to an invalid directory: %JAVA_HOME% 1>&2
echo. 1>&2
echo Please set the JAVA_HOME variable in your environment to match the 1>&2
echo location of your Java installation. 1>&2

goto fail

:execute
@rem Setup the command line

set CLASSPATH=


@rem Execute Gradle
"%JAVA_EXE%" %DEFAULT_JVM_OPTS% %JAVA_OPTS% %GRADLE_OPTS% "-Dorg.gradle.appname=%APP_BASE_NAME%" -classpath "%CLASSPATH%" -jar "%APP_HOME%\gradle\wrapper\gradle-wrapper.jar" %*

:end
@rem End local scope for the variables with windows NT shell
if %ERRORLEVEL% equ 0 goto mainEnd

:fail
rem Set variable GRADLE_EXIT_CONSOLE if you need the _script_ return code instead of
rem the _cmd.exe /c_ return code!
set EXIT_CODE=%ERRORLEVEL%
if %EXIT_CODE% equ 0 set EXIT_CODE=1
if not ""=="%GRADLE_EXIT_CONSOLE%" exit %EXIT_CODE%
exit /b %EXIT_CODE%

:mainEnd
if "%OS%"=="Windows_NT" endlocal

:omega
@@@END FILE

# B. függelék – Bináris fájl (base64)
A Gradle wrapper jar-ja (Apache 2.0 licenc, a Gradle projekt saját fájlja). A wrapper ezzel tölti le a 9.9.1-es disztribúciót a services.gradle.org-ról; az S1-01 a ./gradlew wrapper futtatásával a 9.9.1 saját jar-jára frissíti.
gradle/wrapper/gradle-wrapper.jar  (43764 bájt)
@@@BEGIN FILE path=gradle/wrapper/gradle-wrapper.jar sha256=7d3a4ac4de1c32b59bc6a4eb8ecb8e612ccd0cf1ae1e99f66902da64df296172 encoding=base64 mode=644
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
AmjHZbyJDvTasg8HbXkII7ZUcMyWx3HKlqfpX0gQVYE8KQgRJRUkl93CmVh3Uyg4gXdDFj62cO4a
yXN3SG8eadcCNrH0wMkh+1GNOSRbgtex3Hfewld34Q36zrNKyvaqiJwWVu6uEuHHuip856OVwajv
mybKYQIX7hCS4U/695CVGvpebEu6xnP2/bnI3MS6bXIKUU3SKTtdAzntZtIW0fiCK33f757E5eBh
AZrEr1dKPM2zt4TjKVsGe42w1/PYm9OxVYSttrF7cti9NK4iuU2w0EQkxNoq76J6eeXV0F1Uha6u
PocqNp2NbqqmTUZoOhkitdUUDrNTn4OK/wBQSwcIAIcj5lUGAADFDAAAUEsBAhQAFAAICAgAAAAh
ALC3ox7pDQAAvicAABAACQAAAAAAAAAAAAAAAAAAAE1FVEEtSU5GL0xJQ0VOU0VVVAUAAQAAAABQ
SwECFAAUAAgICAAAACEAlmkO7HsAAACUAAAAFAAJAAAAAAAAAAAAAAAwDgAATUVUQS1JTkYvTUFO
SUZFU1QuTUZVVAUAAQAAAABQSwECFAAUAAgICAAAACEAAsIE3yIBAABwAQAAMQAJAAAAAAAAAAAA
AAD2DgAAb3JnL2dyYWRsZS9jbGkvQ29tbWFuZExpbmVBcmd1bWVudEV4Y2VwdGlvbi5jbGFzc1VU
BQABAAAAAFBLAQIUABQACAgIAAAAIQBsZK5NbgIAALMDAAAmAAkAAAAAAAAAAAAAAIAQAABvcmcv
Z3JhZGxlL2NsaS9Db21tYW5kTGluZU9wdGlvbi5jbGFzc1VUBQABAAAAAFBLAQIUABQACAgIAAAA
IQBrrAeZWwIAALYEAAAzAAkAAAAAAAAAAAAAAEsTAABvcmcvZ3JhZGxlL2NsaS9Db21tYW5kTGlu
ZVBhcnNlciRBZnRlck9wdGlvbnMuY2xhc3NVVAUAAQAAAABQSwECFAAUAAgICAAAACEABUgOxC4D
AABdBwAAPAAJAAAAAAAAAAAAAAAQFgAAb3JnL2dyYWRsZS9jbGkvQ29tbWFuZExpbmVQYXJzZXIk
QmVmb3JlRmlyc3RTdWJDb21tYW5kLmNsYXNzVVQFAAEAAAAAUEsBAhQAFAAICAgAAAAhAO+A7pzc
BgAAYg4AAD0ACQAAAAAAAAAAAAAAsRkAAG9yZy9ncmFkbGUvY2xpL0NvbW1hbmRMaW5lUGFyc2Vy
JEtub3duT3B0aW9uUGFyc2VyU3RhdGUuY2xhc3NVVAUAAQAAAABQSwECFAAUAAgICAAAACEAxIDB
O00CAACXBAAAPAAJAAAAAAAAAAAAAAABIQAAb3JnL2dyYWRsZS9jbGkvQ29tbWFuZExpbmVQYXJz
ZXIkTWlzc2luZ09wdGlvbkFyZ1N0YXRlLmNsYXNzVVQFAAEAAAAAUEsBAhQAFAAICAgAAAAhAKUE
GSPYAgAASgUAAD0ACQAAAAAAAAAAAAAAwSMAAG9yZy9ncmFkbGUvY2xpL0NvbW1hbmRMaW5lUGFy
c2VyJE9wdGlvbkF3YXJlUGFyc2VyU3RhdGUuY2xhc3NVVAUAAQAAAABQSwECFAAUAAgICAAAACEA
IjgzfKIBAAB9AgAAOAAJAAAAAAAAAAAAAAANJwAAb3JnL2dyYWRsZS9jbGkvQ29tbWFuZExpbmVQ
YXJzZXIkT3B0aW9uUGFyc2VyU3RhdGUuY2xhc3NVVAUAAQAAAABQSwECFAAUAAgICAAAACEAXLd3
EQ4CAABDAwAAMwAJAAAAAAAAAAAAAAAeKQAAb3JnL2dyYWRsZS9jbGkvQ29tbWFuZExpbmVQYXJz
ZXIkT3B0aW9uU3RyaW5nLmNsYXNzVVQFAAEAAAAAUEsBAhQAFAAICAgAAAAhAPqZmAqtAQAAzgIA
ADIACQAAAAAAAAAAAAAAlisAAG9yZy9ncmFkbGUvY2xpL0NvbW1hbmRMaW5lUGFyc2VyJFBhcnNl
clN0YXRlLmNsYXNzVVQFAAEAAAAAUEsBAhQAFAAICAgAAAAhAF9ySiV0AgAAxwQAAD8ACQAAAAAA
AAAAAAAArC0AAG9yZy9ncmFkbGUvY2xpL0NvbW1hbmRMaW5lUGFyc2VyJFVua25vd25PcHRpb25Q
YXJzZXJTdGF0ZS5jbGFzc1VUBQABAAAAAFBLAQIUABQACAgIAAAAIQChI9D7sQQAAGMIAAAmAAkA
AAAAAAAAAAAAAJYwAABvcmcvZ3JhZGxlL2NsaS9Db21tYW5kTGluZVBhcnNlci5jbGFzc1VUBQAB
AAAAAFBLAQIUABQACAgIAAAAIQBs5kG4PAQAAOEHAAAmAAkAAAAAAAAAAAAAAKQ1AABvcmcvZ3Jh
ZGxlL2NsaS9QYXJzZWRDb21tYW5kTGluZS5jbGFzc1VUBQABAAAAAFBLAQIUABQACAgIAAAAIQBT
aI5SUwEAAKwBAAAsAAkAAAAAAAAAAAAAAD06AABvcmcvZ3JhZGxlL2NsaS9QYXJzZWRDb21tYW5k
TGluZU9wdGlvbi5jbGFzc1VUBQABAAAAAFBLAQIUABQACAgIAAAAIQDXNTCqAQMAAJwEAAAzAAkA
AAAAAAAAAAAAAPM7AABvcmcvZ3JhZGxlL2ludGVybmFsL2ZpbGUvUGF0aFRyYXZlcnNhbENoZWNr
ZXIuY2xhc3NVVAUAAQAAAABQSwECFAAUAAgICAAAACEAzX+dg4cBAAADAgAAQQAJAAAAAAAAAAAA
AABePwAAb3JnL2dyYWRsZS9pbnRlcm5hbC9maWxlL2xvY2tpbmcvRXhjbHVzaXZlRmlsZUFjY2Vz
c01hbmFnZXIuY2xhc3NVVAUAAQAAAABQSwECFAAUAAgICAAAACEAxlVR5sIBAACjAgAAPgAJAAAA
AAAAAAAAAABdQQAAb3JnL2dyYWRsZS91dGlsL2ludGVybmFsL1dyYXBwZXJEaXN0cmlidXRpb25V
cmxDb252ZXJ0ZXIuY2xhc3NVVAUAAQAAAABQSwECFAAUAAgICAAAACEA6rj0Po4BAAAeAgAALwAJ
AAAAAAAAAAAAAACUQwAAb3JnL2dyYWRsZS93cmFwcGVyL0Jvb3RzdHJhcE1haW5TdGFydGVyJDEu
Y2xhc3NVVAUAAQAAAABQSwECFAAUAAgICAAAACEAjzQ+dCoDAADkBAAAQQAJAAAAAAAAAAAAAACI
RQAAb3JnL2dyYWRsZS93cmFwcGVyL0Rvd25sb2FkJERlZmF1bHREb3dubG9hZFByb2dyZXNzTGlz
dGVuZXIuY2xhc3NVVAUAAQAAAABQSwECFAAUAAgICAAAACEA+xvp5+YCAAARBQAANAAJAAAAAAAA
AAAAAAAqSQAAb3JnL2dyYWRsZS93cmFwcGVyL0Rvd25sb2FkJFByb3h5QXV0aGVudGljYXRvci5j
bGFzc1VUBQABAAAAAFBLAQIUABQACAgIAAAAIQDhpeNBZgkAACoSAAAhAAkAAAAAAAAAAAAAAHtM
AABvcmcvZ3JhZGxlL3dyYXBwZXIvRG93bmxvYWQuY2xhc3NVVAUAAQAAAABQSwECFAAUAAgICAAA
ACEArVD6lNkBAACyAgAALQAJAAAAAAAAAAAAAAA5VgAAb3JnL2dyYWRsZS93cmFwcGVyL0dyYWRs
ZVVzZXJIb21lTG9va3VwLmNsYXNzVVQFAAEAAAAAUEsBAhQAFAAICAgAAAAhAMdVAEMlFQAAyikA
ACoACQAAAAAAAAAAAAAAdlgAAG9yZy9ncmFkbGUvd3JhcHBlci9HcmFkbGVXcmFwcGVyTWFpbi5j
bGFzc1VUBQABAAAAAFBLAQIUABQACAgIAAAAIQBOkCHD5QsAAP8VAAAiAAkAAAAAAAAAAAAAAPxt
AABvcmcvZ3JhZGxlL3dyYXBwZXIvSW5zdGFsbCQxLmNsYXNzVVQFAAEAAAAAUEsBAhQAFAAICAgA
AAAhAESeOwJrAQAA5wEAAC0ACQAAAAAAAAAAAAAAOnoAAG9yZy9ncmFkbGUvd3JhcHBlci9JbnN0
YWxsJEluc3RhbGxDaGVjay5jbGFzc1VUBQABAAAAAFBLAQIUABQACAgIAAAAIQAxIoJL+Q4AAHgc
AAAgAAkAAAAAAAAAAAAAAAl8AABvcmcvZ3JhZGxlL3dyYXBwZXIvSW5zdGFsbC5jbGFzc1VUBQAB
AAAAAFBLAQIUABQACAgIAAAAIQDsCfwFPAIAAB4EAAAfAAkAAAAAAAAAAAAAAFmLAABvcmcvZ3Jh
ZGxlL3dyYXBwZXIvTG9nZ2VyLmNsYXNzVVQFAAEAAAAAUEsBAhQAFAAICAgAAAAhAOswW/wkAQAA
agEAACYACQAAAAAAAAAAAAAA640AAG9yZy9ncmFkbGUvd3JhcHBlci9QYXRoQXNzZW1ibGVyLmNs
YXNzVVQFAAEAAAAAUEsBAhQAFAAICAgAAAAhAF0m+m/2AwAA9gYAAC4ACQAAAAAAAAAAAAAAbI8A
AG9yZy9ncmFkbGUvd3JhcHBlci9Qcm9wZXJ0aWVzRmlsZUhhbmRsZXIuY2xhc3NVVAUAAQAAAABQ
SwECFAAUAAgICAAAACEAUsq4SO8CAABQBgAALQAJAAAAAAAAAAAAAADHkwAAb3JnL2dyYWRsZS93
cmFwcGVyL1dyYXBwZXJDb25maWd1cmF0aW9uLmNsYXNzVVQFAAEAAAAAUEsBAhQAFAAICAgAAAAh
AACHI+ZVBgAAxQwAACgACQAAAAAAAAAAAAAAGpcAAG9yZy9ncmFkbGUvd3JhcHBlci9XcmFwcGVy
RXhlY3V0b3IuY2xhc3NVVAUAAQAAAABQSwUGAAAAACEAIQAQDQAAzp0AAAAA
@@@END FILE

# C. függelék – Eljárásnevek (kódazonosító és felületi név)
A felületi nevek a tankönyv magyar kiadásának pszeudokód-fejléceiből származnak; a kód a bal oszlop azonosítóit használja.
| CLRS-azonosító | Magyar kiadás | § | CLRS-azonosító | Magyar kiadás | § |
| INSERTION-SORT | Beszúró-rendezés(A) | 2.1 | LEFT- / RIGHT-ROTATE | Balra-forgat(T, x) / Jobbra-forgat(T, y) | 13.2 |
| MERGE | Összefésül(A, p, q, r) | 2.3 | RB-INSERT | PF-fába-beszúr(T, z) | 13.3 |
| MERGE-SORT | Összefésülő-rendezés(A, p, r) | 2.3 | RB-INSERT-FIXUP | PF-fába-beszúr-javít(T, z) | 13.3 |
| MAX-HEAPIFY | Maximum-kupacol(A, i) | 6.2 | RB-DELETE / -FIXUP | PF-fából-töröl(T, z) / PF-fából-töröl-javít(T, x) | 13.4 |
| BUILD-MAX-HEAP | Maximum-kupacot-épít(A) | 6.3 | OS-SELECT | RM-kiválaszt(x, i) | 14.1 |
| HEAPSORT | Kupacrendezés(A) | 6.4 | OS-RANK | RM-rang(T, x) | 14.1 |
| HEAP-MAXIMUM | Kupac-maximuma(A) | 6.5 | INTERVAL-INSERT / -SEARCH | Intervallumot-beszúr(T, x) / Intervallumot-keres(T, i) | 14.3 |
| HEAP-EXTRACT-MAX | Kupacból-kivesz-maximum(A) | 6.5 | MATRIX-CHAIN-ORDER | Mátrix-szorzás-sorrend(p) | 15.2 |
| HEAP-INCREASE-KEY | Kupacban-kulcsot-növel(A, i, kulcs) | 6.5 | PRINT-OPTIMAL-PARENS | Optimális-zárójelezés-nyomtatása(s, i, j) | 15.2 |
| MAX-HEAP-INSERT | Maximum-kupacba-beszúr(A, kulcs) | 6.5 | MEMOIZED-MATRIX-CHAIN | Feljegyzéses-mátrix-lánc(p) | 15.3 |
| QUICKSORT | Gyorsrendezés(A, p, r) | 7.1 | LCS-LENGTH | LKR-hossz(X, Y) | 15.4 |
| PARTITION | Feloszt(A, p, r) | 7.1 | PRINT-LCS | LKR-nyomtat(b, X, i, j) | 15.4 |
| RANDOMIZED-PARTITION | Véletlen-feloszt(A, p, r) | 7.3 | RECURSIVE-ACTIVITY-SELECTOR | Rekurzív-eseménykiválasztó(s, f, i, n) | 16.1 |
| RANDOMIZED-QUICKSORT | Véletlen-gyorsrendezés(A, p, r) | 7.3 | GREEDY-ACTIVITY-SELECTOR | Mohó-eseménykiválasztó(s, f) | 16.1 |
| COUNTING-SORT | Leszámláló-rendezés(A, B, k) | 8.2 | HUFFMAN | Huffman(C) | 16.3 |
| RADIX-SORT | Számjegyes-rendezés(A, d) | 8.3 | DISK-READ / DISK-WRITE | Lemezről-olvas(x) / Lemezre-ír(x) | 18 |
| BUCKET-SORT | Edényrendezés(A) | 8.4 | B-TREE-SEARCH | B-fában-keres(x, k) | 18.2 |
| MINIMUM | Minimum(A) | 9.1 | B-TREE-SPLIT-CHILD | B-fa-vágás-gyerek(x, i, y) | 18.2 |
| RANDOMIZED-SELECT | Véletlen-kiválasztás(A, p, r, i) | 9.2 | B-TREE-INSERT | B-fába-beszúr(T, k) | 18.2 |
| SELECT | Kiválasztás | 9.3 | B-TREE-INSERT-NONFULL | Nem-telített-B-fába-beszúr(x, k) | 18.2 |
| STACK-EMPTY / PUSH / POP | Üres-verem(V) / Verembe(V, x) / Veremből(V) | 10.1 | B-TREE-DELETE | B-fából-töröl | 18.3 |
| ENQUEUE / DEQUEUE | Sorba(S, x) / Sorból(S) | 10.1 | EUCLID | Euklidesz(a, b) | 31.2 |
| LIST-SEARCH / -INSERT / -DELETE | Listában-keres / Listába-beszúr / Listából-töröl | 10.2 | EXTENDED-EUCLID | Bővített-Euklidesz(a, b) | 31.2 |
| ALLOCATE- / FREE-OBJECT | Objektumot-lefoglal / Objektumot-felszabadít | 10.3 | MODULAR-LINEAR-EQUATION-SOLVER | Lineáris-kongruencia-megoldó(a, b, n) | 31.4 |
| DIRECT-ADDRESS-SEARCH | Közvetlen-címzésű-keresés(T, k) | 11.1 | MODULAR-EXPONENTIATION | Moduláris-hatványozó(a, b, n) | 31.6 |
| CHAINED-HASH-INSERT | Láncolt-hasító-beszúrás(T, x) | 11.2 | PSEUDOPRIME / MILLER-RABIN | Álprím(n) / Miller–Rabin(n, s) | 31.8 |
| HASH-INSERT / HASH-SEARCH | Hasító-beszúrás(T, k) / Hasító-keresés(T, k) | 11.4 | NAIVE-STRING-MATCHER | Egyszerű-mintaillesztő(T, P) | 32.1 |
| INORDER-TREE-WALK | Inorder-fabejárás(x) | 12.1 | RABIN-KARP-MATCHER | Rabin–Karp-illesztő(T, P, d, q) | 32.2 |
| TREE-SEARCH | Fában-keres(x, k) | 12.2 | FINITE-AUTOMATON-MATCHER | Véges-automata-illesztő(T, δ, m) | 32.3 |
| TREE-MINIMUM / -MAXIMUM | Fában-minimum(x) / Fában-maximum(x) | 12.2 | KMP-MATCHER | KMP-illesztő(T, P) | 32.4 |
| TREE-SUCCESSOR | Fában-következő(x) | 12.2 | COMPUTE-PREFIX-FUNCTION | Prefix-függvény-számítás(P) | 32.4 |
| TREE-INSERT | Fába-beszúrás(T, z) | 12.3 | APPROX-VERTEX-COVER | Közelítő-lefedés(G) | 35.1 |
| TREE-DELETE | Fából-törlés(T, z) | 12.3 | GREEDY-SET-COVER | Mohó-halmazt-lefog(X, F) | 35.3 |
