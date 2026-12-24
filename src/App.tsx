import { useCallback, useEffect, useRef, useState } from 'react';
import { AlertModal, Toast, WriteTestModal } from './components/Dialogs';
import { demoSamples } from './core/demoRun';
import { formatTime, formatWhen, writtenEnd } from './core/format';
import { buildPlan } from './core/plan';
import { totalMinutes, totalSeconds } from './core/preset';
import { readyTypedSet, typedRunProblemIn, typedRunToPreset } from './core/typedRun';
import { DemoRun, Preset, TypedRun, Written } from './core/types';
import { ArrivedTab } from './screens/ArrivedTab';
import { DemoEditScreen } from './screens/DemoEditScreen';
import { DemoLogScreen } from './screens/DemoLogScreen';
import { DemoRunScreen } from './screens/DemoRunScreen';
import { DetailScreen } from './screens/DetailScreen';
import { EditScreen } from './screens/EditScreen';
import { PrivacyScreen } from './screens/PrivacyScreen';
import { SeveralScreen } from './screens/SeveralScreen';
import { TestsTab } from './screens/TestsTab';
import { TypedRunScreen } from './screens/TypedRunScreen';
import { WrittenTab } from './screens/WrittenTab';
import {
  beginWritten,
  buildMinuteRecords,
  buildSessionRecord,
  healthStore,
  overlappingForSet,
  overlappingWritten,
  typedMatches,
  writeWholeTest,
} from './store/health';
import { demoStore, store } from './store/storage';

type Route =
  | { name: 'tabs'; tab: 0 | 1 | 2 }
  | { name: 'detail'; id: string }
  | { name: 'edit'; id?: string }
  | { name: 'several' }
  | { name: 'typed-edit'; id?: string }
  | { name: 'demo' }
  | { name: 'demo-run'; id: string }
  | { name: 'demo-edit'; id?: string }
  | { name: 'privacy' };

interface AlertState {
  title: string;
  message: string;
  actions?: Array<{ label: string; main?: boolean; onClick: () => void }>;
}

