package com.jainz.walksimulator;

import android.content.Context;
import android.content.SharedPreferences;
import com.jainz.walksimulator.core.Gear;
import com.jainz.walksimulator.core.Preset;
import com.jainz.walksimulator.core.TypedRun;
import com.jainz.walksimulator.core.Written;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Saved tests and the list of what was written, kept only on this phone. */
final class Store {
    private final SharedPreferences prefs;

    Store(Context c) {
        prefs = c.getApplicationContext().getSharedPreferences("store", Context.MODE_PRIVATE);
    }

    List<Preset> presets() {
        String raw = prefs.getString("presets", null);
        if (raw == null) return Preset.defaults();
        List<Preset> l = new ArrayList<Preset>();
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) l.add(Preset.fromJson(a.getJSONObject(i)));
        } catch (JSONException e) {
            return Preset.defaults();
        }
        return l;
    }

    Preset preset(String id) {
        for (Preset p : presets()) if (p.id.equals(id)) return p;
        return null;
    }

    void savePreset(Preset p) {
        List<Preset> l = presets();
        boolean found = false;
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).id.equals(p.id)) {
                l.set(i, p);
                found = true;
            }
        }
        if (!found) l.add(p);
        putPresets(l);
    }

    void deletePreset(String id) {
        List<Preset> l = presets();
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id.equals(id)) l.remove(i);
        putPresets(l);
    }

    /** The device new tests are written as coming from. */
    Gear gear() {
        String raw = prefs.getString("gear", null);
        if (raw == null) return Gear.FIRST;
        try {
            return Gear.fromJson(new JSONObject(raw));
        } catch (JSONException e) {
            return Gear.FIRST;
        }
    }

    void putGear(Gear g) {
        prefs.edit().putString("gear", g.toJson().toString()).commit();
    }

    private void putPresets(List<Preset> l) {
        JSONArray a = new JSONArray();
        for (Preset p : l) a.put(p.toJson());
        prefs.edit().putString("presets", a.toString()).commit();
    }

    /** Newest first. */
    synchronized List<Written> written() {
        List<Written> l = new ArrayList<Written>();
        try {
            JSONArray a = new JSONArray(prefs.getString("written", "[]"));
            for (int i = 0; i < a.length(); i++) l.add(Written.fromJson(a.getJSONObject(i)));
        } catch (JSONException e) {
            // An unreadable list must not stop new tests; "Remove all" still works without it.
        }
        return l;
    }

    Written written(String id) {
        for (Written w : written()) if (w.id.equals(id)) return w;
        return null;
    }

    synchronized void saveWritten(Written w) {
        List<Written> l = written();
        boolean found = false;
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).id.equals(w.id)) {
                l.set(i, w);
                found = true;
            }
        }
        if (!found) l.add(0, w);
        putWritten(l);
    }

    synchronized void forgetWritten(String id) {
        List<Written> l = written();
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id.equals(id)) l.remove(i);
        putWritten(l);
    }

    synchronized void markAllRemoved() {
        List<Written> l = written();
        for (int i = l.size() - 1; i >= 0; i--) {
            // A set can be long and is easy to write again, so it doesn't stay on the list.
            if (l.get(i).set.isEmpty()) l.get(i).status = Written.REMOVED;
            else l.remove(i);
        }
        putWritten(l);
    }

    synchronized void saveWritten(List<Written> several) {
        List<Written> l = written();
        l.addAll(0, several);
        putWritten(l);
    }

    // ---- The list being typed ----

    /** Newest first. */
    List<TypedRun> typed() {
        List<TypedRun> l = new ArrayList<TypedRun>();
        try {
            JSONArray a = new JSONArray(prefs.getString("typed", "[]"));
            for (int i = 0; i < a.length(); i++) l.add(TypedRun.fromJson(a.getJSONObject(i)));
        } catch (JSONException e) {
            l.clear();
        }
        Collections.sort(l, new Comparator<TypedRun>() {
            @Override public int compare(TypedRun a, TypedRun b) {
                return Long.compare(b.start, a.start);
            }
        });
        return l;
    }

    void putTyped(List<TypedRun> l) {
        JSONArray a = new JSONArray();
        for (TypedRun d : l) a.put(d.toJson());
        prefs.edit().putString("typed", a.toString()).commit();
    }

    void saveTyped(TypedRun d) {
        deleteTyped(d.id);
        List<TypedRun> l = typed();
        l.add(d);
        putTyped(l);
    }

    void deleteTyped(String id) {
        List<TypedRun> l = typed();
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id.equals(id)) l.remove(i);
        putTyped(l);
    }

    private void putWritten(List<Written> l) {
        JSONArray a = new JSONArray();
        for (Written w : l) a.put(w.toJson());
        prefs.edit().putString("written", a.toString()).commit();
    }
}
