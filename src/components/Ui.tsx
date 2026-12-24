import React from 'react';
import { formatCount, formatKm } from '../core/format';
import { Plan } from '../core/plan';
import { isHoldPreset } from '../core/preset';

export function ScreenFrame({
  field,
  page,
  footer,
}: {
  field: React.ReactNode;
  page: React.ReactNode;
  footer?: React.ReactNode;
}) {
  return (
    <div className="flex h-full justify-center bg-[var(--color-ground)]">
      <div className="flex h-full w-full max-w-[540px] flex-col bg-[var(--color-ground)] shadow-[0_0_40px_rgba(14,63,72,0.08)]">
        <div className="no-scrollbar flex-1 overflow-y-auto">
          <div className="bg-[var(--color-field)] px-5 pt-3 pb-5 text-[var(--color-on-field)]">
            {field}
          </div>
          <div className="px-5 pb-8">{page}</div>
        </div>
        {footer}
      </div>
    </div>
  );
}

export function TabBar({
  active,
  onSelect,
}: {
  active: 0 | 1 | 2;
  onSelect: (tab: 0 | 1 | 2) => void;
}) {
  const labels = ['Tests', 'Written', 'Arrived'] as const;
  return (
    <div className="shrink-0 border-t border-[var(--color-line)] bg-[var(--color-ground)] px-3 py-1.5">
      <div className="flex gap-1">
        {labels.map((label, i) => {
          const on = active === i;
          return (
            <button
              key={label}
              type="button"
              onClick={() => onSelect(i as 0 | 1 | 2)}
              aria-current={on ? 'page' : undefined}
              className={`min-h-[48px] flex-1 cursor-pointer rounded-full text-[15px] font-medium transition-colors ${
                on
                  ? 'bg-[var(--color-tonal)] text-[var(--color-action)]'
                  : 'bg-transparent text-[var(--color-soft)] hover:bg-[var(--color-tonal)]/50'
              }`}
            >
              {label}
            </button>
          );
        })}
      </div>
    </div>
  );
}

export function SampleDataFooter() {
  return (
    <div className="shrink-0 border-t border-[var(--color-line)] bg-[var(--color-ground)] py-2 text-center text-[13px] text-[var(--color-soft)]">
      Sample data
    </div>
  );
}

export function FieldTitle({
  children,
  size = 24,
  right,
  onBack,
}: {
  children: React.ReactNode;
  size?: number;
  right?: React.ReactNode;
  onBack?: () => void;
}) {
  return (
    <div className="flex min-h-[48px] items-center gap-2">
      {onBack && (
        <button
          type="button"
          onClick={onBack}
          aria-label="Back"
          className="-ml-2 flex h-10 w-10 shrink-0 cursor-pointer items-center justify-center rounded-xl text-[var(--color-on-field)] transition-colors hover:bg-[var(--color-field-tonal)]"
        >
          <span className="text-[20px] leading-none" aria-hidden="true">
            &#8592;
          </span>
        </button>
      )}
      <h1
        className="flex-1 font-medium leading-tight text-[var(--color-on-field)]"
        style={{ fontSize: size }}
      >
        {children}
      </h1>
      {right}
    </div>
  );
}

export function SimulatedTag({ onField = false }: { onField?: boolean }) {
  const color = onField ? 'var(--color-field-heart)' : 'var(--color-heart)';
  return (
    <span
      className="ml-2 inline-flex shrink-0 items-center rounded border px-[7px] py-[3px] text-[11px] font-medium tracking-[0.05em]"
      style={{ color, borderColor: color }}
    >
      SIMULATED
    </span>
  );
}

export function SimulatedName({
  name,
  size = 24,
  onField = false,
}: {
  name: string;
  size?: number;
  onField?: boolean;
}) {
  return (
    <div className="flex items-center">
      <div
        className="flex-1 font-medium leading-tight"
        style={{
          fontSize: size,
          color: onField ? 'var(--color-on-field)' : 'var(--color-ink)',
        }}
      >
        {name}
      </div>
      <SimulatedTag onField={onField} />
    </div>
  );
}

export function Panel({
  children,
  className = '',
  onClick,
}: {
  children: React.ReactNode;
  className?: string;
  onClick?: () => void;
}) {
  if (onClick) {
    return (
      <div
        role="button"
        tabIndex={0}
        onClick={onClick}
        onKeyDown={(e) => {
          if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault();
            onClick();
          }
        }}
        className={`mt-2.5 cursor-pointer rounded-[14px] bg-[var(--color-panel)] px-4 py-3.5 transition-colors hover:brightness-[0.98] ${className}`}
      >
        {children}
      </div>
    );
  }
  return (
    <div className={`mt-2.5 rounded-[14px] bg-[var(--color-panel)] px-4 py-3.5 ${className}`}>
      {children}
    </div>
  );
}

