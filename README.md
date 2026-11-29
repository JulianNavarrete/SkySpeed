# SkySpeed

SkySpeed is a free Android dashboard for live GNSS readings and trip tracking. It shows ground speed, altitude, vertical speed, and course alongside a trip timer, distance traveled, and top speed.

<img src="docs/dashboard.png" alt="SkySpeed dashboard in aviation units with ground speed, GNSS altitude, vertical speed, and ambient pressure" width="360">

*SkySpeed 0.1.11 with simulated flight and pressure readings.*

## Install

Download the APK from the [latest GitHub release](https://github.com/JulianNavarrete/SkySpeed/releases/latest) and open it on an Android 8.0 or newer device. Grant precise location access for live GNSS readings.

## Features

- Finish a trip to save its duration, distance, top speed, and maximum GNSS altitude in a local history.
- Aviation units (kt, NM, ft, ft/min, and inHg) are the default. Tap **Aviation units** to apply them together or tap an individual card to change its main unit.
- See estimated vertical accuracy when Android provides it and climb or descent in both ft/min and m/min, calculated from recent GNSS readings.
- View ambient pressure, temperature, and relative humidity on devices with the corresponding sensors. When both temperature and humidity sensors are absent, a single status line replaces their cards.
- Choose English, Spanish, or Brazilian Portuguese. SkySpeed remembers your language and units.

## Run from source

Open the project in Android Studio and let Gradle sync. Install Android SDK 37 if prompted, then select a connected device or an emulator and click **Run**.

## Project status

SkySpeed is a **very early prototype**. So far, the only physical device tested is a Samsung Galaxy S25 Ultra.

**SkySpeed is free and always will be.**
