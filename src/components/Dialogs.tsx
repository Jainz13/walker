import React, { useState } from 'react';
import {
  applyDateInput,
  applyTimeInput,
  formatHeart,
  formatTotals,
  toDateInputValue,
  toTimeInputValue,
} from '../core/format';
import { buildPlan } from '../core/plan';
import { copyPreset, totalMinutes } from '../core/preset';
import { savedName, TITLE_LONGEST } from '../core/titles';
import { Preset } from '../core/types';
import { ActionButton } from './Ui';

export function Modal({
  title,
  onClose,
  children,
}: {
  title: string;
  onClose: () => void;
  children: React.ReactNode;
}) {
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
      onClick={onClose}
    >
      <div
        className="w-full max-w-[420px] rounded-[18px] bg-[var(--color-panel)] p-5 text-[var(--color-ink)] shadow-xl"
        onClick={(e) => e.stopPropagation()}
      >
        <h3 className="text-[19px] font-medium">{title}</h3>
        {children}
      </div>
    </div>
  );
}

export function AlertModal({
  title,
  message,
  onClose,
  actions,
}: {
  title: string;
  message: string;
  onClose: () => void;
  actions?: Array<{ label: string; main?: boolean; onClick: () => void }>;
}) {
  return (
    <Modal title={title} onClose={onClose}>
      <p className="mt-2 whitespace-pre-line text-[15px] leading-relaxed text-[var(--color-soft)]">
        {message}
      </p>
      <div className="mt-5 flex flex-wrap justify-end gap-2">
        {actions ? (
          actions.map((a) => (
            <ActionButton key={a.label} main={a.main} onClick={a.onClick}>
              {a.label}
            </ActionButton>
          ))
        ) : (
          <ActionButton main onClick={onClose}>
            OK
          </ActionButton>
        )}
      </div>
    </Modal>
  );
}

export function WriteTestModal({
  preset,
  mode,
  onClose,
  onWriteNow,
  onWriteAt,
  onStartLive,
}: {
  preset: Preset;
  mode: 'write' | 'live';
  onClose: () => void;
  onWriteNow: (named: Preset) => void;
  onWriteAt: (named: Preset, start: number) => void;
  onStartLive: (named: Preset) => void;
}) {
  const [name, setName] = useState(preset.name);
  const [pickingStart, setPickingStart] = useState(false);
  const mins = totalMinutes(preset);
  const [startEpoch, setStartEpoch] = useState(() =>
    Math.floor(Date.now() / 1000) - mins * 60,
  );
  const plan = buildPlan(preset);

  const preview = preset.writeSession
    ? `Saved as "${savedName(name, preset.name)}"`
    : 'This test saves no workout, so the name shows only in this app.';

  const namedPreset = (): Preset => {
    const n = copyPreset(preset);
    n.name = savedName(name, preset.name);
    return n;
  };

  if (pickingStart) {
    return (
      <Modal title="Choose start time" onClose={onClose}>
        <p className="mt-1 text-[14px] text-[var(--color-soft)]">
          Pick when "{savedName(name, preset.name)}" started ({mins} min).
        </p>
        <div className="mt-4 flex flex-col gap-3">
          <label className="flex flex-col gap-1 text-[14px] text-[var(--color-soft)]">
            Date
            <input
              type="date"
              value={toDateInputValue(startEpoch)}
              max={toDateInputValue(Math.floor(Date.now() / 1000))}
              onChange={(e) => setStartEpoch(applyDateInput(startEpoch, e.target.value))}
              className="min-h-[44px] rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-3 text-[16px] text-[var(--color-ink)]"
            />
          </label>
          <label className="flex flex-col gap-1 text-[14px] text-[var(--color-soft)]">
            Time
            <input
              type="time"
              value={toTimeInputValue(startEpoch)}
              onChange={(e) => setStartEpoch(applyTimeInput(startEpoch, e.target.value))}
              className="min-h-[44px] rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-3 text-[16px] text-[var(--color-ink)]"
            />
          </label>
        </div>
        <div className="mt-5 flex justify-end gap-2">
          <ActionButton onClick={() => setPickingStart(false)}>Back</ActionButton>
          <ActionButton main onClick={() => onWriteAt(namedPreset(), startEpoch)}>
            Write
          </ActionButton>
        </div>
      </Modal>
    );
  }

  return (
    <Modal title={mode === 'write' ? 'Write this test' : 'Run this test live'} onClose={onClose}>
      <p className="mt-2 whitespace-pre-line text-[15px] leading-relaxed text-[var(--color-soft)]">
        {mode === 'write'
          ? `${formatTotals(plan, plan.minutes)}\n${formatHeart(plan, plan.minutes)}\n\nIt goes in as finished, all at once.`
          : `Each minute is written as it passes, for ${mins} minutes.`}
      </p>
      <label className="mt-4 block">
        <span className="text-[14px] font-medium text-[var(--color-soft)]">Name</span>
        <input
          type="text"
          value={name}
          maxLength={TITLE_LONGEST}
          onChange={(e) => setName(e.target.value)}
          className="mt-1 min-h-[44px] w-full rounded-lg border border-[var(--color-line)] bg-[var(--color-ground)] px-3 text-[16px] text-[var(--color-ink)] focus:border-[var(--color-action)] focus:outline-none"
        />
        <span className="mt-1.5 block text-[13px] text-[var(--color-soft)]">{preview}</span>
      </label>
      <div className="mt-5 flex flex-wrap justify-end gap-2">
        <ActionButton onClick={onClose}>Cancel</ActionButton>
        {mode === 'write' ? (
          <>
            <ActionButton onClick={() => setPickingStart(true)}>Choose start</ActionButton>
            <ActionButton main onClick={() => onWriteNow(namedPreset())}>
              End it now
            </ActionButton>
          </>
        ) : (
          <ActionButton main onClick={() => onStartLive(namedPreset())}>
            Start
          </ActionButton>
        )}
      </div>
    </Modal>
  );
}

export function Toast({ message }: { message: string | null }) {
  if (!message) return null;
  return (
    <div className="pointer-events-none fixed bottom-20 left-1/2 z-50 -translate-x-1/2 rounded-full bg-[var(--color-ink)] px-5 py-2.5 text-[14px] font-medium text-[var(--color-ground)] shadow-lg">
      {message}
    </div>
  );
}
