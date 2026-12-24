import { Preset, Stage, WatchTestKind } from './types';
import { typedRunProblem } from './typedRun';

export const MAX_TOTAL_MINUTES = 12 * 60;
export const HOLD_BAND = 5;

export function emptyPreset(): Preset {
  return {
    id: '',
    name: '',
    stages: [],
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
    typed: null,
    walkStepCm: 75,
    runStepCm: 100,
  };
}

export function totalMinutes(p: Preset): number {
  return p.stages.reduce((acc, s) => acc + s.minutes, 0);
}

export function runMinutes(p: Preset): number {
  return p.stages.reduce((acc, s) => acc + (s.run ? s.minutes : 0), 0);
}

/** A test counts as a run when at least half of it is running. */
export function isRunPreset(p: Preset): boolean {
  const run = runMinutes(p);
  return run > 0 && run * 2 >= totalMinutes(p);
}

export function totalSeconds(p: Preset): number {
  return p.typed ? p.typed.seconds : totalMinutes(p) * 60;
}

export function isHoldPreset(p: Preset): boolean {
  return p.watchTest === 'hold';
}

export function stageAt(p: Preset, minute: number): Stage {
  let t = 0;
  for (const s of p.stages) {
    t += s.minutes;
    if (minute < t) return s;
  }
  return p.stages[p.stages.length - 1];
}

/** One of the watch's tests. Minutes are ignored for the 2-minute quick check. */
export function watchPreset(test: WatchTestKind, minutes: number, target: number): Preset {
  const p = emptyPreset();
  p.id = `watch-${test}`;
  p.watchTest = test;
  p.sampleSeconds = 1;
  if (test === 'quick') {
    p.name = 'Quick check';
    p.stages.push({ run: false, minutes: 2, cadence: 110, targetHr: 0 });
  } else if (test === 'walk') {
    p.name = `Walk, ${minutes} min`;
    p.stages.push({ run: false, minutes, cadence: 110, targetHr: 0 });
  } else if (test === 'run') {
    p.name = `Run, ${minutes} min`;
    p.stages.push({ run: true, minutes, cadence: 164, targetHr: 0 });
  } else {
    p.name = `Hold ${target} bpm, ${minutes} min`;
    p.stages.push({ run: false, minutes, cadence: 120, targetHr: target });
  }
  return p;
}

/** Returns a plain-language problem, or null when the preset can be written. */
export function presetProblem(p: Preset): string | null {
  if (p.typed) return typedRunProblem(p.typed);
  if (p.name.trim().length === 0) return 'Give the test a name.';
  if (p.stages.length === 0) return 'Add at least one stage.';
  for (let i = 0; i < p.stages.length; i++) {
    const s = p.stages[i];
    const at = `Stage ${i + 1}: `;
    if (s.minutes < 1 || s.minutes > MAX_TOTAL_MINUTES) return `${at}minutes must be 1 to 720.`;
    if (s.cadence < 1 || s.cadence > 300) return `${at}steps per minute must be 1 to 300.`;
    if (s.targetHr !== 0 && (s.targetHr < 30 || s.targetHr > 230)) {
      return `${at}heart rate must be 30 to 230, or empty.`;
    }
  }
  if (totalMinutes(p) > MAX_TOTAL_MINUTES) return 'A test can last 12 hours at most.';
  if (p.restingHr < 30 || p.restingHr > 120) return 'Resting heart rate must be 30 to 120.';
  if (p.maxHr < 120 || p.maxHr > 230) return 'Maximum heart rate must be 120 to 230.';
  if (p.fitness < 15 || p.fitness > 90) return 'Fitness (VO2 max) must be 15 to 90.';
  if (p.walkStepCm < 20 || p.walkStepCm > 150) return 'Walking step length must be 20 to 150 cm.';
  if (p.runStepCm < 20 || p.runStepCm > 250) return 'Running step length must be 20 to 250 cm.';
  if (p.variation < 0 || p.variation > 15) return 'Variation must be 0 to 15 bpm.';
  if (p.sampleSeconds < 1 || p.sampleSeconds > 60) return 'Heart rate interval must be 1 to 60 seconds.';
  return null;
}

export function copyPreset(p: Preset): Preset {
  return JSON.parse(JSON.stringify(p)) as Preset;
}

function makePreset(id: string, name: string, stages: Stage[]): Preset {
  const p = emptyPreset();
  p.id = id;
  p.name = name;
  p.stages = stages;
  return p;
}

export function defaultPresets(): Preset[] {
  const exact = makePreset('exact-check', 'Exact numbers check', [
    { run: false, minutes: 10, cadence: 100, targetHr: 100 },
    { run: true, minutes: 10, cadence: 160, targetHr: 150 },
  ]);
  exact.natural = false;
  return [
    makePreset('brisk-walk', 'Brisk walk', [
      { run: false, minutes: 5, cadence: 100, targetHr: 0 },
      { run: false, minutes: 20, cadence: 120, targetHr: 0 },
      { run: false, minutes: 5, cadence: 95, targetHr: 0 },
    ]),
    makePreset('steady-run', 'Steady run', [
      { run: false, minutes: 5, cadence: 115, targetHr: 0 },
      { run: true, minutes: 20, cadence: 162, targetHr: 0 },
      { run: false, minutes: 5, cadence: 100, targetHr: 0 },
    ]),
    makePreset('run-intervals', 'Run intervals', [
      { run: false, minutes: 5, cadence: 115, targetHr: 0 },
      { run: true, minutes: 3, cadence: 172, targetHr: 0 },
      { run: false, minutes: 2, cadence: 105, targetHr: 0 },
      { run: true, minutes: 3, cadence: 172, targetHr: 0 },
      { run: false, minutes: 2, cadence: 105, targetHr: 0 },
      { run: true, minutes: 3, cadence: 172, targetHr: 0 },
      { run: false, minutes: 5, cadence: 100, targetHr: 0 },
    ]),
    exact,
  ];
}
