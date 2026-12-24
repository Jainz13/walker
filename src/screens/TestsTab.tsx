import { useMemo, useState } from 'react';
import { PlanChart } from '../components/Charts';
import {
  ActionButton,
  FieldTitle,
  Heading,
  Panel,
  PlanStats,
  ScreenFrame,
  Segments,
  SimulatedName,
  SimulatedTag,
  TabBar,
} from '../components/Ui';
import { formatCount } from '../core/format';
import { buildPlan } from '../core/plan';
import { isHoldPreset, watchPreset } from '../core/preset';
import { Preset, WatchTestKind, Written } from '../core/types';

const TESTS: WatchTestKind[] = ['quick', 'walk', 'run', 'hold'];
const TEST_NAMES = ['Quick', 'Walk', 'Run', 'Hold'];
const LENGTHS = [5, 10, 20, 30];
const TARGETS = [100, 110, 120, 130, 140, 150, 160];

export function TestsTab({
  presets,
  live,
  onSelectTab,
  onAskWrite,
  onAskLive,
  onStopLive,
  onOpenEdit,
  onOpenSeveral,
  onOpenDemo,
  onOpenPrivacy,
}: {
  presets: Preset[];
  live: Written | null;
  onSelectTab: (tab: 0 | 1 | 2) => void;
  onAskWrite: (preset: Preset) => void;
  onAskLive: (preset: Preset) => void;
  onStopLive: () => void;
  onOpenEdit: (id?: string) => void;
  onOpenSeveral: () => void;
  onOpenDemo: () => void;
  onOpenPrivacy: () => void;
}) {
  const [testIdx, setTestIdx] = useState(0);
  const [lengthIdx, setLengthIdx] = useState(1);
  const [targetIdx, setTargetIdx] = useState(2);
  const [openedId, setOpenedId] = useState<string | null>(null);
  const [menuOpen, setMenuOpen] = useState(false);

  const chosen = useMemo(
    () => watchPreset(TESTS[testIdx], LENGTHS[lengthIdx], TARGETS[targetIdx]),
    [testIdx, lengthIdx, targetIdx],
  );
  const chosenPlan = useMemo(() => buildPlan(chosen), [chosen]);
  const livePlan = useMemo(() => (live ? buildPlan(live.preset) : null), [live]);

  const field = (
    <>
      <FieldTitle
        size={19}
        right={
          <div className="relative">
            <ActionButton
              onField
              onClick={() => setMenuOpen((v) => !v)}
              ariaLabel="More options"
            >
              More
            </ActionButton>
            {menuOpen && (
              <>
                <div
                  className="fixed inset-0 z-20"
                  onClick={() => setMenuOpen(false)}
                />
                <div className="absolute right-0 top-full z-30 mt-1 min-w-[200px] rounded-xl border border-[var(--color-line)] bg-[var(--color-panel)] py-1 text-[var(--color-ink)] shadow-lg">
                  <button
                    type="button"
                    onClick={() => {
                      setMenuOpen(false);
                      onOpenPrivacy();
                    }}
                    className="flex min-h-[44px] w-full cursor-pointer items-center px-4 text-left text-[15px] hover:bg-[var(--color-tonal)]"
                  >
                    About your data
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setMenuOpen(false);
                      onSelectTab(2);
                    }}
                    className="flex min-h-[44px] w-full cursor-pointer items-center px-4 text-left text-[15px] hover:bg-[var(--color-tonal)]"
                  >
                    Check stored entries
                  </button>
                </div>
              </>
            )}
          </div>
        }
      >
        Walk Simulator
      </FieldTitle>

      {live && livePlan ? (
        <div className="mt-2.5">
          <SimulatedName name={`Running live: ${live.preset.name}`} size={22} onField />
          <div className="mt-3.5 flex items-end gap-2.5">
            <span className="figure-font text-[72px] font-bold leading-none text-[var(--color-on-field)]">
              {live.minutesWritten}
            </span>
            <span className="pb-2 text-[17px] text-[var(--color-field-soft)]">
              of {livePlan.minutes} minutes written
            </span>
          </div>
          <PlanChart
            plan={livePlan}
            minutes={live.minutesWritten}
            height={130}
            onField
            className="mt-3.5"
          />
          {live.minutesWritten === 0 ? (
            <p className="mt-3.5 text-[15px] text-[var(--color-field-soft)]">
              The first minute goes in when it has passed.
            </p>
          ) : (
            <PlanStats plan={livePlan} minutes={live.minutesWritten} onField size={30} />
          )}
          <ActionButton onField main wide className="mt-5" onClick={onStopLive}>
            Stop
          </ActionButton>
        </div>
      ) : (
        <div>
          <Segments
            labels={TEST_NAMES}
            chosen={testIdx}
            onField
            onPick={setTestIdx}
          />
          <div className="mt-[18px]">
            <SimulatedName name={chosen.name} size={24} onField />
          </div>
          <PlanChart
            plan={chosenPlan}
            minutes={chosenPlan.minutes}
            height={150}
            onField
            className="mt-3.5"
          />
          <PlanStats plan={chosenPlan} minutes={chosenPlan.minutes} onField size={30} />
          {isHoldPreset(chosen) && (
            <div className="mt-4">
              <div className="text-[14px] text-[var(--color-field-soft)]">
                Target heart rate (bpm)
              </div>
              <Segments
                labels={TARGETS.map(String)}
                chosen={targetIdx}
                onField
                onPick={setTargetIdx}
              />
            </div>
          )}
          {testIdx !== 0 && (
            <div className="mt-4">
              <div className="text-[14px] text-[var(--color-field-soft)]">Minutes</div>
              <Segments
                labels={LENGTHS.map(String)}
                chosen={lengthIdx}
                onField
                onPick={setLengthIdx}
              />
            </div>
          )}
          <div className="mt-5 flex gap-2">
            <ActionButton
              onField
              main
              className="flex-1"
              onClick={() => onAskWrite(chosen)}
            >
              Write
            </ActionButton>
            <ActionButton
              onField
              className="flex-1"
              onClick={() => onAskLive(chosen)}
            >
              Run live
            </ActionButton>
          </div>
        </div>
      )}
    </>
  );

  const page = (
    <>
      <Panel className="mt-4">
        <div className="flex items-center gap-3">
          <div className="min-w-0 flex-1">
            <div className="text-[17px] font-medium text-[var(--color-ink)]">
              Several runs at once
            </div>
            <div className="text-[14px] text-[var(--color-soft)]">
              Type a list and write it in one tap
            </div>
          </div>
          <ActionButton main onClick={onOpenSeveral}>
            Open
          </ActionButton>
        </div>
      </Panel>

      <Heading
        right={
          <ActionButton onClick={() => onOpenEdit(undefined)}>New test</ActionButton>
        }
      >
        Your tests
      </Heading>

      <div className="mt-1">
        {presets.map((p, idx) => {
          const open = openedId === p.id;
          const plan = buildPlan(p);
          return (
            <div key={p.id}>
              {idx > 0 && <div className="h-px bg-[var(--color-line)]" />}
              <button
                type="button"
                onClick={() => setOpenedId(open ? null : p.id)}
                className="flex min-h-[64px] w-full cursor-pointer items-center py-2.5 text-left transition-opacity hover:opacity-85"
              >
                <div className="min-w-0 flex-1">
                  <div className="text-[17px] font-medium text-[var(--color-ink)]">
                    {p.name}
                  </div>
                  <div className="text-[14px] text-[var(--color-soft)]">
                    {plan.minutes} min, {formatCount(plan.totalSteps(plan.minutes))} steps
                  </div>
                </div>
                {open ? (
                  <SimulatedTag />
                ) : (
                  <PlanChart plan={plan} minutes={plan.minutes} small className="ml-3" />
                )}
              </button>
              {open && (
                <div className="mb-3 rounded-[14px] bg-[var(--color-panel)] px-4 py-3.5">
                  <PlanChart plan={plan} minutes={plan.minutes} height={110} />
                  <PlanStats plan={plan} minutes={plan.minutes} size={24} />
                  <div className="mt-4 flex gap-2">
                    <ActionButton main className="flex-1" onClick={() => onAskWrite(p)}>
                      Write
                    </ActionButton>
                    <ActionButton className="flex-1" onClick={() => onAskLive(p)}>
                      Run live
                    </ActionButton>
                    <ActionButton className="flex-1" onClick={() => onOpenEdit(p.id)}>
                      Edit
                    </ActionButton>
                  </div>
                </div>
              )}
            </div>
          );
        })}
      </div>

      <Heading>Demo log</Heading>
      <Panel>
        <div className="flex items-center gap-3">
          <div className="min-w-0 flex-1">
            <div className="text-[17px] font-medium text-[var(--color-ink)]">
              A run log to show people
            </div>
            <div className="text-[14px] text-[var(--color-soft)]">
              Your own names, kept in this app
            </div>
          </div>
          <ActionButton onClick={onOpenDemo}>Open</ActionButton>
        </div>
      </Panel>
    </>
  );

  return <ScreenFrame field={field} page={page} footer={<TabBar active={0} onSelect={onSelectTab} />} />;
}
