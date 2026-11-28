package com.nanonaitor.arsenal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nanonaitor.arsenal.combat.CombatEvents;
import com.nanonaitor.arsenal.enchantment.ModEnchantments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * While the local player charges a Morning Star smash, marks where it will land:
 * a faint disc the size of the blast, a ring at its edge and six jagged cracks,
 * lying in the struck face (flat on the ground for enemies and open air).
 * Orange while charging, red and pulsing at full charge, fainter in open air.
 */
final class MorningStarMarker {
    private static final int SEGMENTS = 40;
    private static final double BAND = 0.08D;

    static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null) return;
        long now = mc.level.getGameTime();
        int quarters = ClientControls.morningStarQuarters(now);
        if (quarters < 1 || !CombatEvents.aimedSmash()
            || !com.nanonaitor.arsenal.config.ArsenalClientConfig.get(com.nanonaitor.arsenal.config.ArsenalClientConfig.LANDING_MARKER)) return;
        var stack = player.getMainHandItem();
        double reach = player.getAttributeValue(net.minecraftforge.common.ForgeMod.ENTITY_REACH.get());
        int luna = ModEnchantments.level(player, stack, ModEnchantments.LUNA);
        CombatEvents.SmashImpact impact = CombatEvents.smashImpact(player, reach, quarters, luna);

        Vec3 cam = event.getCamera().getPosition();
        Vec3 c = impact.marker.subtract(cam);
        Vec3 n = Vec3.atLowerCornerOf(impact.face.getNormal());
        Vec3 u = Math.abs(n.y) > 0.9D ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        u = u.subtract(n.scale(u.dot(n))).normalize();
        Vec3 v = n.cross(u).normalize();

        boolean full = quarters >= 4;
        float pulse = full ? 0.75F + 0.25F * (float)Math.sin((now + event.getPartialTick()) * 0.6D) : 1.0F;
        float air = impact.kind == CombatEvents.SmashImpact.AIR ? 0.5F : 1.0F;
        float r = 1.0F, g = full ? 0.06F : 0.55F, b = full ? 0.04F : 0.10F;
        double radius = impact.radius;

        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer buf = buffers.getBuffer(RenderType.lightning());
        Matrix4f m = event.getPoseStack().last().pose();
        float discA = 0.16F * air * pulse, ringA = 0.65F * air * pulse, crackA = 0.5F * air * pulse;
        for (int i = 0; i < SEGMENTS; i++) {
            double a0 = i * Math.PI * 2.0D / SEGMENTS, a1 = (i + 1) * Math.PI * 2.0D / SEGMENTS;
            Vec3 d0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 d1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            // Disc wedge (a quad folded to a triangle), then the ring band at the edge.
            quad(buf, m, c, c, c.add(d1.scale(radius - BAND)), c.add(d0.scale(radius - BAND)), r, g, b, discA);
            quad(buf, m, c.add(d0.scale(radius - BAND)), c.add(d1.scale(radius - BAND)),
                c.add(d1.scale(radius)), c.add(d0.scale(radius)), r, g, b, ringA);
        }
        // Six jagged cracks out from the centre; fixed zig-zags so they don't flicker.
        double[] jag = {0.0D, 0.12D, -0.10D, 0.08D};
        for (int s = 0; s < 6; s++) {
            double base = s * Math.PI / 3.0D + 0.3D;
            Vec3 prev = null;
            for (int k = 0; k < jag.length; k++) {
                double along = radius * (0.18D + 0.72D * k / (jag.length - 1));
                double angle = base + jag[k] * (s % 2 == 0 ? 1 : -1);
                Vec3 dir = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
                Vec3 point = c.add(dir.scale(along));
                if (prev != null) {
                    Vec3 side = n.cross(point.subtract(prev)).normalize().scale(0.03D);
                    quad(buf, m, prev.subtract(side), prev.add(side), point.add(side), point.subtract(side), r, g, b, crackA);
                }
                prev = point;
            }
        }
        buffers.endBatch(RenderType.lightning());
    }

    /** A quad seen from both sides. */
    private static void quad(VertexConsumer buf, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
            float r, float g, float bl, float alpha) {
        Vec3[] p = {a, b, c, d};
        for (int i = 0; i < 4; i++) buf.vertex(m, (float)p[i].x, (float)p[i].y, (float)p[i].z).color(r, g, bl, alpha).endVertex();
        for (int i = 3; i >= 0; i--) buf.vertex(m, (float)p[i].x, (float)p[i].y, (float)p[i].z).color(r, g, bl, alpha).endVertex();
    }

    private MorningStarMarker() {}
}
