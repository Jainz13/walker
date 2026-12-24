import { useEffect, useRef } from 'react';
import { demoClock, demoHeartRate } from '../core/demoRun';
import { formatHeart, formatTotals } from '../core/format';
import { Plan } from '../core/plan';
import { stageAt } from '../core/preset';
import { DemoRun } from '../core/types';

function cssVar(el: HTMLElement, name: string): string {
  return getComputedStyle(el).getPropertyValue(name).trim();
}

export function PlanChart({
  plan,
  minutes,
  height = 150,
  onField = false,
  small = false,
  className = '',
}: {
  plan: Plan;
  minutes: number;
  height?: number;
  onField?: boolean;
  small?: boolean;
  className?: string;
}) {
  const ref = useRef<HTMLCanvasElement>(null);

  useEffect(() => {
    const canvas = ref.current;
    if (!canvas) return;
    const draw = () => {
      const rect = canvas.getBoundingClientRect();
      if (rect.width === 0 || rect.height === 0) return;
      const dpr = window.devicePixelRatio || 1;
      canvas.width = Math.round(rect.width * dpr);
      canvas.height = Math.round(rect.height * dpr);
      const ctx = canvas.getContext('2d');
      if (!ctx) return;
      ctx.scale(dpr, dpr);
      ctx.clearRect(0, 0, rect.width, rect.height);

      if (plan.minutes === 0) return;
      const text = 13;
      const w = rect.width - (small ? 0 : text * 2.5);
      const h = rect.height;
      let most = 1;
      for (const s of plan.steps) most = Math.max(most, s);
      const each = w / plan.minutes;
      const gap = each > 4 ? 1.5 : 0;

      const walkColor = cssVar(canvas, onField ? '--color-field-walk' : '--color-walk');
      const runColor = cssVar(canvas, onField ? '--color-field-run' : '--color-run');
      const bgColor = cssVar(
        canvas,
        onField ? '--color-field' : small ? '--color-ground' : '--color-panel',
      );
      const heartColor = cssVar(canvas, onField ? '--color-field-heart' : '--color-heart');

      for (let m = 0; m < plan.minutes; m++) {
        ctx.fillStyle = stageAt(plan.preset, m).run ? runColor : walkColor;
        ctx.globalAlpha = m < minutes ? 1 : 80 / 255;
        const barH = (plan.steps[m] / most) * h * 0.5;
        ctx.fillRect(m * each, h - barH, Math.max(1, each - gap), barH);
      }
      ctx.globalAlpha = 1;

      if (plan.bpm.length === 0) return;
      let lo = Number.MAX_SAFE_INTEGER;
      let hi = 0;
      for (const b of plan.bpm) {
        lo = Math.min(lo, b);
        hi = Math.max(hi, b);
      }
      const pad = small ? 2 : text * 0.6;
      const span = Math.max(20, hi - lo);
      const fall = h * (small ? 0.75 : 0.72) - pad;

      const drawPath = () => {
        ctx.beginPath();
        let lastY = 0;
        for (let i = 0; i < plan.bpm.length; i++) {
          const x = (w * i * plan.preset.sampleSeconds) / (plan.minutes * 60);
          lastY = pad + ((hi - plan.bpm[i]) / span) * fall;
          if (i === 0) ctx.moveTo(x, lastY);
          else ctx.lineTo(x, lastY);
        }
        ctx.lineTo(w, lastY);
      };

      ctx.lineJoin = 'round';
      ctx.lineCap = 'round';
      drawPath();
      ctx.strokeStyle = bgColor;
      ctx.lineWidth = small ? 4 : 7;
      ctx.stroke();

      drawPath();
      ctx.strokeStyle = heartColor;
      ctx.lineWidth = small ? 1.5 : 3;
      ctx.stroke();

      if (small) return;
      ctx.fillStyle = heartColor;
      ctx.font = `500 ${text}px Roboto, system-ui, sans-serif`;
      ctx.textAlign = 'right';
      ctx.fillText(String(hi), rect.width, pad + text * 0.35);
      if (hi - lo >= 8) {
        ctx.fillText(String(lo), rect.width, pad + ((hi - lo) / span) * fall + text * 0.35);
      }
    };

    draw();
    const ro = new ResizeObserver(draw);
    ro.observe(canvas);
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    mq.addEventListener('change', draw);
    return () => {
      ro.disconnect();
      mq.removeEventListener('change', draw);
    };
  }, [plan, minutes, onField, small]);

  return (
    <canvas
      ref={ref}
      role="img"
      aria-label={`${formatTotals(plan, minutes)}. ${formatHeart(plan, minutes)}`}
      className={`block ${small ? 'w-[92px] shrink-0' : 'w-full'} ${className}`}
      style={{ height: small ? 38 : height }}
    />
  );
}

