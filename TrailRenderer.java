package pl.boatspeed;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Rysuje fioletowy ślad trasy (na żywo przy nagrywaniu i jako trasa Follow).
 * W 1.21.4 własne wywołania GL w AFTER_TRANSLUCENT nie dostają macierzy kamery, więc rysujemy tak jak encje:
 * przez VertexConsumerProvider z kontekstu (zdarzenie AFTER_ENTITIES), ze współrzędnymi względem kamery.
 */
public class TrailRenderer {
    private static final double RANGE2 = 160.0 * 160.0;

    public static void render(WorldRenderContext ctx) {
        if (!BoatSpeedMod.showTrail) return;
        List<BoatSpeedMod.Frame> frames = BoatSpeedMod.frames;
        int n = frames.size();
        if (n < 2) return;
        VertexConsumerProvider consumers = ctx.consumers();
        if (consumers == null) return;
        MatrixStack ms = ctx.matrixStack();
        Matrix4f m = ms != null ? ms.peek().getPositionMatrix() : new Matrix4f();
        Vec3d cam = ctx.camera().getPos();

        VertexConsumer vc = consumers.getBuffer(RenderLayer.getDebugQuads());
        for (int i = 0; i < n - 1; i++) {
            BoatSpeedMod.Frame a = frames.get(i);
            BoatSpeedMod.Frame f = frames.get(i + 1);
            double dx = a.x() - cam.x, dz = a.z() - cam.z;
            if (dx * dx + dz * dz > RANGE2) continue;
            ribbon(vc, m, cam, a, f, 0.55, 0.15, 157, 78, 221, 220);   // szeroka wstęga
            ribbon(vc, m, cam, a, f, 0.14, 0.17, 235, 190, 255, 255);  // jasna linia środkowa
        }
    }

    private static void ribbon(VertexConsumer b, Matrix4f m, Vec3d cam,
                               BoatSpeedMod.Frame a, BoatSpeedMod.Frame f,
                               double half, double yo, int r, int g, int bl, int al) {
        double dx = f.x() - a.x(), dz = f.z() - a.z();
        double len = Math.hypot(dx, dz);
        if (len < 1e-4 || len > 8.0) return;
        double px = -dz / len * half, pz = dx / len * half;

        float ax = (float) (a.x() - cam.x), ay = (float) (a.y() + yo - cam.y), az = (float) (a.z() - cam.z);
        float fx = (float) (f.x() - cam.x), fy = (float) (f.y() + yo - cam.y), fz = (float) (f.z() - cam.z);
        float ox = (float) px, oz = (float) pz;

        b.vertex(m, ax + ox, ay, az + oz).color(r, g, bl, al);
        b.vertex(m, ax - ox, ay, az - oz).color(r, g, bl, al);
        b.vertex(m, fx - ox, fy, fz - oz).color(r, g, bl, al);
        b.vertex(m, fx + ox, fy, fz + oz).color(r, g, bl, al);
    }
}
