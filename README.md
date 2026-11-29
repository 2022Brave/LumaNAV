# LumaNAV

<p align="center">
  <strong>Find your way. Feel the drive.</strong><br/>
  A modern Android navigation and automotive cockpit, built for the road ahead.
</p>

<p align="center">
  <a href="https://github.com/2022Brave/LumaNAV/releases"><strong>Get the latest beta</strong></a>
  &nbsp;·&nbsp;
  <a href="https://github.com/2022Brave/LumaNAV/issues/new/choose">Report a bug</a>
  &nbsp;·&nbsp;
  <a href="https://github.com/2022Brave/LumaNAV/tree/branding/lumanav-android-auto">Explore development</a>
</p>

<p align="center">
  <img alt="Android" src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white"/>
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white"/>
  <img alt="Status" src="https://img.shields.io/badge/Status-Experimental%20Beta-orange"/>
  <img alt="Build" src="https://img.shields.io/badge/CI-Build%20%23480%20passed-brightgreen"/>
</p>

---

## App preview

<p align="center">
  <img src="1795823740774.png" alt="LumaNAV app interface preview" width="900"/>
</p>

*This is an early preview of the interface. More in-app screenshots will be added as the beta evolves.*

## What is LumaNAV?

LumaNAV is an Android navigation and automotive cockpit project built with Kotlin, Jetpack Compose and Material 3. It brings navigation, driving information, voice interaction and media controls together in one driver-focused interface.

The project is in active development. The APKs shared through GitHub Releases are **experimental beta builds**, not a stable production release.

## Features

| Feature | What it offers |
| --- | --- |
| **Navigation & Maps** | GPS-based location, destination search, driving routes, route geometry, ETA and rerouting support. |
| **Android Auto (experimental)** | Native car-screen navigation UI, destination search, manoeuvre guidance, map rendering and spoken turn guidance. Physical head-unit validation is still pending. |
| **Voice assistant** | Speech input for supported commands and spoken navigation guidance. |
| **Drive cockpit** | A focused dashboard with driving-oriented information and vehicle-style visualisations. |
| **HUD & Always-on display** | Dedicated driving display and low-distraction AOD experiences. |
| **Music & media** | Media-session integration for compatible audio apps, including playback metadata and controls where supported. |
| **Traffic Pulse** | Traffic-oriented information and reporting concepts. Some content may be sample/demo data; it is not a verified live traffic feed. |
| **Vehicle view** | Vehicle information and visual telemetry. Values may be demonstration data when no live vehicle data source is connected. |
| **Weather** | Current weather information through the configured weather service. |
| **Over-the-air updates** | In-app update delivery for supported development builds. |

## Download the beta

1. Open the [GitHub Releases](https://github.com/2022Brave/LumaNAV/releases) page.
2. Choose the newest release marked **Pre-release**.
3. Download the .apk asset and install it on your Android phone.
4. If Android asks, allow installation from the browser or file manager you used to download it.

**Requirements:** Android 7.0 (API 24) or newer. The current project targets Android SDK 36.

The beta is distributed directly as an APK. You may see an Android warning because it is not installed through Google Play. Only install builds from this official repository.

## Help test LumaNAV

We welcome feedback from Android users with different devices and OS versions.

When reporting a problem, please include:
- Phone make and model
- Android version
- LumaNAV version or release tag
- What you expected to happen
- What actually happened
- Steps to reproduce the issue
- Screenshots or a screen recording, if useful

Use the [bug report form](https://github.com/2022Brave/LumaNAV/issues/new/choose) for problems and the [Issues page](https://github.com/2022Brave/LumaNAV/issues) to browse existing feedback.

## Important beta limitations

- LumaNAV is experimental software. Features, behaviour and interfaces may change between builds.
- Android Auto support is under active development and has **not yet been physically validated across supported head units**. Compatibility can vary by car display and Android Auto host.
- Navigation quality depends on GPS reception, network availability and external routing services. Always verify directions and road conditions.
- Some vehicle and traffic displays can show demonstration or sample data when a live data source is unavailable.
- Background GPS behaviour and long-duration navigation still require broader device testing.
- Do not interact with the app while driving. Set your destination before moving and follow local road laws.

## Technology

- Kotlin, Jetpack Compose and Material 3
- AndroidX Car App Library for Android Auto integration
- MapLibre for map rendering
- OSRM for driving-route requests
- Open-Meteo for weather data
- Android location, speech recognition, text-to-speech and media-session APIs

## Development

The current Android Auto beta work is maintained on the [branding/lumanav-android-auto](https://github.com/2022Brave/LumaNAV/tree/branding/lumanav-android-auto) branch. The repository's default branch may not contain every feature present in the latest beta APK.

Build prerequisites and project setup are documented in the source tree. Never commit Firebase configuration, API credentials, signing keys or other secrets.

## Feedback and contributions

LumaNAV is a personal project opened up for community testing and feedback. Please open an issue before submitting a large change so we can discuss the direction and avoid duplicated work.

---

<p align="center"><strong>LumaNAV</strong><br/>Built with curiosity. Tested on the road.</p>
