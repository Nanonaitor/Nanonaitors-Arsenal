package com.nanonaitor.arsenal.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.nanonaitor.arsenal.config.ArsenalClientConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import org.joml.Matrix4f;

/**
 * What a charged Morning Star smash does to the surface it lands on: debris of
 * the real blocks rolls outward to the edge of the blast, and (optionally) the
 * weapon's flanged head stays stamped there for a few seconds. Both follow
 * steps, slabs and walls.
 */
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

    /** One landed smash: n points out of the struck face, a and b lie in it. */
    private record Smash(ClientLevel level, Vec3 centre, Direction face, Vec3 n, Vec3 a, Vec3 b, double radius,
                         long start, List<Pixel> pixels) {}

    /** One pixel of the imprint, lying on the block it was stamped into. */
    private record Pixel(Vec3 at, BlockPos block, double half, int depth) {}

    public static void start(Vec3 centre, Direction face, double radius, int quarters) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Smash s = new Smash(mc.level, centre, face, Vec3.atLowerCornerOf(face.getNormal()),
            face.getAxis() == Direction.Axis.X ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0),
            face.getAxis() == Direction.Axis.Y ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0),
            radius, mc.level.getGameTime(), new ArrayList<>());
        if (ArsenalClientConfig.get(ArsenalClientConfig.STAR_IMPRINT)) stamp(s, quarters);
        SMASHES.add(s);
        while (SMASHES.size() > MAX_IMPRINTS) SMASHES.remove(0);
    }

    private static BlockHitResult clip(Smash s, Vec3 from, Vec3 to) {
        return s.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
            Minecraft.getInstance().player));
    }

    /** The surface under (or behind) a point of the blast plane, or null where there is none to hit. */
    private static BlockHitResult surface(Smash s, Vec3 point, double above, double below) {
        BlockHitResult hit = clip(s, point.add(s.n.scale(above)), point.subtract(s.n.scale(below)));
        return hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == s.face && !hit.isInside() ? hit : null;
    }

    private static void stamp(Smash s, int quarters) {
        int scale = quarters >= 4 ? 3 : quarters >= 2 ? 2 : 1;
        double px = scale / 16.0D;
        // Line the stamp up with the blocks' own pixels.
        Vec3 c = new Vec3(snap(s.centre.x), snap(s.centre.y), snap(s.centre.z));
        int lit = s.face.getAxis() == Direction.Axis.Y ? -1 : 1;
        for (int row = -8; row <= 8; row++) {
            for (int col = -7; col <= 7; col++) {
                int depth = depth(row, col);
                if (depth == 0 && depth(row + lit, col) != 0) depth = RIM;
                if (depth == 0) continue;
                Vec3 point = c.add(s.a.scale((col + 0.5D) * px)).add(s.b.scale((row + 0.5D) * px));
                BlockHitResult hit = surface(s, point, 0.75D, 0.75D);
                if (hit != null) s.pixels.add(new Pixel(hit.getLocation(), hit.getBlockPos(), px * 0.5D, depth));
            }
        }
    }

    private static double snap(double v) {
        return Math.round(v * 16.0D) / 16.0D;
    }

    static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SMASHES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        SMASHES.removeIf(s -> {
            long age = mc.level == s.level && mc.player != null ? s.level.getGameTime() - s.start : -1L;
            if (age < 0L || age > (s.pixels.isEmpty() ? WAVE_TICKS : IMPRINT_TICKS)) return true;
            if (age <= WAVE_TICKS) debris(mc, s, s.radius * (age + 0.5D) / (WAVE_TICKS + 0.5D));
            return false;
        });
    }

    /** One ring of the wave: chips of whatever block is there, thrown up and outward. */
    private static void debris(Minecraft mc, Smash s, double r) {
        ParticleStatus setting = mc.options.particles().get();
        if (setting == ParticleStatus.MINIMAL) return;
        var rand = s.level.random;
        Vec3 source = s.centre.add(s.n.scale(1.2D));
        int count = 6 + (int)Math.ceil(r * 12.0D);
        if (setting == ParticleStatus.DECREASED) count /= 2;
        for (int i = 0; i < count; i++) {
            double angle = (i + rand.nextDouble()) * Math.PI * 2.0D / count;
            Vec3 out = s.a.scale(Math.cos(angle)).add(s.b.scale(Math.sin(angle)));
            BlockHitResult hit = surface(s, s.centre.add(out.scale(r)), 1.25D, 1.5D);
            if (hit == null) continue;
            Vec3 at = hit.getLocation().add(s.n.scale(0.08D));
            // The blast does not pass through walls, so neither does its debris.
            if (clip(s, source, at.add(s.n.scale(0.25D))).getType() != HitResult.Type.MISS) continue;
            Vec3 v = out.scale(0.10D + rand.nextDouble() * 0.06D).add(s.n.scale(0.14D + rand.nextDouble() * 0.12D));
            var chip = mc.particleEngine.createParticle(new BlockParticleOption(ParticleTypes.BLOCK,
                s.level.getBlockState(hit.getBlockPos())).setPos(hit.getBlockPos()), at.x, at.y, at.z, 0.0D, 0.0D, 0.0D);
            // Set afterwards: block particles scramble the speed they are created with.
            if (chip != null) chip.setParticleSpeed(v.x, v.y, v.z);
        }
    }

    static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || SMASHES.isEmpty()) return;
        Vec3 camera = event.getCamera().getPosition();
        Matrix4f pose = event.getPoseStack().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        // Like vanilla's block-breaking cracks: drawn on the surface without flickering.
        RenderSystem.polygonOffset(-3.0F, -3.0F);
        RenderSystem.enablePolygonOffset();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Smash s : SMASHES) {
            if (s.level != mc.level) continue;
            float left = IMPRINT_TICKS - (s.level.getGameTime() - s.start + event.getPartialTick());
            float fade = Math.max(0.0F, Math.min(1.0F, left / IMPRINT_FADE_TICKS));
            for (Pixel p : s.pixels) {
                if (s.level.isEmptyBlock(p.block)) continue;
                boolean rim = p.depth == RIM;
                float alpha = (rim ? 0.22F : p.depth == 3 ? 0.62F : p.depth == 2 ? 0.30F : 0.36F) * fade;
                Vec3 c = p.at.subtract(camera).add(s.n.scale(0.002D));
                Vec3 a = s.a.scale(p.half), b = s.b.scale(p.half);
                vertex(buffer, pose, c.subtract(a).subtract(b), alpha, rim);
                vertex(buffer, pose, c.add(a).subtract(b), alpha, rim);
                vertex(buffer, pose, c.add(a).add(b), alpha, rim);
                vertex(buffer, pose, c.subtract(a).add(b), alpha, rim);
            }
        }
        Tesselator.getInstance().end();
        RenderSystem.polygonOffset(0.0F, 0.0F);
        RenderSystem.disablePolygonOffset();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void vertex(BufferBuilder buffer, Matrix4f pose, Vec3 p, float alpha, boolean rim) {
        float c = rim ? 1.0F : 0.05F;
        buffer.vertex(pose, (float)p.x, (float)p.y, (float)p.z).color(c, c, c, alpha).endVertex();
    }
}
