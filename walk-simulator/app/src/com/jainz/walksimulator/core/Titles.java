package com.jainz.walksimulator.core;

/** The title a test is saved under. It always starts with "Test: ", whatever name is typed. */
public final class Titles {
    public static final String PREFIX = "Test: ";
    public static final String UNNAMED = "unnamed";
    public static final int LONGEST = 60;

    private Titles() {}

    /** One line of plain text: no line breaks, or marks that reorder text and could hide the prefix. */
    public static String clean(String name) {
        String s = name == null ? "" : name
                .replaceAll("[\\u061C\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]", "")
                .replaceAll("[\\p{Cntrl}\\u0080-\\u009F\\u2028\\u2029\\s\\u00A0]+", " ").trim();
        if (s.codePointCount(0, s.length()) > LONGEST) {
            s = s.substring(0, s.offsetByCodePoints(0, LONGEST)).trim();
        }
        return s.isEmpty() ? UNNAMED : s;
    }

    public static String of(String name) {
        return PREFIX + clean(name);
    }
}
