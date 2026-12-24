export type WatchTestKind = 'quick' | 'walk' | 'run' | 'hold';

export type WrittenStatus = 'live' | 'done' | 'stopped' | 'failed' | 'removed';

export interface Stage {
  run: boolean;
  minutes: number;
  /** Steps per minute. */
  cadence: number;
  /** Heart rate to settle at, or 0 to work it out from the effort. */
  targetHr: number;
}

export interface TypedRun {
  id: string;
  name: string;
  run: boolean;
  /** Epoch second */
  start: number;
  seconds: number;
  metres: number;
  steps: number;
  averageHr: number;
  maxHr: number;
}

export interface Preset {
  id: string;
  name: string;
  stages: Stage[];
  natural: boolean;
  variation: number;
  seed: number;
  sampleSeconds: number;
  writeSession: boolean;
  writeDistance: boolean;
  restingHr: number;
  maxHr: number;
  fitness: number;
  watchTest: WatchTestKind | null;
  typed: TypedRun | null;
  walkStepCm: number;
  runStepCm: number;
}

export interface Written {
  id: string;
  preset: Preset;
  /** Epoch second */
  start: number;
  minutesWritten: number;
  sessionWritten: boolean;
  status: WrittenStatus;
  title: string;
  set: string;
}

export interface DemoRun {
  id: string;
  name: string;
  run: boolean;
  /** Epoch second */
  start: number;
  seconds: number;
  metres: number;
  steps: number;
  averageHr: number;
  maxHr: number;
  seed: number;
}

export const EntryKind = {
  STEPS: 0,
  HEART: 1,
  DISTANCE: 2,
  EXERCISE: 3,
} as const;

export type EntryKindValue = (typeof EntryKind)[keyof typeof EntryKind];

export interface HealthEntry {
  kind: EntryKindValue;
  start: number;
  end: number;
  source: string;
  method: string;
  device: string;
  steps: number;
  metres: number;
  readings: number;
  bpmSum: number;
  bpmMin: number;
  bpmMax: number;
  exercise: string;
}

export const APP_PACKAGE = 'com.jainz.walksimulator';
export const GARMIN_PACKAGE = 'com.garmin.android.apps.connectmobile';
