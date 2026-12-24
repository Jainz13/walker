import { defaultPresets } from '../core/preset';
import { DemoRun, Preset, TypedRun, Written } from '../core/types';

const PRESETS_KEY = 'walksim_presets';
const WRITTEN_KEY = 'walksim_written';
const TYPED_KEY = 'walksim_typed';
const DEMO_KEY = 'walksim_demo_runs';

function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

function writeJson(key: string, value: unknown): void {
  localStorage.setItem(key, JSON.stringify(value));
}

export const store = {
  presets(): Preset[] {
    const raw = localStorage.getItem(PRESETS_KEY);
    if (raw === null) return defaultPresets();
    try {
      const parsed = JSON.parse(raw) as Preset[];
      return Array.isArray(parsed) ? parsed : defaultPresets();
    } catch {
      return defaultPresets();
    }
  },

  preset(id: string): Preset | undefined {
    return this.presets().find((p) => p.id === id);
  },

  savePreset(p: Preset): void {
    const list = this.presets();
    const idx = list.findIndex((x) => x.id === p.id);
    if (idx >= 0) list[idx] = p;
    else list.push(p);
    writeJson(PRESETS_KEY, list);
  },

  deletePreset(id: string): void {
    writeJson(
      PRESETS_KEY,
      this.presets().filter((p) => p.id !== id),
    );
  },

  written(): Written[] {
    return readJson<Written[]>(WRITTEN_KEY, []).map((w) => ({
      ...w,
      set: w.set ?? '',
      title: w.title ?? `Simulated: ${w.preset.name}`,
    }));
  },

  writtenById(id: string): Written | undefined {
    return this.written().find((w) => w.id === id);
  },

  saveWritten(w: Written): void {
    const list = this.written();
    const idx = list.findIndex((x) => x.id === w.id);
    if (idx >= 0) list[idx] = w;
    else list.unshift(w);
    writeJson(WRITTEN_KEY, list);
  },

  saveWrittenList(several: Written[]): void {
    writeJson(WRITTEN_KEY, [...several, ...this.written()]);
  },

  forgetWritten(id: string): void {
    writeJson(
      WRITTEN_KEY,
      this.written().filter((w) => w.id !== id),
    );
  },

  markAllRemoved(): void {
    const next = this.written()
      .filter((w) => !w.set)
      .map((w) => ({ ...w, status: 'removed' as const }));
    writeJson(WRITTEN_KEY, next);
  },

  /** Newest first. */
  typed(): TypedRun[] {
    return readJson<TypedRun[]>(TYPED_KEY, []).sort((a, b) => b.start - a.start);
  },

  putTyped(list: TypedRun[]): void {
    writeJson(TYPED_KEY, list);
  },

  saveTyped(d: TypedRun): void {
    const next = this.typed().filter((x) => x.id !== d.id);
    next.push(d);
    this.putTyped(next);
  },

  deleteTyped(id: string): void {
    this.putTyped(this.typed().filter((x) => x.id !== id));
  },
};

/** Separate store for the demo log so nothing else in the app reads or exports it. */
export const demoStore = {
  /** Newest first. */
  all(): DemoRun[] {
    return readJson<DemoRun[]>(DEMO_KEY, []).sort((a, b) => b.start - a.start);
  },

  get(id: string): DemoRun | undefined {
    return this.all().find((d) => d.id === id);
  },

  save(d: DemoRun): void {
    const next = this.all().filter((x) => x.id !== d.id);
    next.push(d);
    this.put(next);
  },

  delete(id: string): void {
    this.put(this.all().filter((x) => x.id !== id));
  },

  put(list: DemoRun[]): void {
    writeJson(DEMO_KEY, list);
  },
};
