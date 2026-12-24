import { useMemo, useState } from 'react';
import {
  ActionButton,
  FieldTitle,
  Panel,
  ScreenFrame,
  Segments,
} from '../components/Ui';
import {
  applyDateInput,
  applyTimeInput,
  formatClock,
  toDateInputValue,
  toTimeInputValue,
} from '../core/format';
import { formatTitle, TITLE_LONGEST } from '../core/titles';
import {
  freshTypedRun,
  TYPED_DAYS_BACK,
  typedRunPace,
  typedRunProblemIn,
} from '../core/typedRun';
import { TypedRun } from '../core/types';

export function TypedRunScreen({
  initialRun,
  allRuns,
  onBack,
  onSave,
  onDelete,
  onError,
}: {
  initialRun: TypedRun | null;
  allRuns: TypedRun[];
  onBack: () => void;
  onSave: (d: TypedRun) => void;
  onDelete: (id: string) => void;
  onError: (title: string, msg: string) => void;
}) {
  const isNew = initialRun === null;
  const now = Math.floor(Date.now() / 1000);
  const [d, setD] = useState<TypedRun>(() =>
    initialRun ? { ...initialRun } : freshTypedRun(`t${Date.now()}`, now),
  );
  const [kmText, setKmText] = useState(() => (d.metres / 1000).toFixed(2));

  const problem = useMemo(() => typedRunProblemIn(d, allRuns, now), [d, allRuns, now]);
  const hours = Math.floor(d.seconds / 3600);
  const mins = Math.floor(d.seconds / 60) % 60;
  const secs = d.seconds % 60;

  const setHms = (h: number, m: number, s: number) => {
    setD((prev) => ({ ...prev, seconds: Math.max(0, h) * 3600 + Math.max(0, m) * 60 + Math.max(0, s) }));
  };

  const minDate = toDateInputValue(now - TYPED_DAYS_BACK * 86400);
  const maxDate = toDateInputValue(now);

  const handleSave = () => {
    if (problem !== null) {
      onError('Not saved yet', problem);
      return;
    }
    onSave(d);
  };

  const field = (
    <>
      <FieldTitle onBack={onBack} size={24}>
        {isNew ? 'New run' : 'Edit run'}
      </FieldTitle>
      <p className="mt-1 text-[15px] text-[var(--color-field-soft)]">
        Saved as &ldquo;{formatTitle(d.name)}&rdquo;
      </p>
    </>
  );

  const page = (
    <>
      <Panel className="mt-4">
        <label className="block">
          <span className="text-[14px] text-[var(--color-soft)]">Name</span>
          <input
            type="text"
            maxLength={TITLE_LONGEST}
            value={d.name}
            onChange={(e) => setD((prev) => ({ ...prev, name: e.target.value }))}
            className="mt-1 min-h-[44px] w-full rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-3 text-[16px] text-[var(--color-ink)] focus:border-[var(--color-action)] focus:outline-none"
          />
        </label>
        <Segments
          labels={['Run', 'Walk']}
          chosen={d.run ? 0 : 1}
          onPick={(i) => setD((prev) => ({ ...prev, run: i === 0 }))}
        />
        <div className="mt-2.5 flex gap-2">
          <input
            type="date"
            value={toDateInputValue(d.start)}
            min={minDate}
            max={maxDate}
            onChange={(e) => setD((prev) => ({ ...prev, start: applyDateInput(prev.start, e.target.value) }))}
            className="min-h-[44px] flex-1 rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-3 text-[15px] text-[var(--color-ink)]"
          />
          <input
            type="time"
            value={toTimeInputValue(d.start)}
            onChange={(e) => setD((prev) => ({ ...prev, start: applyTimeInput(prev.start, e.target.value) }))}
            className="min-h-[44px] w-[124px] rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-3 text-[15px] text-[var(--color-ink)]"
          />
        </div>
      </Panel>

      <Panel>
        <label className="flex min-h-[48px] items-center gap-3">
          <span className="flex-1 text-[15px] text-[var(--color-ink)]">Distance (km)</span>
          <input
            type="text"
            inputMode="decimal"
            value={kmText}
            onChange={(e) => {
              setKmText(e.target.value);
              const parsed = Number.parseFloat(e.target.value);
              setD((prev) => ({
                ...prev,
                metres: Number.isNaN(parsed) ? 0 : Math.min(1e9, Math.round(parsed * 1000)),
              }));
            }}
            className="tnum min-h-[40px] w-[96px] rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-2.5 text-right text-[16px] text-[var(--color-ink)]"
          />
        </label>
        <label className="flex min-h-[48px] items-center gap-3">
          <span className="flex-1 text-[15px] text-[var(--color-ink)]">Hours</span>
          <input
            type="number"
            min={0}
            value={hours}
            onChange={(e) => setHms(Number.parseInt(e.target.value || '0', 10) || 0, mins, secs)}
            className="tnum min-h-[40px] w-[96px] rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-2.5 text-right text-[16px] text-[var(--color-ink)]"
          />
        </label>
        <label className="flex min-h-[48px] items-center gap-3">
          <span className="flex-1 text-[15px] text-[var(--color-ink)]">Minutes</span>
          <input
            type="number"
            min={0}
            value={mins}
            onChange={(e) => setHms(hours, Number.parseInt(e.target.value || '0', 10) || 0, secs)}
            className="tnum min-h-[40px] w-[96px] rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-2.5 text-right text-[16px] text-[var(--color-ink)]"
          />
        </label>
        <label className="flex min-h-[48px] items-center gap-3">
          <span className="flex-1 text-[15px] text-[var(--color-ink)]">Seconds</span>
          <input
            type="number"
            min={0}
            value={secs}
            onChange={(e) => setHms(hours, mins, Number.parseInt(e.target.value || '0', 10) || 0)}
            className="tnum min-h-[40px] w-[96px] rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-2.5 text-right text-[16px] text-[var(--color-ink)]"
          />
        </label>
        <label className="flex min-h-[48px] items-center gap-3">
          <span className="flex-1 text-[15px] text-[var(--color-ink)]">Steps</span>
          <input
            type="number"
            min={0}
            value={d.steps}
            onChange={(e) =>
              setD((prev) => ({ ...prev, steps: Number.parseInt(e.target.value || '0', 10) || 0 }))
            }
            className="tnum min-h-[40px] w-[96px] rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-2.5 text-right text-[16px] text-[var(--color-ink)]"
          />
        </label>
        <label className="flex min-h-[48px] items-center gap-3">
          <span className="flex-1 text-[15px] text-[var(--color-ink)]">Average heart rate</span>
          <input
            type="number"
            min={0}
            value={d.averageHr}
            onChange={(e) =>
              setD((prev) => ({
                ...prev,
                averageHr: Number.parseInt(e.target.value || '0', 10) || 0,
              }))
            }
            className="tnum min-h-[40px] w-[96px] rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-2.5 text-right text-[16px] text-[var(--color-ink)]"
          />
        </label>
        <label className="flex min-h-[48px] items-center gap-3">
          <span className="flex-1 text-[15px] text-[var(--color-ink)]">Highest heart rate</span>
          <input
            type="number"
            min={0}
            value={d.maxHr}
            onChange={(e) =>
              setD((prev) => ({ ...prev, maxHr: Number.parseInt(e.target.value || '0', 10) || 0 }))
            }
            className="tnum min-h-[40px] w-[96px] rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-2.5 text-right text-[16px] text-[var(--color-ink)]"
          />
        </label>
        <p
          className="mt-2 text-[15px]"
          style={{ color: problem ? 'var(--color-heart)' : 'var(--color-soft)' }}
        >
          {problem ??
            `Pace ${formatClock(typedRunPace(d))} /km, ${Math.round((d.steps * 60) / d.seconds)} steps per minute`}
        </p>
      </Panel>

      <div className="mt-5 flex gap-2">
        <ActionButton main className="flex-1" onClick={handleSave}>
          Save
        </ActionButton>
        {!isNew && (
          <ActionButton className="flex-1" onClick={() => onDelete(d.id)}>
            Delete
          </ActionButton>
        )}
      </div>
    </>
  );

  return <ScreenFrame field={field} page={page} />;
}
