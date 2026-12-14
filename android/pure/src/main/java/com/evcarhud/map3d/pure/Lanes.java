package com.evcarhud.map3d.pure;

/**
 * R18 extension point for a future LANE ADAS source (camera lane detection, HERE Navigate
 * lane assistance or an OEM CAN feed). Pure Java, no Android types, unit tested.
 *
 * Rules carried over from the master task:
 *  - Missing data is UNKNOWN, never "one lane". A Snapshot with count < 1 cannot be built.
 *  - Real GPS mode shows only data a Source reports as measured; simulated or estimated data
 *    is accepted only while the app is in simulation.
 *  - Data older than MAX_AGE_MS is dropped so a stalled detector cannot freeze the HUD.
 * HERE Explore 4.28.2 has no lane API, so the app ships with Source.NONE.
 */
final class Lanes {
    static final long MAX_AGE_MS = 1500;
    static final int MAX_LANES = 8;

    enum Origin { MEASURED, MAP, ESTIMATED, SIMULATED }

    /** Immutable lane picture. Bit i of a mask is lane i counted from the left. */
    static final class Snapshot {
        final int count, recommended, current;
        final Origin origin;
        final double confidence;
        final long at;

        private Snapshot(int count, int recommended, int current, Origin origin, double confidence, long at) {
            this.count = count; this.recommended = recommended; this.current = current;
            this.origin = origin; this.confidence = confidence; this.at = at;
        }

        /** Returns null for anything incomplete or inconsistent instead of guessing. */
        static Snapshot of(int count, int recommended, int current, Origin origin, double confidence, long at) {
            if (count < 1 || count > MAX_LANES || origin == null) return null;
            if (!(confidence >= 0 && confidence <= 1)) return null;
            int all = (1 << count) - 1;
            if ((recommended & ~all) != 0) return null;
            if (current < -1 || current >= count) return null;
            return new Snapshot(count, recommended, current, origin, confidence, at);
        }

        boolean recommended(int lane) { return lane >= 0 && lane < count && (recommended >> lane & 1) == 1; }
    }

    interface Source {
        /** Latest snapshot or null when the source has nothing. Called on the UI thread. */
        Snapshot latest();

        Source NONE = () -> null;
    }

    /** Gate between a source and the HUD. Returns null whenever the lane panel must stay hidden. */
    static Snapshot visible(Source source, boolean simulation, long now) {
        if (source == null) return null;
        Snapshot s = source.latest();
        if (s == null || now - s.at > MAX_AGE_MS || now < s.at) return null;
        if (!simulation && (s.origin == Origin.SIMULATED || s.origin == Origin.ESTIMATED)) return null;
        if (s.confidence < .6) return null;
        return s;
    }
}
