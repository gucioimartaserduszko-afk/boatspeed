package pl.boatspeed;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.List;

/** Rysuje fioletowy ślad nagranej trasy: na żywo podczas nagrywania i jako trasa dla Follow. */
public class TrailRenderer {
    private static final double RANGE2 = 200.0 * 200.0;

    public static void render(WorldRenderContext ctx) {
        if (!BoatSpeedMod.showTrail) return;
        List<BoatSpeedMod.Frame> frames = BoatSpeedMod.frames;
        int n = frames.size();
        if (n < 2) return;
        Vec3d cam = ctx.camera().getPos();

        int[] idx = new int[n];
        int c = 0;
        for (int i = 0; i < n - 1; i++) {
            BoatSpeedMod.Frame a = frames.get(i);
            BoatSpeedMod.Frame nx = frames.get(i + 1);
            double sl = Math.hypot(nx.x() - a.x(), nx.z() - a.z());
            if (sl < 1e-4 || sl > 8.0) continue; // pomijamy puste i za długie odcinki
            double dx = a.x() - cam.x, dz = a.z() - cam.z;
            if (dx * dx + dz * dz < RANGE2) idx[c++] = i;
        }
        if (c == 0) return;

        // macierz widoku liczymy sami z obrotu kamery (ctx.matrixStack() bywa pusty/null w 1.21.4)
        Matrix4f m = new Matrix4f().rotation(ctx.camera().getRotation().conjugate(new Quaternionf()));

        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        // 1) przebłysk przez ściany/podłogę (bez testu głębi), żeby trasę ZAWSZE było widać
        RenderSystem.disableDepthTest();
        BufferBuilder b1 = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        for (int k = 0; k < c; k++) {
            ribbon(b1, m, cam, frames.get(idx[k]), frames.get(idx[k] + 1), 0.45, 0.25, 157, 78, 221, 90);
        }
        BufferRenderer.drawWithGlobalProgram(b1.end());

        // 2) właściwy, mocny ślad na ziemi
        RenderSystem.enableDepthTest();
        BufferBuilder b2 = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        for (int k = 0; k < c; k++) {
            BoatSpeedMod.Frame a = frames.get(idx[k]);
            BoatSpeedMod.Frame f = frames.get(idx[k] + 1);
            ribbon(b2, m, cam, a, f, 0.55, 0.15, 157, 78, 221, 235);  // szeroka wstęga
            ribbon(b2, m, cam, a, f, 0.14, 0.17, 235, 190, 255, 255); // jasna linia środkowa
        }
        BufferRenderer.drawWithGlobalProgram(b2.end());

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void ribbon(BufferBuilder b, Matrix4f m, Vec3d cam,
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
