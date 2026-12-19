package pl.boatspeed;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class BoatSpeedMod implements ClientModInitializer {
    public static final double MIN_SPEED = 0.1, MAX_SPEED = 4.0;
    private static final int MAX_FRAMES = 72000;      // ~1h nagrania
    private static final double HOLD_DIST = 3.0;      // dalej niż to od celu = czekamy na łódkę
    private static final double MAX_DISTANCE = 40.0;  // max odległość od trasy na starcie Follow
    private static final double LOOP_GAP = 25.0;      // max przerwa koniec->start, żeby jechać w pętli

    // ustawienia (GUI)
    public static boolean speedEnabled = false;
    public static boolean ghostWalls = false;
    public static boolean showTrail = true;
    public static boolean recording = false;
    public static boolean following = false;
    public static double speed = 1.0; // bloki na tick (1.0 = 20 bloków/s)
    public static int lapTarget = 3;  // ile okrążeń robi Follow

    record Frame(double x, double y, double z, float yaw) {}

    static final List<Frame> frames = new ArrayList<>();
    private static int replayIndex = 0;
    private static int wraps = 0;
    private static boolean followInit = false;
    private static boolean loopTrack = false;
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
        WorldRenderEvents.AFTER_TRANSLUCENT.register(TrailRenderer::render);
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
        wraps = 0;
        following = true;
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
            int lap = Math.min(wraps + 1, lapTarget);
            text = "Okrążenie " + lap + "/" + lapTarget + "   "
                    + fmt(replayIndex * 50L) + " / " + fmt(frames.size() * 50L);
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
            frames.add(new Frame(boat.getX(), boat.getY(), boat.getZ(), boat.getYaw()));
        }
    }

    private static double dist2(Frame f, double x, double y, double z) {
        double dx = f.x() - x, dy = f.y() - y, dz = f.z() - z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static void finishFollow(MinecraftClient mc, AbstractBoatEntity boat, String message) {
        following = false;
        boat.setInputs(false, false, false, false);
        msg(mc, message);
    }

    /**
     * Jazda 1:1: co tick łódka celuje w kolejną nagraną klatkę (pozycja + kierunek),
     * więc jedzie dokładnie tą samą drogą i w tym samym tempie, co nagranie.
     */
    private static void follow(MinecraftClient mc, AbstractBoatEntity boat) {
        int n = frames.size();
        if (n < 10) {
            following = false;
            return;
        }
        double bx = boat.getX(), by = boat.getY(), bz = boat.getZ();

        if (followInit) {
            int best = 0;
            double bestD = Double.MAX_VALUE;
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
            replayIndex = best;
            wraps = 0;
            Frame f0 = frames.get(0), fl = frames.get(n - 1);
            loopTrack = Math.hypot(f0.x() - fl.x(), f0.z() - fl.z()) <= LOOP_GAP;
            msg(mc, loopTrack ? "Follow: " + lapTarget + " okrążenia" : "Follow: jedno przejechanie trasy (start i koniec są daleko od siebie)");
        }

        // dojechaliśmy do bieżącego celu -> następna klatka
        if (dist2(frames.get(replayIndex), bx, by, bz) < HOLD_DIST * HOLD_DIST) {
            int next = replayIndex + 1;
            if (next >= n) {
                wraps++;
                if (!loopTrack) {
                    finishFollow(mc, boat, "Koniec trasy");
                    return;
                }
                if (wraps >= lapTarget) {
                    finishFollow(mc, boat, "Ukończono " + lapTarget + "/" + lapTarget + " okrążeń");
                    return;
                }
                next = 0;
            }
            replayIndex = next;
        }

        Frame t = frames.get(replayIndex);
        Frame pv = frames.get(Math.floorMod(replayIndex - 1, n));
        double rs = Math.hypot(t.x() - pv.x(), t.z() - pv.z()); // nagrana prędkość

        double vx = t.x() - bx;
        double vz = t.z() - bz;
        double h = Math.hypot(vx, vz);
        double cap = Math.min(Math.max(rs * 1.5, 0.3), MAX_SPEED);
        if (h > cap) {
            vx = vx / h * cap;
            vz = vz / h * cap;
        }
        double vy = ghostWalls ? (t.y() - by) : boat.getVelocity().y;
        boat.setVelocity(vx, vy, vz);
        boat.setYaw(t.yaw());
        boat.setInputs(false, false, false, false);
    }
}
