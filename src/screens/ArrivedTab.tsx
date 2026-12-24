import { useMemo, useState } from 'react';
import {
  ActionButton,
  FieldTitle,
  Heading,
  Panel,
  ScreenFrame,
  Segments,
  SimulatedName,
  TabBar,
} from '../components/Ui';
import {
  applyDateInput,
  applyTimeInput,
  formatCount,
  formatDay,
  formatTime,
  formatWhen,
  toDateInputValue,
  toTimeInputValue,
} from '../core/format';
import { APP_PACKAGE, EntryKind, EntryKindValue } from '../core/types';
import { entryValue, groupEntries, healthStore, sumEntries } from '../store/health';

const KINDS = ['Steps', 'Heart rate', 'Distance', 'Workouts'] as const;

function defaultSpan(span: number): { from: number; to: number } {
  const to = Math.floor(Date.now() / 1000);
  if (span === 0) return { from: to - 3600, to };
  if (span === 2) return { from: to - 86400, to };
  const startOfDay = new Date();
  startOfDay.setHours(0, 0, 0, 0);
  return { from: Math.floor(startOfDay.getTime() / 1000), to };
}

export function ArrivedTab({
  onSelectTab,
  onError,
}: {
  onSelectTab: (tab: 0 | 1 | 2) => void;
  onError: (title: string, msg: string) => void;
}) {
  const [span, setSpan] = useState(1);
  const [range, setRange] = useState(() => defaultSpan(1));
  const [refreshTick, setRefreshTick] = useState(0);
  const [opened, setOpened] = useState<Set<string>>(() => new Set());
  const [editingBound, setEditingBound] = useState<'from' | 'to' | null>(null);
  const [tempEpoch, setTempEpoch] = useState(0);

  const found = useMemo(() => {
    void refreshTick;
    return [
      healthStore.arrived(EntryKind.STEPS, range.from, range.to),
      healthStore.arrived(EntryKind.HEART, range.from, range.to),
      healthStore.arrived(EntryKind.DISTANCE, range.from, range.to),
      healthStore.arrived(EntryKind.EXERCISE, range.from, range.to),
    ];
  }, [range.from, range.to, refreshTick]);

  const pickSpan = (i: number) => {
    setSpan(i);
    setRange(defaultSpan(i));
    setOpened(new Set());
  };

  const openPicker = (which: 'from' | 'to') => {
    setTempEpoch(which === 'from' ? range.from : range.to);
    setEditingBound(which);
  };

  const applyPicker = () => {
    if (!editingBound) return;
    const nextFrom = editingBound === 'from' ? tempEpoch : range.from;
    const nextTo = editingBound === 'to' ? tempEpoch : range.to;
    if (nextFrom >= nextTo) {
      onError('Pick another time', 'The start has to be before the end.');
      return;
    }
    setSpan(-1);
    setRange({ from: nextFrom, to: nextTo });
    setOpened(new Set());
    setEditingBound(null);
  };

  const toggleGroup = (key: string) => {
    setOpened((prev) => {
      const next = new Set(prev);
      if (next.has(key)) next.delete(key);
      else next.add(key);
      return next;
    });
  };

  const field = (
    <>
      <FieldTitle
        size={24}
        right={
          <ActionButton
            onField
            onClick={() => {
              if (span >= 0) setRange(defaultSpan(span));
              setRefreshTick((t) => t + 1);
            }}
          >
            Check again
          </ActionButton>
        }
      >
        What arrived
      </FieldTitle>

      <Segments
        labels={['Last hour', 'Today', '24 hours']}
        chosen={span}
        onField
        onPick={pickSpan}
      />

      <div className="mt-2 flex gap-2">
        <ActionButton onField className="flex-1 text-[13px]" onClick={() => openPicker('from')}>
          From {formatWhen(range.from)}
        </ActionButton>
        <ActionButton onField className="flex-1 text-[13px]" onClick={() => openPicker('to')}>
          To {formatWhen(range.to)}
        </ActionButton>
      </div>

      {editingBound && (
        <div className="mt-3 rounded-xl bg-[var(--color-field-tonal)] p-3">
          <div className="text-[13px] font-medium text-[var(--color-on-field)]">
            {editingBound === 'from' ? 'Start time' : 'End time'}
          </div>
          <div className="mt-2 flex gap-2">
            <input
              type="date"
              value={toDateInputValue(tempEpoch)}
              max={toDateInputValue(Math.floor(Date.now() / 1000))}
              onChange={(e) => setTempEpoch(applyDateInput(tempEpoch, e.target.value))}
              className="min-h-[40px] flex-1 rounded-lg bg-[var(--color-field)] px-2.5 text-[14px] text-[var(--color-on-field)]"
            />
            <input
              type="time"
              value={toTimeInputValue(tempEpoch)}
              onChange={(e) => setTempEpoch(applyTimeInput(tempEpoch, e.target.value))}
              className="min-h-[40px] rounded-lg bg-[var(--color-field)] px-2.5 text-[14px] text-[var(--color-on-field)]"
            />
          </div>
          <div className="mt-2 flex justify-end gap-2">
            <ActionButton onField onClick={() => setEditingBound(null)}>
              Cancel
            </ActionButton>
            <ActionButton onField main onClick={applyPicker}>
              Apply
            </ActionButton>
          </div>
        </div>
      )}

      <div className="mt-5">
        <div className="text-[19px] font-medium text-[var(--color-on-field)]">
          Nothing from Garmin Connect
        </div>
        <p className="mt-1 text-[15px] leading-snug text-[var(--color-field-soft)]">
          This web view inspects the local Walk Simulator store. Reading real Garmin Connect entries requires the Android 14 APK with Health Connect.
        </p>
      </div>
    </>
  );

  const page = (
    <>
      {KINDS.map((label, k) => {
        const list = found[k as EntryKindValue];
        const groups = groupEntries(list);
        return (
          <div key={label}>
            <Heading>{label}</Heading>
            {list.length === 0 ? (
              <p className="mt-1 text-[15px] text-[var(--color-soft)]">Nothing in this time.</p>
            ) : (
              groups.map((g, gi) => {
                const key = `${k}/${gi}`;
                const isOpen = opened.has(key);
                const firstEntry = g[0];
                let firstTs = Number.MAX_SAFE_INTEGER;
                let lastTs = 0;
                for (const x of g) {
                  firstTs = Math.min(firstTs, x.start);
                  lastTs = Math.max(lastTs, x.end);
                }
                const rangeLabel = `${formatWhen(firstTs)} to ${
                  formatDay(firstTs) === formatDay(lastTs) ? formatTime(lastTs) : formatWhen(lastTs)
                }`;
                return (
                  <Panel key={key}>
                    {firstEntry.source === APP_PACKAGE ? (
                      <SimulatedName name="Walk Simulator" size={17} />
                    ) : (
                      <div className="text-[17px] font-medium text-[var(--color-ink)]">
                        {firstEntry.source || 'App not given'}
                      </div>
                    )}
                    <div className="mt-1 text-[15px] text-[var(--color-ink)]">{sumEntries(g)}</div>
                    <div className="mt-1 whitespace-pre-line text-[14px] text-[var(--color-soft)]">
                      {`Method: ${firstEntry.method}\nDevice: ${firstEntry.device}\n${rangeLabel}`}
                    </div>
                    <ActionButton className="mt-2.5" onClick={() => toggleGroup(key)}>
                      {isOpen ? 'Hide entries' : 'Show entries'}
                    </ActionButton>
                    {isOpen && (
                      <div className="mt-2.5 space-y-2.5 border-t border-[var(--color-line)] pt-2.5">
                        {g.slice(0, 60).map((x, xi) => (
                          <div key={xi} className="text-[14px] text-[var(--color-ink)]">
                            <div>
                              {formatWhen(x.start)} to {formatTime(x.end)}
                            </div>
                            <div className="text-[var(--color-soft)]">{entryValue(x)}</div>
                          </div>
                        ))}
                        {g.length > 60 && (
                          <div className="text-[14px] text-[var(--color-soft)]">
                            These are the newest 60 of {formatCount(g.length)}.
                          </div>
                        )}
                      </div>
                    )}
                  </Panel>
                );
              })
            )}
          </div>
        );
      })}
    </>
  );

  return <ScreenFrame field={field} page={page} footer={<TabBar active={2} onSelect={onSelectTab} />} />;
}
