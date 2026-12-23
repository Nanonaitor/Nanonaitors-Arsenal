package com.nanonaitor.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import com.nanonaitor.arsenal.client.model.ModelSunWarBulwark;
import com.nanonaitor.arsenal.client.model.ModelTartsyShield;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.function.Consumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.minecraft.client.renderer.special.SpecialModelRenderer.BakingContext;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs.LateBoundIdMapper;
import org.joml.Vector3fc;

public final class LegacyShieldSpecialRenderer implements NoDataSpecialModelRenderer {
   private final ModelPart model;
   private final Identifier texture;
   private final boolean bulwark;

   private LegacyShieldSpecialRenderer(boolean bulwark) {
      this.bulwark = bulwark;
      this.model = bulwark ? new ModelSunWarBulwark().bake() : new ModelTartsyShield().bake();
      this.texture = Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "textures/item/" + (bulwark ? "sun_war_bulwark" : "tartsy_shield") + ".png");
   }

   @Override
   public void submit(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outline) {
      pose.pushPose();
      pose.translate(0.0, this.bulwark ? -0.9375 : -0.96875, this.bulwark ? -0.09375 : 0.09375);
      pose.mulPose(Axis.YP.rotationDegrees(180.0F));
      if (this.bulwark) {
         pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
         pose.scale(1.2F, 1.2F, 1.2F);
      }

      collector.submitModelPart(this.model, pose, RenderTypes.entityCutout(this.texture), light, overlay, null, false, hasFoil);
      pose.popPose();
   }

   @Override
   public void getExtents(Consumer<Vector3fc> output) {
      this.model.getExtentsForGui(new PoseStack(), output);
   }

   public static void bootstrap() {
      try {
         Field field = Arrays.stream(SpecialModelRenderers.class.getDeclaredFields())
            .filter(candidate -> LateBoundIdMapper.class.isAssignableFrom(candidate.getType()))
            .findFirst()
            .orElseThrow(() -> new NoSuchFieldException("special model type mapper"));
         field.setAccessible(true);
         LateBoundIdMapper<Identifier, MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> mapper = (LateBoundIdMapper<Identifier, MapCodec<? extends SpecialModelRenderer.Unbaked<?>>>)field.get(null);
         mapper.put(Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "tartsy_shield"), LegacyShieldSpecialRenderer.TartsyUnbaked.MAP_CODEC);
         mapper.put(Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "sun_war_bulwark"), LegacyShieldSpecialRenderer.BulwarkUnbaked.MAP_CODEC);
      } catch (ReflectiveOperationException var2) {
         throw new IllegalStateException("Unable to register Arsenal legacy shield renderers", var2);
      }
   }

   public record BulwarkUnbaked() implements NoDataSpecialModelRenderer.Unbaked {
      public static final LegacyShieldSpecialRenderer.BulwarkUnbaked INSTANCE = new LegacyShieldSpecialRenderer.BulwarkUnbaked();
      public static final MapCodec<LegacyShieldSpecialRenderer.BulwarkUnbaked> MAP_CODEC = MapCodec.unit(INSTANCE);

      @Override
      public MapCodec<LegacyShieldSpecialRenderer.BulwarkUnbaked> type() {
         return MAP_CODEC;
      }

      public LegacyShieldSpecialRenderer bake(BakingContext context) {
         return new LegacyShieldSpecialRenderer(true);
      }
   }

   public record TartsyUnbaked() implements NoDataSpecialModelRenderer.Unbaked {
      public static final LegacyShieldSpecialRenderer.TartsyUnbaked INSTANCE = new LegacyShieldSpecialRenderer.TartsyUnbaked();
      public static final MapCodec<LegacyShieldSpecialRenderer.TartsyUnbaked> MAP_CODEC = MapCodec.unit(INSTANCE);

      @Override
      public MapCodec<LegacyShieldSpecialRenderer.TartsyUnbaked> type() {
         return MAP_CODEC;
      }

      public LegacyShieldSpecialRenderer bake(BakingContext context) {
         return new LegacyShieldSpecialRenderer(false);
      }
   }
}
