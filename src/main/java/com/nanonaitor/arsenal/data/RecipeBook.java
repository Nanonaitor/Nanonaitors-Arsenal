package com.nanonaitor.arsenal.data;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.config.ArsenalConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;

/** Optional: all of this mod's recipes in the vanilla recipe book. */
@Mod.EventBusSubscriber(modid = NanonaitorsArsenal.MOD_ID)
public final class RecipeBook {
    private RecipeBook() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (ArsenalConfig.worldEquipment.unlockRecipesInBook) event.player.unlockRecipes(own());
    }

    static List<IRecipe> own() {
        List<IRecipe> own = new ArrayList<>();
        for (IRecipe recipe : CraftingManager.REGISTRY)
            if (NanonaitorsArsenal.MOD_ID.equals(recipe.getRegistryName().getResourceDomain())) own.add(recipe);
        return own;
    }
}
