/** Longest name a workout can have. */
export const TITLE_LONGEST = 60;

/**
 * The name a workout is saved under: what was typed, without line breaks and other marks that
 * don't show. The other name stands in for a blank one.
 */
export function savedName(name: string | null | undefined, otherwise = ''): string {
  let s = (name ?? '')
    .replace(/[\u061C\u200E\u200F\u202A-\u202E\u2066-\u2069]/g, '')
    .replace(/[\u0000-\u001F\u007F-\u009F\u2028\u2029\s\u00A0]+/g, ' ')
    .trim();
  const points = Array.from(s);
  if (points.length > TITLE_LONGEST) {
    s = points.slice(0, TITLE_LONGEST).join('').trim();
  }
  return s.length === 0 ? otherwise : s;
}
