import { Preset, TypedRun } from './types';

export const TYPED_DAYS_BACK = 30;

export function typedRunEnd(d: TypedRun): number {
  return d.start + d.seconds;
}

/** Seconds per kilometre. */
export function typedRunPace(d: TypedRun): number {
  return d.metres === 0 ? 0 : Math.round((d.seconds * 1000) / d.metres);
}

/** What is wrong with the numbers themselves, or null. */
export function typedRunProblem(d: TypedRun): string | null {
  if (d.name.trim().length === 0) return 'Give it a name.';
  if (d.seconds < 60 || d.seconds > 12 * 3600) return 'Duration must be 1 minute to 12 hours.';
  if (d.metres < 10 || d.metres > 200_000) return 'Distance must be 0.01 to 200 km.';
  const minutes = Math.floor((d.seconds + 59) / 60);
  if (d.steps < minutes || d.steps > d.seconds * 5) {
    return `Steps must be ${minutes} to ${d.seconds * 5} for this duration.`;
  }
  if (d.averageHr < 50 || d.averageHr > 220) return 'Average heart rate must be 50 to 220.';
  if (d.maxHr < d.averageHr || d.maxHr > 230) {
    return 'Highest heart rate must be from the average up to 230.';
  }
  return null;
}

/** What is wrong with its place in the list or in time, or null. */
export function typedRunProblemIn(d: TypedRun, all: TypedRun[], now: number): string | null {
  const p = typedRunProblem(d);
  if (p !== null) return p;
  if (typedRunEnd(d) > now) return 'It ends in the future.';
  if (d.start < now - TYPED_DAYS_BACK * 86400) {
    return `It is more than ${TYPED_DAYS_BACK} days ago.`;
  }
  for (const o of all) {
    if (o.id !== d.id && o.start < typedRunEnd(d) && d.start < typedRunEnd(o)) {
      return `It overlaps ${o.name}.`;
    }
  }
  return null;
}

export function typedRunToPreset(d: TypedRun): Preset {
  const minutes = Math.floor((d.seconds + 59) / 60);
  return {
    id: `typed-${d.id}`,
    name: d.name,
    stages: [
      {
        run: d.run,
        minutes,
        cadence: Math.max(1, Math.round((d.steps * 60) / d.seconds)),
        targetHr: d.averageHr,
      },
    ],
    natural: true,
    variation: 0,
    seed: 1,
    sampleSeconds: 10,
    writeSession: true,
    writeDistance: true,
    restingHr: 65,
    maxHr: 185,
    fitness: 42,
    watchTest: null,
    typed: { ...d },
    walkStepCm: 75,
    runStepCm: 100,
  };
}

/** A copy on the nearest earlier day, at the same time, where it fits; else on the same day. */
export function duplicateTypedRun(d: TypedRun, all: TypedRun[], newId: string, now: number): TypedRun {
  const copy: TypedRun = { ...d, id: newId };
  for (let back = 1; back < TYPED_DAYS_BACK; back++) {
    const dt = new Date(d.start * 1000);
    dt.setDate(dt.getDate() - back);
    copy.start = Math.floor(dt.getTime() / 1000);
    if (typedRunProblemIn(copy, all, now) === null) return copy;
  }
  copy.start = d.start;
  return copy;
}

function at(
  id: string,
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
): TypedRun {
  const dt = new Date(now * 1000);
  dt.setDate(dt.getDate() - daysAgo);
  dt.setHours(hour, minute, 0, 0);
  return {
    id,
    name,
    run,
    start: Math.floor(dt.getTime() / 1000),
    metres,
    seconds,
    steps,
    averageHr,
    maxHr,
  };
}

/** A new entry with everyday numbers: yesterday morning, 5 km. */
export function freshTypedRun(id: string, now: number): TypedRun {
  return at(id, now, 1, 6, 30, 'Run', true, 5000, 1800, 4900, 146, 165);
}

/** Eight runs and walks over the last two weeks. */
export function readyTypedSet(now: number): TypedRun[] {
  return [
    at(`r${now}-0`, now, 1, 6, 10, 'Morning run', true, 5200, 1716, 4700, 149, 168),
    at(`r${now}-1`, now, 2, 18, 20, 'Evening walk', false, 3000, 2160, 4050, 99, 115),
    at(`r${now}-2`, now, 4, 5, 55, 'Tempo run', true, 7000, 2100, 5950, 162, 180),
    at(`r${now}-3`, now, 5, 18, 5, 'Afternoon walk', false, 2200, 1620, 3000, 96, 110),
    at(`r${now}-4`, now, 7, 5, 40, 'Long run', true, 12000, 4320, 11500, 150, 171),
    at(`r${now}-5`, now, 9, 6, 15, 'Easy run', true, 5000, 1850, 4850, 138, 152),
    at(`r${now}-6`, now, 11, 18, 30, 'Hill run', true, 6400, 2240, 6200, 158, 182),
    at(`r${now}-7`, now, 13, 17, 50, 'Evening walk', false, 4000, 2820, 5380, 101, 118),
  ];
}
