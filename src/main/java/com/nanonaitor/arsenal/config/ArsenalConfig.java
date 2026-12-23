package com.nanonaitor.arsenal.config;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.common.ForgeConfigSpec.Builder;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

public final class ArsenalConfig {
   private static final Builder BUILDER = new Builder();
   public static final BooleanValue ENABLE_ENCHANTMENTS;
   public static final IntValue ROTATION_FORCE_MAX_LEVEL;
   public static final BooleanValue MOB_EQUIPMENT;
   public static final DoubleValue MOB_REPLACEMENT_CHANCE;
   public static final Map<String, BooleanValue> ENCHANTMENTS = new LinkedHashMap<>();
   public static final BooleanValue UNLOCK_RECIPES;
   public static final ForgeConfigSpec SPEC;

   public static boolean enabled(String id) {
      return ENABLE_ENCHANTMENTS.get() && ENCHANTMENTS.get(id).get();
   }

   private ArsenalConfig() {
   }

   static {
      BUILDER.push("enchantments");
      ENABLE_ENCHANTMENTS = BUILDER.comment("Master switch for every Nanonaitor's Arsenal enchantment.").define("enabled", true);

      for (String id : new String[]{"rotation_force", "reverso", "luna", "magic_log", "endure", "recovery", "breeched"}) {
         ENCHANTMENTS.put(id, BUILDER.define(id, true));
      }

      ROTATION_FORCE_MAX_LEVEL = BUILDER.comment(
            "Maximum effective Rotation Force level. Each level speeds Flail and Ball & Chain rotations; the default cap is 3."
         )
         .defineInRange("rotationForceMaxLevel", 3, 1, 100);
      BUILDER.pop();
      BUILDER.push("worldEquipment");
      MOB_EQUIPMENT = BUILDER.comment("Allow newly spawned vanilla humanoids already carrying a vanilla melee weapon to use a same-tier Arsenal weapon.")
         .define("mobEquipment", true);
      MOB_REPLACEMENT_CHANCE = BUILDER.defineInRange("mobReplacementChance", 0.25, 0.0, 1.0);
      BUILDER.pop();
      UNLOCK_RECIPES = BUILDER.comment("Give every player all Arsenal recipes in the vanilla recipe book when they join. Off: the book is left alone.")
         .define("unlockRecipesInBook", false);
      SPEC = BUILDER.build();
   }
}
