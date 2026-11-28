package com.nanonaitor.arsenal.client;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.combat.ModernBackportCombat;
import com.nanonaitor.arsenal.combat.ModernBackportCombat.SmashImpact;
import com.nanonaitor.arsenal.item.ItemMorningStar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * While the local player charges a Morning Star, a cracked ring shows where the
 * smash will land and how wide it will be: flat on the floor or wall being
 * aimed at, around an enemy's feet, or faintly in the air. It grows and
 * brightens with the charge.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = NanonaitorsArsenal.MOD_ID, value = Side.CLIENT)
public final class MorningStarAimMarker {
    private static final int SEGMENTS = 40;

    private MorningStarAimMarker() {}

    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        if (player == null || mc.world == null || !(player.getHeldItemMainhand().getItem() instanceof ItemMorningStar)) return;
        // Only the aimed smash lands at a point; the marker can also be switched off.
        if (!com.nanonaitor.arsenal.config.ArsenalConfig.morningStar.aimedSmash
            || !com.nanonaitor.arsenal.config.ArsenalConfig.morningStar.landingMarker) return;
        float charge = ModernWeaponInputHandler.debugMorningCharge >= 0.0F
            ? ModernWeaponInputHandler.debugMorningCharge : ModernWeaponInputHandler.morningCharge(player);
        // Only once the click has become a charge (a tap is a normal hit).
        if (charge <= 0.0F || charge * ModernBackportCombat.chargeTicks(player.getHeldItemMainhand())
            < ModernBackportCombat.TAP_TICKS) return;
        int quarters = Math.max(1, Math.min(4, (int) Math.floor(charge * 4.0F)));
        int luna = com.nanonaitor.arsenal.config.ContentSwitches.enabledEnchantmentLevel(
            com.nanonaitor.arsenal.registry.ModContent.LUNA, player.getHeldItemMainhand());
        double reach = player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue();
        SmashImpact impact = ModernBackportCombat.smashImpact(player, reach, quarters, luna);
        render(mc, impact, charge, event.getPartialTicks());
    }

    private static void render(Minecraft mc, SmashImpact impact, float charge, float partial) {
        RenderManager rm = mc.getRenderManager();
        Vec3d c = impact.point;
        // The ring's plane: the struck face, the ground under an enemy, flat in open air.
        EnumFacing face = impact.kind == SmashImpact.BLOCK ? impact.face : EnumFacing.UP;
        if (impact.kind == SmashImpact.ENTITY && !impact.targets.isEmpty()) {
            net.minecraft.util.math.AxisAlignedBB box = impact.targets.get(0).getEntityBoundingBox();
            c = new Vec3d(c.x, box.minY, c.z);
        }
        Vec3d n = new Vec3d(face.getFrontOffsetX(), face.getFrontOffsetY(), face.getFrontOffsetZ());
        Vec3d u = Math.abs(n.y) > 0.9D ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
        Vec3d a = u.crossProduct(n).normalize();
        Vec3d b = n.crossProduct(a).normalize();
        Vec3d o = c.add(n.scale(0.03D)).subtract(rm.viewerPosX, rm.viewerPosY, rm.viewerPosZ);
        double r = impact.radius;
        boolean full = charge >= 1.0F;
        float alpha = (impact.kind == SmashImpact.AIR ? 0.45F : 0.95F) * (0.6F + 0.4F * charge);
        float red = 1.0F, green = full ? 0.25F : 0.55F, blue = 0.15F;
        float pulse = full ? (float) (0.75D + 0.25D * Math.sin((mc.world.getTotalWorldTime() + partial) * 0.6D)) : 1.0F;

        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        GlStateManager.glLineWidth(2.5F);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        // A translucent disc, so the blast area reads at a glance.
        buf.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
        buf.pos(o.x, o.y, o.z).color(red, green, blue, alpha * 0.35F * pulse).endVertex();
        for (int i = 0; i <= SEGMENTS; i++) {
            double t = i * Math.PI * 2.0D / SEGMENTS;
            Vec3d p = o.add(a.scale(Math.cos(t) * r)).add(b.scale(Math.sin(t) * r));
            buf.pos(p.x, p.y, p.z).color(red, green, blue, alpha * 0.12F * pulse).endVertex();
        }
        tess.draw();
        // Outer ring (a band, since line width is not honoured by every driver).
        buf.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= SEGMENTS; i++) {
            double t = i * Math.PI * 2.0D / SEGMENTS;
            Vec3d dir = a.scale(Math.cos(t)).add(b.scale(Math.sin(t)));
            Vec3d outer = o.add(dir.scale(r)), inner = o.add(dir.scale(r - 0.08D));
            buf.pos(outer.x, outer.y, outer.z).color(red, green, blue, alpha * pulse).endVertex();
            buf.pos(inner.x, inner.y, inner.z).color(red, green, blue, alpha * pulse).endVertex();
        }
        tess.draw();
        // Outer ring outline.
        buf.begin(GL11.GL_LINE_LOOP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < SEGMENTS; i++) {
            double t = i * Math.PI * 2.0D / SEGMENTS;
            Vec3d p = o.add(a.scale(Math.cos(t) * r)).add(b.scale(Math.sin(t) * r));
            buf.pos(p.x, p.y, p.z).color(red, green, blue, alpha * pulse).endVertex();
        }
        tess.draw();
        // Cracks: jagged spokes from the centre, longer with charge.
        buf.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
        int spokes = 6;
        for (int i = 0; i < spokes; i++) {
            double t = i * Math.PI * 2.0D / spokes + 0.35D * Math.sin(i * 2.3D);
            double len = r * (0.45D + 0.5D * charge) * (0.8D + 0.2D * Math.sin(i * 1.7D));
            Vec3d prev = o;
            for (int k = 1; k <= 3; k++) {
                double along = len * k / 3.0D;
                double jag = (k % 2 == 0 ? 1 : -1) * 0.12D * r;
                double tt = t + jag / Math.max(0.5D, along);
                Vec3d p = o.add(a.scale(Math.cos(tt) * along)).add(b.scale(Math.sin(tt) * along));
                buf.pos(prev.x, prev.y, prev.z).color(red, green, blue, alpha).endVertex();
                buf.pos(p.x, p.y, p.z).color(red, green, blue, alpha * 0.6F).endVertex();
                prev = p;
            }
        }
        tess.draw();
        GlStateManager.glLineWidth(1.0F);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }
}
