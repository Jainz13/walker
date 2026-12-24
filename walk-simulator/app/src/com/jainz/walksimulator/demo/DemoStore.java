package com.jainz.walksimulator.demo;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;

/** The demo log's own file. Nothing else in the app reads it, and it never leaves the app. */
final class DemoStore {
    private final SharedPreferences prefs;

    DemoStore(Context c) {
        prefs = c.getApplicationContext().getSharedPreferences("demo", Context.MODE_PRIVATE);
    }

    /** Newest first. */
    List<DemoRun> all() {
        List<DemoRun> l = new ArrayList<DemoRun>();
        try {
            JSONArray a = new JSONArray(prefs.getString("runs", "[]"));
            for (int i = 0; i < a.length(); i++) l.add(DemoRun.fromJson(a.getJSONObject(i)));
        } catch (JSONException e) {
            l.clear();
        }
        Collections.sort(l, new Comparator<DemoRun>() {
            @Override public int compare(DemoRun a, DemoRun b) {
                return Long.compare(b.start, a.start);
            }
        });
        return l;
    }

    DemoRun get(String id) {
        for (DemoRun d : all()) if (d.id.equals(id)) return d;
        return null;
    }

    void save(DemoRun d) {
        List<DemoRun> l = all();
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id.equals(d.id)) l.remove(i);
        l.add(d);
        put(l);
    }

    void delete(String id) {
        List<DemoRun> l = all();
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id.equals(id)) l.remove(i);
        put(l);
    }

    void put(List<DemoRun> l) {
        JSONArray a = new JSONArray();
        for (DemoRun d : l) a.put(d.toJson());
        prefs.edit().putString("runs", a.toString()).commit();
    }
}
