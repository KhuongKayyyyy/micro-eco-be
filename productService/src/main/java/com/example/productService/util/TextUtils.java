package com.example.productService.util;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Text helpers for accent-insensitive matching (Vietnamese diacritics).
 */
public final class TextUtils {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final String[] ACCENT_CLASSES = buildAccentClasses();

    private TextUtils() {
    }

    /** Lower-cases, trims and removes diacritics ("\u0110i\u1ec7n" becomes "dien"). */
    public static String stripAccents(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(text.trim(), Normalizer.Form.NFD);
        return MARKS.matcher(decomposed).replaceAll("")
                .replace('\u0111', 'd')
                .replace('\u0110', 'd')
                .toLowerCase();
    }

    /**
     * Builds a regex fragment matching {@code keyword} contained in a string, ignoring case and diacritics.
     * Every letter becomes a character class of its accented variants; all other characters are escaped,
     * so user input can never inject regex syntax. Use it with the "i" option.
     */
    public static String toAccentInsensitiveRegex(String keyword) {
        String base = stripAccents(keyword);
        StringBuilder regex = new StringBuilder();
        for (int i = 0; i < base.length(); i++) {
            char c = base.charAt(i);
            if (c >= 'a' && c <= 'z') {
                regex.append(ACCENT_CLASSES[c - 'a']);
            } else if (Character.isLetterOrDigit(c)) {
                regex.append(c);
            } else if (Character.isWhitespace(c)) {
                regex.append("\\s+");
            } else {
                regex.append('\\').append(c);
            }
        }
        return regex.toString();
    }

    private static String[] buildAccentClasses() {
        StringBuilder[] builders = new StringBuilder[26];
        for (int i = 0; i < 26; i++) {
            builders[i] = new StringBuilder("[").append((char) ('a' + i)).append((char) ('A' + i));
        }
        for (int cp = 0xC0; cp <= 0x1EF9; cp++) {
            if (!Character.isLetter(cp)) {
                continue;
            }
            String stripped = stripAccents(new String(Character.toChars(cp)));
            if (stripped.length() == 1 && stripped.charAt(0) >= 'a' && stripped.charAt(0) <= 'z') {
                builders[stripped.charAt(0) - 'a'].append((char) cp);
            }
        }
        String[] result = new String[26];
        for (int i = 0; i < 26; i++) {
            result[i] = builders[i].append(']').toString();
        }
        return result;
    }
}
