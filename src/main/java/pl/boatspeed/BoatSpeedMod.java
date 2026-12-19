package pl.boatspeed;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class BoatSpeedMod implements ClientModInitializer {
    public static final double MIN_SPEED = 0.1, MAX_SPEED = 4.0;
    private static final int MAX_FRAMES = 72000;      // ~1h nagrania
    private static final int LOOKAHEAD = 3;           // ile ticków do przodu celujemy
    private static final int WINDOW = 40;             // okno szukania najbliższej klatki
    private static final double MAX_DISTANCE = 40.0;  // max odległość od trasy na starcie Follow

    // ustawienia (GUI)
    public static boolean speedEnabled = false;
    public static boolean ghostWalls = false;
    public static boolean recording = false;
    public static boolean following = false;
    public static double speed = 1.0; // bloki na tick (1.0 = 20 bloków/s)

    private record Frame(double x, double y, double z) {}

    private static final List<Frame> frames = new ArrayList<>();
    private static int replayIndex = 0;
    private static boolean followInit = false;
    private static long recordStartNanos = 0;
    private static AbstractBoatEntity lastBoat = null;

    private static KeyBinding openGui, toggleSpeed, toggleRecord, toggleFollow;

    @Override
    public void onInitializeClient() {
        openGui = reg("key.boatspeed.gui", GLFW.GLFW_KEY_RIGHT_SHIFT);
        toggleSpeed = reg("key.boatspeed.speed", GLFW.GLFW_KEY_UNKNOWN);
        toggleRecord = reg("key.boatspeed.record", GLFW.GLFW_KEY_UNKNOWN);
        toggleFollow = reg("key.boatspeed.follow", GLFW.GLFW_KEY_UNKNOWN);
        ClientTickEvents.END_CLIENT_TICK.register(BoatSpeedMod::tick);
        HudRenderCallback.EVENT.register(BoatSpeedMod::renderHud);
    }

    private static KeyBinding reg(String name, int key) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding(name, InputUtil.Type.KEYSYM, key, "category.boatspeed"));
    }

    // ---------- API dla GUI ----------

    public static int frameCount() { return frames.size(); }

    public static long recordingElapsedMs() {
        return (System.nanoTime() - recordStartNanos) / 1_000_000L;
    }

    public static String fmt(long ms) {
        long m = ms / 60000;
        long s = (ms / 1000) % 60;
        long r = ms % 1000;
        return String.format("%d:%02d.%03d", m, s, r);
    }

    private static AbstractBoatEntity currentBoat(MinecraftClient mc) {
        if (mc.player != null && mc.player.getVehicle() instanceof AbstractBoatEntity b) return b;
        return null;
    }

    public static void toggleRecord() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!recording) {
            if (currentBoat(mc) == null) {
                msg(mc, "Najpierw wsiądź do łódki");
                return;
            }
            frames.clear();
            following = false;
            recording = true;
            recordStartNanos = System.nanoTime();
            msg(mc, "Nagrywanie... jedź trasę");
        } else {
            recording = false;
            msg(mc, "Nagrano " + fmt(frames.size() * 50L));
        }
    }

    public static void toggleFollow() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (following) {
            following = false;
            msg(mc, "Follow wyłączony");
            return;
        }
        if (currentBoat(mc) == null) {
            msg(mc, "Najpierw wsiądź do łódki");
            return;
        }
        if (recording) {
            recording = false;
        }
        if (frames.size() < 10) {
            msg(mc, "Brak nagrania - najpierw Record");
            return;
        }
        followInit = true;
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

    // ---------- HUD: licznik nad hotbarem ----------

    private static void renderHud(DrawContext ctx, RenderTickCounter tc) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;

        String text;
        int color;
        if (recording) {
            text = "REC  " + fmt(recordingElapsedMs());
            color = 0xFFFF5C84;
        } else if (following) {
            text = "FOLLOW  " + fmt(replayIndex * 50L) + " / " + fmt(frames.size() * 50L);
            color = 0xFFD9A6FF;
        } else {
            return;
        }
        int w = mc.textRenderer.getWidth(text);
        int cx = mc.getWindow().getScaledWidth() / 2;
        int y = mc.getWindow().getScaledHeight() - 75;
        ctx.fill(cx - w / 2 - 6, y - 3, cx + w / 2 + 6, y + 11, 0xB0150B26);
        ctx.fill(cx - w / 2 - 6, y + 11, cx + w / 2 + 6, y + 12, 0xFF9D4EDD);
        ctx.drawCenteredTextWithShadow(mc.textRenderer, text, cx, y, color);
    }

    // ---------- logika ----------

    private static void tick(MinecraftClient mc) {
        while (openGui.wasPressed()) mc.setScreen(new BoatSpeedScreen());
        while (toggleSpeed.wasPressed()) {
            speedEnabled = !speedEnabled;
            msg(mc, "Boat Speed: " + (speedEnabled ? "ON" : "OFF"));
        }
        while (toggleRecord.wasPressed()) toggleRecord();
        while (toggleFollow.wasPressed()) toggleFollow();

        if (mc.player == null) return;
        AbstractBoatEntity boat = currentBoat(mc);

        if (boat != lastBoat) {
            release(lastBoat);
            lastBoat = boat;
        }
        if (boat == null) {
            recording = false;
            following = false;
            return;
        }

        boat.noClip = ghostWalls;
        boat.setNoGravity(ghostWalls);

        if (following) {
            follow(mc, boat);
            return;
        }

        Vec3d vel = boat.getVelocity();
        double vy = ghostWalls ? 0.0 : vel.y;
        if (speedEnabled) {
            if (mc.options.forwardKey.isPressed()) {
                double yaw = Math.toRadians(boat.getYaw());
                boat.setVelocity(-Math.sin(yaw) * speed, vy, Math.cos(yaw) * speed);
            } else if (mc.options.backKey.isPressed()) {
                boat.setVelocity(vel.x * 0.5, vy, vel.z * 0.5);
            } else if (ghostWalls) {
                boat.setVelocity(vel.x, 0.0, vel.z);
            }
        } else if (ghostWalls) {
            boat.setVelocity(vel.x, 0.0, vel.z);
        }

        if (recording && frames.size() < MAX_FRAMES) {
            frames.add(new Frame(boat.getX(), boat.getY(), boat.getZ()));
        }
    }

    private static double dist2(Frame f, double x, double y, double z) {
        double dx = f.x() - x, dy = f.y() - y, dz = f.z() - z;
        return dx * dx + dy * dy + dz * dz;
    }

    /** Łódka jedzie sama po nagranej trasie zwykłą fizyką (bez teleportów). */
    private static void follow(MinecraftClient mc, AbstractBoatEntity boat) {
        int n = frames.size();
        if (n < 10) {
            following = false;
            return;
        }
        double bx = boat.getX(), by = boat.getY(), bz = boat.getZ();
        int best = replayIndex;
        double bestD = Double.MAX_VALUE;

        if (followInit) {
            for (int i = 0; i < n; i++) {
                double d = dist2(frames.get(i), bx, by, bz);
                if (d < bestD) { bestD = d; best = i; }
            }
            followInit = false;
            if (bestD > MAX_DISTANCE * MAX_DISTANCE) {
                following = false;
                msg(mc, "Jesteś za daleko od nagranej trasy");
                return;
            }
        } else {
            for (int k = -2; k <= WINDOW; k++) {
                int i = Math.floorMod(replayIndex + k, n);
                double d = dist2(frames.get(i), bx, by, bz);
                if (d < bestD) { bestD = d; best = i; }
            }
        }
        replayIndex = best;

        Frame t = frames.get((best + LOOKAHEAD) % n);
        double vx = (t.x() - bx) / LOOKAHEAD;
        double vz = (t.z() - bz) / LOOKAHEAD;
        double h = Math.hypot(vx, vz);
        if (h > MAX_SPEED) {
            vx = vx / h * MAX_SPEED;
            vz = vz / h * MAX_SPEED;
            h = MAX_SPEED;
        }
        double vy = ghostWalls ? (t.y() - by) / LOOKAHEAD : boat.getVelocity().y;
        boat.setVelocity(vx, vy, vz);

        if (h > 0.05) {
            float want = (float) Math.toDegrees(Math.atan2(-vx, vz));
            float d = MathHelper.clamp(MathHelper.wrapDegrees(want - boat.getYaw()), -15f, 15f);
            boat.setYaw(boat.getYaw() + d);
        }
        boat.setInputs(false, false, false, false);
    }
}
