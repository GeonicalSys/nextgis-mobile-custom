package com.nextgis.mobile.util;

import java.util.Locale;

/** Android exit codes are stable API constants. Kept independent of Android for archive replay. */
final class DiagnosticsExitPolicy {
    static final int LOW_MEMORY = 3, OTHER = 13, CACHED = 400;
    enum Route { ORIGINAL, COUNT, SYNC_REPORT, SYNC, TRACK, IMPORT, SAVE, STARTUP, ACTIVE, UNCERTAIN }

    static boolean candidate(int reason) {
        return reason == LOW_MEMORY || reason == OTHER;
    }

    static Route route(int reason, int status, int importance, int build, boolean linked,
                       boolean recording, boolean importing, String operation, String phase,
                       String checkpoint, int memoryLow) {
        if (!candidate(reason)) return Route.ORIGINAL;
        // An unrelated unfinished operation must remain visible even alongside a sync report.
        if (recording || "TRACK".equals(operation) || "WALK".equals(operation)
                || checkpoint.startsWith("LOCATION_")) return Route.TRACK;
        if (importing || (checkpoint.startsWith("LAYER_") && !"LAYER_DONE".equals(checkpoint)))
            return Route.IMPORT;
        if ("SAVE".equals(phase) || "RESTORE".equals(phase) || "GEOMETRY_EDIT".equals(operation)
                || "ATTRIBUTE_FORM".equals(operation) || "PREPARE_BACKUP".equals(checkpoint))
            return Route.SAVE;
        if (linked) return Route.SYNC_REPORT;
        if (("SYNC".equals(operation) && ("START".equals(phase) || "FAILED".equals(phase)))
                || "SYNC_CREATE".equals(checkpoint) || "SYNC_READY".equals(checkpoint)) return Route.SYNC;
        if ("INIT".equals(checkpoint) || "MAP_BOOTSTRAP".equals(checkpoint)
                || "WORKER_SETUP".equals(checkpoint) || "TRACK_MIGRATION".equals(checkpoint))
            return Route.STARTUP;
        if (importance != CACHED || status != 0 || memoryLow == 1
                || "RENDER_PRESSURE".equals(checkpoint)) return Route.ACTIVE;
        if (build <= 0 || "FAILED".equals(phase)) return Route.UNCERTAIN;
        // 230 introduced the witness. Do not treat its unexpected absence as a clean exit.
        if (checkpoint.isEmpty()) return build < 230 ? Route.COUNT : Route.UNCERTAIN;
        if (!"READY".equals(checkpoint) && !"SYNC_DONE".equals(checkpoint)
                && !"RENDER_DETACH".equals(checkpoint)) return Route.UNCERTAIN;
        if ("STARTUP".equals(operation) && "START".equals(phase)) return Route.COUNT;
        if ("SYNC".equals(operation) && ("FINISHED".equals(phase) || "CANCELLED".equals(phase)))
            return Route.COUNT;
        return Route.UNCERTAIN;
    }

    /** OS text is unstable and can contain private strings. Never persist it or use it to suppress. */
    static String category(String description) {
        if (description == null || description.trim().isEmpty()) return "unavailable";
        String value = description.toLowerCase(Locale.ROOT);
        if (value.contains("low memory") || value.contains("lowmemorykiller") || value.contains("lmkd"))
            return "memory";
        if (value.contains("cached") || value.contains("empty process")) return "cached";
        if (value.contains("package update") || value.contains("system update")) return "update";
        if (value.contains("idle")) return "idle";
        return "other";
    }

    private DiagnosticsExitPolicy() {}
}
