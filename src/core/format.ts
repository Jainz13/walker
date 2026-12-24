import { Plan } from './plan';
import { isHoldPreset } from './preset';
import { Written } from './types';

export function formatCount(n: number): string {
  return Math.round(n).toLocaleString();
}

export function formatKm(metres: number, places = 2): string {
  return (metres / 1000).toFixed(places);
}

export function formatKmWithUnit(metres: number): string {
  return `${(metres / 1000).toFixed(2)} km`;
}

export function formatClock(seconds: number): string {
  const s = Math.max(0, Math.round(seconds));
  const h = Math.floor(s / 3600);
  const m = Math.floor(s / 60) % 60;
  const sec = s % 60;
  const pad = (n: number) => String(n).padStart(2, '0');
  return s >= 3600 ? `${h}:${pad(m)}:${pad(sec)}` : `${Math.floor(s / 60)}:${pad(sec)}`;
}

export function formatDay(epochSecond: number): string {
  return new Date(epochSecond * 1000).toLocaleDateString(undefined, {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
  });
}

export function formatMonthYear(epochSecond: number): string {
  return new Date(epochSecond * 1000).toLocaleDateString(undefined, {
    month: 'long',
    year: 'numeric',
  });
}

export function formatTime(epochSecond: number): string {
  return new Date(epochSecond * 1000).toLocaleTimeString(undefined, {
    hour: 'numeric',
    minute: '2-digit',
  });
}

export function formatWhen(epochSecond: number): string {
  return `${formatDay(epochSecond)}, ${formatTime(epochSecond)}`;
}

export function formatTotals(p: Plan, minutes: number): string {
  return `${minutes} min, ${formatCount(p.totalSteps(minutes))} steps, ${formatKmWithUnit(p.totalMetres(minutes))}`;
}

export function formatHeart(p: Plan, minutes: number): string {
  return (
    `Heart rate ${p.minHr(minutes)} to ${p.maxHr(minutes)}, average ${p.averageHr(0, minutes).toFixed(1)} bpm` +
    (isHoldPreset(p.preset) ? `, on target ${p.percentOnTarget(minutes)}%` : '')
  );
}

export function writtenEnd(w: Written): number {
  const totalSec = w.preset.typed ? w.preset.typed.seconds : w.preset.stages.reduce((a, s) => a + s.minutes, 0) * 60;
  return w.start + Math.min(w.minutesWritten * 60, totalSec);
}

export function writtenLabel(w: Written): string {
  if (w.status === 'done') return 'Simulated, in local Health Connect store';
  if (w.status === 'stopped') return 'Simulated, stopped early';
  if (w.status === 'failed') return 'Not fully written';
  if (w.status === 'removed') return 'Removed from Health Connect';
  return 'Running';
}

export function toDateInputValue(epochSecond: number): string {
  const d = new Date(epochSecond * 1000);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function toTimeInputValue(epochSecond: number): string {
  const d = new Date(epochSecond * 1000);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function applyDateInput(epochSecond: number, value: string): number {
  const [y, m, d] = value.split('-').map(Number);
  if (!y || !m || !d) return epochSecond;
  const dt = new Date(epochSecond * 1000);
  dt.setFullYear(y, m - 1, d);
  return Math.floor(dt.getTime() / 1000);
}

export function applyTimeInput(epochSecond: number, value: string): number {
  const [h, m] = value.split(':').map(Number);
  if (Number.isNaN(h) || Number.isNaN(m)) return epochSecond;
  const dt = new Date(epochSecond * 1000);
  dt.setHours(h, m, 0, 0);
  return Math.floor(dt.getTime() / 1000);
}
