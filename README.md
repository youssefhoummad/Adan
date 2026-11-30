# Adhan (com.temzit.adan)

Offline Android prayer-times app (Morocco, Habous-calibrated). Java, no libraries, no INTERNET permission.
Build: GitHub Actions builds and signs the APK into Releases (secrets KS_B64 and KS_PASS). Locally: KS=/path/keystore.jks KS_PASS=... app/build.sh (JDK 17, ANDROID_HOME with build-tools 34.0.0 and platform 34).
Version 2.11 (versionCode 13).
