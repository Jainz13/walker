import { useMemo } from 'react';
import {
  ActionButton,
  FieldTitle,
  Heading,
  ScreenFrame,
  StatCell,
  TabBar,
} from '../components/Ui';
import {
  formatCount,
  formatDay,
  formatKm,
  formatTime,
  writtenEnd,
  writtenLabel,
} from '../core/format';
import { buildPlan } from '../core/plan';
import { Written } from '../core/types';

export function WrittenTab({
  items,
  onSelectTab,
  onOpenDetail,
  onRemoveAll,
}: {
  items: Written[];
  onSelectTab: (tab: 0 | 1 | 2) => void;
  onOpenDetail: (id: string) => void;
  onRemoveAll: () => void;
}) {
  const sorted = useMemo(() => [...items].sort((a, b) => b.start - a.start), [items]);

  const summary = useMemo(() => {
    let count = 0;
    let steps = 0;
    let metres = 0;
    for (const w of sorted) {
      if (w.status === 'removed' || w.status === 'failed') continue;
      const plan = buildPlan(w.preset);
      count++;
      steps += plan.totalSteps(w.minutesWritten);
      if (w.preset.writeDistance) metres += plan.totalMetres(w.minutesWritten);
    }
    return { count, steps, metres };
  }, [sorted]);

  const grouped = useMemo(() => {
    const out: Array<{ day: string; items: Written[] }> = [];
    for (const w of sorted) {
      const d = formatDay(w.start);
      const last = out[out.length - 1];
      if (!last || last.day !== d) out.push({ day: d, items: [w] });
      else last.items.push(w);
    }
    return out;
  }, [sorted]);

  const field = (
    <>
      <FieldTitle size={24}>Written tests</FieldTitle>
      <p className="mt-1 text-[15px] text-[var(--color-field-soft)]">
        Simulated data saved in this browser now
      </p>
      <div className="mt-3.5 flex gap-2">
        <StatCell
          value={formatCount(summary.count)}
          label={summary.count === 1 ? 'Test' : 'Tests'}
          size={30}
          onField
        />
        <StatCell value={formatCount(summary.steps)} label="Steps" size={30} onField />
        <StatCell
          value={formatKm(summary.metres, 2)}
          unit="km"
          label="Distance"
          size={30}
          onField
        />
      </div>
    </>
  );

  const page = (
    <>
      {sorted.length === 0 && (
        <p className="mt-6 text-[15px] leading-relaxed text-[var(--color-soft)]">
          Nothing written yet. Write a test and it shows here with its exact numbers.
        </p>
      )}
      {grouped.map((g) => (
        <div key={g.day}>
          <Heading>{g.day}</Heading>
          {g.items.map((w, idx) => {
            const plan = buildPlan(w.preset);
            const gone = w.status === 'removed';
            return (
              <div key={w.id}>
                {idx > 0 && <div className="h-px bg-[var(--color-line)]" />}
                <button
                  type="button"
                  onClick={() => onOpenDetail(w.id)}
                  className="flex min-h-[64px] w-full cursor-pointer items-center gap-3 py-2.5 text-left transition-opacity hover:opacity-85"
                >
                  <div className="min-w-0 flex-1">
                    <div className="text-[17px] font-medium text-[var(--color-ink)]">
                      {w.preset.name}
                    </div>
                    <div className="whitespace-pre-line text-[14px] text-[var(--color-soft)]">
                      {`${formatTime(w.start)} to ${formatTime(writtenEnd(w))}\n${writtenLabel(w)}`}
                    </div>
                  </div>
                  <div className="shrink-0 text-right">
                    <div
                      className="figure-font text-[24px] font-bold leading-none"
                      style={{ color: gone ? 'var(--color-soft)' : 'var(--color-ink)' }}
                    >
                      {formatCount(plan.totalSteps(w.minutesWritten))}
                    </div>
                    <div className="text-[13px] text-[var(--color-soft)]">steps</div>
                  </div>
                </button>
              </div>
            );
          })}
        </div>
      ))}
      <div className="mt-6">
        <ActionButton onClick={onRemoveAll}>Remove all test data</ActionButton>
      </div>
    </>
  );

  return <ScreenFrame field={field} page={page} footer={<TabBar active={1} onSelect={onSelectTab} />} />;
}
