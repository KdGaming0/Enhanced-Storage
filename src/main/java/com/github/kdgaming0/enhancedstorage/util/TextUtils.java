package com.github.kdgaming0.enhancedstorage.util;

import net.minecraft.network.chat.Component;

public final class TextUtils {

    private TextUtils() {
    }

    /**
     * Converts a Text component into raw plain text, with formatting codes stripped.
     */
    public static String stripText(Component component) {
        if (component == null) return "";
        return stripString(component.getString());
    }

    /**
     * Strips formatting codes, lowercases, and collapses whitespace in a single pass.
     */
    public static String stripString(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        int len = raw.length();

        // Fast path: already clean (no '§', no uppercase, no leading/trailing/repeated/non-space whitespace).
        boolean clean = true;
        boolean prevSpace = true;
        for (int i = 0; i < len; i++) {
            char c = raw.charAt(i);
            if (c == '§' || (c >= 'A' && c <= 'Z') || c > 127) {
                clean = false;
                break;
            }
            if (c <= ' ') {
                if (c != ' ' || prevSpace || i == len - 1) {
                    clean = false;
                    break;
                }
                prevSpace = true;
            } else {
                prevSpace = false;
            }
        }
        if (clean) return raw;

        char[] out = new char[len];
        int pos = 0;
        boolean needSpace = false;
        for (int i = 0; i < len; i++) {
            char c = raw.charAt(i);
            if (c == '§' && i + 1 < len && isFormatCode(raw.charAt(i + 1))) {
                i++;
                continue;
            }
            if (c <= ' ' ? Character.isWhitespace(c) : Character.isWhitespace(c)) {
                if (pos > 0) needSpace = true;
                continue;
            }
            if (needSpace) {
                out[pos++] = ' ';
                needSpace = false;
            }
            if (c >= 'A' && c <= 'Z') {
                out[pos++] = (char) (c + 32);
            } else if (c > 127) {
                out[pos++] = Character.toLowerCase(c);
            } else {
                out[pos++] = c;
            }
        }
        return pos == 0 ? "" : new String(out, 0, pos);
    }

    /**
     * Turns "&c"-style colour and format codes in a user-typed page or section name into "§" codes for drawing.
     * Names are stored as typed, since the text box doesn't accept "§". An "&" not followed by a code stays as is.
     */
    public static String colorCodes(String name) {
        if (name == null) return null;
        int first = name.indexOf('&');
        if (first < 0) return name;
        int len = name.length();
        char[] out = null;
        for (int i = first; i < len - 1; i++) {
            if (name.charAt(i) == '&' && isFormatCode(name.charAt(i + 1))) {
                if (out == null) out = name.toCharArray();
                out[i] = '§';
                i++;
            }
        }
        return out == null ? name : new String(out);
    }

    /**
     * Collapses repeated whitespace and trims leading/trailing spaces in a single pass.
     */
    public static String normalizeWhitespace(String input) {
        if (input == null || input.isEmpty()) return "";
        int len = input.length();
        boolean clean = true;
        boolean prevSpace = true;
        for (int i = 0; i < len; i++) {
            char c = input.charAt(i);
            if (Character.isWhitespace(c)) {
                if (c != ' ' || prevSpace || i == len - 1) {
                    clean = false;
                    break;
                }
                prevSpace = true;
            } else {
                prevSpace = false;
            }
        }
        if (clean) return input;

        char[] out = new char[len];
        int pos = 0;
        boolean needSpace = false;
        for (int i = 0; i < len; i++) {
            char c = input.charAt(i);
            if (Character.isWhitespace(c)) {
                if (pos > 0) needSpace = true;
            } else {
                if (needSpace) {
                    out[pos++] = ' ';
                    needSpace = false;
                }
                out[pos++] = c;
            }
        }
        return pos == 0 ? "" : new String(out, 0, pos);
    }

    private static boolean isFormatCode(char c) {
        return (c >= '0' && c <= '9')
                || (c >= 'a' && c <= 'f')
                || (c >= 'A' && c <= 'F')
                || (c >= 'k' && c <= 'o')
                || (c >= 'K' && c <= 'O')
                || c == 'r' || c == 'R';
    }
}