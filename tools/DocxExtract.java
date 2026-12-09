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
