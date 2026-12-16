# WakeCode

A daily Android alarm for LeetCode user `letscrackit01`. The continuous two-tone buzzer stops when LeetCode reports a new Accepted submission for the daily problem after the alarm starts. There is no in-app snooze, timeout or dismiss button. The service checks playback every second and retries if playback stops, even when the network is offline.

## Install

Download [WakeCode.apk](WakeCode.apk) on Android 8 or newer, install it and grant the requested notification and alarm permissions. Allow full-screen alerts for the lock screen. Preview the sound, choose a local time and enable the daily alarm.

Solve on any device using the configured account. WakeCode checks the 20 most recent public accepted submissions every 25 seconds. It locks in the daily problem on the first successful lookup while ringing. An internet connection is required. If LeetCode is unreachable or changes its API, the alarm can keep ringing. Android volume and force-stop controls remain available.

## Build

Run `bash build.sh` with a JDK, Python 3, OpenSSL, zip, Android SDK platform 35 and Build Tools 35.0.0 installed. Set `ANDROID_HOME` to the SDK directory. The script generates a local signing key on first use. Keep signing.p12 and signing.pass private and backed up for updates.

The live verification test in test/Verify.java uses the org.json library on a desktop JVM. The APK signature and verification logic were tested. Test alarm delivery on your phone before relying on it.