export function DemoBarsChart({
  values,
  names,
}: {
  values: number[];
  names: string[];
}) {
  const ref = useRef<HTMLCanvasElement>(null);

  useEffect(() => {
    const canvas = ref.current;
    if (!canvas) return;
    const draw = () => {
      const rect = canvas.getBoundingClientRect();
      if (rect.width === 0 || rect.height === 0) return;
      const dpr = window.devicePixelRatio || 1;
      canvas.width = Math.round(rect.width * dpr);
      canvas.height = Math.round(rect.height * dpr);
      const ctx = canvas.getContext('2d');
      if (!ctx) return;
      ctx.scale(dpr, dpr);
      ctx.clearRect(0, 0, rect.width, rect.height);

      let most = 1;
      for (const v of values) most = Math.max(most, v);

      const base = rect.height - 16;
      const each = rect.width / values.length;
      const wide = 12;
      const round = 3;

      const runColor = cssVar(canvas, '--color-field-run');
      const lineColor = cssVar(canvas, '--color-field-line');
      const softColor = cssVar(canvas, '--color-field-soft');

      ctx.font = '500 11px Roboto, system-ui, sans-serif';
      ctx.textAlign = 'center';

      for (let i = 0; i < values.length; i++) {
        const x = (i + 0.5) * each;
        ctx.fillStyle = values[i] > 0 ? runColor : lineColor;
        const top = values[i] > 0 ? base - Math.max(round * 2, (base * values[i]) / most) : base - 3;
        ctx.beginPath();
        ctx.roundRect(x - wide / 2, top, wide, base - top, round);
        ctx.fill();
        ctx.fillStyle = softColor;
        ctx.fillText(names[i], x, rect.height - 2);
      }
    };
    draw();
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    mq.addEventListener('change', draw);
    return () => mq.removeEventListener('change', draw);
  }, [values, names]);

  return (
    <canvas
      ref={ref}
      role="img"
      aria-label="Distance for each of the last 7 days"
      className="block h-[96px] w-[150px] shrink-0"
    />
  );
}

export function DemoHeartChart({ run }: { run: DemoRun }) {
  const ref = useRef<HTMLCanvasElement>(null);

  useEffect(() => {
    const canvas = ref.current;
    if (!canvas) return;
    const draw = () => {
      const rect = canvas.getBoundingClientRect();
      if (rect.width === 0 || rect.height === 0) return;
      const dpr = window.devicePixelRatio || 1;
      canvas.width = Math.round(rect.width * dpr);
      canvas.height = Math.round(rect.height * dpr);
      const ctx = canvas.getContext('2d');
      if (!ctx) return;
      ctx.scale(dpr, dpr);
      ctx.clearRect(0, 0, rect.width, rect.height);

      const bpm = demoHeartRate(run, 160);
      let lo = Number.MAX_SAFE_INTEGER;
      for (const b of bpm) lo = Math.min(lo, b);
      const from = Math.floor(lo / 20) * 20;
      let to = Math.floor((run.maxHr + 19) / 20) * 20;
      if (to - from < 40) to = from + 40;

      const left = 28;
      const right = rect.width;
      const top = 8;
      const base = rect.height - 20;
      const step = to - from > 100 ? 40 : 20;

      const lineColor = cssVar(canvas, '--color-line');
      const softColor = cssVar(canvas, '--color-soft');
      const heartColor = cssVar(canvas, '--color-heart');

      ctx.font = '400 11px Roboto, system-ui, sans-serif';
      for (let v = from; v <= to; v += step) {
        const y = base - ((v - from) / (to - from)) * (base - top);
        ctx.strokeStyle = lineColor;
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(left, y);
        ctx.lineTo(right, y);
        ctx.stroke();
        ctx.fillStyle = softColor;
        ctx.textAlign = 'left';
        ctx.fillText(String(v), 0, y + 4);
      }

      const trace = () => {
        ctx.beginPath();
        for (let i = 0; i < bpm.length; i++) {
          const x = left + ((right - left) * i) / (bpm.length - 1);
          const y = base - ((bpm[i] - from) / (to - from)) * (base - top);
          if (i === 0) ctx.moveTo(x, y);
          else ctx.lineTo(x, y);
        }
      };

      trace();
      ctx.lineTo(right, base);
      ctx.lineTo(left, base);
      ctx.closePath();
      const grad = ctx.createLinearGradient(0, top, 0, base);
      grad.addColorStop(0, heartColor + '55');
      grad.addColorStop(1, heartColor + '00');
      ctx.fillStyle = grad;
      ctx.fill();

      const avgY = base - ((run.averageHr - from) / (to - from)) * (base - top);
      ctx.save();
      ctx.strokeStyle = softColor;
      ctx.lineWidth = 1;
      ctx.setLineDash([5, 4]);
      ctx.beginPath();
      ctx.moveTo(left, avgY);
      ctx.lineTo(right, avgY);
      ctx.stroke();
      ctx.restore();

      trace();
      ctx.strokeStyle = heartColor;
      ctx.lineWidth = 2.5;
      ctx.lineJoin = 'round';
      ctx.stroke();

      ctx.fillStyle = softColor;
      const y = rect.height - 3;
      ctx.textAlign = 'left';
      ctx.fillText('0:00', left, y);
      ctx.textAlign = 'center';
      ctx.fillText(demoClock(Math.floor(run.seconds / 2)), (left + right) / 2, y);
      ctx.textAlign = 'right';
      ctx.fillText(demoClock(run.seconds), right, y);
    };

    draw();
    const ro = new ResizeObserver(draw);
    ro.observe(canvas);
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    mq.addEventListener('change', draw);
    return () => {
      ro.disconnect();
      mq.removeEventListener('change', draw);
    };
  }, [run]);

  return (
    <canvas
      ref={ref}
      role="img"
      aria-label={`Heart rate over time, average ${run.averageHr}, highest ${run.maxHr}`}
      className="mt-3.5 block h-[190px] w-full"
    />
  );
}
