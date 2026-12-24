import { formatCount, formatKmWithUnit } from '../core/format';
import { buildPlan, Plan } from '../core/plan';
import { isHoldPreset, isRunPreset } from '../core/preset';
import { formatTitle } from '../core/titles';
import { APP_PACKAGE, EntryKind, EntryKindValue, HealthEntry, TypedRun, Written } from '../core/types';
import { store } from './storage';

export interface StoredRecord {
  id: string;
  testId: string;
  kind: EntryKindValue;
  start: number;
  end: number;
  source: string;
  method: string;
  device: string;
  steps?: number;
  metres?: number;
  samples?: Array<{ time: number; bpm: number }>;
  exerciseType?: string;
  title?: string;
}

const RECORDS_KEY = 'walksim_hc_records';

function readRecords(): StoredRecord[] {
  try {
    const raw = localStorage.getItem(RECORDS_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw) as StoredRecord[];
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function writeRecords(records: StoredRecord[]): void {
  localStorage.setItem(RECORDS_KEY, JSON.stringify(records));
}

export function buildMinuteRecords(
  w: Written,
  plan: Plan,
  fromMinute: number,
  toMinute: number,
): StoredRecord[] {
  const out: StoredRecord[] = [];
  for (let m = fromMinute; m < toMinute; m++) {
    const s = w.start + m * 60;
    const e = w.start + plan.secondsAt(m + 1);
    out.push({
      id: `${w.id}-s${m}`,
      testId: w.id,
      kind: EntryKind.STEPS,
      start: s,
      end: e,
      source: APP_PACKAGE,
      method: 'Manual entry',
      device: 'no device given',
      steps: plan.steps[m],
    });
    if (w.preset.writeDistance) {
      out.push({
        id: `${w.id}-d${m}`,
        testId: w.id,
        kind: EntryKind.DISTANCE,
        start: s,
        end: e,
        source: APP_PACKAGE,
        method: 'Manual entry',
        device: 'no device given',
        metres: plan.metres[m],
      });
    }
    const a = plan.firstSample(m);
    const b = plan.firstSample(m + 1);
    if (b > a) {
      const samples: Array<{ time: number; bpm: number }> = [];
      for (let i = a; i < b; i++) {
        samples.push({ time: w.start + i * w.preset.sampleSeconds, bpm: plan.bpm[i] });
      }
      out.push({
        id: `${w.id}-h${m}`,
        testId: w.id,
        kind: EntryKind.HEART,
        start: samples[0].time,
        end: samples[samples.length - 1].time,
        source: APP_PACKAGE,
        method: 'Manual entry',
        device: 'no device given',
        samples,
      });
    }
  }
  return out;
}

export function buildSessionRecord(w: Written): StoredRecord {
  const plan = buildPlan(w.preset);
  const type = isHoldPreset(w.preset)
    ? 'Workout'
    : isRunPreset(w.preset)
      ? 'Running'
      : 'Walking';
  return {
    id: `${w.id}-x`,
    testId: w.id,
    kind: EntryKind.EXERCISE,
    start: w.start,
    end: w.start + plan.secondsAt(w.minutesWritten),
    source: APP_PACKAGE,
    method: 'Manual entry',
    device: 'no device given',
    exerciseType: type,
    title: w.title,
  };
}

/** Local browser stand-in for Android Health Connect, using identical record structures. */
export const healthStore = {
  insert(records: StoredRecord[]): void {
    const existing = readRecords();
    const incomingIds = new Set(records.map((r) => r.id));
    const kept = existing.filter((r) => !incomingIds.has(r.id));
    writeRecords([...kept, ...records]);
  },

  removeTest(testId: string): void {
    writeRecords(readRecords().filter((r) => r.testId !== testId));
  },

  removeAll(): void {
    writeRecords([]);
  },

  check(w: Written): { steps: number; records: number; metres: number; bpm: number[] } {
    const rows = readRecords().filter((r) => r.testId === w.id);
    let steps = 0;
    let metres = 0;
    const bpm: number[] = [];
    for (const r of rows) {
      if (r.kind === EntryKind.STEPS) steps += r.steps ?? 0;
      else if (r.kind === EntryKind.DISTANCE) metres += r.metres ?? 0;
      else if (r.kind === EntryKind.HEART && r.samples) {
        for (const s of r.samples) bpm.push(s.bpm);
      }
    }
    return { steps, records: rows.length, metres, bpm };
  },

  arrived(kind: EntryKindValue, from: number, to: number): HealthEntry[] {
    const out: HealthEntry[] = [];
    for (const r of readRecords()) {
      if (r.kind !== kind) continue;
      if (r.end < from || r.start > to) continue;
      if (kind === EntryKind.STEPS) {
        out.push({
          kind,
          start: r.start,
          end: r.end,
          source: r.source,
          method: r.method,
          device: r.device,
          steps: r.steps ?? 0,
          metres: 0,
          readings: 0,
          bpmSum: 0,
          bpmMin: Number.MAX_SAFE_INTEGER,
          bpmMax: 0,
          exercise: '',
        });
      } else if (kind === EntryKind.DISTANCE) {
        out.push({
          kind,
          start: r.start,
          end: r.end,
          source: r.source,
          method: r.method,
          device: r.device,
          steps: 0,
          metres: r.metres ?? 0,
          readings: 0,
          bpmSum: 0,
          bpmMin: Number.MAX_SAFE_INTEGER,
          bpmMax: 0,
          exercise: '',
        });
      } else if (kind === EntryKind.HEART && r.samples) {
        let readings = 0;
        let bpmSum = 0;
        let bpmMin = Number.MAX_SAFE_INTEGER;
        let bpmMax = 0;
        for (const s of r.samples) {
          if (s.time < from || s.time > to) continue;
          readings++;
          bpmSum += s.bpm;
          bpmMin = Math.min(bpmMin, s.bpm);
          bpmMax = Math.max(bpmMax, s.bpm);
        }
        if (readings > 0) {
          out.push({
            kind,
            start: r.start,
            end: r.end,
            source: r.source,
            method: r.method,
            device: r.device,
            steps: 0,
            metres: 0,
            readings,
            bpmSum,
            bpmMin,
            bpmMax,
            exercise: '',
          });
        }
      } else if (kind === EntryKind.EXERCISE) {
        out.push({
          kind,
          start: r.start,
          end: r.end,
          source: r.source,
          method: r.method,
          device: r.device,
          steps: 0,
          metres: 0,
          readings: 0,
          bpmSum: 0,
          bpmMin: Number.MAX_SAFE_INTEGER,
          bpmMax: 0,
          exercise: `${r.exerciseType ?? 'Workout'}${r.title ? `, "${r.title}"` : ''}`,
        });
      }
    }
    return out.sort((a, b) => b.start - a.start);
  },
};

export function groupEntries(all: HealthEntry[]): HealthEntry[][] {
  const map = new Map<string, HealthEntry[]>();
  for (const e of all) {
    const key = `${e.source}\n${e.method}\n${e.device}`;
    const list = map.get(key);
    if (list) list.push(e);
    else map.set(key, [e]);
  }
  return Array.from(map.values());
}

export function sumEntries(list: HealthEntry[]): string {
  let steps = 0;
  let bpm = 0;
  let metres = 0;
  let readings = 0;
  let lo = Number.MAX_SAFE_INTEGER;
  let hi = 0;
  for (const e of list) {
    steps += e.steps;
    metres += e.metres;
    bpm += e.bpmSum;
    readings += e.readings;
    lo = Math.min(lo, e.bpmMin);
    hi = Math.max(hi, e.bpmMax);
  }
  const suffix = list.length === 1 ? ' in 1 entry' : ` in ${formatCount(list.length)} entries`;
  switch (list[0].kind) {
    case EntryKind.STEPS:
      return `${formatCount(steps)} steps${suffix}`;
    case EntryKind.HEART:
      return `${formatCount(readings)} readings, ${lo} to ${hi}, average ${(bpm / readings).toFixed(1)} bpm`;
    case EntryKind.DISTANCE:
      return `${formatKmWithUnit(metres)}${suffix}`;
    default:
      return list.length === 1 ? '1 workout' : `${formatCount(list.length)} workouts`;
  }
}

export function entryValue(e: HealthEntry): string {
  switch (e.kind) {
    case EntryKind.STEPS:
      return `${formatCount(e.steps)} steps`;
    case EntryKind.HEART:
      return e.readings === 1
        ? `${e.bpmMax} bpm`
        : `${e.bpmMin} to ${e.bpmMax} bpm, ${formatCount(e.readings)} readings`;
    case EntryKind.DISTANCE:
      return `${e.metres.toFixed(1)} m`;
    default:
      return e.exercise;
  }
}

export function compareWithPlan(
  plan: Plan,
  w: Written,
  steps: number,
  metres: number,
  bpm: number[],
): string {
  const n = w.minutesWritten;
  const samples = plan.firstSample(n);
  const sum = bpm.reduce((a, b) => a + b, 0);
  let planned = 0;
  for (let i = 0; i < samples; i++) planned += plan.bpm[i];
  const distanceOk = !w.preset.writeDistance || Math.abs(metres - plan.totalMetres(n)) < 0.5;
  if (steps === plan.totalSteps(n) && bpm.length === samples && sum === planned && distanceOk) {
    return `Stored records hold exactly these numbers: ${formatCount(steps)} steps and ${formatCount(samples)} heart rate readings.`;
  }
  return `Stored records hold something different: ${formatCount(steps)} of ${formatCount(plan.totalSteps(n))} steps and ${formatCount(bpm.length)} of ${formatCount(samples)} heart rate readings.`;
}

export function typedMatches(
  d: TypedRun,
  steps: number,
  metres: number,
  bpm: number[],
): boolean {
  let sum = 0;
  let top = 0;
  for (const b of bpm) {
    sum += b;
    top = Math.max(top, b);
  }
  return (
    steps === d.steps &&
    Math.abs(metres - d.metres) < 0.01 &&
    bpm.length > 0 &&
    sum === d.averageHr * bpm.length &&
    top === d.maxHr
  );
}

export function overlappingWritten(start: number, end: number): Written | undefined {
  return store.written().find((w) => {
    if (w.status === 'removed') return false;
    const totalSec = w.preset.typed
      ? w.preset.typed.seconds
      : w.preset.stages.reduce((a, s) => a + s.minutes, 0) * 60;
    const wEnd = w.start + Math.min(w.minutesWritten * 60, totalSec);
    return w.start < end && start < wEnd;
  });
}

export function overlappingForSet(runs: TypedRun[]): Written[] {
  return store.written().filter((w) => {
    if (w.status === 'removed') return false;
    const totalSec = w.preset.typed
      ? w.preset.typed.seconds
      : w.preset.stages.reduce((a, s) => a + s.minutes, 0) * 60;
    const wEnd = w.start + Math.min(w.minutesWritten * 60, totalSec);
    return runs.some((d) => w.start < d.start + d.seconds && d.start < wEnd);
  });
}

export function beginWritten(preset: Written['preset'], start: number): Written {
  const id = `wsim-${Date.now()}-${Math.floor(Math.random() * 1000)}`;
  return {
    id,
    preset,
    start,
    minutesWritten: 0,
    sessionWritten: false,
    status: 'live',
    title: formatTitle(preset.name),
    set: '',
  };
}

export function writeWholeTest(w: Written): Written {
  const plan = buildPlan(w.preset);
  const done: Written = {
    ...w,
    minutesWritten: plan.minutes,
    sessionWritten: w.preset.writeSession,
    status: 'done',
  };
  const records = buildMinuteRecords(done, plan, 0, plan.minutes);
  if (done.sessionWritten) {
    records.push(buildSessionRecord(done));
  }
  healthStore.insert(records);
  store.saveWritten(done);
  return done;
}
