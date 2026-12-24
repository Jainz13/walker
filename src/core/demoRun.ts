import { heartCurveShape } from './heartCurve';
import { JavaRandom } from './javaRandom';
import { DemoRun } from './types';

export const DEMO_LONGEST_NAME = 60;

export function demoPace(d: DemoRun): number {
  return d.metres === 0 ? 0 : Math.round((d.seconds * 1000) / d.metres);
}

export function demoCadence(d: DemoRun): number {
  return d.seconds === 0 ? 0 : Math.round((d.steps * 60) / d.seconds);
}

export function demoProblem(d: DemoRun): string | null {
  if (d.name.trim().length === 0) return 'Give it a name.';
  if (d.metres < 100 || d.metres > 200_000) return 'Distance must be 0.1 to 200 km.';
  if (d.seconds < 60 || d.seconds > 24 * 3600) return 'Duration must be 1 minute to 24 hours.';
  if (d.steps < 1 || d.steps > 300_000) return 'Steps must be 1 to 300,000.';
  if (d.averageHr < 50 || d.averageHr > 220) return 'Average heart rate must be 50 to 220.';
  if (d.maxHr < d.averageHr || d.maxHr > 230) {
    return 'Highest heart rate must be at least the average, and 230 at most.';
  }
  return null;
}

export function demoHeartRate(d: DemoRun, points: number): number[] {
  const shape = heartCurveShape(points, d.seed);
  let top = 0;
  let gap = 0;
  for (const s of shape) top = Math.max(top, s);
  for (const s of shape) gap += (top - s) / points;
  const out = new Array<number>(points);
  for (let i = 0; i < points; i++) {
    out[i] = Math.max(
      45,
      Math.round(gap === 0 ? d.averageHr : d.maxHr - ((d.maxHr - d.averageHr) * (top - shape[i])) / gap),
    );
  }
  return out;
}

export function demoSplits(d: DemoRun): number[] {
  const n = Math.floor((d.metres + 999) / 1000);
  const weight = new Array<number>(n);
  let all = 0;
  const r = new JavaRandom(d.seed + 7);
  for (let i = 0; i < n; i++) {
    weight[i] = Math.min(1000, d.metres - i * 1000) * (1 + (r.nextDouble() - 0.5) * 0.09);
    all += weight[i];
  }
  const out = new Array<number>(n);
  let done = 0;
  let before = 0;
  for (let i = 0; i < n; i++) {
    done += weight[i];
    const upTo = i === n - 1 ? d.seconds : Math.round((d.seconds * done) / all);
    out[i] = upTo - before;
    before = upTo;
  }
  return out;
}

export function demoClock(seconds: number): string {
  const h = Math.floor(seconds / 3600);
  const m = Math.floor(seconds / 60) % 60;
  const s = seconds % 60;
  const pad = (n: number) => String(n).padStart(2, '0');
  return seconds >= 3600 ? `${h}:${pad(m)}:${pad(s)}` : `${Math.floor(seconds / 60)}:${pad(s)}`;
}

function addSample(
  l: DemoRun[],
  now: number,
  daysAgo: number,
  hour: number,
  minute: number,
  name: string,
  run: boolean,
  metres: number,
  seconds: number,
  steps: number,
  averageHr: number,
  maxHr: number,
) {
  const dt = new Date(now * 1000);
  dt.setDate(dt.getDate() - daysAgo);
  dt.setHours(hour, minute, 0, 0);
  const idx = l.length;
  l.push({
    id: `d${now}-${idx}`,
    name,
    run,
    start: Math.floor(dt.getTime() / 1000),
    seconds,
    metres,
    steps,
    averageHr,
    maxHr,
    seed: 31 * idx + 5,
  });
}

/** About three weeks of runs and walks, the newest yesterday. */
export function demoSamples(now: number): DemoRun[] {
  const l: DemoRun[] = [];
  addSample(l, now, 1, 6, 12, 'Morning run', true, 6240, 2061, 5610, 148, 166);
  addSample(l, now, 2, 18, 5, 'Evening walk', false, 3410, 2418, 4580, 98, 114);
  addSample(l, now, 3, 5, 58, 'Tempo run', true, 8050, 2392, 6820, 161, 179);
  addSample(l, now, 5, 6, 20, 'Easy run', true, 5120, 1843, 4870, 139, 153);
  addSample(l, now, 6, 5, 41, 'Long run', true, 14300, 5034, 13480, 151, 172);
  addSample(l, now, 8, 19, 2, 'Walk after dinner', false, 2680, 1987, 3650, 94, 109);
  addSample(l, now, 9, 6, 8, 'Morning run', true, 6480, 2170, 5890, 147, 165);
  addSample(l, now, 11, 18, 34, 'Hill run', true, 7260, 2519, 7050, 158, 181);
  addSample(l, now, 13, 5, 49, 'Long run', true, 12150, 4338, 11590, 149, 169);
  addSample(l, now, 15, 6, 15, 'Easy run', true, 5010, 1836, 4850, 138, 151);
  addSample(l, now, 17, 17, 55, 'Evening walk', false, 4120, 2905, 5530, 101, 118);
  addSample(l, now, 20, 6, 3, '5 km run', true, 5000, 1522, 4310, 164, 183);
  return l;
}
