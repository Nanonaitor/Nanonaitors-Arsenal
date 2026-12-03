package com.nanonaitor.arsenal.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.nanonaitor.arsenal.combat.ChainWeaponStats;
import com.nanonaitor.arsenal.config.ArsenalClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** The soft trail behind a whirling Flail's head, and the optional ring showing its reach. */
final class FlailTrail extends RenderType {
    private static final RenderType SOFT = create("nanonaitors_arsenal_flail_trail", DefaultVertexFormat.POSITION_COLOR,
        VertexFormat.Mode.QUADS, 1536, false, true, CompositeState.builder().setShaderState(POSITION_COLOR_SHADER)
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false));
    private static final int STEPS = 40;
    private static final double LENGTH = Math.toRadians(130.0D), HEIGHT = 1.05D;

    static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        for (Player player : mc.level.players()) {
            if (player.isInvisible() || !WeaponVisualState.flailSpinning(player)) continue;
            double angle = WeaponVisualState.flailAngle(player, partial);
            double reach = ChainWeaponStats.flailReach(player, player.getMainHandItem());
            var pose = event.getPoseStack();
            pose.pushPose();
            pose.translate(Mth.lerp(partial, player.xOld, player.getX()) - camera.x,
                Mth.lerp(partial, player.yOld, player.getY()) - camera.y,
                Mth.lerp(partial, player.zOld, player.getZ()) - camera.z);
            VertexConsumer buffer = buffers.getBuffer(SOFT);
            Matrix4f m = pose.last().pose();
            // A soft crescent behind the head, plus an upright edge so it also reads from eye level.
            crescent(buffer, m, angle, reach, false);
            crescent(buffer, m, angle, reach, true);
            if (ArsenalClientConfig.get(ArsenalClientConfig.REACH_RING)) ring(buffer, m, reach);
            pose.popPose();
            buffers.endBatch(SOFT);
        }
    }

    private static void crescent(VertexConsumer b, Matrix4f m, double angle, double radius, boolean upright) {
        for (int i = 0; i < STEPS; i++) {
            edge(b, m, angle, radius, upright, i / (double)STEPS, false);
            edge(b, m, angle, radius, upright, (i + 1) / (double)STEPS, true);
        }
    }

    /** One cross-section of the crescent, s of the way to its tail (0-1). */
    private static void edge(VertexConsumer b, Matrix4f m, double angle, double radius, boolean upright, double s, boolean back) {
        double fade = (1.0D - s) * (1.0D - s), size = 0.06D + 0.5D * (1.0D - s);
        // The head moves toward smaller angles, so its trail lies at larger ones.
        double a = angle + s * LENGTH, half = upright ? size * 0.28D : 0.0D;
        double outer = radius + (upright ? 0.0D : 0.12D * (1.0D - s)), inner = upright ? radius : radius - size;
        float outerAlpha = (float)(fade * (upright ? 0.45D : 0.6D)), innerAlpha = upright ? outerAlpha : 0.0F;
        if (!back) vertex(b, m, a, outer, HEIGHT + half, outerAlpha);
        vertex(b, m, a, inner, HEIGHT - half, innerAlpha);
        if (back) vertex(b, m, a, outer, HEIGHT + half, outerAlpha);
    }

    private static void ring(VertexConsumer b, Matrix4f m, double radius) {
        for (int i = 0; i < 96; i++) {
            double a = i / 96.0D * Math.PI * 2.0D, next = (i + 1) / 96.0D * Math.PI * 2.0D;
            vertex(b, m, a, radius, 0.03D, 0.28F);
            vertex(b, m, a, radius - 0.09D, 0.03D, 0.0F);
            vertex(b, m, next, radius - 0.09D, 0.03D, 0.0F);
            vertex(b, m, next, radius, 0.03D, 0.28F);
        }
    }

    private static void vertex(VertexConsumer b, Matrix4f m, double a, double r, double y, float alpha) {
        b.vertex(m, (float)(Math.cos(a) * r), (float)y, (float)(Math.sin(a) * r)).color(0.90F, 0.93F, 0.97F, alpha).endVertex();
    }

    private FlailTrail() { super("", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {}); }
}
