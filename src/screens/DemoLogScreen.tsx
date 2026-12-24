import { useMemo, useState } from 'react';
import { DemoBarsChart } from '../components/Charts';
import {
  ActionButton,
  FieldTitle,
  Panel,
  SampleDataFooter,
  ScreenFrame,
  StatCell,
} from '../components/Ui';
import { demoClock, demoPace, demoSamples } from '../core/demoRun';
import { formatDay, formatKm, formatMonthYear, formatTime } from '../core/format';
import { DemoRun } from '../core/types';

export function DemoLogScreen({
  runs,
  onBack,
  onFill,
  onAskStartOver,
  onOpenRun,
  onEditRun,
}: {
  runs: DemoRun[];
  onBack: () => void;
  onFill: (list: DemoRun[]) => void;
  onAskStartOver: () => void;
  onOpenRun: (id: string) => void;
  onEditRun: (id?: string) => void;
}) {
  const [editing, setEditing] = useState(false);

  const week = useMemo(() => {
    const metres = new Array<number>(7).fill(0);
    const names = new Array<string>(7).fill('');
    const d = new Date();
    d.setHours(0, 0, 0, 0);
    d.setDate(d.getDate() + 1);
    let end = Math.floor(d.getTime() / 1000);
    let total = 0;
    let seconds = 0;
    let count = 0;
    for (let i = 6; i >= 0; i--) {
      d.setDate(d.getDate() - 1);
      const from = Math.floor(d.getTime() / 1000);
      names[i] = d.toLocaleDateString(undefined, { weekday: 'narrow' });
      for (const r of runs) {
        if (r.start < from || r.start >= end) continue;
        metres[i] += r.metres;
        total += r.metres;
        seconds += r.seconds;
        count++;
      }
      end = from;
    }
    return { metres, names, total, seconds, count };
  }, [runs]);

  const months = useMemo(() => {
    const out: Array<{ label: string; metres: number; items: DemoRun[] }> = [];
    for (const r of runs) {
      const m = formatMonthYear(r.start);
      const last = out[out.length - 1];
      if (!last || last.label !== m) {
        out.push({ label: m, metres: r.metres, items: [r] });
      } else {
        last.metres += r.metres;
        last.items.push(r);
      }
    }
    return out;
  }, [runs]);

  const field = (
    <>
      <FieldTitle
        onBack={onBack}
        size={24}
        right={
          runs.length > 0 && (
            <ActionButton onField onClick={() => setEditing((v) => !v)}>
              {editing ? 'Done' : 'Edit'}
            </ActionButton>
          )
        }
      >
        Activities
      </FieldTitle>

      {runs.length === 0 ? (
        <>
          <p className="mt-2 text-[15px] text-[var(--color-field-soft)]">
            Fill the log with sample runs and walks, then change any of them. It all stays in
            this app.
          </p>
          <ActionButton
            onField
            main
            wide
            className="mt-5"
            onClick={() => {
              onFill(demoSamples(Math.floor(Date.now() / 1000)));
              setEditing(false);
            }}
          >
            Fill with sample runs
          </ActionButton>
          <ActionButton onField wide className="mt-2" onClick={() => onEditRun(undefined)}>
            Add one myself
          </ActionButton>
        </>
      ) : editing ? (
        <div className="mt-2">
          <p className="text-[15px] text-[var(--color-field-soft)]">
            Tap an activity to change or delete it.
          </p>
          <div className="mt-3.5 flex gap-2">
            <ActionButton onField main className="flex-1" onClick={() => onEditRun(undefined)}>
              Add
            </ActionButton>
            <ActionButton onField className="flex-1" onClick={onAskStartOver}>
              Start over
            </ActionButton>
          </div>
        </div>
      ) : (
        <div className="mt-1.5 flex items-end gap-3">
          <div className="min-w-0 flex-1">
            <div className="text-[15px] text-[var(--color-field-soft)]">Last 7 days</div>
            <div className="flex items-baseline gap-1">
              <span className="figure-font text-[60px] font-bold leading-none text-[var(--color-on-field)]">
                {formatKm(week.total, 1)}
              </span>
              <span className="text-[20px] font-medium text-[var(--color-field-soft)]">km</span>
            </div>
            <div className="mt-1 text-[15px] text-[var(--color-field-soft)]">
              {week.count} {week.count === 1 ? 'activity' : 'activities'},{' '}
              {demoClock(week.seconds)}
            </div>
          </div>
          <DemoBarsChart values={week.metres} names={week.names} />
        </div>
      )}
    </>
  );

  const page = (
    <>
      {months.map((m) => (
        <div key={m.label}>
          <div className="mt-6 flex items-baseline">
            <h2 className="flex-1 text-[17px] font-medium text-[var(--color-ink)]">{m.label}</h2>
            <span className="text-[14px] text-[var(--color-soft)]">
              {formatKm(m.metres, 1)} km
            </span>
          </div>
          {m.items.map((d) => (
            <Panel
              key={d.id}
              onClick={() => (editing ? onEditRun(d.id) : onOpenRun(d.id))}
            >
              <div className="flex items-center">
                <span
                  className="mr-2.5 h-2.5 w-2.5 shrink-0 rounded-full"
                  style={{
                    backgroundColor: d.run ? 'var(--color-run)' : 'var(--color-walk)',
                  }}
                />
                <div className="min-w-0 flex-1 truncate text-[17px] font-medium text-[var(--color-ink)]">
                  {d.name}
                </div>
                <div className="ml-2 shrink-0 text-[13px] text-[var(--color-soft)]">
                  {formatDay(d.start)}, {formatTime(d.start)}
                </div>
              </div>
              <div className="mt-3 flex gap-2">
                <StatCell value={formatKm(d.metres, 2)} unit="km" label="Distance" size={24} />
                <StatCell value={demoClock(d.seconds)} label="Time" size={24} />
                <StatCell value={demoClock(demoPace(d))} label="Pace /km" size={24} />
                <StatCell value={String(d.averageHr)} unit="bpm" label="Heart rate" size={24} />
              </div>
            </Panel>
          ))}
        </div>
      ))}
    </>
  );

  return <ScreenFrame field={field} page={page} footer={<SampleDataFooter />} />;
}
