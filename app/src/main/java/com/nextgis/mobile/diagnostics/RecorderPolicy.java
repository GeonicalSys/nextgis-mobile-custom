package com.nextgis.mobile.diagnostics;

/** Time is elapsedRealtime, including suspend. No preference or lifecycle event can renew it. */
final class RecorderPolicy {
    static final long LIMIT = 30 * 60_000L;
    static final int RAW = 24 * 1024 * 1024, ZIP = 16 * 1024 * 1024;
    static final long UNPACKED = 40L * 1024 * 1024;
    static final long RETAIN = 7L * 86_400_000L;
    final long start;
    RecorderPolicy(long start) { this.start = start; }

    boolean accepts(long now) {
        return now >= start && now - start < LIMIT;
    }

    static boolean armed(long issuedAt, long now) {
        return issuedAt > 0 && now >= issuedAt && now - issuedAt < LIMIT;
    }

    static boolean temporary(int status) {
        return status == 408 || status == 429 || status >= 500;
    }
}