export function App() {
  const [route, setRoute] = useState<Route>({ name: 'tabs', tab: 0 });
  const [presets, setPresets] = useState<Preset[]>(() => store.presets());
  const [written, setWritten] = useState<Written[]>(() => {
    const list = store.written();
    // Mark any leftover live entries as stopped after a reload.
    let changed = false;
    for (const w of list) {
      if (w.status === 'live') {
        w.status = 'stopped';
        store.saveWritten(w);
        changed = true;
      }
    }
    return changed ? store.written() : list;
  });
  const [typedRuns, setTypedRuns] = useState<TypedRun[]>(() => store.typed());
  const [demoRuns, setDemoRuns] = useState<DemoRun[]>(() => demoStore.all());

  const [live, setLive] = useState<Written | null>(null);
  const liveTimerRef = useRef<number | null>(null);

  const [setResult, setSetResult] = useState<string | null>(null);
  const [setResultGood, setSetResultGood] = useState(true);

  const [writeModal, setWriteModal] = useState<{ preset: Preset; mode: 'write' | 'live' } | null>(
    null,
  );
  const [alertState, setAlertState] = useState<AlertState | null>(null);
  const [toastMsg, setToastMsg] = useState<string | null>(null);

  const showToast = useCallback((msg: string) => {
    setToastMsg(msg);
    window.setTimeout(() => {
      setToastMsg((cur) => (cur === msg ? null : cur));
    }, 2800);
  }, []);

  const showAlert = useCallback(
    (title: string, message: string, actions?: AlertState['actions']) => {
      setAlertState({ title, message, actions });
    },
    [],
  );

  const reloadStore = useCallback(() => {
    setPresets(store.presets());
    setWritten(store.written());
    setTypedRuns(store.typed());
    setDemoRuns(demoStore.all());
  }, []);

  const clearLiveTimer = useCallback(() => {
    if (liveTimerRef.current !== null) {
      window.clearInterval(liveTimerRef.current);
      liveTimerRef.current = null;
    }
  }, []);

  useEffect(() => () => clearLiveTimer(), [clearLiveTimer]);

  const finishLive = useCallback(
    (current: Written, status: 'done' | 'stopped') => {
      clearLiveTimer();
      const updated: Written = {
        ...current,
        status,
        sessionWritten: current.preset.writeSession && current.minutesWritten > 0,
      };
      if (updated.sessionWritten) {
        healthStore.insert([buildSessionRecord(updated)]);
      }
      store.saveWritten(updated);
      setLive(null);
      reloadStore();
      showToast(
        status === 'done'
          ? `${updated.preset.name} finished`
          : `${updated.preset.name} stopped`,
      );
    },
    [clearLiveTimer, reloadStore, showToast],
  );

  const startLive = useCallback(
    (preset: Preset) => {
      if (live) {
        showAlert('A live test is already running', 'Stop it before you start another.');
        return;
      }
      const w = beginWritten(preset, Math.floor(Date.now() / 1000));
      store.saveWritten(w);
      setLive(w);
      reloadStore();
      const plan = buildPlan(preset);
      let current = w;

      liveTimerRef.current = window.setInterval(() => {
        const nextMinute = current.minutesWritten + 1;
        healthStore.insert(buildMinuteRecords(current, plan, current.minutesWritten, nextMinute));
        current = { ...current, minutesWritten: nextMinute };
        store.saveWritten(current);
        setLive(current);
        reloadStore();
        if (nextMinute >= plan.minutes) {
          finishLive(current, 'done');
        }
      }, 60_000);
    },
    [live, finishLive, reloadStore, showAlert],
  );

  const stopLive = useCallback(() => {
    if (!live) return;
    finishLive(live, 'stopped');
  }, [live, finishLive]);

  const commitWrite = useCallback(
    (p: Preset, start: number) => {
      const w = beginWritten(p, start);
      writeWholeTest(w);
      reloadStore();
      showToast(`${p.name} written`);
    },
    [reloadStore, showToast],
  );

  const tryWrite = useCallback(
    (p: Preset, start: number) => {
      const now = Math.floor(Date.now() / 1000);
      const end = start + totalSeconds(p);
      if (end > now) {
        showAlert(
          'That ends in the future',
          `Pick a start at least ${totalMinutes(p)} minutes ago, or use Run live.`,
        );
        return;
      }
      if (start < now - 30 * 86400) {
        showAlert(
          'That is too long ago',
          'Apps read only about the last 30 days from Health Connect, so pick a more recent start.',
        );
        return;
      }
      const overlap = overlappingWritten(start, end);
      if (!overlap) {
        commitWrite(p, start);
        return;
      }
      showAlert(
        'This overlaps another test',
        `${overlap.preset.name} already covers ${formatWhen(overlap.start)} to ${formatTime(writtenEnd(overlap))}. The totals for that time would mix both.`,
        [
          { label: 'Cancel', onClick: () => setAlertState(null) },
          {
            label: 'Write anyway',
            main: true,
            onClick: () => {
              setAlertState(null);
              commitWrite(p, start);
            },
          },
        ],
      );
    },
    [commitWrite, showAlert],
  );

  const removeOne = useCallback(
    (w: Written) => {
      healthStore.removeTest(w.id);
      store.saveWritten({ ...w, status: 'removed' });
      reloadStore();
      showAlert(
        'Removed from local store',
        'Google Fit keeps its own copy of what it read. If a test was written on Android and still shows there later, delete it in Google Fit as well.',
      );
    },
    [reloadStore, showAlert],
  );

  const removeAll = useCallback(() => {
    if (live) {
      showAlert('A live test is running', 'Stop it first, then remove everything.');
      return;
    }
    showAlert(
      'Remove all test data?',
      'This removes everything Walk Simulator wrote in this browser store.',
      [
        { label: 'Cancel', onClick: () => setAlertState(null) },
        {
          label: 'Remove all',
          main: true,
          onClick: () => {
            setAlertState(null);
            healthStore.removeAll();
            store.markAllRemoved();
            reloadStore();
            showToast('Removed all test data');
          },
        },
      ],
    );
  }, [live, reloadStore, showAlert, showToast]);

  const executeWriteSet = useCallback(
    (runs: TypedRun[], old: Written[]) => {
      for (const o of old) {
        healthStore.removeTest(o.id);
        store.forgetWritten(o.id);
      }
      const setId = `set-${Date.now()}`;
      const wrong: string[] = [];
      for (let i = 0; i < runs.length; i++) {
        const d = runs[i];
        const w = beginWritten(typedRunToPreset(d), d.start);
        w.id = `wsim-${Date.now()}-${i}`;
        w.set = setId;
        const done = writeWholeTest(w);
        const check = healthStore.check(done);
        if (!typedMatches(d, check.steps, check.metres, check.bpm)) {
          wrong.push(d.name);
        }
      }
      reloadStore();
      const label = runs.length === 1 ? '1 run' : `${runs.length} runs`;
      if (wrong.length === 0) {
        setSetResultGood(true);
        setSetResult(`${label} written. Read back, they hold exactly the numbers you typed.`);
      } else {
        setSetResultGood(false);
        setSetResult(
          `${label} written, but these hold other numbers than you typed: ${wrong.join(', ')}.`,
        );
      }
    },
    [reloadStore],
  );

  const askWriteAll = useCallback(() => {
    const now = Math.floor(Date.now() / 1000);
    for (const d of typedRuns) {
      const p = typedRunProblemIn(d, typedRuns, now);
      if (p !== null) {
        showAlert(`Fix ${d.name} first`, p);
        return;
      }
    }
    const old = overlappingForSet(typedRuns);
    if (live && old.some((w) => w.id === live.id)) {
      showAlert(
        'A live test is running',
        'It covers the same time as one of these. Stop it first.',
      );
      return;
    }
    if (old.length === 0) {
      executeWriteSet(typedRuns, []);
      return;
    }
    showAlert(
      "Replace what's there?",
      `${old.length === 1 ? '1 test you wrote before covers' : `${old.length} tests you wrote before cover`} the same times. Replacing removes ${old.length === 1 ? 'it' : 'them'} and writes this list.`,
      [
        { label: 'Cancel', onClick: () => setAlertState(null) },
        {
          label: 'Replace',
          main: true,
          onClick: () => {
            setAlertState(null);
            executeWriteSet(typedRuns, old);
          },
        },
      ],
    );
  }, [executeWriteSet, live, showAlert, typedRuns]);

  const removeSet = useCallback(
    (items: Written[]) => {
      for (const w of items) {
        healthStore.removeTest(w.id);
        store.forgetWritten(w.id);
      }
      reloadStore();
      setSetResultGood(true);
      setSetResult(
        `${items.length === 1 ? '1 run' : `${items.length} runs`} removed from the local store.`,
      );
    },
    [reloadStore],
  );

  const renderScreen = () => {
    if (route.name === 'tabs') {
      if (route.tab === 0) {
        return (
          <TestsTab
            presets={presets}
            live={live}
            onSelectTab={(tab) => setRoute({ name: 'tabs', tab })}
            onAskWrite={(preset) => setWriteModal({ preset, mode: 'write' })}
            onAskLive={(preset) => setWriteModal({ preset, mode: 'live' })}
            onStopLive={stopLive}
            onOpenEdit={(id) => setRoute({ name: 'edit', id })}
            onOpenSeveral={() => setRoute({ name: 'several' })}
            onOpenDemo={() => setRoute({ name: 'demo' })}
            onOpenPrivacy={() => setRoute({ name: 'privacy' })}
          />
        );
      }
      if (route.tab === 1) {
        return (
          <WrittenTab
            items={written}
            onSelectTab={(tab) => setRoute({ name: 'tabs', tab })}
            onOpenDetail={(id) => setRoute({ name: 'detail', id })}
            onRemoveAll={removeAll}
          />
        );
      }
      return (
        <ArrivedTab
          onSelectTab={(tab) => setRoute({ name: 'tabs', tab })}
          onError={(title, msg) => showAlert(title, msg)}
        />
      );
    }

    if (route.name === 'detail') {
      const item = written.find((w) => w.id === route.id);
      if (!item) {
        return (
          <WrittenTab
            items={written}
            onSelectTab={(tab) => setRoute({ name: 'tabs', tab })}
            onOpenDetail={(id) => setRoute({ name: 'detail', id })}
            onRemoveAll={removeAll}
          />
        );
      }
      return (
        <DetailScreen
          written={item}
          isLive={live?.id === item.id}
          onBack={() => setRoute({ name: 'tabs', tab: 1 })}
          onAskWrite={(preset) => setWriteModal({ preset, mode: 'write' })}
          onRemove={removeOne}
          onForget={(id) => {
            store.forgetWritten(id);
            reloadStore();
            setRoute({ name: 'tabs', tab: 1 });
          }}
          onToast={showToast}
          onError={(title, msg) => showAlert(title, msg)}
        />
      );
    }

    if (route.name === 'edit') {
      const initial = route.id ? presets.find((p) => p.id === route.id) ?? null : null;
      return (
        <EditScreen
          initialPreset={initial}
          initialIsNew={!initial}
          onBack={() => setRoute({ name: 'tabs', tab: 0 })}
          onSave={(p) => {
            store.savePreset(p);
            reloadStore();
            setRoute({ name: 'tabs', tab: 0 });
          }}
          onDelete={(p) => {
            showAlert(
              `Delete ${p.name}?`,
              'Anything it already wrote stays in the list until you remove it there.',
              [
                { label: 'Cancel', onClick: () => setAlertState(null) },
                {
                  label: 'Delete',
                  main: true,
                  onClick: () => {
                    setAlertState(null);
                    store.deletePreset(p.id);
                    reloadStore();
                    setRoute({ name: 'tabs', tab: 0 });
                  },
                },
              ],
            );
          }}
          onError={(title, msg) => showAlert(title, msg)}
          onToast={showToast}
        />
      );
    }

    if (route.name === 'several') {
      return (
        <SeveralScreen
          runs={typedRuns}
          written={written}
          result={setResult}
          resultGood={setResultGood}
          onBack={() => setRoute({ name: 'tabs', tab: 0 })}
          onLoadReady={(list) => {
            setSetResult(null);
            store.putTyped(list);
            reloadStore();
          }}
          onClearList={() => {
            setSetResult(null);
            store.putTyped([]);
            reloadStore();
          }}
          onDuplicate={(d) => {
            setSetResult(null);
            store.saveTyped(d);
            reloadStore();
          }}
          onEditRun={(id) => setRoute({ name: 'typed-edit', id })}
          onWriteAll={askWriteAll}
          onRemoveSet={removeSet}
          onAskStartOver={() => {
            showAlert(
              'Start the list over?',
              `This clears the ${typedRuns.length} on your list. Runs already written stay there until you remove their set.`,
              [
                { label: 'Cancel', onClick: () => setAlertState(null) },
                {
                  label: 'Empty it',
                  onClick: () => {
                    setAlertState(null);
                    setSetResult(null);
                    store.putTyped([]);
                    reloadStore();
                  },
                },
                {
                  label: 'Load a ready set',
                  main: true,
                  onClick: () => {
                    setAlertState(null);
                    setSetResult(null);
                    store.putTyped(readyTypedSet(Math.floor(Date.now() / 1000)));
                    reloadStore();
                  },
                },
              ],
            );
          }}
        />
      );
    }

    if (route.name === 'typed-edit') {
      const initial = route.id ? typedRuns.find((d) => d.id === route.id) ?? null : null;
      return (
        <TypedRunScreen
          initialRun={initial}
          allRuns={typedRuns}
          onBack={() => setRoute({ name: 'several' })}
          onSave={(d) => {
            setSetResult(null);
            store.saveTyped(d);
            reloadStore();
            setRoute({ name: 'several' });
          }}
          onDelete={(id) => {
            setSetResult(null);
            store.deleteTyped(id);
            reloadStore();
            setRoute({ name: 'several' });
          }}
          onError={(title, msg) => showAlert(title, msg)}
        />
      );
    }

    if (route.name === 'demo') {
      return (
        <DemoLogScreen
          runs={demoRuns}
          onBack={() => setRoute({ name: 'tabs', tab: 0 })}
          onFill={(list) => {
            demoStore.put(list);
            reloadStore();
          }}
          onAskStartOver={() => {
            showAlert(
              'Start the log over?',
              `This replaces all ${demoRuns.length} activities in this log.`,
              [
                { label: 'Cancel', onClick: () => setAlertState(null) },
                {
                  label: 'Empty it',
                  onClick: () => {
                    setAlertState(null);
                    demoStore.put([]);
                    reloadStore();
                  },
                },
                {
                  label: 'Fill with samples',
                  main: true,
                  onClick: () => {
                    setAlertState(null);
                    demoStore.put(demoSamples(Math.floor(Date.now() / 1000)));
                    reloadStore();
                  },
                },
              ],
            );
          }}
          onOpenRun={(id) => setRoute({ name: 'demo-run', id })}
          onEditRun={(id) => setRoute({ name: 'demo-edit', id })}
        />
      );
    }

    if (route.name === 'demo-run') {
      const run = demoRuns.find((d) => d.id === route.id);
      if (!run) {
        return (
          <DemoLogScreen
            runs={demoRuns}
            onBack={() => setRoute({ name: 'tabs', tab: 0 })}
            onFill={(list) => {
              demoStore.put(list);
              reloadStore();
            }}
            onAskStartOver={() => {}}
            onOpenRun={(id) => setRoute({ name: 'demo-run', id })}
            onEditRun={(id) => setRoute({ name: 'demo-edit', id })}
          />
        );
      }
      return (
        <DemoRunScreen
          run={run}
          onBack={() => setRoute({ name: 'demo' })}
          onEdit={() => setRoute({ name: 'demo-edit', id: run.id })}
        />
      );
    }

    if (route.name === 'demo-edit') {
      const initial = route.id ? demoRuns.find((d) => d.id === route.id) ?? null : null;
      return (
        <DemoEditScreen
          initialRun={initial}
          onBack={() => setRoute(initial ? { name: 'demo-run', id: initial.id } : { name: 'demo' })}
          onSave={(d) => {
            demoStore.save(d);
            reloadStore();
            setRoute({ name: 'demo' });
          }}
          onDelete={(d) => {
            showAlert(`Delete ${d.name}?`, 'This removes the activity from the demo log.', [
              { label: 'Cancel', onClick: () => setAlertState(null) },
              {
                label: 'Delete',
                main: true,
                onClick: () => {
                  setAlertState(null);
                  demoStore.delete(d.id);
                  reloadStore();
                  setRoute({ name: 'demo' });
                },
              },
            ]);
          }}
          onError={(title, msg) => showAlert(title, msg)}
        />
      );
    }

    return <PrivacyScreen onBack={() => setRoute({ name: 'tabs', tab: 0 })} />;
  };

  return (
    <>
      {renderScreen()}

      {writeModal && (
        <WriteTestModal
          preset={writeModal.preset}
          mode={writeModal.mode}
          onClose={() => setWriteModal(null)}
          onWriteNow={(named) => {
            setWriteModal(null);
            tryWrite(named, Math.floor(Date.now() / 1000) - totalSeconds(named));
          }}
          onWriteAt={(named, start) => {
            setWriteModal(null);
            tryWrite(named, start);
          }}
          onStartLive={(named) => {
            setWriteModal(null);
            startLive(named);
          }}
        />
      )}

      {alertState && (
        <AlertModal
          title={alertState.title}
          message={alertState.message}
          actions={alertState.actions}
          onClose={() => setAlertState(null)}
        />
      )}

      <Toast message={toastMsg} />
    </>
  );
}

export default App;
