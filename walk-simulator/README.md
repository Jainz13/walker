# Walk Simulator

An Android app for testing your own apps. It writes made-up walks and runs (steps, distance, heart
rate, workout) to Health Connect, where Google Fit can read them. It needs Android 14 or later.

Every record is marked as a manual entry from Walk Simulator. It is a test tool: don't use it for
rewards, step challenges or insurance.

## New in 1.5

- **Names exactly as typed.** "Morning 5 km" is saved as "Morning 5 km". The note inside the workout
  still says it is test data.
- **Device picker:** every entry names the phone, watch, band, ring or chest strap you choose, Garmin
  first. Change it on the Tests tab, for each run of a set, or type a device that isn't listed.
  - A phone writes steps only, and a chest strap heart rate and the workout, as the real ones do.
  - In published samples, Garmin Connect's own entries say only "watch", without brand or model. An
    app that wants to show "Garmin" for real customers then has to go by the source app,
    `com.garmin.android.apps.connectmobile`. **Watch, no brand or model** writes entries like that.
    The Arrived tab shows what your own watch sends.
  - The source app of a simulated entry is always Walk Simulator. Health Connect fills that in.
- **Edit** on every written test changes its name, device, date, time, duration, steps, distance and
  heart rate. The entries keep their ids, so other apps see the same walk changed and not a second
  one. What you don't change stays as it was, the pattern of the steps and heart rate too.
- **Old names:** the Written tab offers to take "Test: " off the workouts older versions wrote.
- **Day:** twelve hours with a few short walks in them, about 10,000 steps and no workout, to see how
  an all-day step count looks.
- The Arrived tab knows the phone's own step count by the name Android gives it since June 2026.

## New in 1.4

**Several runs at once** (on the Tests tab): list runs and walks, then write them all in one tap.

- Each one has a name, date and start time, distance, duration, steps, and average and highest heart
  rate. **Load a ready set** gives you 8 over the last two weeks to change. **Duplicate** copies one to
  the nearest free earlier day.
- What goes into Health Connect adds up to exactly what you typed: the steps, the distance, the
  duration to the second, and the average and highest heart rate. The app reads it back to check.
- It stops overlapping times, future times and dates more than 30 days back.
- A set is all or nothing. If one run fails, the runs already written are taken out again. If the
  phone closes the app part way, the set stays listed so you can remove it.
- Writing the list again replaces the tests on the same times after asking.
- **Remove set** takes out the whole set. Your list stays, so you can change it and write again.
- Entries are written as every other test: manual entry, and a note that it is test data. Nothing is
  taken from the demo log.

## New in 1.3

- **Demo log:** a clean log of runs and walks to show people. Open it from the Tests tab and tap
  **Fill with sample runs** for 12 activities over the last three weeks, or add your own. Every name
  shows exactly as you type it. Each one has distance, time, pace, steps, a heart rate chart and a
  time for each kilometre. **Edit** changes, adds or deletes them.
- The demo log lives only in this app. It never writes to Health Connect or Google Fit, it can't be
  exported, and a small "Sample data" line stays at the bottom of its screens.
- **New look:** three tabs (Tests, Written, Arrived), bigger numbers and charts, and less text. A
  saved test opens with a tap. Google Fit and Health Connect are under **More**.

## New in 1.2

- **Name each test:** a name box appears when you write a test or run it live. Up to 1.4 the workout
  got "Test: " in front of the name.
- The name goes on the workout. Steps, heart rate and distance entries have no name of their own.

## Seen on a Galaxy S24 Ultra (Dec 23, 2026)

- 1.1 installs and runs.
- Steps, distance and workouts show in Google Fit.
- Heart rate is in Health Connect, but Google Fit doesn't show it, although it has access.

## New in 1.1

- **Same tests as the watch:** quick check, walk, run and hold heart rate, with the lengths and
  targets of the Garmin test app. Steps and heart rate match that app's simulated tests second by
  second. The watch has no simulated quick check, so here it uses the walk's numbers.
- **Did my real data arrive?** Shows steps, heart rate, distance and workouts in Health Connect for
  a time you choose, with the app, recording method and device each came from. It is read only and
  asks for reading access only when you open it.
- Made-up data now carries a SIMULATED mark on every screen.

Each version installs over the older one and keeps your saved tests and list.

## Check a real watch test

1. On the watch, run **Real test > Quick check**, then sync in Garmin Connect.
2. In Health Connect, allow Garmin Connect to write steps, heart rate, distance and exercise.
3. In Walk Simulator, open the **Arrived** tab and tap **Allow reading**.

An entry that only partly overlaps the chosen time counts in full. The check covers about the last
30 days.

## Install and connect

1. Open `WalkSimulator.apk` on the phone and allow the install. If Samsung blocks it, turn off
   Auto Blocker in Settings > Security and privacy, and turn it back on afterwards.
2. Open Walk Simulator, tap **Allow access** and turn on all four items.
3. In Google Fit, open Profile > Settings and turn on **Sync Fit with Health Connect**. Allow it to
   read steps, distance, exercise and heart rate.
4. In Walk Simulator, tap "Exact numbers check", then **Write** and **End it now**.
5. Google Fit should show it after its next sync, which can take a while.

## What it does

- **Write** puts a finished test in at once, ending now or starting at a time you choose.
- **Run live** writes each minute as it passes, with a Stop button in the notification.
- **Edit** on one of your saved tests (tap it first) sets the stages (walk or run, minutes, steps per minute, heart rate) and body values.
- The **Written** tab lists each test. Open one to see its numbers by stage and minute, edit it,
  check it against what Health Connect holds, save a CSV, write it again or remove it.
- **Remove all test data** removes only what this app wrote. Google Fit keeps its own copy of what
  it already read, so look there too.

## How the numbers are made

- Steps: exactly the steps per minute you set. Distance: steps times step length.
- Heart rate, when left empty: oxygen cost from the ACSM level walking and running equations, turned
  into a share of the range between resting and maximum heart rate.
- Natural curve: climbs faster in a run than a walk, eases down over about a minute, and creeps up
  1 bpm per 5 minutes of running after the first 10. Turn it off for exact flat values.
- The same settings always give the same numbers, also with random variation on.
- Defaults: resting 65, maximum 185, VO2 max 42, steps of 75 cm walking and 100 cm running, one
  reading every 10 seconds.

"Exact numbers check" gives 2,600 steps, 2.35 km, and an average heart rate of 125 bpm: 100 for the
10 walking minutes and 150 for the 10 running minutes.

## Build and test

GitHub builds and tests each push to `walk-simulator`: see **Actions > Build the APK**, where a
finished run has the APK and pictures of every screen.

By hand, `FRAMEWORK=<jar> ./build.sh` makes `dist/WalkSimulator.apk`. The jar is Maven Central's
`org.robolectric:android-all:14-robolectric-10818077`. Tools on Ubuntu: a JDK, `aapt`,
`dalvik-exchange`, `zipalign`, `apksigner`. Keep `signing/test.keystore`: updates install over the
old app only when signed with the same key.

`run-tests.sh` runs the tests with Robolectric 4.16 (`LIBS` = its jars, `SDK_DIR` = the folder with
the framework jar under its original name). `tests/pom.xml` lists the jars. `tests/stubs` holds small stand-ins for androidx.test
classes, only for the tests.
