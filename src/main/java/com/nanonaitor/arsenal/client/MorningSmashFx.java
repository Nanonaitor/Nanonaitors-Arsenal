package com.nanonaitor.arsenal.client;

import com.nanonaitor.arsenal.NanonaitorsArsenal;
import com.nanonaitor.arsenal.config.ArsenalConfig;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * What a charged Morning Star smash does to the surface it lands on: debris of
 * the real blocks rolls outward to the edge of the blast, and (optionally) the
 * weapon's flanged head stays stamped there for a few seconds. Both follow
 * steps, slabs and walls.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = NanonaitorsArsenal.MOD_ID, value = Side.CLIENT)
public final class MorningSmashFx {
    /** Ticks the debris takes to reach the edge of the blast. */
    private static final int WAVE_TICKS = 6;
    private static final int IMPRINT_TICKS = 100;
    private static final int IMPRINT_FADE_TICKS = 30;
    private static final int MAX_IMPRINTS = 12;

    /**
     * The weapon's spiked head in pixels: one quarter, from the outer corner to
     * the centre, mirrored both ways. 1 and 2 = dent, 3 = dark edge.
     */
    private static final String[] STAR = {
        "00000003",
        "00000003",
        "00300003",
        "00033031",
        "00031311",
        "00003111",
        "00031133",
        "33311132",
    };
    /** A lit pixel beside the dark edge, so the mark reads as pressed in. */
    private static final int RIM = 4;

    private static int depth(int row, int col) {
        return Math.abs(row) > 7 || Math.abs(col) > 7 ? 0 : STAR[7 - Math.abs(row)].charAt(7 - Math.abs(col)) - '0';
    }

    private static final List<Smash> SMASHES = new ArrayList<>();

    private MorningSmashFx() {}

    private static final class Smash {
        World world;
        Vec3d centre, n, a, b;
        EnumFacing face;
        double radius;
        long start;
        final List<Pixel> pixels = new ArrayList<>();
    }

    /** One pixel of the imprint, lying on the block it was stamped into. */
    private static final class Pixel {
        Vec3d at;
        BlockPos block;
        double half;
        int depth;
    }

