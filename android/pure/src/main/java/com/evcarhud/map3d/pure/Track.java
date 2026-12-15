package com.evcarhud.map3d.pure;

import java.util.Arrays;

/** Distances are metres along the original HERE vertices. No extrapolation. */
final class Track {
    final double[] lat, lon, metres;

    Track(double[] lat, double[] lon) {
        this.lat = lat;
        this.lon = lon;
        metres = new double[lat.length];
        for (int i = 1; i < lat.length; i++) {
            double east = (lon[i] - lon[i-1]) * Math.cos(Math.toRadians(lat[i-1]));
            metres[i] = metres[i-1] + 111320 * Math.hypot(east, lat[i] - lat[i-1]);
        }
    }

    int segment(double d) {
        int i = Arrays.binarySearch(metres, d);
        if (i < 0) i = -i - 2;
        while (i + 1 < metres.length && metres[i+1] <= d) i++;
        return Math.max(0, Math.min(i, metres.length - 2));
    }

    // Search near last progress to avoid jumping to a different lap at a crossing.
    // Return NaN when no plausible segment is available.
    double match(double y, double x, double accuracy, double previous, double travel) {
        if (accuracy > 25) return Double.NaN;
        double scale = 111320 * Math.cos(Math.toRadians(y));
        double best = Double.POSITIVE_INFINITY, result = Double.NaN;
        boolean local = Double.isFinite(previous);
        double end = local ? previous + 40 + travel * 1.6 : Double.POSITIVE_INFINITY;
        double corridor = Math.max(8, Math.min(20, accuracy * 1.5));
        for (int i = local ? segment(previous - 20) : 0;
             i + 1 < metres.length && metres[i] <= end; i++) {
            double dx = (lon[i+1]-lon[i])*scale, dy = (lat[i+1]-lat[i])*111320;
            double square = dx*dx + dy*dy;
            if (square < 1e-6) continue;
            double ax = (x-lon[i])*scale, ay = (y-lat[i])*111320;
            double t = Math.max(0, Math.min(1, (ax*dx + ay*dy)/square));
            double d = metres[i] + t*(metres[i+1]-metres[i]);
            if (local && (d < previous-20 || d > end)) continue;
            double error = Math.hypot(ax-t*dx, ay-t*dy);
            double score = error + (local ? .12*Math.abs(d-previous-travel) : 0);
            if (error <= corridor && score < best) {
                result = d;
                best = score;
            }
        }
        return result;
    }

    static boolean usable(long age, double accuracy, boolean cached, boolean acquiring) {
        if (age < 0 || accuracy <= 0 || !Double.isFinite(accuracy)) return false;
        return cached ? age <= 2500 && accuracy <= 20
                      : age < 5000 && accuracy <= (acquiring ? 30 : 60);
    }

    static double duration(long intervalMs) {
        return Math.max(250, Math.min(2000, intervalMs));
    }

    static double fraction(long elapsedMs, double durationMs) {
        return Math.max(0, Math.min(1, elapsedMs / durationMs));
    }

    // Hold the last accepted point inside the accuracy radius, not the last jitter sample.
    static boolean hold(double moved, double accuracy, double speed, boolean hasSpeed) {
        double radius = Math.max(2, Math.min(6, accuracy * .65));
        return hasSpeed ? speed < .6 && moved <= Math.max(radius, Math.min(10,accuracy))
                        : moved <= radius;
    }

    // Detect slow travel without accepting a single noisy fix as movement.
    static final class Motion {
        private double lastCourse = Double.NaN;
        boolean advance(double step, double bearing, long interval, double accuracy) {
            if (interval <= 0 || interval > 3000 || accuracy > 15 ||
                    step < Math.max(.75, accuracy * .22) || step * 1000 / interval < .6) {
                lastCourse = Double.NaN;
                return false;
            }
            boolean aligned = Math.abs((bearing - lastCourse + 540) % 360 - 180) <= 32;
            lastCourse = bearing;
            return aligned;
        }
    }

    static boolean plausible(double moved, double accuracy, long intervalMs) {
        return intervalMs > 5000 || moved <= 65 * intervalMs / 1000. + Math.max(12, accuracy);
    }

    static boolean highway(boolean wasHighway, double speedKph) {
        return speedKph >= (wasHighway ? 62 : 75);
    }

    static double suvScale(double range) {
        return Math.max(.65, Math.min(1.65, 1.35*Math.sqrt(195/Math.max(1, range))));
    }
    /** R24: display size of the car relative to R22 (menu "Cỡ xe"). Default 65% = 35% smaller. */
    static final double[] CAR_SIZES = {.65, .8, 1};
    static double carSize(int choice) { return CAR_SIZES[Math.floorMod(choice, CAR_SIZES.length)]; }
    /** R24: how many times wider the drawn car is than a real 1.89 m VF7 at the camera target. */
    static double oversize(double carWidthPx, double pxPerMetre) {
        return pxPerMetre > 0 ? carWidthPx / (1.89 * pxPerMetre) : Double.NaN;
    }
}
