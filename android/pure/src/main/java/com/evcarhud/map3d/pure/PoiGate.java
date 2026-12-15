package com.evcarhud.map3d.pure;

/**
 * R25: when to hide HERE POI icons while following the car on a real drive, without flicker.
 * R19 used speed with a 5/12 km/h hysteresis only; with a weak GPS the speed and freshness jump,
 * so icons blinked on and off. Now:
 *  - hide only on a trusted fix (GPS panel good, accuracy ≤ 20 m) above 12 km/h while following;
 *  - once hidden, show again only after 8 s continuously stopped (< 5 km/h, trusted) or when the
 *    driver leaves follow mode;
 *  - a weak or stale fix never changes the state (hold).
 * Pure Java for tests/pure/PoiGateTest.java.
 */
final class PoiGate {
    static final double HIDE_KPH = 12, STOP_KPH = 5, TRUST_M = 20;
    static final long SHOW_AFTER_MS = 8000;
    boolean hidden;
    private long stoppedSince = -1;

    void interruptStop() { stoppedSince = -1; }

    boolean update(boolean follow, boolean gpsGood, double kph, double accuracy, long now) {
        if (!follow) { hidden = false; stoppedSince = -1; return false; }
        boolean trusted = gpsGood && accuracy > 0 && accuracy <= TRUST_M;
        if (!trusted) { stoppedSince = -1; return hidden; }
        if (!hidden) {
            if (kph > HIDE_KPH) hidden = true;
            return hidden;
        }
        if (kph < STOP_KPH) {
            if (stoppedSince < 0) stoppedSince = now;
            if (now - stoppedSince >= SHOW_AFTER_MS) { hidden = false; stoppedSince = -1; }
        } else stoppedSince = -1;
        return hidden;
    }
}
