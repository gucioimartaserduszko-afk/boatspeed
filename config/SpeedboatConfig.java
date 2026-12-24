package com.speedboatauto.config;

import com.speedboatauto.SpeedboatAutoMod;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public class SpeedboatConfig {
   public SpeedboatConfig.TrackMode trackMode = SpeedboatConfig.TrackMode.AUTO_WALLS;
   public boolean autoStartOnBoat = true;
   public double pidP = 1.05;
   public double pidD = 1.15;
   public double straightDeadband = 3.2;
   public double driftLead = 0.9;
   public double wallMargin = 1.05;
   public double maxLookahead = 22.0;
   public int scanDepth = 105;
   public boolean playerAvoidance = true;
   public boolean autoBoostUse = true;
   public boolean renderRacingLine = true;
   public boolean renderTrackEdges = true;
   public boolean renderHud = true;
   public boolean smoothCameraFollow = false;
   public double vectorAssist = 0.0;

   private static Path configPath() {
      return FabricLoader.getInstance().getConfigDir().resolve("speedboatauto_v4.properties");
   }

   public static SpeedboatConfig load() {
      SpeedboatConfig cfg = new SpeedboatConfig();
      Path path = configPath();
      if (!Files.exists(path)) {
         cfg.save();
         return cfg;
      } else {
         Properties props = new Properties();

         try (InputStream in = Files.newInputStream(path)) {
            props.load(in);
            cfg.trackMode = parseTrackMode(props.getProperty("trackMode", cfg.trackMode.name()));
            cfg.autoStartOnBoat = Boolean.parseBoolean(props.getProperty("autoStartOnBoat", String.valueOf(cfg.autoStartOnBoat)));
            cfg.pidP = parseDouble(props, "pidP", cfg.pidP, 0.4, 2.0);
            cfg.pidD = parseDouble(props, "pidD", cfg.pidD, 0.5, 2.0);
            cfg.straightDeadband = parseDouble(props, "straightDeadband", cfg.straightDeadband, 1.0, 6.0);
            cfg.driftLead = parseDouble(props, "driftLead", cfg.driftLead, 0.0, 1.5);
            cfg.wallMargin = parseDouble(props, "wallMargin", cfg.wallMargin, 0.8, 2.2);
            cfg.maxLookahead = parseDouble(props, "maxLookahead", cfg.maxLookahead, 10.0, 32.0);
            cfg.scanDepth = (int)parseDouble(props, "scanDepth", (double)cfg.scanDepth, 55.0, 116.0);
            cfg.playerAvoidance = Boolean.parseBoolean(props.getProperty("playerAvoidance", String.valueOf(cfg.playerAvoidance)));
            cfg.autoBoostUse = Boolean.parseBoolean(props.getProperty("autoBoostUse", String.valueOf(cfg.autoBoostUse)));
            cfg.renderRacingLine = Boolean.parseBoolean(props.getProperty("renderRacingLine", String.valueOf(cfg.renderRacingLine)));
            cfg.renderTrackEdges = Boolean.parseBoolean(props.getProperty("renderTrackEdges", String.valueOf(cfg.renderTrackEdges)));
            cfg.renderHud = Boolean.parseBoolean(props.getProperty("renderHud", String.valueOf(cfg.renderHud)));
            cfg.smoothCameraFollow = Boolean.parseBoolean(props.getProperty("smoothCameraFollow", String.valueOf(cfg.smoothCameraFollow)));
            cfg.vectorAssist = parseDouble(props, "vectorAssist", cfg.vectorAssist, 0.0, 1.0);
         } catch (Exception var8) {
            SpeedboatAutoMod.LOGGER.warn("Failed to load config, using defaults: {}", var8.getMessage());
         }

         return cfg;
      }
   }

   private static SpeedboatConfig.TrackMode parseTrackMode(String raw) {
      try {
         return SpeedboatConfig.TrackMode.valueOf(raw);
      } catch (IllegalArgumentException var2) {
         return SpeedboatConfig.TrackMode.AUTO_WALLS;
      }
   }

   private static double parseDouble(Properties p, String key, double def, double min, double max) {
      try {
         String raw = p.getProperty(key, String.valueOf(def)).replace(',', '.');
         double v = Double.parseDouble(raw);
         return Math.max(min, Math.min(max, v));
      } catch (NumberFormatException var11) {
         return def;
      }
   }

   public void save() {
      Properties props = new Properties();
      props.setProperty("trackMode", this.trackMode.name());
      props.setProperty("autoStartOnBoat", String.valueOf(this.autoStartOnBoat));
      props.setProperty("pidP", String.format(Locale.ROOT, "%.3f", this.pidP));
      props.setProperty("pidD", String.format(Locale.ROOT, "%.3f", this.pidD));
      props.setProperty("straightDeadband", String.format(Locale.ROOT, "%.2f", this.straightDeadband));
      props.setProperty("driftLead", String.format(Locale.ROOT, "%.3f", this.driftLead));
      props.setProperty("wallMargin", String.format(Locale.ROOT, "%.3f", this.wallMargin));
      props.setProperty("maxLookahead", String.format(Locale.ROOT, "%.2f", this.maxLookahead));
      props.setProperty("scanDepth", String.valueOf(this.scanDepth));
      props.setProperty("playerAvoidance", String.valueOf(this.playerAvoidance));
      props.setProperty("autoBoostUse", String.valueOf(this.autoBoostUse));
      props.setProperty("renderRacingLine", String.valueOf(this.renderRacingLine));
      props.setProperty("renderTrackEdges", String.valueOf(this.renderTrackEdges));
      props.setProperty("renderHud", String.valueOf(this.renderHud));
      props.setProperty("smoothCameraFollow", String.valueOf(this.smoothCameraFollow));
      props.setProperty("vectorAssist", String.format(Locale.ROOT, "%.3f", this.vectorAssist));
      Path path = configPath();

      try {
         Files.createDirectories(path.getParent());

         try (OutputStream out = Files.newOutputStream(path)) {
            props.store(out, "Speedboat Autopilot v5.0 Quantum Line Configuration");
         }
      } catch (IOException var8) {
         SpeedboatAutoMod.LOGGER.error("Failed to save config", var8);
      }
   }

   public static enum TrackMode {
      AUTO_WALLS("Auto (Walls / Any Ice)"),
      WALLS_ANY_FLOOR("Walls Only (Any Floor)"),
      ICE_ONLY("All Ice Blocks Only");

      public final String displayName;

      private TrackMode(String displayName) {
         this.displayName = displayName;
      }

      public SpeedboatConfig.TrackMode next() {
         SpeedboatConfig.TrackMode[] vals = values();
         return vals[(this.ordinal() + 1) % vals.length];
      }
   }
}
