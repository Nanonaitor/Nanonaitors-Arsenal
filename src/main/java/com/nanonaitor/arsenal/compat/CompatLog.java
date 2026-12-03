package com.nanonaitor.arsenal.compat;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reports a broken optional-mod integration once instead of crashing a tick
 * handler. Callers fall back to Arsenal's built-in behavior afterwards.
 */
public final class CompatLog {
    private static final Set<String> REPORTED =
        Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    private CompatLog() {}

    /** Mods Arsenal works with when present. All optional. */
    private static final String[] SUPPORTED = {"baubles", "bettercombatmod", "defiledlands", "iceandfire", "mobends",
        "quark", "reskillable", "setbonus", "shieldbreak", "socketed", "spartanshields", "spartanweaponry", "srparasites", "xat"};

    /**
     * Runs one optional part of loading. If another mod, or a piece of one, is
     * missing or different, only that part is skipped and the game still loads.
     */
    public static void optional(String feature, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException | LinkageError missing) {
            NanonaitorsArsenal.LOGGER.error("Skipped {}: something it needs is missing or different. The rest of Arsenal works normally.",
                feature, missing);
        }
    }

    /** One log line: which supported mods are here, and which are not (their features are simply off). */
    public static void reportSupportedMods() {
        StringBuilder found = new StringBuilder(), missing = new StringBuilder();
        for (String id : SUPPORTED) {
            StringBuilder list = net.minecraftforge.fml.common.Loader.isModLoaded(id) ? found : missing;
            list.append(list.length() == 0 ? "" : ", ").append(id);
        }
        NanonaitorsArsenal.LOGGER.info("Supported mods found: {}. Not installed (not needed): {}.",
            found.length() == 0 ? "none" : found, missing.length() == 0 ? "none" : missing);
    }

    public static void warnOnce(String key, String message, Throwable cause) {
        if (REPORTED.add(key)) {
            NanonaitorsArsenal.LOGGER.error("{} Arsenal will use its fallback behavior.", message, cause);
        }
    }
}
