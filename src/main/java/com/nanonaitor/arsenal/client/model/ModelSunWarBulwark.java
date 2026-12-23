package com.nanonaitor.arsenal.client.model;

import net.minecraft.client.model.geom.ModelPart;

public final class ModelSunWarBulwark extends LegacyShieldModel {
   private final LegacyShieldModel.LegacyPart shield;
   private final LegacyShieldModel.LegacyPart main;

   public ModelSunWarBulwark() {
      this.textureWidth = 64;
      this.textureHeight = 64;
      this.shield = new LegacyShieldModel.LegacyPart(this);
      this.shield.setRotationPoint(6.65F, 23.75F, 0.75F);
      LegacyShieldModel.LegacyPart slab = this.child(this.shield, 0.0F, 0.0F, 0.0F, 0.0F);
      slab.cubeList.add(new LegacyShieldModel.LegacyBox(slab, 0, 0, -13.65F, -17.75F, -2.75F, 14, 19, 3, 0.0F, false));
      slab.cubeList.add(new LegacyShieldModel.LegacyBox(slab, 34, 0, -3.65F, -12.9107F, -0.25F, 2, 7, 4, 0.0F, false));
      slab.cubeList.add(new LegacyShieldModel.LegacyBox(slab, 0, 38, -11.65F, -12.9107F, -0.25F, 2, 7, 4, 0.0F, false));
      LegacyShieldModel.LegacyPart metal = this.child(this.shield, 0.5F, -16.5F, 0.5F, 0.0F);
      metal.cubeList.add(new LegacyShieldModel.LegacyBox(metal, 0, 22, -15.65F, -4.75F, -3.75F, 17, 4, 4, 0.0F, false));
      LegacyShieldModel.LegacyPart lowerLeft = this.child(metal, -7.9087F, 20.4397F, -1.75F, 0.2138F);
      lowerLeft.cubeList.add(new LegacyShieldModel.LegacyBox(lowerLeft, 26, 30, -8.0F, -3.0F, -2.0F, 9, 4, 4, 0.0F, false));
      LegacyShieldModel.LegacyPart lowerRight = this.child(metal, -6.3786F, 20.4397F, -1.725F, -0.2138F);
      lowerRight.cubeList.add(new LegacyShieldModel.LegacyBox(lowerRight, 0, 30, -1.0F, -3.0F, -2.0F, 9, 4, 4, 0.0F, false));
      this.main = new LegacyShieldModel.LegacyPart(this);
      this.main.setRotationPoint(0.0F, 24.0F, 0.0F);
      LegacyShieldModel.LegacyPart rightRail = this.child(this.main, 5.5709F, -8.811F, -0.5F, 0.0175F);
      rightRail.cubeList.add(new LegacyShieldModel.LegacyBox(rightRail, 50, 33, -0.5F, -13.0F, -2.5F, 1, 26, 5, 0.0F, true));
      LegacyShieldModel.LegacyPart leftRail = this.child(this.main, -5.0905F, -5.8357F, -1.5F, -0.0654F);
      leftRail.cubeList.add(new LegacyShieldModel.LegacyBox(leftRail, 50, 33, -1.0F, -16.0F, -1.5F, 1, 26, 5, 0.0F, false));
   }

   private LegacyShieldModel.LegacyPart child(LegacyShieldModel.LegacyPart parent, float x, float y, float z, float rz) {
      LegacyShieldModel.LegacyPart part = new LegacyShieldModel.LegacyPart(this);
      part.setRotationPoint(x, y, z);
      part.rotateAngleZ = rz;
      parent.addChild(part);
      return part;
   }

   public ModelPart bake() {
      return this.bakeParts(this.shield, this.main);
   }
}
