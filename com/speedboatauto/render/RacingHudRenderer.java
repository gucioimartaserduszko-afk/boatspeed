package com.speedboatauto.render;

import com.speedboatauto.config.SpeedboatConfig;
import com.speedboatauto.control.BoatPhysicsController;
import java.util.Locale;
import net.minecraft.class_10255;
import net.minecraft.class_243;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;
import net.minecraft.class_9779;

public class RacingHudRenderer {
   public static void render(class_332 ctx, class_9779 tickCounter, BoatPhysicsController controller, SpeedboatConfig config) {
      if (config.renderHud) {
         class_310 client = class_310.method_1551();
         if (client.field_1724 != null && !client.field_1690.field_1842) {
            boolean inBoat = client.field_1724.method_5854() instanceof class_10255;
            if (inBoat || controller.isActive() || controller.isNpcModeArmed()) {
               class_327 tr = client.field_1772;
               int x = 10;
               int y = 10;
               int w = 258;
               int h = 112;
               ctx.method_25294(x, y, x + w, y + h, -385347557);
               ctx.method_25294(x + 1, y + 1, x + w - 1, y + 3, -14623243);
               ctx.method_25294(x + 1, y + 4, x + w - 1, y + 5, -2009433944);
               ctx.method_25294(x + 6, y + 19, x + w - 6, y + 20, 1429790197);

               int borderColor = switch (controller.getState()) {
                  case RACING -> -13241601;
                  case WAITING_GATE -> -8926;
                  case WAITING_BOAT -> -5601025;
                  case RECOVERY -> -39390;
                  case IDLE -> -11180425;
               };
               ctx.method_49601(x, y, w, h, borderColor);
               int threats = controller.getAvoidedObstacles().size();
               String threatBadge = threats > 0 ? " §c[" + threats + " THREAT]" : "";

               String statusText = switch (controller.getState()) {
                  case RACING -> "§b◆ QUANTUM LINE v5" + threatBadge;
                  case WAITING_GATE -> "§e● WAITING FOR BARRIER";
                  case WAITING_BOAT -> "§d● ARMED (WAIT BOAT)";
                  case RECOVERY -> "§6● RECOVERY MODE";
                  case IDLE -> controller.isNpcModeArmed() ? "§b◆ NPC LINK ARMED" : "§7○ IDLE (G TO START)";
               };
               ctx.method_27535(tr, class_2561.method_43470(statusText), x + 8, y + 7, -1);
               double bps = controller.getCurrentSpeedBps();
               double kmh = bps * 3.6;
               ctx.method_27535(
                  tr, class_2561.method_43470(String.format(Locale.ROOT, "V / SPEED  §f%.1f b/t  §7|  %.0f km/h", bps / 20.0, kmh)), x + 8, y + 21, -5192482
               );
               int barX = x + 170;
               int barY = y + 24;
               ctx.method_25294(barX, barY, barX + 76, barY + 5, -15193542);
               int fill = (int)(76.0 * Math.max(0.0, Math.min(1.0, bps / 72.7)));
               if (fill > 0) {
                  ctx.method_25294(barX, barY, barX + fill, barY + 5, -14558733);
               }

               ctx.method_27535(
                  tr,
                  class_2561.method_43470(
                     String.format(Locale.ROOT, "Slip: §f%.1f°  §7Yaw target: §f%.1f°", controller.getCurrentSlipDeg(), controller.getTargetYawDeg())
                  ),
                  x + 8,
                  y + 33,
                  -5192482
               );
               class_243 accel = controller.getEstimatedAcceleration();
               ctx.method_27535(
                  tr,
                  class_2561.method_43470(
                     String.format(Locale.ROOT, "A⃗: §f%+.1f / %+.1f  §7MODE: §e%s", accel.field_1352, accel.field_1350, controller.getActiveMechanic())
                  ),
                  x + 8,
                  y + 45,
                  -7345409
               );
               int kx = x + 8;
               int ky = y + 62;
               drawKeyBox(ctx, tr, kx + 18, ky, "W", controller.isPressingW());
               drawKeyBox(ctx, tr, kx, ky + 15, "A", controller.isPressingA());
               drawKeyBox(ctx, tr, kx + 18, ky + 15, "S", controller.isPressingS());
               drawKeyBox(ctx, tr, kx + 36, ky + 15, "D", controller.isPressingD());
               ctx.method_27535(tr, class_2561.method_43470("§7[G] Toggle  [H] CONFIG"), x + 70, ky + 3, -3355444);
               ctx.method_27535(
                  tr, class_2561.method_43470(controller.isNpcModeArmed() ? "§bNPC LINK: ARMED" : "§7RIGHT-CLICK NPC: LINK"), x + 70, ky + 16, -3355444
               );
               String autoStr = config.autoStartOnBoat ? "§aAuto-Gate" : "§7Manual";
               ctx.method_27535(tr, class_2561.method_43470(autoStr), x + 124, ky + 3, -3355444);
               String assistStr = controller.isBoostWindow() ? "§aSHIFT BOOST SAFE" : (config.autoBoostUse ? "§bSHIFT BOOST ARMED" : "§7BOOST MANUAL");
               ctx.method_27535(tr, class_2561.method_43470(assistStr), x + 124, ky + 16, -3355444);
               ctx.method_27535(tr, class_2561.method_43470("§8VECTOR / CURVATURE / THREAT PREDICTION"), x + 8, y + 99, -10059880);
            }
         }
      }
   }

   private static void drawKeyBox(class_332 ctx, class_327 tr, int x, int y, String label, boolean active) {
      int bg = active ? -14890776 : -2010895560;
      int fg = active ? -16117996 : -6706501;
      ctx.method_25294(x, y, x + 15, y + 13, bg);
      ctx.method_49601(x, y, 15, 13, active ? -1 : -12298906);
      ctx.method_51433(tr, label, x + 5, y + 3, fg, false);
   }
}
