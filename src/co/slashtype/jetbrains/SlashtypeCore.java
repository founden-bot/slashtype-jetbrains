package co.slashtype.jetbrains;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Pure-Java core for Slashtype for JetBrains IDEs.
 * Zero IntelliJ SDK dependency so unit tests run directly on standard JDK 17+.
 */
public final class SlashtypeCore {
    public static final int FREE_LIMIT = 20;
    public static final String DEFAULT_BASE_URL = "https://slashtype.co";
    public static final String PAIR_URL = "https://slashtype.co/link?app=jetbrains";

    public static final class Snippet {
        public final String keyword;
        public final String name;
        public final String text;

        public Snippet(String keyword, String name, String text) {
            this.keyword = normalizeKeyword(keyword);
            this.name = name == null || name.isBlank() ? this.keyword : name.trim();
            this.text = text == null ? "" : text;
        }
    }

    public static final class TriggerMatch {
        public final String keyword;
        public final int startInLine;
        public final int endInLine;

        public TriggerMatch(String keyword, int startInLine, int endInLine) {
            this.keyword = keyword;
            this.startInLine = startInLine;
            this.endInLine = endInLine;
        }
    }

    public static final class ExpandContext {
        public final String filename;
        public final String selection;
        public final Supplier<String> clipboardSupplier;
        public final LocalDate date;
        public final LocalTime time;

        public ExpandContext(String filename, String selection, Supplier<String> clipboardSupplier, LocalDate date, LocalTime time) {
            this.filename = filename == null ? "" : filename;
            this.selection = selection == null ? "" : selection;
            this.clipboardSupplier = clipboardSupplier;
            this.date = date == null ? LocalDate.now() : date;
            this.time = time == null ? LocalTime.now() : time;
        }
    }

    private static final List<Snippet> STARTERS;

    static {
        List<Snippet> s = new ArrayList<>();
        s.add(new Snippet(
            "/pr",
            "Pull Request Summary",
            "## Summary\n- File: {filename}\n- Change: {selection}\n\n## Verification\n- [ ] Unit tests pass\n- [ ] Manually verified\n"
        ));
        s.add(new Snippet(
            "/review",
            "Code Review Note",
            "Reviewed {filename} ({date}):\n- Looks solid overall.\n- One small note: "
        ));
        s.add(new Snippet(
            "/bug",
            "Bug Report Template",
            "### Bug Report ({date})\n- **File:** {filename}\n- **Expected:** \n- **Actual:** \n- **Steps to reproduce:**\n  1. \n"
        ));
        s.add(new Snippet(
            "/adr",
            "Architecture Decision Record",
            "# ADR ({date})\n\n## Context\n\n## Decision\n\n## Consequences\n"
        ));
        STARTERS = Collections.unmodifiableList(s);
    }

    private SlashtypeCore() {}

    public static List<Snippet> starterSnippets() {
        return new ArrayList<>(STARTERS);
    }

    public static String normalizeKeyword(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return "";
        if (!trimmed.startsWith("/")) trimmed = "/" + trimmed;
        return trimmed.replaceAll("\\s+", "");
    }

    /**
     * Extracts a /keyword immediately before caretCol in lineText.
     * Safe inside URLs (https://example.com/pr) and file paths (src/review.ts):
     * requires the slash to be at column 0 or preceded by whitespace or opening punctuation.
     */
    public static TriggerMatch extractTriggerBeforeCaret(String lineText, int caretCol) {
        if (lineText == null || caretCol <= 0) return null;
        int end = Math.min(caretCol, lineText.length());
        int i = end - 1;
        while (i >= 0 && isKeywordChar(lineText.charAt(i))) {
            i--;
        }
        if (i < 0 || lineText.charAt(i) != '/') return null;
        int slashPos = i;
        if (end - slashPos < 2) return null; // bare "/"
        if (slashPos > 0) {
            char before = lineText.charAt(slashPos - 1);
            if (!isSafeBoundary(before)) return null;
        }
        String keyword = lineText.substring(slashPos, end);
        return new TriggerMatch(keyword, slashPos, end);
    }