    public static void start(Vec3d centre, EnumFacing face, double radius, int quarters) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;
        Smash s = new Smash();
        s.world = mc.world;
        s.centre = centre;
        s.face = face;
        s.n = new Vec3d(face.getDirectionVec());
        s.a = face.getAxis() == EnumFacing.Axis.X ? new Vec3d(0, 0, 1) : new Vec3d(1, 0, 0);
        s.b = face.getAxis() == EnumFacing.Axis.Y ? new Vec3d(0, 0, 1) : new Vec3d(0, 1, 0);
        s.radius = radius;
        s.start = mc.world.getTotalWorldTime();
        if (ArsenalConfig.morningStar.starImprint) stamp(s, quarters);
        SMASHES.add(s);
        while (SMASHES.size() > MAX_IMPRINTS) SMASHES.remove(0);
    }

    /** The surface under (or behind) a point of the blast plane, or null where there is none to hit. */
    private static RayTraceResult surface(Smash s, Vec3d point, double above, double below) {
        RayTraceResult hit = s.world.rayTraceBlocks(point.add(s.n.scale(above)), point.subtract(s.n.scale(below)),
            false, true, false);
        return hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK && hit.sideHit == s.face ? hit : null;
    }

    private static void stamp(Smash s, int quarters) {
        int scale = quarters >= 4 ? 3 : quarters >= 2 ? 2 : 1;
        double px = scale / 16.0D;
        // Line the stamp up with the blocks' own pixels.
        Vec3d c = new Vec3d(snap(s.centre.x), snap(s.centre.y), snap(s.centre.z));
        int lit = s.face.getAxis() == EnumFacing.Axis.Y ? -1 : 1;
        for (int row = -8; row <= 8; row++) {
            for (int col = -7; col <= 7; col++) {
                int depth = depth(row, col);
                if (depth == 0 && depth(row + lit, col) != 0) depth = RIM;
                if (depth == 0) continue;
                Vec3d point = c.add(s.a.scale((col + 0.5D) * px)).add(s.b.scale((row + 0.5D) * px));
                RayTraceResult hit = surface(s, point, 0.75D, 0.75D);
                if (hit == null) continue;
                Pixel pixel = new Pixel();
                pixel.at = hit.hitVec;
                pixel.block = hit.getBlockPos();
                pixel.half = px * 0.5D;
                pixel.depth = depth;
                s.pixels.add(pixel);
            }
        }
    }

    private static double snap(double v) {
        return Math.round(v * 16.0D) / 16.0D;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SMASHES.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.isGamePaused()) return;
        for (Iterator<Smash> it = SMASHES.iterator(); it.hasNext();) {
            Smash s = it.next();
            long age = mc.world == s.world ? mc.world.getTotalWorldTime() - s.start : -1L;
            if (age < 0L || age > (s.pixels.isEmpty() ? WAVE_TICKS : IMPRINT_TICKS)) {
                it.remove();
            } else if (age <= WAVE_TICKS) {
                debris(s, s.radius * (age + 0.5D) / (WAVE_TICKS + 0.5D));
            }
        }
    }

    /** One ring of the wave: chips of whatever block is there, thrown up and outward. */
    private static void debris(Smash s, double r) {
        java.util.Random rand = s.world.rand;
        Vec3d source = s.centre.add(s.n.scale(1.2D));
        int count = 6 + (int) Math.ceil(r * 12.0D);
        for (int i = 0; i < count; i++) {
            double angle = (i + rand.nextDouble()) * Math.PI * 2.0D / count;
            Vec3d out = s.a.scale(Math.cos(angle)).add(s.b.scale(Math.sin(angle)));
            RayTraceResult hit = surface(s, s.centre.add(out.scale(r)), 1.25D, 1.5D);
            if (hit == null) continue;
            Vec3d at = hit.hitVec.add(s.n.scale(0.08D));
            // The blast does not pass through walls, so neither does its debris.
            if (s.world.rayTraceBlocks(source, at.add(s.n.scale(0.25D)), false, true, false) != null) continue;
            Vec3d v = out.scale(0.10D + rand.nextDouble() * 0.06D).add(s.n.scale(0.14D + rand.nextDouble() * 0.12D));
            s.world.spawnParticle(EnumParticleTypes.BLOCK_DUST, at.x, at.y, at.z, v.x, v.y, v.z,
                Block.getStateId(s.world.getBlockState(hit.getBlockPos())));
        }
    }

    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || SMASHES.isEmpty()) return;
        RenderManager manager = mc.getRenderManager();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        // Like vanilla's block-breaking cracks: drawn on the surface without flickering.
        GlStateManager.doPolygonOffset(-3.0F, -3.0F);
        GlStateManager.enablePolygonOffset();
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (Smash s : SMASHES) {
            if (s.world != mc.world) continue;
            float left = IMPRINT_TICKS - (mc.world.getTotalWorldTime() - s.start + event.getPartialTicks());
            float fade = Math.max(0.0F, Math.min(1.0F, left / IMPRINT_FADE_TICKS));
            for (Pixel p : s.pixels) {
                if (mc.world.isAirBlock(p.block)) continue;
                boolean rim = p.depth == RIM;
                float alpha = (rim ? 0.22F : p.depth == 3 ? 0.62F : p.depth == 2 ? 0.30F : 0.36F) * fade;
                Vec3d c = p.at.subtract(manager.viewerPosX, manager.viewerPosY, manager.viewerPosZ).add(s.n.scale(0.002D));
                Vec3d a = s.a.scale(p.half), b = s.b.scale(p.half);
                vertex(buffer, c.subtract(a).subtract(b), alpha, rim);
                vertex(buffer, c.add(a).subtract(b), alpha, rim);
                vertex(buffer, c.add(a).add(b), alpha, rim);
                vertex(buffer, c.subtract(a).add(b), alpha, rim);
            }
        }
        tessellator.draw();
        GlStateManager.doPolygonOffset(0.0F, 0.0F);
        GlStateManager.disablePolygonOffset();
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
    }

    private static void vertex(BufferBuilder buffer, Vec3d p, float alpha, boolean rim) {
        float c = rim ? 1.0F : 0.05F;
        buffer.pos(p.x, p.y, p.z).color(c, c, c, alpha).endVertex();
    }
}
