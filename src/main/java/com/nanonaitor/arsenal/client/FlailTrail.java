package com.nanonaitor.arsenal.client;

import com.nanonaitor.arsenal.config.ArsenalConfig;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/** The soft trail behind a whirling Flail's head, and the optional ring showing its reach. */
final class FlailTrail {
    private static final int STEPS = 40;
    private static final double LENGTH = Math.toRadians(130.0D);

    private FlailTrail() {}

    /** Draws at the wielder's feet (x, y, z, relative to the camera); height is the head's above them. */
    static void render(double x, double y, double z, double yaw, double angle, double radius, double height) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.depthMask(false);
        GlStateManager.shadeModel(7425);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        // A soft crescent behind the head, plus an upright edge so it also reads from eye level.
        crescent(yaw, angle, radius, height, false);
        crescent(yaw, angle, radius, height, true);
        if (ArsenalConfig.flail.reachRing) ring(radius);
        GlStateManager.shadeModel(7424);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    private static void crescent(double yaw, double angle, double radius, double height, boolean upright) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(5, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= STEPS; i++) {
            double s = i / (double) STEPS, fade = (1.0D - s) * (1.0D - s);
            double a = angle - s * LENGTH, size = 0.06D + 0.5D * (1.0D - s);
            double outer = radius + (upright ? 0.0D : 0.12D * (1.0D - s)), inner = upright ? radius : radius - size;
            double half = upright ? size * 0.28D : 0.0D;
            vertex(b, yaw, a, outer, height + half, (float) (fade * (upright ? 0.45D : 0.6D)));
            vertex(b, yaw, a, inner, height - half, upright ? (float) (fade * 0.45D) : 0.0F);
        }
        Tessellator.getInstance().draw();
    }

    private static void ring(double radius) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(5, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 96; i++) {
            double a = i / 96.0D * Math.PI * 2.0D;
            vertex(b, 0.0D, a, radius, 0.03D, 0.28F);
            vertex(b, 0.0D, a, radius - 0.09D, 0.03D, 0.0F);
        }
        Tessellator.getInstance().draw();
    }

    /** A point on the circle the Flail's head follows. */
    private static void vertex(BufferBuilder b, double yaw, double a, double r, double y, float alpha) {
        double px = -Math.cos(yaw) * Math.cos(a) * r - Math.sin(yaw) * Math.sin(a) * r;
        double pz = -Math.sin(yaw) * Math.cos(a) * r + Math.cos(yaw) * Math.sin(a) * r;
        b.pos(px, y, pz).color(0.90F, 0.93F, 0.97F, alpha).endVertex();
    }
}