    private static boolean isKeywordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '.';
    }

    private static boolean isSafeBoundary(char c) {
        return Character.isWhitespace(c) || c == '(' || c == '[' || c == '{' || c == '"' || c == '\'' || c == '`' || c == '>' || c == ':';
    }

    public static Snippet findByKeyword(List<Snippet> snippets, String keyword) {
        if (snippets == null || keyword == null) return null;
        String target = normalizeKeyword(keyword).toLowerCase(Locale.ROOT);
        for (Snippet s : snippets) {
            if (s.keyword.toLowerCase(Locale.ROOT).equals(target)) {
                return s;
            }
        }
        return null;
    }

    public static List<Snippet> filter(List<Snippet> snippets, String query) {
        if (snippets == null) return Collections.emptyList();
        if (query == null || query.isBlank()) return new ArrayList<>(snippets);
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Snippet> out = new ArrayList<>();
        for (Snippet s : snippets) {
            if (s.keyword.toLowerCase(Locale.ROOT).contains(q)
                || s.name.toLowerCase(Locale.ROOT).contains(q)
                || s.text.toLowerCase(Locale.ROOT).contains(q)) {
                out.add(s);
            }
        }
        return out;
    }

    public static final class ExpandedResult {
        public final String text;
        public final int cursorOffset;

        public ExpandedResult(String text, int cursorOffset) {
            this.text = text;
            this.cursorOffset = cursorOffset;
        }
    }

    /**
     * Normalizes Windows CRLF (\r\n) and bare CR (\r) to LF (\n), which IntelliJ's
     * DocumentImpl.insertString and replaceString require.
     */
    public static String normalizeLineEndings(String s) {
        if (s == null || s.isEmpty()) return "";
        if (s.indexOf('\r') < 0) return s;
        return s.replace("\r\n", "\n").replace('\r', '\n');
    }

    /**
     * Expands supported local placeholders, normalizes line endings to LF, and resolves {cursor}.
     * Privacy guarantee: clipboardSupplier is invoked ONLY if template contains "{clipboard}".
     */
    public static ExpandedResult expandWithCursor(String template, ExpandContext ctx) {
        if (template == null) return new ExpandedResult("", 0);
        String out = normalizeLineEndings(template);
        if (out.contains("{filename}")) {
            out = out.replace("{filename}", normalizeLineEndings(ctx.filename));
        }
        if (out.contains("{selection}")) {
            out = out.replace("{selection}", normalizeLineEndings(ctx.selection));
        }
        if (out.contains("{clipboard}")) {
            String clip = ctx.clipboardSupplier == null ? "" : normalizeLineEndings(safeString(ctx.clipboardSupplier.get()));
            out = out.replace("{clipboard}", clip);
        }
        if (out.contains("{date}")) {
            out = out.replace("{date}", ctx.date.format(DateTimeFormatter.ISO_LOCAL_DATE));
        }
        if (out.contains("{time}")) {
            out = out.replace("{time}", ctx.time.format(DateTimeFormatter.ofPattern("HH:mm")));
        }
        out = normalizeLineEndings(out);
        int cursorIdx = out.indexOf("{cursor}");
        if (cursorIdx >= 0) {
            String cleaned = out.replace("{cursor}", "");
            return new ExpandedResult(cleaned, Math.min(cursorIdx, cleaned.length()));
        }
        return new ExpandedResult(out, out.length());
    }

    /**
     * Expands supported local placeholders (stripping {cursor} and normalizing line endings to LF).
     */
    public static String expand(String template, ExpandContext ctx) {
        return expandWithCursor(template, ctx).text;
    }

    private static String safeString(String s) {
        return s == null ? "" : s;
    }

    // --- Minimal zero-dependency JSON serializer & parser for snippet arrays ---

    public static String toJsonArray(List<Snippet> snippets) {
        StringBuilder sb = new StringBuilder();
        sb.append("[\n");
        for (int i = 0; i < snippets.size(); i++) {
            Snippet s = snippets.get(i);
            sb.append("  {\"keyword\":\"").append(escapeJson(s.keyword))
              .append("\",\"name\":\"").append(escapeJson(s.name))
              .append("\",\"text\":\"").append(escapeJson(s.text)).append("\"}");
            if (i + 1 < snippets.size()) sb.append(",");
            sb.append("\n");
        }
        sb.append("]\n");
        return sb.toString();
    }

    public static String toCreateJson(Snippet s) {
        return "{\"keyword\":\"" + escapeJson(s.keyword)
            + "\",\"name\":\"" + escapeJson(s.name)
            + "\",\"text\":\"" + escapeJson(s.text) + "\"}";
    }

    public static String escapeJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    /**
     * Parses either a JSON array `[...]` or an envelope `{"snippets":[...]}` returned by /api/v1/snippets.
     */
    public static List<Snippet> parseSnippetsJson(String json) {
        List<Snippet> result = new ArrayList<>();
        if (json == null || json.isBlank()) return result;
        JsonParser p = new JsonParser(json);
        Object root = p.parseValue();
        List<?> arr = null;
        if (root instanceof List<?>) {
            arr = (List<?>) root;
        } else if (root instanceof java.util.Map<?, ?>) {
            Object nested = ((java.util.Map<?, ?>) root).get("snippets");
            if (nested instanceof List<?>) {
                arr = (List<?>) nested;
            }
        }
        if (arr == null) return result;
        for (Object item : arr) {
            if (!(item instanceof java.util.Map<?, ?>)) continue;
            java.util.Map<?, ?> map = (java.util.Map<?, ?>) item;
            String kw = asString(map.get("keyword"));
            if (kw.isEmpty()) kw = asString(map.get("shortcut"));
            String name = asString(map.get("name"));
            if (name.isEmpty()) name = asString(map.get("title"));
            String text = asString(map.get("text"));
            if (text.isEmpty()) text = asString(map.get("body"));
            if (!kw.isEmpty()) {
                result.add(new Snippet(kw, name, text));
            }
        }
        return result;
    }

    private static String asString(Object o) {
        return o instanceof String ? (String) o : "";
    }

    private static final class JsonParser {
        private final String src;
        private int pos = 0;

        JsonParser(String src) {
            this.src = src;
        }

        Object parseValue() {
            skipWs();
            if (pos >= src.length()) return null;
            char c = src.charAt(pos);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't' && src.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
            if (c == 'f' && src.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
            if (c == 'n' && src.startsWith("null", pos)) { pos += 4; return null; }
            return parseNumber();
        }

        private java.util.Map<String, Object> parseObject() {
            java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
            pos++; // {
            skipWs();
            if (pos < src.length() && src.charAt(pos) == '}') { pos++; return map; }
            while (pos < src.length()) {
                skipWs();
                if (pos >= src.length() || src.charAt(pos) != '"') break;
                String key = parseString();
                skipWs();
                if (pos < src.length() && src.charAt(pos) == ':') pos++;
                Object val = parseValue();
                map.put(key, val);
                skipWs();
                if (pos < src.length() && src.charAt(pos) == ',') { pos++; continue; }
                if (pos < src.length() && src.charAt(pos) == '}') { pos++; break; }
                break;
            }
            return map;
        }

        private List<Object> parseArray() {
            List<Object> list = new ArrayList<>();
            pos++; // [
            skipWs();
            if (pos < src.length() && src.charAt(pos) == ']') { pos++; return list; }
            while (pos < src.length()) {
                list.add(parseValue());
                skipWs();
                if (pos < src.length() && src.charAt(pos) == ',') { pos++; continue; }
                if (pos < src.length() && src.charAt(pos) == ']') { pos++; break; }
                break;
            }
            return list;
        }

        private String parseString() {
            pos++; // opening quote
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\' && pos < src.length()) {
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 <= src.length()) {
                                String hex = src.substring(pos, pos + 4);
                                try {
                                    sb.append((char) Integer.parseInt(hex, 16));
                                } catch (NumberFormatException ignored) {}
                                pos += 4;
                            }
                            break;
                        default: sb.append(esc); break;
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        private Object parseNumber() {
            int start = pos;
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') {
                    pos++;
                } else {
                    break;
                }
            }
            return src.substring(start, pos);
        }

        private void skipWs() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) pos++;
        }
    }
}
