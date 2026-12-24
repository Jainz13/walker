import { useMemo, useState } from 'react';
import { PlanChart } from '../components/Charts';
import {
  ActionButton,
  FieldTitle,
  Heading,
  Panel,
  PlanStats,
  ScreenFrame,
  SimulatedName,
} from '../components/Ui';
import {
  formatCount,
  formatKmWithUnit,
  formatTime,
  formatWhen,
  writtenEnd,
  writtenLabel,
} from '../core/format';
import { buildPlan } from '../core/plan';
import { isHoldPreset } from '../core/preset';
import { Preset, Written } from '../core/types';
import { compareWithPlan, healthStore } from '../store/health';

export function DetailScreen({
  written,
  isLive,
  onBack,
  onAskWrite,
  onRemove,
  onForget,
  onToast,
  onError,
}: {
  written: Written;
  isLive: boolean;
  onBack: () => void;
  onAskWrite: (preset: Preset) => void;
  onRemove: (w: Written) => void;
  onForget: (id: string) => void;
  onToast: (msg: string) => void;
  onError: (title: string, msg: string) => void;
}) {
  const [checkedMsg, setCheckedMsg] = useState<string | null>(null);
  const plan = useMemo(() => buildPlan(written.preset), [written]);
  const n = written.minutesWritten;
  const removed = written.status === 'removed';

  const checkStored = () => {
    const res = healthStore.check(written);
    setCheckedMsg(compareWithPlan(plan, written, res.steps, res.metres, res.bpm));
  };

  const saveCsv = () => {
    const slug = written.preset.name.toLowerCase().replace(/[^a-z0-9]+/g, '-');
    const csv = plan.toCsv(written.id, written.start, n, written.sessionWritten);
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${slug}-${written.start}.csv`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
    onToast('Saved');
  };

  const stageRows = useMemo(() => {
    const rows: Array<{ label: string; steps: number; metres: number; avgHr: number }> = [];
    let m = 0;
    for (const s of written.preset.stages) {
      const to = Math.min(n, m + s.minutes);
      if (to <= m) break;
      rows.push({
        label: `${isHoldPreset(written.preset) ? 'Hold ' : s.run ? 'Run ' : 'Walk '}${to - m} min`,
        steps: plan.totalSteps(to) - plan.totalSteps(m),
        metres: plan.totalMetres(to) - plan.totalMetres(m),
        avgHr: plan.averageHr(m, to),
      });
      m += s.minutes;
    }
    return rows;
  }, [plan, written.preset, n]);

  const field = (
    <>
      <FieldTitle onBack={onBack} size={20}>
        Details
      </FieldTitle>
      <div className="mt-1">
        <SimulatedName name={written.preset.name} size={26} onField />
      </div>
      <div className="mt-1 whitespace-pre-line text-[15px] leading-snug text-[var(--color-field-soft)]">
        {`${formatWhen(written.start)} to ${formatTime(writtenEnd(written))}\n${writtenLabel(written)}${
          written.sessionWritten ? `\nWorkout title: ${written.title}` : ''
        }`}
      </div>
      <PlanChart plan={plan} minutes={n} height={150} onField className="mt-3.5" />
      <PlanStats plan={plan} minutes={n} onField size={30} />
      {!removed && (
        <div className="mt-5 flex gap-2">
          <ActionButton onField main className="flex-1" onClick={checkStored}>
            Check what&apos;s stored
          </ActionButton>
          <ActionButton
            onField
            className="flex-1"
            onClick={() => {
              if (isLive) onError('Still running', 'Stop it first.');
              else onRemove(written);
            }}
          >
            Remove
          </ActionButton>
        </div>
      )}
      {checkedMsg && (
        <p className="mt-3.5 text-[15px] text-[var(--color-on-field)]">{checkedMsg}</p>
      )}
    </>
  );

  const page = (
    <>
      <div className="mt-4 flex gap-2">
        <ActionButton className="flex-1" onClick={() => onAskWrite(written.preset)}>
          Write again
        </ActionButton>
        <ActionButton className="flex-1" onClick={saveCsv}>
          Save as CSV
        </ActionButton>
      </div>
      <p className="mt-3.5 text-[15px] leading-relaxed text-[var(--color-soft)]">
        One heart rate reading every{' '}
        {written.preset.sampleSeconds === 1
          ? 'second'
          : `${written.preset.sampleSeconds} seconds`}
        , {formatCount(plan.firstSample(n))} in all, from {plan.minHr(n)} to {plan.maxHr(n)} bpm.
        All of it is labelled as a manual entry.
      </p>

      <Heading>By stage</Heading>
      <Panel>
        <div className="tnum grid grid-cols-[1.3fr_1fr_1fr_1fr] gap-2 py-1 text-[14px] font-medium text-[var(--color-soft)]">
          <div>Stage</div>
          <div className="text-right">Steps</div>
          <div className="text-right">Distance</div>
          <div className="text-right">Avg bpm</div>
        </div>
        {stageRows.map((r, i) => (
          <div
            key={i}
            className="tnum grid grid-cols-[1.3fr_1fr_1fr_1fr] gap-2 py-1.5 text-[14px] text-[var(--color-ink)]"
          >
            <div>{r.label}</div>
            <div className="text-right">{formatCount(r.steps)}</div>
            <div className="text-right">{formatKmWithUnit(r.metres)}</div>
            <div className="text-right">{r.avgHr.toFixed(1)}</div>
          </div>
        ))}
      </Panel>

      <Heading>By minute</Heading>
      <Panel>
        <div className="tnum grid grid-cols-[1.3fr_1fr_1fr_1fr] gap-2 py-1 text-[14px] font-medium text-[var(--color-soft)]">
          <div>Starts</div>
          <div className="text-right">Steps</div>
          <div className="text-right">Metres</div>
          <div className="text-right">Avg bpm</div>
        </div>
        {Array.from({ length: Math.min(n, 180) }, (_, i) => (
          <div
            key={i}
            className="tnum grid grid-cols-[1.3fr_1fr_1fr_1fr] gap-2 py-1 text-[14px] text-[var(--color-ink)]"
          >
            <div>{formatTime(written.start + i * 60)}</div>
            <div className="text-right">{plan.steps[i]}</div>
            <div className="text-right">{plan.metres[i].toFixed(1)}</div>
            <div className="text-right">{plan.averageHr(i, i + 1).toFixed(1)}</div>
          </div>
        ))}
        {n > 180 && (
          <p className="mt-2 text-[14px] text-[var(--color-soft)]">
            The CSV has all {n} minutes.
          </p>
        )}
      </Panel>

      {removed && (
        <div className="mt-4">
          <ActionButton onClick={() => onForget(written.id)}>
            Take off this list
          </ActionButton>
        </div>
      )}
    </>
  );

  return <ScreenFrame field={field} page={page} />;
}
