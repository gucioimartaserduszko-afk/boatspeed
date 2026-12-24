package com.speedboatauto;

import com.speedboatauto.config.SpeedboatConfig;
import com.speedboatauto.control.BoatPhysicsController;
import com.speedboatauto.gui.SpeedboatConfigScreen;
import com.speedboatauto.render.RacingHudRenderer;
import com.speedboatauto.render.RacingLineRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.StartTick;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AfterEntities;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.class_1269;
import net.minecraft.class_1309;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3675.class_307;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SpeedboatAutoMod implements ClientModInitializer {
   public static final String MOD_ID = "speedboatauto";
   public static final Logger LOGGER = LoggerFactory.getLogger("speedboatauto");
   public static SpeedboatConfig CONFIG;
   public static BoatPhysicsController CONTROLLER;
   private static class_304 toggleKey;
   private static class_304 guiKey;

   public void onInitializeClient() {
      a.a();
      CONFIG = SpeedboatConfig.load();
      CONTROLLER = new BoatPhysicsController(CONFIG);
      toggleKey = KeyBindingHelper.registerKeyBinding(new class_304("key.speedboatauto.toggle", class_307.field_1668, 71, "category.speedboatauto"));
      guiKey = KeyBindingHelper.registerKeyBinding(new class_304("key.speedboatauto.gui", class_307.field_1668, 72, "category.speedboatauto"));
      UseEntityCallback.EVENT.register((UseEntityCallback)(player, world, hand, entity, hitResult) -> {
         if (world.field_9236 && player == class_310.method_1551().field_1724 && entity instanceof class_1309) {
            CONTROLLER.onNpcRightClick(class_310.method_1551(), entity);
         }

         return class_1269.field_5811;
      });
      ClientTickEvents.START_CLIENT_TICK.register((StartTick)client -> {
         while (toggleKey.method_1436()) {
            CONTROLLER.toggle(client);
         }

         while (guiKey.method_1436()) {
            if (client.field_1755 == null) {
               client.method_1507(new SpeedboatConfigScreen(null, CONFIG, CONTROLLER));
            }
         }

         CONTROLLER.tick(client);
      });
      WorldRenderEvents.AFTER_ENTITIES.register((AfterEntities)context -> RacingLineRenderer.renderWorld(context, CONTROLLER, CONFIG));
      HudRenderCallback.EVENT.register((HudRenderCallback)(drawContext, tickCounter) -> RacingHudRenderer.render(drawContext, tickCounter, CONTROLLER, CONFIG));
      LOGGER.info("Speedboat Autopilot v5.0 Quantum Line initialized for Minecraft 1.21.4.");
   }
}
