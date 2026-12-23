package com.nanonaitor.arsenal.client.model;

import net.minecraft.client.model.geom.ModelPart;

public final class ModelTartsyShield extends LegacyShieldModel {
   private final LegacyShieldModel.LegacyPart bone;
   private final LegacyShieldModel.LegacyPart main;

   public ModelTartsyShield() {
      this.textureWidth = 64;
      this.textureHeight = 64;
      this.bone = new LegacyShieldModel.LegacyPart(this);
      this.bone.setRotationPoint(0.0F, 15.5F, -1.5F);
      LegacyShieldModel.LegacyPart cubeR1 = this.child(this.bone, 0.0F, 0.0F, 0.0F, 0.0F, 0.7854F, 0.0F);
      cubeR1.cubeList.add(new LegacyShieldModel.LegacyBox(cubeR1, 0, 24, -3.5F, -3.5F, -3.5F, 7, 7, 7, 0.0F, false));
      LegacyShieldModel.LegacyPart cubeR2 = this.child(this.bone, 0.0F, 0.0F, 0.0F, 0.0F, 0.7854F, 1.5708F);
      cubeR2.cubeList.add(new LegacyShieldModel.LegacyBox(cubeR2, 0, 38, -3.5F, -3.5F, -3.5F, 7, 7, 7, 0.0F, false));
      LegacyShieldModel.LegacyPart bone2 = this.child(this.bone, 0.0F, -6.5F, -3.5355F, 0.7854F, 0.0F, 0.0F);
      LegacyShieldModel.LegacyPart cubeR3 = this.child(bone2, 0.0F, 0.0F, 0.0F, 0.0F, 0.7854F, 0.0F);
      cubeR3.cubeList.add(new LegacyShieldModel.LegacyBox(cubeR3, 24, 40, 3.625F, 9.4298F, -5.625F, 2, 2, 2, 0.0F, false));
      this.main = new LegacyShieldModel.LegacyPart(this);
      this.main.setRotationPoint(0.0F, 24.0F, 0.0F);
      this.main.cubeList.add(new LegacyShieldModel.LegacyBox(this.main, 15, 14, -1.0F, -11.0F, -1.0F, 2, 6, 3, 0.0F, false));
      this.addSpike(this.main, -5.192F, -8.674F, -2.2929F, -0.9553F, -0.5236F, -0.9553F, true);
      this.addSpike(this.main, 5.192F, -8.674F, -2.2929F, -0.9553F, 0.5236F, 0.9553F, false);
      this.addSpike(this.main, 0.0F, -14.1057F, -2.2657F, -0.9553F, 0.5236F, -0.6155F, false);
      LegacyShieldModel.LegacyPart rimRight = this.child(this.main, 4.9493F, -3.7243F, -1.5F, 0.0F, 0.0F, -0.7418F);
      rimRight.cubeList.add(new LegacyShieldModel.LegacyBox(rimRight, 0, 14, -4.0F, -1.0F, -0.5F, 8, 2, 1, 0.0F, true));
      LegacyShieldModel.LegacyPart rimTopRight = this.child(this.main, 3.3061F, -14.8082F, -1.5F, 0.0F, 0.0F, -2.3562F);
      rimTopRight.cubeList.add(new LegacyShieldModel.LegacyBox(rimTopRight, 0, 14, -6.0F, -0.675F, -0.5F, 8, 2, 1, 0.0F, false));
      LegacyShieldModel.LegacyPart rimTopLeft = this.child(this.main, -3.3061F, -14.8082F, -1.5F, 0.0F, 0.0F, 2.3562F);
      rimTopLeft.cubeList.add(new LegacyShieldModel.LegacyBox(rimTopLeft, 0, 14, -2.0F, -0.675F, -0.5F, 8, 2, 1, 0.0F, true));
      LegacyShieldModel.LegacyPart rimLeft = this.child(this.main, -4.9493F, -3.7243F, -1.5F, 0.0F, 0.0F, 0.7854F);
      rimLeft.cubeList.add(new LegacyShieldModel.LegacyBox(rimLeft, 0, 14, -4.0F, -1.0F, -0.5F, 8, 2, 1, 0.0F, false));
      LegacyShieldModel.LegacyPart plate = this.child(this.main, -0.0014F, -8.675F, -1.85F, 0.0F, 0.0F, 0.7854F);
      plate.cubeList.add(new LegacyShieldModel.LegacyBox(plate, 0, 0, -5.9986F, -6.0F, -1.15F, 12, 12, 2, 0.0F, false));
   }

   private void addSpike(LegacyShieldModel.LegacyPart parent, float x, float y, float z, float rx, float ry, float rz, boolean mirror) {
      LegacyShieldModel.LegacyPart spike = this.child(parent, x, y, z, rx, ry, rz);
      spike.cubeList.add(new LegacyShieldModel.LegacyBox(spike, 28, 34, -1.0F, -1.0F, -1.0F, 2, 2, 2, 0.0F, mirror));
   }

   private LegacyShieldModel.LegacyPart child(LegacyShieldModel.LegacyPart parent, float x, float y, float z, float rx, float ry, float rz) {
      LegacyShieldModel.LegacyPart part = new LegacyShieldModel.LegacyPart(this);
      part.setRotationPoint(x, y, z);
      part.rotateAngleX = rx;
      part.rotateAngleY = ry;
      part.rotateAngleZ = rz;
      parent.addChild(part);
      return part;
   }

   public ModelPart bake() {
      return this.bakeParts(this.bone, this.main);
   }
}
