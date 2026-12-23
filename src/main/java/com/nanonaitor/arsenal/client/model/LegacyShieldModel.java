package com.nanonaitor.arsenal.client.model;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

public abstract class LegacyShieldModel {
   protected int textureWidth;
   protected int textureHeight;

   protected ModelPart bakeParts(LegacyShieldModel.LegacyPart... parts) {
      MeshDefinition mesh = new MeshDefinition();

      for (int i = 0; i < parts.length; i++) {
         parts[i].add(mesh.getRoot(), "root" + i);
      }

      return LayerDefinition.create(mesh, this.textureWidth, this.textureHeight).bakeRoot();
   }

   protected static final class LegacyBox {
      int u;
      int v;
      float x;
      float y;
      float z;
      float w;
      float h;
      float d;
      boolean mirror;

      LegacyBox(LegacyShieldModel.LegacyPart parent, int u, int v, float x, float y, float z, int w, int h, int d, float inflate, boolean mirror) {
         this.u = u;
         this.v = v;
         this.x = x;
         this.y = y;
         this.z = z;
         this.w = w;
         this.h = h;
         this.d = d;
         this.mirror = mirror;
      }
   }

   protected static final class LegacyPart {
      float x;
      float y;
      float z;
      float rotateAngleX;
      float rotateAngleY;
      float rotateAngleZ;
      final List<LegacyShieldModel.LegacyBox> cubeList = new ArrayList<>();
      final List<LegacyShieldModel.LegacyPart> children = new ArrayList<>();

      LegacyPart(LegacyShieldModel model) {
      }

      void setRotationPoint(float x, float y, float z) {
         this.x = x;
         this.y = y;
         this.z = z;
      }

      void addChild(LegacyShieldModel.LegacyPart part) {
         this.children.add(part);
      }

      void add(PartDefinition parent, String name) {
         CubeListBuilder cubes = CubeListBuilder.create();

         for (LegacyShieldModel.LegacyBox c : this.cubeList) {
            cubes.texOffs(c.u, c.v).mirror(c.mirror).addBox(c.x, c.y, c.z, c.w, c.h, c.d);
         }

         PartDefinition part = parent.addOrReplaceChild(
            name, cubes, PartPose.offsetAndRotation(this.x, this.y, this.z, this.rotateAngleX, this.rotateAngleY, this.rotateAngleZ)
         );

         for (int i = 0; i < this.children.size(); i++) {
            this.children.get(i).add(part, "part" + i);
         }
      }
   }
}
