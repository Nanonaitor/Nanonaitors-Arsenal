package com.nanonaitor.arsenal.compat;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraftforge.fml.ModList;

/** Log lines about other mods. All of them are optional: a missing or different one only turns its own feature off. */
public final class CompatLog {
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();
    /** Mods Arsenal works with when present. */
    private static final String[] SUPPORTED = {"iceandfire", "jei", "justlevelingfork", "mobends", "rlcombat",
        "spartanweaponry", "spore", "srp_spartans", "srparasites", "talents"};

    /** Logs a feature that had to be skipped, once per game start. */
    public static void skipped(String feature, Throwable cause) {
        if (REPORTED.add(feature)) com.mojang.logging.LogUtils.getLogger().warn(
            "Skipped {}: the other mod is a different version or incomplete. The rest of Arsenal works normally.", feature, cause);
    }

    /** One log line: which supported mods are here, and which are not (their features are simply off). */
    public static void reportSupportedMods() {
        com.mojang.logging.LogUtils.getLogger().info("Arsenal: supported mods found: {}. Not installed (not needed): {}.",
            list(true), list(false));
    }

    private static String list(boolean installed) {
        String ids = Stream.of(SUPPORTED).filter(id -> ModList.get().isLoaded(id) == installed).collect(Collectors.joining(", "));
        return ids.isEmpty() ? "none" : ids;
    }

    private CompatLog() {}
}
