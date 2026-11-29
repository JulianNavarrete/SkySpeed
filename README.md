# SkySpeed

SkySpeed is an Android dashboard for live GPS readings and trip tracking. It shows ground speed, altitude, and course, and tracks elapsed time, distance traveled, and top speed during a trip.

<img src="docs/dashboard.png" alt="SkySpeed dashboard showing ground speed, trip stats, and environmental readings" width="360">

*SkySpeed dashboard with simulated GPS and pressure readings.*

## Features

- Finish a trip to save its duration, distance, top speed, and maximum GNSS altitude in a local history.
- Aviation units (kt, NM, ft, ft/min, and inHg) are the default. Tap **Aviation units** to apply them together or tap a card to change its main unit.
- The altitude card shows estimated vertical accuracy when Android provides it.
- The vertical speed card estimates climb and descent from recent GNSS readings and shows both ft/min and m/min. Tap it to choose the main unit independently of altitude.
- View ambient pressure, temperature, and relative humidity on devices with the corresponding sensors.
- Choose English, Spanish, or Brazilian Portuguese. SkySpeed remembers your language and units.

## Run from source

Open the project in Android Studio and let Gradle sync. Install Android SDK 37 if prompted, then select a connected device or an emulator and click **Run**. SkySpeed supports Android 8.0 and later. Grant precise location access to see live GPS readings.

## Project status

SkySpeed is a **very early prototype**. So far, the only physical device tested is a Samsung Galaxy S25 Ultra.

**SkySpeed is free and always will be.**
