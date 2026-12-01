<p align="center"><img src="docs/store/icon-512.png" width="128" alt="Adhan icon"></p>

# Adhan (com.temzit.adan)

Offline Android prayer-times app for Morocco. Prayer times follow the official tables of the Ministry of Habous and Islamic Affairs. Java, no libraries, no INTERNET permission.

All times are computed on the device and calibrated to Morocco's official Habous tables; no connection is ever needed.

| Prayer times | Qibla compass | Calendar |
| --- | --- | --- |
| ![Prayer times](docs/store/screenshots/01-times.jpg) | ![Qibla compass](docs/store/screenshots/02-qibla.jpg) | ![Calendar](docs/store/screenshots/03-calendar.jpg) |

Build: GitHub Actions builds and signs the APK into Releases (secrets KS_B64 and KS_PASS). Locally: KS=/path/keystore.jks KS_PASS=... app/build.sh (JDK 17, ANDROID_HOME with build-tools 34.0.0 and platform 34).
Version 2.13 (versionCode 15).
