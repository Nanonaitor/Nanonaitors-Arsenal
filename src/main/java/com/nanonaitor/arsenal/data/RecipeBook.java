package com.nanonaitor.arsenal.data;

import com.nanonaitor.arsenal.config.ArsenalConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

/** Optional: all of this mod's recipes in the vanilla recipe book. */
public final class RecipeBook {
    private RecipeBook() {}

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!ArsenalConfig.UNLOCK_RECIPES.get() || !(event.getEntity() instanceof ServerPlayer player)) return;
        player.awardRecipes(player.level().getServer().getRecipeManager().getRecipes().stream()
            .filter(recipe -> recipe.id().identifier().getNamespace().equals("nanonaitors_arsenal")).toList());
    }
}
