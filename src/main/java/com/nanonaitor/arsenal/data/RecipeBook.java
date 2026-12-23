package com.nanonaitor.arsenal.data;

import com.nanonaitor.arsenal.config.ArsenalConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Optional: all of this mod's recipes in the vanilla recipe book. */
@Mod.EventBusSubscriber(modid = "nanonaitors_arsenal")
public final class RecipeBook {
    private RecipeBook() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!ArsenalConfig.UNLOCK_RECIPES.get() || !(event.getEntity() instanceof ServerPlayer player)) return;
        player.awardRecipes(player.server.getRecipeManager().getRecipes().stream()
            .filter(recipe -> recipe.getId().getNamespace().equals("nanonaitors_arsenal")).toList());
    }
}
