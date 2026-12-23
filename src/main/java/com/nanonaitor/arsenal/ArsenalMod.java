package com.nanonaitor.arsenal;

import com.nanonaitor.arsenal.client.ClientControls;
import com.nanonaitor.arsenal.client.LegacyShieldSpecialRenderer;
import com.nanonaitor.arsenal.combat.CombatEvents;
import com.nanonaitor.arsenal.config.ArsenalConfig;
import com.nanonaitor.arsenal.data.RecipeBook;
import com.nanonaitor.arsenal.network.ModNetwork;
import com.nanonaitor.arsenal.registry.ModEffects;
import com.nanonaitor.arsenal.registry.ModItems;
import com.nanonaitor.arsenal.registry.ModSounds;
import com.nanonaitor.arsenal.registry.ModTabs;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent.PlayerTickEvent.Post;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig.Type;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod("nanonaitors_arsenal")
public final class ArsenalMod {
   public static final String MOD_ID = "nanonaitors_arsenal";

   public ArsenalMod(FMLJavaModLoadingContext context) {
      BusGroup group = context.getModBusGroup();
      ModItems.ITEMS.register(group);
      ModEffects.EFFECTS.register(group);
      ModSounds.SOUNDS.register(group);
      ModTabs.TABS.register(group);
      context.registerConfig(Type.COMMON, ArsenalConfig.SPEC);
      ModNetwork.init();
      LivingAttackEvent.BUS.addListener(CombatEvents::onLivingAttack);
      LivingHurtEvent.BUS.addListener(CombatEvents::onLivingHurt);
      AttackEntityEvent.BUS.addListener(CombatEvents::onAttackEntity);
      LeftClickBlock.BUS.addListener(CombatEvents::onLeftClickBlock);
      EntityJoinLevelEvent.BUS.addListener(CombatEvents::onEntityJoin);
      Post.BUS.addListener(CombatEvents::onPlayerTick);
      PlayerLoggedInEvent.BUS.addListener(RecipeBook::onLogin);
      net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(CombatEvents::onLoggedOut);
      if (FMLEnvironment.dist == Dist.CLIENT) {
         LegacyShieldSpecialRenderer.bootstrap();
         ClientControls.register();
      }
   }
}
