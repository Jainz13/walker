import { heartCurveExact } from './heartCurve';
import { JavaRandom } from './javaRandom';
import { HOLD_BAND, isHoldPreset, isRunPreset, stageAt, totalMinutes, totalSeconds } from './preset';
import { Preset, Stage } from './types';

export interface Plan {
  preset: Preset;
  minutes: number;
  seconds: number;
  steps: number[];
  metres: number[];
  bpm: number[];
  secondsAt: (minute: number) => number;
  firstSample: (minute: number) => number;
  totalSteps: (upToMinute: number) => number;
  totalMetres: (upToMinute: number) => number;
  averageHr: (fromMinute: number, toMinute: number) => number;
  minHr: (upToMinute: number) => number;
  maxHr: (upToMinute: number) => number;
  percentOnTarget: (upToMinute: number) => number;
  toCsv: (testId: string, startEpochSecond: number, upToMinute: number, session: boolean) => string;
}

/**
 * Heart rate a stage settles at. Oxygen cost comes from the ACSM walking and running
 * equations on level ground, and heart rate reserve is taken as equal to VO2 reserve.
 */
export function settledHr(p: Preset, s: Stage): number {
  if (s.targetHr > 0) return s.targetHr;
  const speed = (s.cadence * (s.run ? p.runStepCm : p.walkStepCm)) / 100.0; // m/min
  const vo2 = 3.5 + (s.run ? 0.2 : 0.1) * speed;
  let effort = (vo2 - 3.5) / (p.fitness - 3.5);
  effort = Math.max(0, Math.min(1, effort));
  return Math.round(p.restingHr + effort * (p.maxHr - p.restingHr));
}

function watchHeartRate(p: Preset, minutes: number): number[] {
  let from = 78;
  let to = 108;
  let ramp = 120;
  if (p.watchTest === 'run') {
    from = 82;
    to = 152;
    ramp = 180;
  } else if (isHoldPreset(p)) {
    from = 80;
    to = p.stages[0].targetHr;
    ramp = 90;
  }
  const wobble = [0, 1, 2, 1, 0, -1, -2, -1];
  const out = new Array<number>(Math.floor((minutes * 60 + p.sampleSeconds - 1) / p.sampleSeconds));
  for (let i = 0; i < out.length; i++) {
    const second = i * p.sampleSeconds;
    out[i] =
      from +
      Math.trunc(((to - from) * Math.min(second, ramp)) / ramp) +
      wobble[Math.floor(second / 4) % 8];
  }
  return out;
}

function heartRate(p: Preset, minutes: number): number[] {
  const seconds = minutes * 60;
  const out = new Array<number>(Math.floor((seconds + p.sampleSeconds - 1) / p.sampleSeconds));
  let hr = p.restingHr;
  let ranSeconds = 0;
  let wobble = 0;
  const random = new JavaRandom(p.seed);
  for (let t = 0, i = 0; t < seconds; t++) {
    const s = stageAt(p, Math.floor(t / 60));
    let target = settledHr(p, s);
    if (s.run) ranSeconds++;
    if (!p.natural) {
      hr = target;
    } else {
      if (s.run && s.targetHr === 0) {
        target += Math.min(10, Math.max(0, (ranSeconds - 600) / 300));
        target = Math.min(target, p.maxHr);
      }
      const lag = target > hr ? (s.run ? 35 : 45) : 60;
      if (t > 0) hr += (target - hr) / lag;
    }
    if (t % p.sampleSeconds === 0) {
      if (p.variation > 0) {
        wobble = 0.8 * wobble + 0.2 * (random.nextDouble() * 2 - 1) * p.variation * 3;
        wobble = Math.max(-p.variation, Math.min(p.variation, wobble));
      }
      out[i++] = Math.max(30, Math.min(230, Math.round(hr + wobble)));
    }
  }
  return out;
}

