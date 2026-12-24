package com.speedboatauto.gui;

import com.speedboatauto.config.SpeedboatConfig;
import com.speedboatauto.control.BoatPhysicsController;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_357;
import net.minecraft.class_4185;
import net.minecraft.class_437;

public class SpeedboatConfigScreen extends class_437 {
   private final class_437 parent;
   private final SpeedboatConfig config;
   private final BoatPhysicsController controller;

   public SpeedboatConfigScreen(class_437 parent, SpeedboatConfig config, BoatPhysicsController controller) {
      super(class_2561.method_43470("QUANTUM LINE v5 — Predictive Racing Systems"));
      this.parent = parent;
      this.config = config;
      this.controller = controller;
   }

   protected void method_25426() {
      int colW = 172;
      int gap = 12;
      int leftX = this.field_22789 / 2 - colW - gap / 2;
      int rightX = this.field_22789 / 2 + gap / 2;
      int y = 28;
      int row = 20;
      this.method_37063(class_4185.method_46430(class_2561.method_43470("Autopilot: " + (this.controller.isActive() ? "§aON" : "§cOFF")), btn -> {
         if (this.field_22787 != null) {
            this.controller.toggle(this.field_22787);
            btn.method_25355(class_2561.method_43470("Autopilot: " + (this.controller.isActive() ? "§aON" : "§cOFF")));
         }
      }).method_46434(leftX, y, colW, 20).method_46431());
      this.method_37063(class_4185.method_46430(class_2561.method_43470("Auto-Start Boat: " + (this.config.autoStartOnBoat ? "§aON" : "§cOFF")), btn -> {
         this.config.autoStartOnBoat = !this.config.autoStartOnBoat;
         btn.method_25355(class_2561.method_43470("Auto-Start Boat: " + (this.config.autoStartOnBoat ? "§aON" : "§cOFF")));
      }).method_46434(rightX, y, colW, 20).method_46431());
      y += row;
      this.method_37063(class_4185.method_46430(class_2561.method_43470("Track: " + this.config.trackMode.displayName), btn -> {
         this.config.trackMode = this.config.trackMode.next();
         btn.method_25355(class_2561.method_43470("Track: " + this.config.trackMode.displayName));
      }).method_46434(leftX, y, colW, 20).method_46431());
      this.method_37063(class_4185.method_46430(class_2561.method_43470("Avoid Enemies: " + (this.config.playerAvoidance ? "§aON" : "§cOFF")), btn -> {
         this.config.playerAvoidance = !this.config.playerAvoidance;
         btn.method_25355(class_2561.method_43470("Avoid Enemies: " + (this.config.playerAvoidance ? "§aON" : "§cOFF")));
      }).method_46434(rightX, y, colW, 20).method_46431());
      y += row;
      this.method_37063(class_4185.method_46430(class_2561.method_43470("Auto Boost (Left Shift): " + (this.config.autoBoostUse ? "§aON" : "§cOFF")), btn -> {
         this.config.autoBoostUse = !this.config.autoBoostUse;
         btn.method_25355(class_2561.method_43470("Auto Boost (Left Shift): " + (this.config.autoBoostUse ? "§aON" : "§cOFF")));
      }).method_46434(leftX, y, colW, 20).method_46431());
      this.method_37063(class_4185.method_46430(class_2561.method_43470("NPC Mode: Right-click NPC"), btn -> {
         if (this.field_22787 != null && this.field_22787.field_1724 != null) {
            this.field_22787.field_1724.method_7353(class_2561.method_43470("§bRight-click a living NPC to arm/start; right-click again to stop."), true);
         }
      }).method_46434(rightX, y, colW, 20).method_46431());
      y += row;
      this.method_37063(
         new SpeedboatConfigScreen.ConfigSlider(
            leftX, y, colW, 20, 0.4, 2.0, this.config.pidP, v -> this.config.pidP = v, v -> String.format(Locale.ROOT, "PID Steer (P): %.2fx", v)
         )
      );
      this.method_37063(
         new SpeedboatConfigScreen.ConfigSlider(
            rightX, y, colW, 20, 0.5, 2.0, this.config.pidD, v -> this.config.pidD = v, v -> String.format(Locale.ROOT, "PID Damping (D): %.2fx", v)
         )
      );
      y += row;
      this.method_37063(
         new SpeedboatConfigScreen.ConfigSlider(
            leftX,
            y,
            colW,
            20,
            1.0,
            6.0,
            this.config.straightDeadband,
            v -> this.config.straightDeadband = v,
            v -> String.format(Locale.ROOT, "Pure-W Deadband: %.1f°", v)
         )
      );
      this.method_37063(
         new SpeedboatConfigScreen.ConfigSlider(
            rightX,
            y,
            colW,
            20,
            0.0,
            1.5,
            this.config.driftLead,
            v -> this.config.driftLead = v,
            v -> String.format(Locale.ROOT, "Corner Drift Lead: %.2fx", v)
         )
      );
      y += row;
      this.method_37063(
         new SpeedboatConfigScreen.ConfigSlider(
            leftX,
            y,
            colW,
            20,
            0.8,
            2.2,
            this.config.wallMargin,
            v -> this.config.wallMargin = v,
            v -> String.format(Locale.ROOT, "Apex Wall Margin: %.2f b", v)
         )
      );
      this.method_37063(
         new SpeedboatConfigScreen.ConfigSlider(
            rightX,
            y,
            colW,
            20,
            10.0,
            32.0,
            this.config.maxLookahead,
            v -> this.config.maxLookahead = v,
            v -> String.format(Locale.ROOT, "Lookahead: %.0f b", v)
         )
      );
      y += row;
      this.method_37063(
         new SpeedboatConfigScreen.ConfigSlider(
            leftX,
            y,
            colW,
            20,
            55.0,
            116.0,
            (double)this.config.scanDepth,
            v -> this.config.scanDepth = (int)Math.round(v),
            v -> String.format(Locale.ROOT, "Track Scan Ahead: %.0f b", v)
         )
      );
      this.method_37063(class_4185.method_46430(class_2561.method_43470("Track Edge Overlay: " + (this.config.renderTrackEdges ? "§aON" : "§cOFF")), btn -> {
         this.config.renderTrackEdges = !this.config.renderTrackEdges;
         btn.method_25355(class_2561.method_43470("Track Edge Overlay: " + (this.config.renderTrackEdges ? "§aON" : "§cOFF")));
      }).method_46434(rightX, y, colW, 20).method_46431());
      y += row;
      this.method_37063(class_4185.method_46430(class_2561.method_43470("3D Racing Line: " + (this.config.renderRacingLine ? "§aON" : "§cOFF")), btn -> {
         this.config.renderRacingLine = !this.config.renderRacingLine;
         btn.method_25355(class_2561.method_43470("3D Racing Line: " + (this.config.renderRacingLine ? "§aON" : "§cOFF")));
      }).method_46434(leftX, y, colW, 20).method_46431());
      this.method_37063(class_4185.method_46430(class_2561.method_43470("Camera Control: USER"), btn -> {
         if (this.field_22787 != null && this.field_22787.field_1724 != null) {
            this.field_22787.field_1724.method_7353(class_2561.method_43470("§bCamera remains fully under your control."), true);
         }
      }).method_46434(rightX, y, colW, 20).method_46431());
      y += row + 6;
      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("Save & Close"), btn -> this.method_25419())
            .method_46434(this.field_22789 / 2 - 80, y, 160, 20)
            .method_46431()
      );
   }

   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      super.method_25394(context, mouseX, mouseY, delta);
      context.method_27534(this.field_22793, this.field_22785, this.field_22789 / 2, 12, -13373697);
      context.method_27534(
         this.field_22793,
         class_2561.method_43470("§7NPC right-click arms the driver. Hold a boost item with boost in its ID in your main hand for safe-straight use."),
         this.field_22789 / 2,
         this.field_22790 - 15,
         -5592406
      );
   }

   public void method_25419() {
      this.config.save();
      if (this.field_22787 != null) {
         this.field_22787.method_1507(this.parent);
      }
   }

   public boolean method_25421() {
      return false;
   }

   private static class ConfigSlider extends class_357 {
      private final double min;
      private final double max;
      private final DoubleConsumer onChange;
      private final DoubleFunction<String> formatter;

      public ConfigSlider(
         int x, int y, int width, int height, double min, double max, double current, DoubleConsumer onChange, DoubleFunction<String> formatter
      ) {
         super(x, y, width, height, class_2561.method_43473(), (current - min) / (max - min));
         this.min = min;
         this.max = max;
         this.onChange = onChange;
         this.formatter = formatter;
         this.method_25346();
      }

      private double actualValue() {
         return this.min + this.field_22753 * (this.max - this.min);
      }

      protected void method_25346() {
         this.method_25355(class_2561.method_43470(this.formatter.apply(this.actualValue())));
      }

      protected void method_25344() {
         this.onChange.accept(this.actualValue());
      }
   }
}
