package com.eservices.util;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lightweight zero-dependency JSON parser and serializer for REST endpoints.
 */
public class JsonUtil {
    public static String escape(String value) {
        if (value == null) return "";
        StringBuilder sb = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    public static String toJson(Object obj) {
        if (obj == null) return "null";
        if (obj instanceof Number || obj instanceof Boolean) return obj.toString();
        if (obj instanceof Enum<?>) return "\"" + escape(obj.toString()) + "\"";
        if (obj instanceof String s) return "\"" + escape(s) + "\"";
        if (obj instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append('"').append(escape(String.valueOf(entry.getKey()))).append("\":");
                sb.append(toJson(entry.getValue()));
            }
            sb.append('}');
            return sb.toString();
        }
        if (obj instanceof Collection<?> col) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Object item : col) {
                if (!first) sb.append(',');
                first = false;
                sb.append(toJson(item));
            }
            sb.append(']');
            return sb.toString();
        }
        return "\"" + escape(obj.toString()) + "\"";
    }

    /**
     * Parses a flat JSON object body (string, number, boolean, null values) into a Map.
     */
    public static Map<String, String> parseObject(String json) {
        Map<String, String> map = new LinkedHashMap<>();
        if (json == null) return map;
        String s = json.trim();
        if (!s.startsWith("{") || !s.endsWith("}")) return map;

        int i = 1;
        int n = s.length() - 1;
        while (i < n) {
            while (i < n && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == ',')) i++;
            if (i >= n) break;
            if (s.charAt(i) != '"') break;
            int[] next = new int[1];
            String key = readString(s, i, next);
            i = next[0];
            while (i < n && Character.isWhitespace(s.charAt(i))) i++;
            if (i >= n || s.charAt(i) != ':') break;
            i++;
            while (i < n && Character.isWhitespace(s.charAt(i))) i++;
            if (i >= n) break;

            String val;
            if (s.charAt(i) == '"') {
                val = readString(s, i, next);
                i = next[0];
            } else {
                int start = i;
                while (i < n && s.charAt(i) != ',' && s.charAt(i) != '}') i++;
                val = s.substring(start, i).trim();
                if ("null".equals(val)) val = null;
            }
            map.put(key, val);
        }
        return map;
    }

    private static String readString(String s, int startQuote, int[] nextIndex) {
        StringBuilder sb = new StringBuilder();
        int i = startQuote + 1;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char esc = s.charAt(i + 1);
                switch (esc) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    default -> sb.append(esc);
                }
                i += 2;
            } else if (c == '"') {
                nextIndex[0] = i + 1;
                return sb.toString();
            } else {
                sb.append(c);
                i++;
            }
        }
        nextIndex[0] = i;
        return sb.toString();
    }
}
