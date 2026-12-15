package com.evcarhud.map3d.pure;

/** Monotonic time only. A route preview never arms a return to the car. */
final class FollowController {
    static final long IDLE_MS = 8000;
    /** R21: user setting for the automatic return to the car after map gestures. */
    static final long[] IDLE_CHOICES = {8000, 15000, 30000};
    long idleMs = IDLE_MS;
    static long choice(int index) { return IDLE_CHOICES[Math.floorMod(index, IDLE_CHOICES.length)]; }
    private long released = -1, returning = -1;
    private double seconds;
    private boolean exploring, touching;
    double startLat, startLon, startBearing, startPitch, startRange;

    void reset() {
        touching = exploring = false;
        released = returning = -1;
    }

    boolean touching(){return touching;}

    void down() { touching = true; }

    void explore() {
        exploring = true;
        released = returning = -1;
    }

    void release(long now) {
        touching = false;
        if (exploring) released = now;
    }

    void extend(long now) {
        if (exploring && !touching) released = now;
    }

    boolean due(long now) {
        return exploring && !touching && released >= 0 && now - released >= idleMs;
    }

    void begin(long now, double lat, double lon, double bearing, double pitch,
               double range, boolean automatic) {
        reset();
        startLat = lat;
        startLon = lon;
        startBearing = bearing;
        startPitch = pitch;
        startRange = range;
        seconds = automatic ? .85 : .36;
        returning = now;
    }

    boolean returning() { return returning >= 0; }

    double fraction(long now) {
        if (!returning()) return 1;
        double t = Math.max(0, (now - returning) / (seconds * 1000));
        if (t >= 1) {
            returning = -1;
            return 1;
        }
        return t*t*(3-2*t);
    }

    static double angle(double from, double to, double f) {
        return (from + ((to-from+540)%360-180)*f + 360)%360;
    }
}
