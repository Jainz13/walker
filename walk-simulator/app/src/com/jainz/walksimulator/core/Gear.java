package com.jainz.walksimulator.core;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * The watch, phone or other device a test stands in for. It is named in every entry, and it
 * decides what is written: a phone counts steps and nothing else, a chest strap only reads the
 * heart.
 */
public final class Gear {
    public static final String WATCH = "watch";
    public static final String BAND = "band";
    public static final String RING = "ring";
    public static final String STRAP = "strap";
    public static final String PHONE = "phone";
    public static final String[] KINDS = {WATCH, BAND, RING, STRAP, PHONE};
    public static final String[] KIND_NAMES = {"Watch", "Fitness band", "Ring", "Chest strap", "Phone"};
    /** Longest brand or model that can be typed. */
    public static final int LONGEST = 40;

    /** No device named, and everything written. */
    public static final Gear NONE = new Gear("", "", "");
    /** What the app starts with. */
    public static final Gear FIRST = new Gear(WATCH, "Garmin", "Forerunner 265");

    /** One of KINDS, or empty for no device. */
    public final String kind;
    public final String maker;
    public final String model;

    public Gear(String kind, String maker, String model) {
        this.kind = kind;
        this.maker = maker.trim();
        this.model = model.trim();
    }

    // ---- What it sends ----

    public boolean steps() {
        return !kind.equals(STRAP);
    }

    public boolean distance() {
        return !kind.equals(STRAP) && !kind.equals(PHONE);
    }

    public boolean heart() {
        return !kind.equals(PHONE);
    }

    public boolean workout() {
        return !kind.equals(PHONE);
    }

    // ---- Words ----

    public String kindName() {
        for (int i = 0; i < KINDS.length; i++) if (KINDS[i].equals(kind)) return KIND_NAMES[i];
        return "No device";
    }

    /** "Garmin Forerunner 265", or what it is when it has no name. */
    public String name() {
        String s = (maker + " " + model).trim();
        if (!s.isEmpty()) return s;
        return kind.isEmpty() ? "No device" : kindName() + ", no brand or model";
    }

    /** What it is, and what is left out when it can't measure everything. */
    public String about() {
        if (kind.equals(PHONE)) return "Phone, writes steps only";
        if (kind.equals(STRAP)) return "Chest strap, writes heart rate and the workout";
        return kindName();
    }

    // ---- The picker's list ----

    public static final String[] GROUPS = {"Garmin", "Phone", "Samsung", "Others"};

    /** The devices of a group. This phone itself is added by the screen, which knows its name. */
    public static Gear[] group(int i) {
        switch (i) {
            case 0: return new Gear[] {
                FIRST,
                new Gear(WATCH, "Garmin", "Forerunner 170"),
                new Gear(WATCH, "Garmin", "Forerunner 570"),
                new Gear(WATCH, "Garmin", "Forerunner 970"),
                new Gear(WATCH, "Garmin", "Fenix 8"),
                new Gear(WATCH, "Garmin", "Fenix 9"),
                new Gear(WATCH, "Garmin", "Venu 4"),
                new Gear(WATCH, "Garmin", "Vivoactive 6"),
                new Gear(WATCH, "Garmin", "Instinct 3"),
                new Gear(BAND, "Garmin", "Vivosmart 5"),
                new Gear(STRAP, "Garmin", "HRM 600"),
                // In published samples, Garmin Connect's entries leave brand and model empty.
                new Gear(WATCH, "", ""),
            };
            case 1: return new Gear[] {new Gear(PHONE, "Google", "Pixel 9 Pro")};
            case 2: return new Gear[] {
                new Gear(WATCH, "Samsung", "Galaxy Watch 8"),
                new Gear(WATCH, "Samsung", "Galaxy Watch Ultra"),
                new Gear(BAND, "Samsung", "Galaxy Fit 3"),
                new Gear(RING, "Samsung", "Galaxy Ring"),
            };
            default: return new Gear[] {
                new Gear(WATCH, "Google", "Pixel Watch 4"),
                new Gear(BAND, "Fitbit", "Charge 6"),
                new Gear(BAND, "Xiaomi", "Smart Band 10"),
                new Gear(RING, "Oura", "Ring 4"),
                new Gear(STRAP, "Polar", "H10"),
                NONE,
            };
        }
    }

    // ---- Saving ----

    public JSONObject toJson() {
        try {
            return new JSONObject().put("kind", kind).put("maker", maker).put("model", model);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nothing saved, as in tests from before 1.5, means no device. */
    public static Gear fromJson(JSONObject o) {
        if (o == null) return NONE;
        String kind = o.optString("kind");
        for (String k : KINDS) {
            if (k.equals(kind)) return new Gear(k, o.optString("maker"), o.optString("model"));
        }
        return NONE;
    }

    @Override public boolean equals(Object x) {
        if (!(x instanceof Gear)) return false;
        Gear g = (Gear) x;
        return g.kind.equals(kind) && g.maker.equals(maker) && g.model.equals(model);
    }

    @Override public int hashCode() {
        return (kind + "\n" + maker + "\n" + model).hashCode();
    }
}
