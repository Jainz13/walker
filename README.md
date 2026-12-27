# Walk Simulator

An Android app for testing health apps without doing the exercise. It writes simulated walks and runs
(steps, distance, heart rate and workouts) to Health Connect, where the app you are testing can read
them. It needs Android 14 or later. The current version is **1.5**.

Every entry is marked as a manual entry from Walk Simulator. It is a test tool: don't use it for
rewards, step challenges or insurance.

## What it can do

- **Ready tests:** a 2-minute quick check, a walk, a run, a heart rate to hold, and a 12-hour day with
  about 10,000 steps.
- **Your own tests:** stages of walking and running, each with its minutes, steps per minute and heart
  rate.
- **Several runs at once:** type the exact distance, time, steps and heart rate of each run, then
  write them all in one tap.
- **Live runs:** each minute is written as it passes.
- **Device picker:** every entry names the phone, watch, band, ring or chest strap you choose, with
  Garmin first. You can also type a device that isn't listed.
- **Edit:** change the name, device, date, time or numbers of anything it has already written. The
  same entry is updated, so there is no second copy.
- **Check and clean up:** compare Health Connect with what was planned, save a CSV, and remove one
  test, a set or everything.
- **Arrived:** see what other apps, such as Garmin Connect, wrote to Health Connect, with the
  recording method and device of each entry.

## Install

1. Sign in to GitHub and open
   [Actions > Build the APK](https://github.com/Jainz13/walker/actions/workflows/build-apk.yml).
2. Open the newest run with a green tick and download **WalkSimulator.apk** under *Artifacts*. GitHub
   keeps it for 90 days. After that, **Run workflow** makes a fresh one.
3. Open the file on the phone and allow the install. If a Samsung phone blocks it, turn off Auto
   Blocker while installing.
4. Open Walk Simulator, tap **Allow access** and turn on all four items.

Each version installs over the older one and keeps your tests. `WalkSimulator.apk` in this folder is
still version 1.4.

## What is in this repository

| Folder | What it holds |
|---|---|
| [`walk-simulator`](walk-simulator) | The Android app, its tests, and a [detailed guide](walk-simulator/README.md) with what is new in each version and how the numbers are made |
| [`src`](src) | A copy of the screens for the browser, made with React. It saves only in the browser and never reaches Health Connect, and it has the plain names of 1.5 but not the device picker or editing |
| [`.github/workflows`](.github/workflows) | The build that runs on GitHub after each change to the Android app |

## Work on it

- **Android app:** push a change to `walk-simulator` and GitHub builds it, runs the tests and keeps the
  APK. To build it on your own computer, see the
  [detailed guide](walk-simulator/README.md#build-and-test).
- **Browser copy:** `npm install`, then `npm run dev`, and open http://localhost:3000.
