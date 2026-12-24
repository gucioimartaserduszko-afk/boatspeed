package com.speedboatauto.render;

import com.speedboatauto.config.SpeedboatConfig;
import com.speedboatauto.control.BoatPhysicsController;
import com.speedboatauto.track.RacingLineOptimizer;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.class_1921;
import net.minecraft.class_243;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import net.minecraft.class_4587.class_4665;

public class RacingLineRenderer {
   public static void renderWorld(WorldRenderContext context, BoatPhysicsController controller, SpeedboatConfig config) {
      try {
         if (!config.renderRacingLine) {
            return;
         }

         List<RacingLineOptimizer.PathNode> path = controller.getCurrentPath();
         if (path == null || path.size() < 2) {
            return;
         }

         class_4587 matrices = context.matrixStack();
         class_4597 consumers = context.consumers();
         if (matrices == null || consumers == null) {
            return;
         }

         class_243 cam = context.camera().method_19326();
         matrices.method_22903();
         matrices.method_22904(-cam.field_1352, -cam.field_1351, -cam.field_1350);
         class_4588 lines = consumers.getBuffer(class_1921.method_23594());
         class_4665 entry = matrices.method_23760();

         for (int i = 0; i < path.size() - 1; i++) {
            RacingLineOptimizer.PathNode a = path.get(i);
            RacingLineOptimizer.PathNode b = path.get(i + 1);
            double absK = Math.abs(b.curvature);
            float r;
            float g;
            float bl;
            if (absK > 0.1) {
               r = 1.0F;
               g = 0.25F;
               bl = 0.15F;
            } else if (absK > 0.04) {
               r = 1.0F;
               g = 0.85F;
               bl = 0.15F;
            } else {
               r = 0.15F;
               g = 0.95F;
               bl = 1.0F;
            }

            float yA = (float)(a.y + 0.18);
            float yB = (float)(b.y + 0.18);
            drawLine(lines, entry, (float)a.x, yA, (float)a.z, (float)b.x, yB, (float)b.z, r, g, bl, 1.0F);
            drawLine(lines, entry, (float)a.x, yA + 0.12F, (float)a.z, (float)b.x, yB + 0.12F, (float)b.z, r, g, bl, 0.65F);
            if (i > 0 && i % 4 == 0) {
               float rx = (float)(-a.tangentZ);
               float rz = (float)a.tangentX;
               float tipX = (float)(a.x + a.tangentX * 0.65);
               float tipZ = (float)(a.z + a.tangentZ * 0.65);
               float wingLX = (float)(a.x - (double)rx * 0.45);
               float wingLZ = (float)(a.z - (double)rz * 0.45);
               float wingRX = (float)(a.x + (double)rx * 0.45);
               float wingRZ = (float)(a.z + (double)rz * 0.45);
               drawLine(lines, entry, wingLX, yA + 0.06F, wingLZ, tipX, yA + 0.06F, tipZ, 0.2F, 1.0F, 0.4F, 0.9F);
               drawLine(lines, entry, wingRX, yA + 0.06F, wingRZ, tipX, yA + 0.06F, tipZ, 0.2F, 1.0F, 0.4F, 0.9F);
            }

            if (config.renderTrackEdges) {
               float eY = (float)(a.y + 0.08);
               float eY2 = (float)(b.y + 0.08);
               drawLine(lines, entry, (float)a.leftEdgeX, eY, (float)a.leftEdgeZ, (float)b.leftEdgeX, eY2, (float)b.leftEdgeZ, 0.45F, 0.55F, 0.95F, 0.5F);
               drawLine(lines, entry, (float)a.rightEdgeX, eY, (float)a.rightEdgeZ, (float)b.rightEdgeX, eY2, (float)b.rightEdgeZ, 0.45F, 0.55F, 0.95F, 0.5F);
            }
         }

         class_243 target = controller.getActiveTargetPoint();
         if (target != null && controller.isActive()) {
            drawCrossBeacon(lines, entry, (float)target.field_1352, (float)target.field_1351, (float)target.field_1350, 0.55F, 0.2F, 1.0F, 0.4F, 1.0F);
         }

         for (class_243 obs : controller.getAvoidedObstacles()) {
            drawCrossBeacon(lines, entry, (float)obs.field_1352, (float)obs.field_1351, (float)obs.field_1350, 0.75F, 1.0F, 0.15F, 0.2F, 1.0F);
         }

         matrices.method_22909();
      } catch (Exception var27) {
      }
   }

   private static void drawCrossBeacon(class_4588 lines, class_4665 entry, float x, float y, float z, float size, float r, float g, float b, float a) {
      drawLine(lines, entry, x - size, y, z, x + size, y, z, r, g, b, a);
      drawLine(lines, entry, x, y, z - size, x, y, z + size, r, g, b, a);
      drawLine(lines, entry, x, y, z, x, y + size * 2.2F, z, r, g, b, a);
   }

   private static void drawLine(
      class_4588 lines, class_4665 entry, float x1, float y1, float z1, float x2, float y2, float z2, float r, float g, float b, float a
   ) {
      float dx = x2 - x1;
      float dy = y2 - y1;
      float dz = z2 - z1;
      float len = (float)Math.sqrt((double)(dx * dx + dy * dy + dz * dz));
      if (!(len < 1.0E-4F)) {
         lines.method_56824(entry, x1, y1, z1).method_22915(r, g, b, a).method_60831(entry, dx / len, dy / len, dz / len);
         lines.method_56824(entry, x2, y2, z2).method_22915(r, g, b, a).method_60831(entry, dx / len, dy / len, dz / len);
      }
   }
}
