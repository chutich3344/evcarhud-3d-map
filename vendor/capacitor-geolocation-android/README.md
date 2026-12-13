# Capacitor Geolocation Android 6.1.1

Local copy of the Android source from `@capacitor/geolocation` 6.1.1. The original license is in `LICENSE`. The only change is in `Geolocation.java`, where the fused location request uses the configured minimum update interval, bounded to 1–10 seconds, for its requested interval and maximum batching delay. The original implementation requested 10 seconds regardless of that setting.

`android/settings.gradle` selects this directory after loading the Capacitor-generated settings. Updating the npm package does not automatically update this Android copy. Review upstream changes before upgrading.
