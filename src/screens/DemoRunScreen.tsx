import { useMemo } from 'react';
import { DemoHeartChart } from '../components/Charts';
import {
  ActionButton,
  FieldTitle,
  Heading,
  Panel,
  SampleDataFooter,
  ScreenFrame,
  StatCell,
} from '../components/Ui';
import { demoCadence, demoClock, demoPace, demoSplits } from '../core/demoRun';
import { formatCount, formatDay, formatKm, formatTime } from '../core/format';
import { DemoRun } from '../core/types';

export function DemoRunScreen({
  run,
  onBack,
  onEdit,
}: {
  run: DemoRun;
  onBack: () => void;
  onEdit: () => void;
}) {
  const splitRows = useMemo(() => {
    const splits = demoSplits(run);
    const paces = splits.map((s, i) => {
      const m = Math.min(1000, run.metres - i * 1000);
      return Math.round((s * 1000) / m);
    });
    const slowest = Math.max(1, ...paces);
    return splits.map((_, i) => {
      const m = Math.min(1000, run.metres - i * 1000);
      const pace = paces[i];
      const share = Math.max(0.05, 1 - (slowest - pace) / (slowest * 0.5));
      return {
        label: m === 1000 ? String(i + 1) : formatKm(m, 2),
        pace,
        share,
      };
    });
  }, [run]);

  const field = (
    <>
      <FieldTitle
        onBack={onBack}
        size={26}
        right={
          <ActionButton onField onClick={onEdit}>
            Edit
          </ActionButton>
        }
      >
        {run.name}
      </FieldTitle>
      <div className="mt-1 text-[15px] text-[var(--color-field-soft)]">
        {run.run ? 'Run, ' : 'Walk, '}
        {formatDay(run.start)}, {formatTime(run.start)} to {formatTime(run.start + run.seconds)}
      </div>
      <div className="mt-3.5 flex items-baseline gap-1.5">
        <span className="figure-font text-[84px] font-bold leading-none text-[var(--color-on-field)]">
          {formatKm(run.metres, 2)}
        </span>
        <span className="text-[26px] font-medium text-[var(--color-field-soft)]">km</span>
      </div>
      <div className="mt-3 flex gap-2">
        <StatCell value={demoClock(run.seconds)} label="Time" size={30} onField />
        <StatCell value={demoClock(demoPace(run))} unit="/km" label="Average pace" size={30} onField />
      </div>
      <div className="mt-3.5 flex gap-2">
        <StatCell value={formatCount(run.steps)} label="Steps" size={30} onField />
        <StatCell value={String(demoCadence(run))} unit="/min" label="Cadence" size={30} onField />
      </div>
    </>
  );

  const page = (
    <>
      <Heading>Heart rate</Heading>
      <Panel>
        <div className="flex gap-2">
          <StatCell value={String(run.averageHr)} unit="bpm" label="Average" size={28} />
          <StatCell value={String(run.maxHr)} unit="bpm" label="Highest" size={28} />
        </div>
        <DemoHeartChart run={run} />
      </Panel>

      <Heading>Kilometres</Heading>
      <Panel>
        <div className="space-y-2">
          {splitRows.map((row) => (
            <div key={row.label} className="flex items-center gap-2">
              <span className="tnum w-10 text-[14px] text-[var(--color-soft)]">{row.label}</span>
              <div className="h-[18px] flex-1">
                <div
                  className="h-full bg-[var(--color-walk)]"
                  style={{ width: `${row.share * 100}%` }}
                />
              </div>
              <span className="figure-font w-[60px] text-right text-[16px] font-bold text-[var(--color-ink)]">
                {demoClock(row.pace)}
              </span>
            </div>
          ))}
        </div>
      </Panel>
    </>
  );

  return <ScreenFrame field={field} page={page} footer={<SampleDataFooter />} />;
}
