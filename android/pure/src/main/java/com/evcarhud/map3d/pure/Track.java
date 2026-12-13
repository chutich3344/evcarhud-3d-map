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

    static double duration(long intervalMs) {
        return Math.max(250, Math.min(2000, intervalMs));
    }

    static double fraction(long elapsedMs, double durationMs) {
        return Math.max(0, Math.min(1, elapsedMs / durationMs));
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
}
