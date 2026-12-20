package env.dal;

import env.shared.exceptions.DataAccessException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * قارئ/كاتب JSON خفيف بدون مكتبات خارجية (نفس مبدأ Products).
 * object -> LinkedHashMap, array -> ArrayList, number -> Long/Double, string, boolean, null.
 */
public final class Json {
    private final String s;
    private int i;

    private Json(String s) { this.s = s; }

    public static Object parse(String text) {
        if (text == null) return null;
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        Json p = new Json(text);
        p.ws();
        Object v = p.value();
        p.ws();
        if (p.i != p.s.length()) throw p.err("بيانات زائدة بعد نهاية JSON");
        return v;
    }

    private Object value() {
        if (i >= s.length()) throw err("نهاية غير متوقعة");
        char c = s.charAt(i);
        switch (c) {
            case '{': return object();
            case '[': return array();
            case '"': return string();
            case 't': literal("true"); return Boolean.TRUE;
            case 'f': literal("false"); return Boolean.FALSE;
            case 'n': literal("null"); return null;
            default: return number();
        }
    }

    private Map<String, Object> object() {
        Map<String, Object> map = new LinkedHashMap<>();
        i++;
        ws();
        if (peek() == '}') { i++; return map; }
        while (true) {
            ws();
            String key = string();
            ws();
            expect(':');
            ws();
            map.put(key, value());
            ws();
            char c = next();
            if (c == ',') continue;
            if (c == '}') return map;
            throw err("متوقع ',' أو '}'");
        }
    }

    private List<Object> array() {
        List<Object> list = new ArrayList<>();
        i++;
        ws();
        if (peek() == ']') { i++; return list; }
        while (true) {
            ws();
            list.add(value());
            ws();
            char c = next();
            if (c == ',') continue;
            if (c == ']') return list;
            throw err("متوقع ',' أو ']'");
        }
    }

    private String string() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (true) {
            char c = next();
            if (c == '"') return sb.toString();
            if (c != '\\') { sb.append(c); continue; }
            char e = next();
            switch (e) {
                case '"': case '\\': case '/': sb.append(e); break;
                case 'b': sb.append('\b'); break;
                case 'f': sb.append('\f'); break;
                case 'n': sb.append('\n'); break;
                case 'r': sb.append('\r'); break;
                case 't': sb.append('\t'); break;
                case 'u':
                    if (i + 4 > s.length()) throw err("هروب unicode ناقص");
                    sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    i += 4;
                    break;
                default: throw err("هروب غير معروف \\" + e);
            }
        }
    }

    private Object number() {
        int start = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        String t = s.substring(start, i);
        if (t.isEmpty()) throw err("قيمة غير متوقعة");
        try {
            if (t.contains(".") || t.contains("e") || t.contains("E")) return Double.parseDouble(t);
            return Long.parseLong(t);
        } catch (NumberFormatException ex) {
            try { return Double.parseDouble(t); } catch (NumberFormatException ex2) { throw err("رقم غير صالح: " + t); }
        }
    }

    private void literal(String word) {
        if (!s.startsWith(word, i)) throw err("متوقع " + word);
        i += word.length();
    }

    private void ws() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }

    private char peek() {
        if (i >= s.length()) throw err("نهاية غير متوقعة");
        return s.charAt(i);
    }

    private char next() {
        if (i >= s.length()) throw err("نهاية غير متوقعة");
        return s.charAt(i++);
    }

    private void expect(char expected) {
        char c = next();
        if (c != expected) throw err("متوقع '" + expected + "' ولكن وجد '" + c + "'");
    }

    private DataAccessException err(String msg) {
        return new DataAccessException("JSON خطأ عند الموضع " + i + ": " + msg);
    }

    public static String write(Object value) {
        StringBuilder sb = new StringBuilder();
        writeVal(sb, value, 0);
        return sb.toString();
    }

    private static void writeVal(StringBuilder sb, Object v, int indent) {
        if (v == null) { sb.append("null"); return; }
        if (v instanceof String str) { writeStr(sb, str); return; }
        if (v instanceof Boolean || v instanceof Integer || v instanceof Long || v instanceof Double || v instanceof BigDecimal) {
            sb.append(v);
            return;
        }
        if (v instanceof Map<?, ?> map) {
            if (map.isEmpty()) { sb.append("{}"); return; }
            sb.append("{\n");
            int idx = 0, size = map.size();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                pad(sb, indent + 2);
                writeStr(sb, String.valueOf(e.getKey()));
                sb.append(": ");
                writeVal(sb, e.getValue(), indent + 2);
                if (++idx < size) sb.append(',');
                sb.append('\n');
            }
            pad(sb, indent);
            sb.append('}');
            return;
        }
        if (v instanceof Collection<?> col) {
            if (col.isEmpty()) { sb.append("[]"); return; }
            sb.append("[\n");
            int idx = 0, size = col.size();
            for (Object item : col) {
                pad(sb, indent + 2);
                writeVal(sb, item, indent + 2);
                if (++idx < size) sb.append(',');
                sb.append('\n');
            }
            pad(sb, indent);
            sb.append(']');
            return;
        }
        writeStr(sb, String.valueOf(v));
    }

    private static void writeStr(StringBuilder sb, String str) {
        sb.append('"');
        for (int k = 0; k < str.length(); k++) {
            char c = str.charAt(k);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
    }

    private static void pad(StringBuilder sb, int n) {
        for (int k = 0; k < n; k++) sb.append(' ');
    }

    public static String str(Map<String, Object> m, String k, String def) {
        Object v = m.get(k);
        return v == null ? def : String.valueOf(v);
    }

    public static int integer(Map<String, Object> m, String k, int def) {
        Object v = m.get(k);
        if (v instanceof Number n) return n.intValue();
        if (v instanceof String s && !s.isBlank()) {
            try { return Integer.parseInt(s.trim()); } catch (NumberFormatException ignored) { }
        }
        return def;
    }

    public static boolean bool(Map<String, Object> m, String k, boolean def) {
        Object v = m.get(k);
        if (v instanceof Boolean b) return b;
        if (v instanceof String s) return "true".equalsIgnoreCase(s.trim()) || "1".equals(s.trim());
        return def;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> map(Object v) {
        return v instanceof Map<?, ?> ? (Map<String, Object>) v : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public static List<Object> list(Object v) {
        return v instanceof List<?> ? (List<Object>) v : new ArrayList<>();
    }
}
