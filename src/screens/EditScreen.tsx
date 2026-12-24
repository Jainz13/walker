import { useMemo, useState } from 'react';
import { PlanChart } from '../components/Charts';
import {
  ActionButton,
  FieldTitle,
  Heading,
  Panel,
  PlanStats,
  ScreenFrame,
} from '../components/Ui';
import { buildPlan } from '../core/plan';
import { copyPreset, emptyPreset, presetProblem } from '../core/preset';
import { Preset } from '../core/types';

function NumberRow({
  label,
  value,
  placeholder,
  allowBlankZero = false,
  onChange,
}: {
  label: string;
  value: number;
  placeholder?: string;
  allowBlankZero?: boolean;
  onChange: (v: number) => void;
}) {
  return (
    <label className="flex min-h-[48px] items-center gap-3 py-1">
      <span className="flex-1 text-[15px] text-[var(--color-ink)]">{label}</span>
      <input
        type="number"
        inputMode="numeric"
        value={allowBlankZero && value === 0 ? '' : String(value)}
        placeholder={placeholder}
        onChange={(e) => {
          const raw = e.target.value.trim();
          if (raw === '') {
            onChange(0);
            return;
          }
          const n = Number.parseInt(raw, 10);
          onChange(Number.isNaN(n) ? 0 : n);
        }}
        className="tnum min-h-[40px] w-[88px] rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-2.5 text-right text-[16px] text-[var(--color-ink)] focus:border-[var(--color-action)] focus:outline-none"
      />
    </label>
  );
}

function ToggleRow({
  label,
  help,
  checked,
  onChange,
}: {
  label: string;
  help: string;
  checked: boolean;
  onChange: (v: boolean) => void;
}) {
  return (
    <label className="flex min-h-[52px] cursor-pointer items-center gap-3 py-1.5">
      <div className="min-w-0 flex-1">
        <div className="text-[15px] text-[var(--color-ink)]">{label}</div>
        <div className="text-[13px] text-[var(--color-soft)]">{help}</div>
      </div>
      <input
        type="checkbox"
        checked={checked}
        onChange={(e) => onChange(e.target.checked)}
        className="h-5 w-5 accent-[var(--color-action)]"
      />
    </label>
  );
}

