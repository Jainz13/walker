/** The title a test is saved under. It always starts with "Test: ", whatever name is typed. */
export const TITLE_PREFIX = 'Test: ';
export const TITLE_UNNAMED = 'unnamed';
export const TITLE_LONGEST = 60;

/** One line of plain text: no line breaks, or marks that reorder text and could hide the prefix. */
export function cleanTitle(name: string | null | undefined): string {
  let s = (name ?? '')
    .replace(/[\u061C\u200E\u200F\u202A-\u202E\u2066-\u2069]/g, '')
    .replace(/[\u0000-\u001F\u007F-\u009F\u2028\u2029\s\u00A0]+/g, ' ')
    .trim();
  const points = Array.from(s);
  if (points.length > TITLE_LONGEST) {
    s = points.slice(0, TITLE_LONGEST).join('').trim();
  }
  return s.length === 0 ? TITLE_UNNAMED : s;
}

export function formatTitle(name: string | null | undefined): string {
  return TITLE_PREFIX + cleanTitle(name);
}
