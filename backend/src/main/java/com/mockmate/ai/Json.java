package com.mockmate.ai;

import java.util.Map;

import org.springframework.boot.json.JsonParserFactory;

/** Small JSON helpers that avoid touching the Jackson classes directly. */
public final class Json {
    private Json() {}

    /** The text as a JSON string literal, with the quotes. Escapes quotes, backslashes and control characters. */
    public static String quote(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    /**
     * Finds the JSON object in a model reply. Models often add a code fence or a sentence around it,
     * so we take everything from the first { to the last }.
     */
    public static Map<String, Object> parseModelObject(String text) {
        if (text == null || text.isBlank()) {
            throw new AiOutputException("The reply was empty.");
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new AiOutputException("The reply did not contain a JSON object.");
        }
        try {
            return JsonParserFactory.getJsonParser().parseMap(text.substring(start, end + 1));
        } catch (RuntimeException e) {
            throw new AiOutputException("The reply was not valid JSON.");
        }
    }
}