package pl.boatspeed;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class BoatSpeedMod implements ClientModInitializer {
    public static final double MIN_SPEED = 0.1, MAX_SPEED = 4.0;
    private static final int MAX_FRAMES = 72000; // ~1h

    // ustawienia (GUI)
    public static boolean speedEnabled = false;
    public static boolean ghostWalls = false;
    public static boolean recording = false;
    public static boolean following = false;
    public static double speed = 1.0; // bloki na tick (1.0 = 20 bloków/s)

    private record Frame(double x, double y, double z, float yaw) {}

    private static final List<Frame> frames = new ArrayList<>();
    private static int replayIndex = 0;
    private static AbstractBoatEntity lastBoat = null;

    private static KeyBinding openGui, toggleSpeed, toggleRecord, toggleFollow;

    @Override
    public void onInitializeClient() {
        openGui = reg("key.boatspeed.gui", GLFW.GLFW_KEY_RIGHT_SHIFT);
        toggleSpeed = reg("key.boatspeed.speed", GLFW.GLFW_KEY_UNKNOWN);
        toggleRecord = reg("key.boatspeed.record", GLFW.GLFW_KEY_UNKNOWN);
        toggleFollow = reg("key.boatspeed.follow", GLFW.GLFW_KEY_UNKNOWN);
        ClientTickEvents.END_CLIENT_TICK.register(BoatSpeedMod::tick);
    }

    private static KeyBinding reg(String name, int key) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding(name, InputUtil.Type.KEYSYM, key, "category.boatspeed"));
    }

    public static int frameCount() { return frames.size(); }

    public static void toggleRecord() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!recording) {
            frames.clear();
            following = false;
            recording = true;
            msg(mc, "Nagrywanie... jedź trasę");
        } else {
            recording = false;
            msg(mc, "Nagrano klatek: " + frames.size());
        }
    }

    public static void toggleFollow() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (following) {
            following = false;
            msg(mc, "Follow wyłączony");
            return;
        }
        if (frames.isEmpty()) {
            msg(mc, "Brak nagrania - najpierw Record");
            return;
        }
        recording = false;
        replayIndex = 0;
        if (mc.player != null && mc.player.getVehicle() != null) {
            Entity v = mc.player.getVehicle();
            double best = Double.MAX_VALUE;
            for (int i = 0; i < frames.size(); i++) {
                Frame f = frames.get(i);
                double dx = f.x() - v.getX(), dy = f.y() - v.getY(), dz = f.z() - v.getZ();
                double d = dx * dx + dy * dy + dz * dz;
                if (d < best) { best = d; replayIndex = i; }
            }
        }
        following = true;
        msg(mc, "Follow włączony (pętla)");
    }

    private static void msg(MinecraftClient mc, String s) {
        if (mc.player != null) mc.player.sendMessage(Text.literal("[BoatSpeed] " + s), true);
    }

    private static void release(AbstractBoatEntity b) {
        if (b != null) {
            b.noClip = false;
            b.setNoGravity(false);
        }
    }

    private static void tick(MinecraftClient mc) {
        while (openGui.wasPressed()) mc.setScreen(new BoatSpeedScreen());
        while (toggleSpeed.wasPressed()) {
            speedEnabled = !speedEnabled;
            msg(mc, "Boat Speed: " + (speedEnabled ? "ON" : "OFF"));
        }
        while (toggleRecord.wasPressed()) toggleRecord();
        while (toggleFollow.wasPressed()) toggleFollow();

        if (mc.player == null) return;
        Entity v = mc.player.getVehicle();
        AbstractBoatEntity boat = v instanceof AbstractBoatEntity b ? b : null;

        if (boat != lastBoat) {
            release(lastBoat);
            lastBoat = boat;
        }
        if (boat == null) {
            recording = false;
            following = false;
            return;
        }

        boolean replaying = following && !frames.isEmpty();
        boolean noclip = ghostWalls || replaying;
        boat.noClip = noclip;
        boat.setNoGravity(noclip);

        if (replaying) {
            Frame f = frames.get(replayIndex);
            boat.refreshPositionAndAngles(f.x(), f.y(), f.z(), f.yaw(), boat.getPitch());
            boat.setVelocity(Vec3d.ZERO);
            replayIndex = (replayIndex + 1) % frames.size(); // pętla
            return;
        }

        if (speedEnabled) {
            Vec3d vel = boat.getVelocity();
            double vy = ghostWalls ? 0.0 : vel.y;
            if (mc.options.forwardKey.isPressed()) {
                double yaw = Math.toRadians(boat.getYaw());
                boat.setVelocity(-Math.sin(yaw) * speed, vy, Math.cos(yaw) * speed);
            } else if (mc.options.backKey.isPressed()) {
                boat.setVelocity(vel.x * 0.5, vy, vel.z * 0.5);
            }
        } else if (ghostWalls) {
            Vec3d vel = boat.getVelocity();
            boat.setVelocity(vel.x, 0.0, vel.z);
        }

        if (recording && frames.size() < MAX_FRAMES) {
            frames.add(new Frame(boat.getX(), boat.getY(), boat.getZ(), boat.getYaw()));
        }
    }
}
