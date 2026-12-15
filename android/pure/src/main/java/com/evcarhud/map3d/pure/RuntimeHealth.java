package com.evcarhud.map3d.pure;

/** Android thermal severity levels and a monotonic clock. No location or request payloads. */
final class RuntimeHealth {
    static final int MODERATE = 2;
    static final long COOL_MS = 15_000;
    enum Event { LOAD, SAMPLE, OFFLINE, SEARCH_FAILED, ROUTE_FAILED, RETRY, ROUTE_OK, REROUTE_FAILED }
    int thermal = -1;
    boolean limited;
    private long coolSince = -1;

    void sample(int status, long now) {
        thermal = status;
        if (status >= MODERATE) {
            limited = true;
            coolSince = -1;
        } else if (status < 0) {
            coolSince = -1;
        } else if (limited) {
            if (coolSince < 0) coolSince = now;
            if (now - coolSince >= COOL_MS) limited = false;
        }
    }

    int cap(boolean eco) { return eco || limited ? 30 : 40; }

    String diagnostic(Event event, boolean eco, int gpsState, boolean guiding, boolean sim, int calls) {
        return "event=" + event + " cap=" + cap(eco) + " thermal=" + thermal + " eco=" + eco
                + " gps=" + gpsState + " guiding=" + guiding + " sim=" + sim + " routeCalls=" + calls;
    }
}