export function Heading({
  children,
  right,
  className = '',
}: {
  children: React.ReactNode;
  right?: React.ReactNode;
  className?: string;
}) {
  return (
    <div className={`mt-[22px] flex items-center ${className}`}>
      <h2 className="flex-1 text-[19px] font-medium text-[var(--color-ink)]">{children}</h2>
      {right}
    </div>
  );
}

export function ActionButton({
  children,
  main = false,
  onField = false,
  wide = false,
  disabled = false,
  className = '',
  onClick,
  ariaLabel,
}: {
  children: React.ReactNode;
  main?: boolean;
  onField?: boolean;
  wide?: boolean;
  disabled?: boolean;
  className?: string;
  onClick?: (e: React.MouseEvent<HTMLButtonElement>) => void;
  ariaLabel?: string;
}) {
  const palette = onField
    ? main
      ? 'bg-[var(--color-on-field)] text-[var(--color-field)]'
      : 'bg-[var(--color-field-tonal)] text-[var(--color-on-field)]'
    : main
      ? 'bg-[var(--color-action)] text-[var(--color-on-action)]'
      : 'bg-[var(--color-tonal)] text-[var(--color-action)]';

  return (
    <button
      type="button"
      disabled={disabled}
      aria-label={ariaLabel}
      onClick={onClick}
      className={`min-h-[48px] cursor-pointer rounded-xl px-4 py-1.5 text-[15px] font-medium transition-opacity hover:opacity-90 active:opacity-80 disabled:cursor-not-allowed disabled:opacity-50 ${palette} ${wide ? 'w-full' : ''} ${className}`}
    >
      {children}
    </button>
  );
}

export function Segments({
  labels,
  chosen,
  onField = false,
  onPick,
  className = '',
}: {
  labels: string[];
  chosen: number;
  onField?: boolean;
  onPick: (index: number) => void;
  className?: string;
}) {
  return (
    <div
      className={`mt-2 flex rounded-xl ${
        onField ? 'bg-[var(--color-field-tonal)]' : 'bg-[var(--color-tonal)]'
      } ${className}`}
    >
      {labels.map((label, i) => {
        const on = i === chosen;
        const styleClass = onField
          ? on
            ? 'bg-[var(--color-on-field)] text-[var(--color-field)]'
            : 'text-[var(--color-on-field)]'
          : on
            ? 'bg-[var(--color-action)] text-[var(--color-on-action)]'
            : 'text-[var(--color-action)]';
        return (
          <button
            key={label}
            type="button"
            aria-pressed={on}
            onClick={() => onPick(i)}
            className={`min-h-[48px] flex-1 cursor-pointer truncate rounded-xl px-1 text-[15px] font-medium transition-colors ${styleClass}`}
          >
            {label}
          </button>
        );
      })}
    </div>
  );
}

export function StatCell({
  value,
  unit = '',
  label,
  size = 30,
  onField = false,
}: {
  value: string;
  unit?: string;
  label: string;
  size?: number;
  onField?: boolean;
}) {
  const soft = onField ? 'var(--color-field-soft)' : 'var(--color-soft)';
  const fg = onField ? 'var(--color-on-field)' : 'var(--color-ink)';
  return (
    <div className="min-w-0 flex-1">
      <div className="flex items-baseline whitespace-nowrap">
        <span
          className="figure-font font-bold leading-none"
          style={{ fontSize: size, color: fg }}
        >
          {value}
        </span>
        {unit && (
          <span
            className="ml-[3px] whitespace-nowrap"
            style={{ fontSize: Math.max(12, size * 0.5), color: soft }}
          >
            {unit}
          </span>
        )}
      </div>
      <div className="mt-0.5 text-[13px]" style={{ color: soft }}>
        {label}
      </div>
    </div>
  );
}

export function PlanStats({
  plan,
  minutes,
  onField = false,
  size = 30,
  className = '',
}: {
  plan: Plan;
  minutes: number;
  onField?: boolean;
  size?: number;
  className?: string;
}) {
  const hold = isHoldPreset(plan.preset);
  const sp = hold ? size * 0.78 : size;
  return (
    <div className={`mt-3.5 flex gap-2 ${className}`}>
      <StatCell
        value={formatCount(plan.totalSteps(minutes))}
        label="Steps"
        size={sp}
        onField={onField}
      />
      <StatCell
        value={formatKm(plan.totalMetres(minutes), 2)}
        unit="km"
        label="Distance"
        size={sp}
        onField={onField}
      />
      <StatCell
        value={plan.averageHr(0, minutes).toFixed(1)}
        unit="bpm"
        label="Average"
        size={sp}
        onField={onField}
      />
      {hold && (
        <StatCell
          value={String(plan.percentOnTarget(minutes))}
          unit="%"
          label="On target"
          size={sp}
          onField={onField}
        />
      )}
    </div>
  );
}
