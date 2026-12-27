package com.jainz.walksimulator;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.health.connect.datatypes.Record;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import com.jainz.walksimulator.core.Plan;
import com.jainz.walksimulator.core.Preset;
import com.jainz.walksimulator.core.Written;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Runs a test in real time: each minute is written once that minute has passed. */
public class LiveService extends Service {
    static final String START = "start";
    static final String STOP = "stop";
    private static final String CHANNEL = "live";
    private static final int NOTE = 1;

    /** Id of the test running now, or null. Lives as long as the process does. */
    static String running;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            step();
        }
    };
    private PowerManager.WakeLock wake;
    private Health health;
    private Store store;
    Written test;
    private Plan plan;
    /** When the test began on the phone's running clock, which a time change can't move. */
    private long begunAt;
    private boolean writing;
    private boolean stopping;

    @Override public IBinder onBind(Intent i) {
        return null;
    }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        if (i != null && STOP.equals(i.getAction())) {
            if (test == null) {
                stopSelf();
            } else {
                stopping = true;
                if (!writing) finish(Written.STOPPED);
            }
            return START_NOT_STICKY;
        }
        if (test != null || i == null) return START_NOT_STICKY;
        store = new Store(this);
        health = BaseActivity.override != null ? BaseActivity.override : new Health(this);
        Preset p = fromJson(i.getStringExtra("preset"));
        // Android requires the notification before anything else, even when there is no test.
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Live test",
                NotificationManager.IMPORTANCE_LOW));
        startForeground(NOTE, note("Starting"), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        if (p == null || p.problem() != null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        test = Writer.begin(p, System.currentTimeMillis() / 1000);
        begunAt = SystemClock.elapsedRealtime();
        test.status = Written.LIVE;
        plan = Plan.of(test.preset);
        running = test.id;
        store.saveWritten(test);
        wake = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "walksimulator:live");
        wake.acquire((plan.minutes + 5) * 60_000L);
        update();
        handler.postDelayed(tick, untilNextMinute());
        return START_NOT_STICKY;
    }

    private static Preset fromJson(String s) {
        try {
            return s == null ? null : Preset.fromJson(new JSONObject(s));
        } catch (JSONException e) {
            return null;
        }
    }

    private long untilNextMinute() {
        // test.start is a whole second, up to 1 s before begunAt, so a minute due is a minute over.
        long due = begunAt + (test.minutesWritten + 1) * 60_000L;
        return Math.max(500, due - SystemClock.elapsedRealtime());
    }

    private void step() {
        if (test == null || writing) return;
        long passed = (SystemClock.elapsedRealtime() - begunAt) / 60_000;
        final int to = (int) Math.min(plan.minutes, passed);
        if (to <= test.minutesWritten) {
            handler.postDelayed(tick, untilNextMinute());
            return;
        }
        List<Record> records;
        try {
            records = Health.minuteRecords(test, plan, test.minutesWritten, to);
        } catch (IllegalArgumentException e) {
            // Health Connect refuses future times, which happens if the clock was set back.
            getSystemService(NotificationManager.class).notify(NOTE,
                    note("Waiting: the phone's clock is behind the test's start."));
            handler.postDelayed(tick, 30_000);
            return;
        }
        writing = true;
        health.insert(records, new Health.Done() {
            @Override public void ok() {
                writing = false;
                if (test == null) return;
                test.minutesWritten = to;
                store.saveWritten(test);
                if (to >= plan.minutes) finish(Written.DONE);
                else if (stopping) finish(Written.STOPPED);
                else {
                    update();
                    handler.postDelayed(tick, untilNextMinute());
                }
            }

            @Override public void failed(String why) {
                writing = false;
                if (test == null) return;
                if (stopping) {
                    finish(Written.STOPPED);
                    return;
                }
                // The minute stays due, so nothing is lost if the next try works.
                getSystemService(NotificationManager.class).notify(NOTE, note(why + " Retrying."));
                handler.postDelayed(tick, 30_000);
            }
        });
    }

    private void finish(final String status) {
        handler.removeCallbacks(tick);
        if (!test.preset.savesWorkout() || test.minutesWritten == 0) {
            end(status);
            return;
        }
        writing = true;
        List<Record> session = new ArrayList<Record>();
        session.add(Health.sessionRecord(test));
        health.insert(session, new Health.Done() {
            @Override public void ok() {
                if (test == null) return;
                test.sessionWritten = true;
                end(status);
            }

            @Override public void failed(String why) {
                if (test != null) end(status);
            }
        });
    }

    private void end(String status) {
        test.status = status;
        store.saveWritten(test);
        close();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void close() {
        handler.removeCallbacks(tick);
        running = null;
        test = null;
        if (wake != null && wake.isHeld()) wake.release();
    }

    @Override public void onDestroy() {
        if (test != null) {
            test.status = Written.STOPPED;
            store.saveWritten(test);
            close();
        }
        super.onDestroy();
    }

    private void update() {
        getSystemService(NotificationManager.class).notify(NOTE, note(
                "Minute " + test.minutesWritten + " of " + plan.minutes + " written"
                        + (test.preset.savesSteps() ? ", " + Ui.count(plan.totalSteps(test.minutesWritten))
                        + " steps" : "")));
    }

    private Notification note(String text) {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, LiveService.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_note)
                .setContentTitle(test == null ? "Live test" : "Simulated, live: " + test.preset.name)
                .setContentText(text)
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .addAction(new Notification.Action.Builder(null, "Stop", stop).build())
                .build();
    }
}
