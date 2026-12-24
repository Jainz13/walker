package com.jainz.walksimulator;

import android.health.connect.datatypes.Device;
import android.health.connect.datatypes.DistanceRecord;
import android.health.connect.datatypes.ExerciseSessionRecord;
import android.health.connect.datatypes.ExerciseSessionType;
import android.health.connect.datatypes.HeartRateRecord;
import android.health.connect.datatypes.IntervalRecord;
import android.health.connect.datatypes.Metadata;
import android.health.connect.datatypes.Record;
import android.health.connect.datatypes.StepsRecord;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One record as Health Connect holds it, with where it came from. */
final class Entry {
    // The same order as Health.READ_PERMISSIONS.
    static final int STEPS = 0;
    static final int HEART = 1;
    static final int DISTANCE = 2;
    static final int EXERCISE = 3;

    int kind;
    long start;
    long end;
    String source;
    String method;
    String device;
    long steps;
    double metres;
    /** Heart rate readings inside the chosen time. */
    int readings;
    long bpmSum;
    int bpmMin = Integer.MAX_VALUE;
    int bpmMax;
    String exercise = "";

    /** Returns null when the record lies outside from..to. */
    static Entry of(Record r, long from, long to) {
        IntervalRecord i = (IntervalRecord) r;
        Entry e = new Entry();
        e.start = i.getStartTime().getEpochSecond();
        e.end = i.getEndTime().getEpochSecond();
        if (e.end < from || e.start > to) return null;
        Metadata m = r.getMetadata();
        e.source = m.getDataOrigin().getPackageName();
        if (e.source == null) e.source = "";
        e.method = method(m.getRecordingMethod());
        e.device = device(m.getDevice());
        if (r instanceof StepsRecord) {
            e.kind = STEPS;
            e.steps = ((StepsRecord) r).getCount();
        } else if (r instanceof HeartRateRecord) {
            e.kind = HEART;
            for (HeartRateRecord.HeartRateSample s : ((HeartRateRecord) r).getSamples()) {
                long at = s.getTime().getEpochSecond();
                if (at < from || at > to) continue;
                int bpm = (int) s.getBeatsPerMinute();
                e.readings++;
                e.bpmSum += bpm;
                e.bpmMin = Math.min(e.bpmMin, bpm);
                e.bpmMax = Math.max(e.bpmMax, bpm);
            }
            if (e.readings == 0) return null;
        } else if (r instanceof DistanceRecord) {
            e.kind = DISTANCE;
            e.metres = ((DistanceRecord) r).getDistance().getInMeters();
        } else {
            ExerciseSessionRecord x = (ExerciseSessionRecord) r;
            e.kind = EXERCISE;
            e.exercise = exercise(x.getExerciseType());
            if (x.getTitle() != null && x.getTitle().length() > 0) e.exercise += ", \"" + x.getTitle() + "\"";
        }
        return e;
    }

    static String method(int m) {
        switch (m) {
            case Metadata.RECORDING_METHOD_ACTIVELY_RECORDED: return "Actively recorded";
            case Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED: return "Automatically recorded";
            case Metadata.RECORDING_METHOD_MANUAL_ENTRY: return "Manual entry";
            default: return "Recording method not given";
        }
    }

    static String device(Device d) {
        if (d == null) return "no device given";
        String type;
        switch (d.getType()) {
            case Device.DEVICE_TYPE_WATCH: type = "watch"; break;
            case Device.DEVICE_TYPE_PHONE: type = "phone"; break;
            case Device.DEVICE_TYPE_SCALE: type = "scale"; break;
            case Device.DEVICE_TYPE_RING: type = "ring"; break;
            case Device.DEVICE_TYPE_HEAD_MOUNTED: type = "headset"; break;
            case Device.DEVICE_TYPE_FITNESS_BAND: type = "fitness band"; break;
            case Device.DEVICE_TYPE_CHEST_STRAP: type = "chest strap"; break;
            case Device.DEVICE_TYPE_SMART_DISPLAY: type = "smart display"; break;
            default: type = "";
        }
        String name = ((d.getManufacturer() == null ? "" : d.getManufacturer()) + " "
                + (d.getModel() == null ? "" : d.getModel())).trim();
        if (name.isEmpty()) return type.isEmpty() ? "no device given" : type;
        return type.isEmpty() ? name + ", device type not given" : name + ", " + type;
    }

    /** "running" for EXERCISE_SESSION_TYPE_RUNNING, and so on for every type Android knows. */
    static String exercise(int type) {
        String prefix = "EXERCISE_SESSION_TYPE_";
        for (Field f : ExerciseSessionType.class.getFields()) {
            try {
                if (f.getType() == int.class && f.getName().startsWith(prefix) && f.getInt(null) == type) {
                    String s = f.getName().substring(prefix.length()).replace('_', ' ')
                            .toLowerCase(Locale.ROOT);
                    return Character.toUpperCase(s.charAt(0)) + s.substring(1);
                }
            } catch (IllegalAccessException e) {
                break;
            }
        }
        return "Workout type " + type;
    }

    /** Entries of one kind split by app, recording method and device, in the order they came. */
    static List<List<Entry>> groups(List<Entry> all) {
        Map<String, List<Entry>> m = new LinkedHashMap<String, List<Entry>>();
        for (Entry e : all) {
            String key = e.source + "\n" + e.method + "\n" + e.device;
            List<Entry> l = m.get(key);
            if (l == null) {
                l = new ArrayList<Entry>();
                m.put(key, l);
            }
            l.add(e);
        }
        return new ArrayList<List<Entry>>(m.values());
    }

    /** What a group adds up to. Entries that only partly overlap the time count in full. */
    static String sum(List<Entry> l) {
        long steps = 0, bpm = 0;
        double metres = 0;
        int readings = 0, lo = Integer.MAX_VALUE, hi = 0;
        for (Entry e : l) {
            steps += e.steps;
            metres += e.metres;
            bpm += e.bpmSum;
            readings += e.readings;
            lo = Math.min(lo, e.bpmMin);
            hi = Math.max(hi, e.bpmMax);
        }
        String in = l.size() == 1 ? " in 1 entry" : " in " + Ui.count(l.size()) + " entries";
        switch (l.get(0).kind) {
            case STEPS: return Ui.count(steps) + " steps" + in;
            case HEART: return String.format(Locale.getDefault(),
                    "%,d readings, %d to %d, average %.1f bpm", readings, lo, hi, (double) bpm / readings);
            case DISTANCE: return Ui.km(metres) + in;
            default: return l.size() == 1 ? "1 workout" : Ui.count(l.size()) + " workouts";
        }
    }

    /** The value of this one entry. */
    String value() {
        switch (kind) {
            case STEPS: return Ui.count(steps) + " steps";
            case HEART: return readings == 1 ? bpmMax + " bpm"
                    : bpmMin + " to " + bpmMax + " bpm, " + Ui.count(readings) + " readings";
            case DISTANCE: return String.format(Locale.getDefault(), "%.1f m", metres);
            default: return exercise;
        }
    }
}
