import { JavaRandom } from './javaRandom';

const LOWEST = 35;

function gcd(a: number, b: number): number {
  let x = Math.abs(a);
  let y = Math.abs(b);
  while (y !== 0) {
    const t = y;
    y = x % y;
    x = t;
  }
  return x;
}

/** Relative heights only; the caller fits them to the numbers it needs. */
export function heartCurveShape(points: number, seed: number): number[] {
  const shape = new Array<number>(points);
  const r = new JavaRandom(seed);
  const a = r.nextDouble() * 6.28;
  const b = r.nextDouble() * 6.28;
  let noise = 0;
  for (let i = 0; i < points; i++) {
    const t = i / Math.max(1, points - 1);
    noise = 0.7 * noise + 0.3 * (r.nextDouble() * 2 - 1);
    let s =
      0.67 +
      0.21 * (1 - Math.exp(-t / 0.05)) +
      0.1 * t +
      0.018 * Math.sin(t * 19 + a) +
      0.012 * Math.sin(t * 43 + b) +
      0.02 * noise;
    if (t > 0.96) s -= (t - 0.96) * 2;
    shape[i] = s;
  }
  return shape;
}

/** The shape as whole beats whose mean is exactly average and whose highest is exactly max. */
export function heartCurveExact(
  points: number,
  seed: number,
  average: number,
  max: number,
): number[] {
  if (points <= 0) return [];
  const shape = heartCurveShape(points, seed);
  let peak = 0;
  let gap = 0;
  for (let i = 0; i < points; i++) {
    if (shape[i] > shape[peak]) peak = i;
  }
  for (const s of shape) {
    gap += (shape[peak] - s) / points;
  }
  const out = new Array<number>(points);
  let off = average * points;
  for (let i = 0; i < points; i++) {
    const v = gap === 0 ? average : max - ((max - average) * (shape[peak] - shape[i])) / gap;
    out[i] = i === peak ? max : Math.max(LOWEST, Math.min(max, Math.round(v)));
    off -= out[i];
  }
  // Rounding leaves the sum a little off. Single beats, spread out, make up the difference.
  let stride = Math.max(1, Math.floor((points * 5) / 13));
  while (gcd(stride, points) !== 1) stride++;
  for (let i = stride % points, idle = 0; off !== 0 && idle < points; i = (i + stride) % points) {
    const step = off > 0 ? 1 : -1;
    const room = step > 0 ? out[i] < max : out[i] > LOWEST;
    if (i === peak || !room) {
      idle++;
      continue;
    }
    idle = 0;
    out[i] += step;
    off -= step;
  }
  return out;
}
