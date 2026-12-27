package com.jainz.walksimulator.core;

/** The name a workout is saved under: what was typed, on one line. */
public final class Titles {
    public static final int LONGEST = 60;

    private Titles() {}

    /** As typed, without line breaks and other marks that don't show. Empty when nothing is left. */
    public static String of(String name) {
        String s = name == null ? "" : name
                .replaceAll("[\\u061C\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]", "")
                .replaceAll("[\\p{Cntrl}\\u0080-\\u009F\\u2028\\u2029\\s\\u00A0]+", " ").trim();
        if (s.codePointCount(0, s.length()) > LONGEST) {
            s = s.substring(0, s.offsetByCodePoints(0, LONGEST)).trim();
        }
        return s;
    }
}
