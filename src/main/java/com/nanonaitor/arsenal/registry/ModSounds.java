package com.nanonaitor.arsenal.registry;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
   public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, "nanonaitors_arsenal");
   public static final RegistryObject<SoundEvent> REVERSO_HEAL = SOUNDS.register(
      "reverso_heal", () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "reverso_heal"))
   );
   public static final RegistryObject<SoundEvent> BLADE_STAFF_REFLECT = SOUNDS.register(
      "blade_staff_reflect", () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "blade_staff_reflect"))
   );
   public static final RegistryObject<SoundEvent> SCIMITAR_BASH = SOUNDS.register(
      "scimitar_bash", () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "scimitar_bash"))
   );

   private ModSounds() {
   }
}
