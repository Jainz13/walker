package com.jainz.walksimulator;

import android.health.connect.*;
import android.health.connect.datatypes.Record;
import android.os.OutcomeReceiver;
import java.util.*;
import java.util.concurrent.Executor;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;

/** Stands in for the phone's Health Connect: keeps records by type and client id, like the real one. */
@Implements(value = HealthConnectManager.class, minSdk = 34, isInAndroidSdk = false)
public class FakeHealthConnect {
    public static final Map<String, Record> stored = new LinkedHashMap<>();
    public static int failAfterInserts = Integer.MAX_VALUE;
    public static int biggestBatch;
    public static int failAfterDeletes = Integer.MAX_VALUE;
    public static int reads;

    public static void reset() {
        stored.clear();
        failAfterInserts = Integer.MAX_VALUE;
        biggestBatch = 0;
        failAfterDeletes = Integer.MAX_VALUE;
        reads = 0;
    }

    private static String key(Class<?> type, String id) {
        return type.getSimpleName() + "/" + id;
    }

    @Implementation
    protected void insertRecords(List<Record> records, Executor e,
            OutcomeReceiver<InsertRecordsResponse, HealthConnectException> r) {
        biggestBatch = Math.max(biggestBatch, records.size());
        if (failAfterInserts-- <= 0) {
            e.execute(() -> r.onError(new HealthConnectException(HealthConnectException.ERROR_IO, "disk")));
            return;
        }
        for (Record x : records) {
            String k = key(x.getClass(), x.getMetadata().getClientRecordId());
            Record old = stored.get(k);
            if (old == null || x.getMetadata().getClientRecordVersion()
                    > old.getMetadata().getClientRecordVersion()) stored.put(k, x);
        }
        e.execute(() -> r.onResult(new InsertRecordsResponse(records)));
    }

    @Implementation
    protected void deleteRecords(List<RecordIdFilter> ids, Executor e,
            OutcomeReceiver<Void, HealthConnectException> r) {
        if (failAfterDeletes-- <= 0) {
            e.execute(() -> r.onError(new HealthConnectException(HealthConnectException.ERROR_IO, "disk")));
            return;
        }
        for (RecordIdFilter f : ids) stored.remove(key(f.getRecordType(), f.getClientRecordId()));
        e.execute(() -> r.onResult(null));
    }

    @Implementation
    protected void deleteRecords(Class<? extends Record> type, TimeRangeFilter t, Executor e,
            OutcomeReceiver<Void, HealthConnectException> r) {
        stored.values().removeIf(type::isInstance);
        e.execute(() -> r.onResult(null));
    }

    @Implementation
    @SuppressWarnings("unchecked")
    protected <T extends Record> void readRecords(ReadRecordsRequest<T> q, Executor e,
            OutcomeReceiver<ReadRecordsResponse<T>, HealthConnectException> r) {
        List<T> out = new ArrayList<>();
        reads++;
        if (q instanceof ReadRecordsRequestUsingFilters) {
            ReadRecordsRequestUsingFilters<T> f = (ReadRecordsRequestUsingFilters<T>) q;
            TimeInstantRangeFilter t = (TimeInstantRangeFilter) f.getTimeRangeFilter();
            List<T> all = new ArrayList<>();
            for (Record x : stored.values()) {
                if (!q.getRecordType().isInstance(x)) continue;
                java.time.Instant at = ((android.health.connect.datatypes.IntervalRecord) x).getStartTime();
                if (!at.isBefore(t.getStartTime()) && at.isBefore(t.getEndTime())) all.add((T) x);
            }
            all.sort((a, b) -> ((android.health.connect.datatypes.IntervalRecord) b).getStartTime()
                    .compareTo(((android.health.connect.datatypes.IntervalRecord) a).getStartTime()));
            int a = f.getPageToken() == -1 ? 0 : (int) f.getPageToken();
            int b = Math.min(all.size(), a + f.getPageSize());
            List<T> part = new ArrayList<>(all.subList(a, b));
            e.execute(() -> r.onResult(new ReadRecordsResponse<>(part, b < all.size() ? b : -1)));
            return;
        }
        for (RecordIdFilter f : ((ReadRecordsRequestUsingIds<T>) q).getRecordIdFilters()) {
            Record x = stored.get(key(q.getRecordType(), f.getClientRecordId()));
            if (x != null) out.add((T) x);
        }
        e.execute(() -> r.onResult(new ReadRecordsResponse<>(out, -1)));
    }
}
