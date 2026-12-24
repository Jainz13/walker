import { useMemo } from 'react';
import {
  ActionButton,
  FieldTitle,
  Heading,
  Panel,
  ScreenFrame,
  SimulatedTag,
  StatCell,
} from '../components/Ui';
import { formatClock, formatCount, formatDay, formatKm, formatWhen, writtenEnd } from '../core/format';
import { duplicateTypedRun, readyTypedSet, typedRunProblemIn } from '../core/typedRun';
import { TypedRun, Written } from '../core/types';

export function SeveralScreen({
  runs,
  written,
  result,
  resultGood,
  onBack,
  onLoadReady,
  onClearList,
  onDuplicate,
  onEditRun,
  onWriteAll,
  onRemoveSet,
  onAskStartOver,
}: {
  runs: TypedRun[];
  written: Written[];
  result: string | null;
  resultGood: boolean;
  onBack: () => void;
  onLoadReady: (list: TypedRun[]) => void;
  onClearList: () => void;
  onDuplicate: (d: TypedRun) => void;
  onEditRun: (id?: string) => void;
  onWriteAll: () => void;
  onRemoveSet: (items: Written[]) => void;
  onAskStartOver: () => void;
}) {
  const now = Math.floor(Date.now() / 1000);
  const totalSteps = runs.reduce((a, d) => a + d.steps, 0);
  const totalMetres = runs.reduce((a, d) => a + d.metres, 0);

  const sets = useMemo(() => {
    const map = new Map<string, Written[]>();
    for (const w of written) {
      if (!w.set || w.status === 'removed') continue;
      const list = map.get(w.set);
      if (list) list.push(w);
      else map.set(w.set, [w]);
    }
    return Array.from(map.values());
  }, [written]);

  void onClearList;

  const field = (
    <>
      <FieldTitle onBack={onBack} size={24} right={<SimulatedTag onField />}>
        Several runs
      </FieldTitle>

      {runs.length === 0 ? (
        <>
          <p className="mt-2 text-[15px] text-[var(--color-field-soft)]">
            List runs and walks with their dates and numbers, then write them all in one tap.
          </p>
          <ActionButton
            onField
            main
            wide
            className="mt-5"
            onClick={() => onLoadReady(readyTypedSet(now))}
          >
            Load a ready set
          </ActionButton>
          <ActionButton
            onField
            wide
            className="mt-2"
            onClick={() => onEditRun(undefined)}
          >
            Type my own
          </ActionButton>
        </>
      ) : (
        <>
          <div className="mt-3 flex gap-2">
            <StatCell value={String(runs.length)} label="On the list" size={34} onField />
            <StatCell
              value={formatKm(totalMetres, 1)}
              unit="km"
              label="Distance"
              size={34}
              onField
            />
            <StatCell value={formatCount(totalSteps)} label="Steps" size={34} onField />
          </div>
          <ActionButton onField main wide className="mt-5" onClick={onWriteAll}>
            Write all {runs.length}
          </ActionButton>
        </>
      )}

      {result && (
        <p
          className="mt-4 text-[15px]"
          style={{
            color: resultGood ? 'var(--color-on-field)' : 'var(--color-field-heart)',
          }}
        >
          {result}
        </p>
      )}
    </>
  );

  const page = (
    <>
      {sets.length > 0 && (
        <>
          <Heading>In local Health Connect store</Heading>
          {sets.map((list, idx) => {
            let first = Number.MAX_SAFE_INTEGER;
            let last = 0;
            let whole = true;
            for (const w of list) {
              first = Math.min(first, w.start);
              last = Math.max(last, writtenEnd(w));
              if (w.status !== 'done') whole = false;
            }
            return (
              <Panel key={list[0].set || idx}>
                <div className="flex items-center gap-3">
                  <div className="min-w-0 flex-1">
                    <div className="text-[17px] font-medium text-[var(--color-ink)]">
                      {list.length} {list.length === 1 ? 'simulated run' : 'simulated runs'}
                    </div>
                    <div className="whitespace-pre-line text-[14px] text-[var(--color-soft)]">
                      {`${formatDay(first)} to ${formatDay(last)}${whole ? '' : '\nNot fully written'}`}
                    </div>
                  </div>
                  <ActionButton onClick={() => onRemoveSet(list)}>Remove set</ActionButton>
                </div>
              </Panel>
            );
          })}
        </>
      )}

      {runs.length > 0 && (
        <>
          <Heading
            right={
              <ActionButton onClick={() => onEditRun(undefined)}>Add a run</ActionButton>
            }
          >
            Your list
          </Heading>
          {runs.map((d) => {
            const problem = typedRunProblemIn(d, runs, now);
            return (
              <Panel key={d.id} onClick={() => onEditRun(d.id)}>
                <div className="flex items-center gap-2">
                  <div className="min-w-0 flex-1">
                    <div className="text-[17px] font-medium text-[var(--color-ink)]">
                      {d.name}
                    </div>
                    <div className="text-[14px] text-[var(--color-soft)]">
                      {d.run ? 'Run, ' : 'Walk, '}
                      {formatWhen(d.start)}
                    </div>
                  </div>
                  <ActionButton
                    ariaLabel={`Duplicate ${d.name}, ${formatWhen(d.start)}`}
                    onClick={(e) => {
                      e.stopPropagation();
                      onDuplicate(duplicateTypedRun(d, runs, `t${Date.now()}`, now));
                    }}
                  >
                    Duplicate
                  </ActionButton>
                </div>
                <div className="mt-2.5 flex gap-2">
                  <StatCell
                    value={formatKm(d.metres, 2)}
                    unit="km"
                    label="Distance"
                    size={22}
                  />
                  <StatCell value={formatClock(d.seconds)} label="Time" size={22} />
                  <StatCell value={formatCount(d.steps)} label="Steps" size={22} />
                  <StatCell value={`${d.averageHr}/${d.maxHr}`} label="Avg/max" size={22} />
                </div>
                {problem && (
                  <p className="mt-2 text-[14px] text-[var(--color-heart)]">{problem}</p>
                )}
              </Panel>
            );
          })}
          <div className="mt-5">
            <ActionButton onClick={onAskStartOver}>Start the list over</ActionButton>
          </div>
        </>
      )}
    </>
  );

  return <ScreenFrame field={field} page={page} />;
}