export function buildPlan(p: Preset): Plan {
  const minutes = totalMinutes(p);
  const seconds = totalSeconds(p);
  const steps = new Array<number>(minutes);
  const metres = new Array<number>(minutes);

  const secondsAt = (minute: number) => Math.min(minute * 60, seconds);

  let bpm: number[];
  if (p.typed) {
    for (let m = 0; m < minutes; m++) {
      const a = secondsAt(m) / seconds;
      const b = secondsAt(m + 1) / seconds;
      steps[m] = Math.round(p.typed.steps * b) - Math.round(p.typed.steps * a);
      metres[m] = p.typed.metres * b - p.typed.metres * a;
    }
    bpm = heartCurveExact(
      Math.floor((seconds + p.sampleSeconds - 1) / p.sampleSeconds),
      Math.trunc(Math.floor(p.typed.start / 60) % 100_000),
      p.typed.averageHr,
      p.typed.maxHr,
    );
  } else {
    for (let m = 0; m < minutes; m++) {
      const s = stageAt(p, m);
      steps[m] = s.cadence;
      metres[m] = (s.cadence * (s.run ? p.runStepCm : p.walkStepCm)) / 100.0;
    }
    bpm = p.watchTest !== null ? watchHeartRate(p, minutes) : heartRate(p, minutes);
  }

  const firstSample = (minute: number) =>
    Math.min(bpm.length, Math.floor((minute * 60 + p.sampleSeconds - 1) / p.sampleSeconds));

  const totalSteps = (upToMinute: number) => {
    let t = 0;
    for (let m = 0; m < Math.min(upToMinute, steps.length); m++) t += steps[m];
    return t;
  };

  const totalMetres = (upToMinute: number) => {
    let t = 0;
    for (let m = 0; m < Math.min(upToMinute, metres.length); m++) t += metres[m];
    return t;
  };

  const averageHr = (fromMinute: number, toMinute: number) => {
    const a = firstSample(fromMinute);
    const b = firstSample(toMinute);
    let t = 0;
    for (let i = a; i < b; i++) t += bpm[i];
    return b > a ? t / (b - a) : 0;
  };

  const minHr = (upToMinute: number) => {
    let v = Number.MAX_SAFE_INTEGER;
    for (let i = 0; i < firstSample(upToMinute); i++) v = Math.min(v, bpm[i]);
    return v === Number.MAX_SAFE_INTEGER ? 0 : v;
  };

  const maxHr = (upToMinute: number) => {
    let v = 0;
    for (let i = 0; i < firstSample(upToMinute); i++) v = Math.max(v, bpm[i]);
    return v;
  };

  const percentOnTarget = (upToMinute: number) => {
    const n = firstSample(upToMinute);
    if (n === 0 || p.stages.length === 0) return 0;
    const target = p.stages[0].targetHr;
    let on = 0;
    for (let i = 0; i < n; i++) {
      if (Math.abs(bpm[i] - target) <= HOLD_BAND) on++;
    }
    return Math.floor((on * 100) / n);
  };

  const toCsv = (testId: string, startEpochSecond: number, upToMinute: number, session: boolean) => {
    const rows = ['type,record_id,start_utc,end_utc,value,unit'];
    const line = (
      type: string,
      id: string,
      start: number,
      end: number,
      value: string,
      unit: string,
    ) => {
      rows.push(
        `${type},${id},${new Date(start * 1000).toISOString()},${new Date(end * 1000).toISOString()},${value},${unit}`,
      );
    };
    if (session) {
      line(
        'exercise_session',
        `${testId}-x`,
        startEpochSecond,
        startEpochSecond + secondsAt(upToMinute),
        isHoldPreset(p) ? 'workout' : isRunPreset(p) ? 'running' : 'walking',
        '',
      );
    }
    for (let m = 0; m < upToMinute; m++) {
      const s = startEpochSecond + m * 60;
      line('steps', `${testId}-s${m}`, s, startEpochSecond + secondsAt(m + 1), String(steps[m]), 'steps');
    }
    if (p.writeDistance) {
      for (let m = 0; m < upToMinute; m++) {
        const s = startEpochSecond + m * 60;
        line(
          'distance',
          `${testId}-d${m}`,
          s,
          startEpochSecond + secondsAt(m + 1),
          metres[m].toFixed(2),
          'm',
        );
      }
    }
    for (let m = 0; m < upToMinute; m++) {
      for (let i = firstSample(m); i < firstSample(m + 1); i++) {
        const at = startEpochSecond + i * p.sampleSeconds;
        line('heart_rate', `${testId}-h${m}`, at, at, String(bpm[i]), 'bpm');
      }
    }
    return rows.join('\n') + '\n';
  };

  return {
    preset: p,
    minutes,
    seconds,
    steps,
    metres,
    bpm,
    secondsAt,
    firstSample,
    totalSteps,
    totalMetres,
    averageHr,
    minHr,
    maxHr,
    percentOnTarget,
    toCsv,
  };
}