export function EditScreen({
  initialPreset,
  initialIsNew,
  onBack,
  onSave,
  onDelete,
  onError,
  onToast,
}: {
  initialPreset: Preset | null;
  initialIsNew: boolean;
  onBack: () => void;
  onSave: (p: Preset) => void;
  onDelete: (p: Preset) => void;
  onError: (title: string, msg: string) => void;
  onToast: (msg: string) => void;
}) {
  const [isNew, setIsNew] = useState(initialIsNew);
  const [preset, setPreset] = useState<Preset>(() => {
    if (initialPreset) return copyPreset(initialPreset);
    const p = emptyPreset();
    p.id = `p${Date.now()}`;
    p.name = 'New test';
    p.stages = [
      { run: false, minutes: 5, cadence: 110, targetHr: 0 },
      { run: true, minutes: 10, cadence: 160, targetHr: 0 },
    ];
    return p;
  });

  const problem = useMemo(() => presetProblem(preset), [preset]);
  const plan = useMemo(() => (problem === null ? buildPlan(preset) : null), [preset, problem]);

  const update = (patch: Partial<Preset>) => setPreset((prev) => ({ ...prev, ...patch }));

  const updateStage = (index: number, patch: Partial<Preset['stages'][number]>) => {
    setPreset((prev) => ({
      ...prev,
      stages: prev.stages.map((s, i) => (i === index ? { ...s, ...patch } : s)),
    }));
  };

  const addStage = (run: boolean) => {
    setPreset((prev) => ({
      ...prev,
      stages: [...prev.stages, { run, minutes: 5, cadence: run ? 160 : 110, targetHr: 0 }],
    }));
  };

  const removeStage = (index: number) => {
    setPreset((prev) => ({
      ...prev,
      stages: prev.stages.filter((_, i) => i !== index),
    }));
  };

  const handleSave = () => {
    if (problem !== null) {
      onError('Not saved yet', problem);
      return;
    }
    onSave({ ...preset, name: preset.name.trim() });
  };

  const handleCopy = () => {
    setPreset((prev) => ({
      ...copyPreset(prev),
      id: `p${Date.now()}`,
      name: `${prev.name} copy`,
    }));
    setIsNew(true);
    onToast('This is a copy. Save it to keep it.');
  };

  const field = (
    <>
      <FieldTitle onBack={onBack} size={24}>
        {isNew ? 'New test' : 'Edit test'}
      </FieldTitle>
      {plan ? (
        <>
          <PlanChart plan={plan} minutes={plan.minutes} height={130} onField className="mt-3" />
          <PlanStats plan={plan} minutes={plan.minutes} onField size={30} />
        </>
      ) : (
        <div className="mt-4 rounded-xl bg-[var(--color-field-tonal)] p-3 text-[15px] text-[var(--color-field-heart)]">
          {problem}
        </div>
      )}
    </>
  );

  const page = (
    <>
      <Panel className="mt-4">
        <label className="block">
          <span className="text-[14px] text-[var(--color-soft)]">Name</span>
          <input
            type="text"
            value={preset.name}
            onChange={(e) => update({ name: e.target.value })}
            className="mt-1 min-h-[44px] w-full rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-3 text-[18px] text-[var(--color-ink)] focus:border-[var(--color-action)] focus:outline-none"
          />
        </label>
      </Panel>

      <Heading>Stages</Heading>
      <p className="mt-1 text-[15px] text-[var(--color-soft)]">
        Leave heart rate empty to have it follow the effort.
      </p>

      {preset.stages.map((s, i) => (
        <Panel key={i}>
          <div className="mb-1 flex items-center gap-2">
            <div className="flex-1 text-[16px] font-medium text-[var(--color-ink)]">
              {i + 1}. {s.run ? 'Run' : 'Walk'}
            </div>
            <ActionButton
              onClick={() =>
                updateStage(i, {
                  run: !s.run,
                  cadence: !s.run ? 160 : 110,
                })
              }
            >
              {s.run ? 'Make it a walk' : 'Make it a run'}
            </ActionButton>
            <ActionButton
              ariaLabel={`Remove stage ${i + 1}`}
              onClick={() => removeStage(i)}
            >
              Remove
            </ActionButton>
          </div>
          <NumberRow
            label="Minutes"
            value={s.minutes}
            onChange={(v) => updateStage(i, { minutes: v })}
          />
          <NumberRow
            label="Steps per minute"
            value={s.cadence}
            onChange={(v) => updateStage(i, { cadence: v })}
          />
          <NumberRow
            label="Heart rate (bpm)"
            value={s.targetHr}
            placeholder="auto"
            allowBlankZero
            onChange={(v) => updateStage(i, { targetHr: v })}
          />
        </Panel>
      ))}

      <div className="mt-3 flex gap-2">
        <ActionButton className="flex-1" onClick={() => addStage(false)}>
          Add walk
        </ActionButton>
        <ActionButton className="flex-1" onClick={() => addStage(true)}>
          Add run
        </ActionButton>
      </div>

      <Heading>Heart rate</Heading>
      <Panel>
        <ToggleRow
          label="Natural curve"
          help="Rises, recovers and creeps up on long runs. Turn off for exact flat values."
          checked={preset.natural}
          onChange={(v) => update({ natural: v })}
        />
        <NumberRow
          label="Random variation (bpm)"
          value={preset.variation}
          onChange={(v) => update({ variation: v })}
        />
        <NumberRow
          label="Seconds between readings"
          value={preset.sampleSeconds}
          onChange={(v) => update({ sampleSeconds: v })}
        />
        <NumberRow
          label="Resting heart rate"
          value={preset.restingHr}
          onChange={(v) => update({ restingHr: v })}
        />
        <NumberRow
          label="Maximum heart rate"
          value={preset.maxHr}
          onChange={(v) => update({ maxHr: v })}
        />
        <NumberRow
          label="Fitness (VO2 max)"
          value={preset.fitness}
          onChange={(v) => update({ fitness: v })}
        />
      </Panel>

      <Heading>Distance and session</Heading>
      <Panel>
        <NumberRow
          label="Walking step (cm)"
          value={preset.walkStepCm}
          onChange={(v) => update({ walkStepCm: v })}
        />
        <NumberRow
          label="Running step (cm)"
          value={preset.runStepCm}
          onChange={(v) => update({ runStepCm: v })}
        />
        <ToggleRow
          label="Write distance"
          help="Steps times step length."
          checked={preset.writeDistance}
          onChange={(v) => update({ writeDistance: v })}
        />
        <ToggleRow
          label="Write a workout"
          help="Adds one walking or running session around the steps."
          checked={preset.writeSession}
          onChange={(v) => update({ writeSession: v })}
        />
      </Panel>

      <div className="mt-5 flex gap-2">
        <ActionButton main className="flex-1" onClick={handleSave}>
          Save
        </ActionButton>
        {!isNew && (
          <>
            <ActionButton className="flex-1" onClick={handleCopy}>
              Copy
            </ActionButton>
            <ActionButton className="flex-1" onClick={() => onDelete(preset)}>
              Delete
            </ActionButton>
          </>
        )}
      </div>
    </>
  );

  return <ScreenFrame field={field} page={page} />;
}
