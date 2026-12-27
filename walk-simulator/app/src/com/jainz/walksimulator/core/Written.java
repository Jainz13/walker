package com.jainz.walksimulator.core;

import org.json.JSONException;
import org.json.JSONObject;

/** A test that was written: its settings at the time, when, and how much went in. */
public final class Written {
    public static final String LIVE = "live";
    public static final String DONE = "done";
    public static final String STOPPED = "stopped";
    public static final String FAILED = "failed";
    public static final String REMOVED = "removed";

    public String id;
    public Preset preset;
    public long start; // epoch second
    public int minutesWritten;
    public boolean sessionWritten;
    public String status = DONE;
    /** The workout title it was saved under, for showing here. */
    public String title = "";
    /** The set it was written with, or empty for a test of its own. */
    public String set = "";
    /** Goes up with each change, so Health Connect takes the newer entries over the older. */
    public int version;
    /** The most minutes any version of it had, so removing it never leaves some behind. */
    public int longest;

    /** Versions before 1.5 saved workouts as "Test: " or "Simulated: " and the name. */
    public boolean hasOldTitle() {
        return sessionWritten && !title.equals(Titles.of(preset.name));
    }

    public long end() {
        return start + Math.min(minutesWritten * 60L, preset.totalSeconds());
    }

    public JSONObject toJson() {
        try {
            return new JSONObject().put("id", id).put("preset", preset.toJson()).put("start", start)
                    .put("minutesWritten", minutesWritten).put("sessionWritten", sessionWritten)
                    .put("status", status).put("title", title).put("set", set)
                    .put("version", version).put("longest", longest);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Written fromJson(JSONObject o) throws JSONException {
        Written w = new Written();
        w.id = o.getString("id");
        w.preset = Preset.fromJson(o.getJSONObject("preset"));
        w.start = o.getLong("start");
        w.minutesWritten = o.getInt("minutesWritten");
        w.sessionWritten = o.optBoolean("sessionWritten");
        w.status = o.getString("status");
        // Versions 1.0 and 1.1 saved this title and didn't note it.
        w.set = o.optString("set");
        w.title = o.optString("title", "Simulated: " + w.preset.name);
        w.version = o.optInt("version");
        w.longest = o.optInt("longest");
        return w;
    }
}
