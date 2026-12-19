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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class BoatSpeedMod implements ClientModInitializer {
    public static final double MIN_SPEED = 0.1, MAX_SPEED = 4.0;
    private static final int MAX_FRAMES = 72000;      // ~1h nagrania
    private static final double MAX_DISTANCE = 40.0;  // max odległość od trasy na starcie Follow
    private static final double LOOP_GAP = 25.0;      // max przerwa koniec->start, żeby jechać w pętli

    // ustawienia (GUI)
    public static boolean speedEnabled = false;
    public static boolean ghostWalls = false;
    public static boolean showTrail = true;
    public static boolean recording = false;
    public static boolean following = false;
    public static double speed = 1.0; // bloki na tick (1.0 = 20 bloków/s)
    public static int lapTarget = 3;  // ile okrążeń robi Follow (0 = bez końca)

    record Frame(double x, double y, double z, float yaw) {}

    static final List<Frame> frames = new ArrayList<>();
    private static int prog = 0;          // nieprzycięty indeks klatki (rośnie z każdym okrążeniem)
    private static int wraps = 0;         // ile okrążeń już skończone
    private static boolean followInit = false;
    private static boolean loopTrack = false;
    private static long recordStartNanos = 0;

    // Follow: model łódki i diagnostyka
    private static double decay = 0.98;   // ile prędkości zostaje po ticku (lód ~0.98), mierzone w locie
    private static boolean hasLast = false;
    private static double lastX, lastZ, lastCx, lastCz;
    private static double dbgDev = 0, dbgSpeed = 0;
    private static int lostTicks = 0;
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
        prog = 0;
        hasLast = false;
        lostTicks = 0;
        decay = 0.98;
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
            int n = Math.max(1, frames.size());
            int lap = lapTarget > 0 ? Math.min(wraps + 1, lapTarget) : wraps + 1;
            String laps = lapTarget > 0 ? lap + "/" + lapTarget : lap + "/∞";
            text = "Okrążenie " + laps + "   "
                    + fmt(Math.floorMod(prog, n) * 50L) + " / " + fmt(n * 50L);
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
        if (following) {
            String dbg = String.format("odch %.2f | v %.2f", dbgDev, dbgSpeed);
            ctx.drawCenteredTextWithShadow(mc.textRenderer, dbg, cx, y - 14, 0xFFB0A0D0);
        }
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
                double[] sv = slide(mc, boat, -Math.sin(yaw) * speed * 0.98, Math.cos(yaw) * speed * 0.98);
                boat.setVelocity(sv[0] / 0.98, vy, sv[1] / 0.98);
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

    // ---------- ściany: nigdy nie wpychamy łódki w ścianę (to powodowało buga/trzęsienie) ----------

    private static boolean sweepFree(MinecraftClient mc, AbstractBoatEntity boat, Box box, double dx, double dz) {
        return mc.world.isSpaceEmpty(boat, box.stretch(dx, 0, dz));
    }

    /** Zwraca przesunięcie (dx,dz), które nie wchodzi w ścianę: ślizg wzdłuż ściany albo dojazd do niej. */
    private static double[] slide(MinecraftClient mc, AbstractBoatEntity boat, double dx, double dz) {
        if (ghostWalls || mc.world == null) return new double[]{dx, dz};
        Box box = boat.getBoundingBox().offset(0, 0.03, 0); // lekko nad podłożem, żeby lód nie liczył się jako ściana
        if (sweepFree(mc, boat, box, dx, dz)) return new double[]{dx, dz};
        if (dx != 0 && sweepFree(mc, boat, box, dx, 0)) return new double[]{dx, 0};
        if (dz != 0 && sweepFree(mc, boat, box, 0, dz)) return new double[]{0, dz};
        for (double f : new double[]{0.75, 0.5, 0.25, 0.1}) {
            if (sweepFree(mc, boat, box, dx * f, dz * f)) return new double[]{dx * f, dz * f};
        }
        return new double[]{0, 0};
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

    private static Frame frameAt(int k, int n) {
        if (loopTrack) return frames.get(Math.floorMod(k, n));
        return frames.get(Math.max(0, Math.min(n - 1, k)));
    }

    /**
     * Jazda 1:1 po nagranej linii. Co tick:
     * 1) znajdujemy najbliższą nagraną klatkę (blisko poprzedniej - to jest "gdzie jestem na trasie"),
     * 2) ustawiamy prędkość tak, żeby po tym ticku łódka wylądowała DOKŁADNIE w następnej klatce
     *    (uwzględniamy tarcie lodu, które mierzymy na bieżąco).
     * Dzięki temu łódka jedzie dokładnie po fioletowej linii, w tym samym tempie co nagranie,
     * a każde zboczenie (poślizg, lag) jest korygowane od razu, więc nie ścina zakrętów.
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
            Frame f0 = frames.get(0), fl = frames.get(n - 1);
            loopTrack = Math.hypot(f0.x() - fl.x(), f0.z() - fl.z()) <= LOOP_GAP;
            prog = best;
            wraps = 0;
            lostTicks = 0;
            decay = 0.98;
            hasLast = false;
            String laps = lapTarget > 0 ? String.valueOf(lapTarget) : "bez końca";
            msg(mc, loopTrack ? "Follow: okrążenia " + laps
                    : "Follow: jedno przejechanie trasy (start i koniec są daleko od siebie)");
        }

        // kalibracja tarcia: ile z zadanej prędkości faktycznie przejechaliśmy
        if (hasLast) {
            double cm = lastCx * lastCx + lastCz * lastCz;
            if (cm > 0.04) {
                double r = ((bx - lastX) * lastCx + (bz - lastZ) * lastCz) / cm;
                if (r > 0.4 && r < 1.05) decay += 0.3 * (r - decay);
            }
        }

        // gdzie jesteśmy na trasie? (najbliższa klatka w oknie wokół poprzedniej; przy remisie - późniejsza)
        int lo = prog - 8, hi = prog + 40;
        if (!loopTrack) {
            lo = Math.max(0, lo);
            hi = Math.min(n - 1, hi);
        }
        int near = Math.max(lo, Math.min(hi, prog));
        double nd = Double.MAX_VALUE;
        for (int k = lo; k <= hi; k++) {
            double d = dist2(frameAt(k, n), bx, by, bz);
            if (d <= nd) { nd = d; near = k; }
        }
        prog = near;

        if (loopTrack) {
            wraps = Math.max(0, Math.floorDiv(prog, n));
            if (lapTarget > 0 && wraps >= lapTarget) {
                finishFollow(mc, boat, "Ukończono " + lapTarget + "/" + lapTarget + " okrążeń");
                return;
            }
        } else if (prog >= n - 2) {
            finishFollow(mc, boat, "Koniec trasy");
            return;
        }

        Frame cur = frameAt(prog, n);
        Frame nx = frameAt(prog + 1, n);

        dbgDev = Math.hypot(bx - cur.x(), bz - cur.z());
        if (dbgDev > 10.0) {
            if (++lostTicks > 40) {
                finishFollow(mc, boat, "Zgubiłem trasę - Follow wyłączony");
                return;
            }
        } else {
            lostTicks = 0;
        }

        double rs = Math.hypot(nx.x() - cur.x(), nx.z() - cur.z()); // nagrana prędkość (bloki/tick)
        double dx = nx.x() - bx;
        double dz = nx.z() - bz;
        double h = Math.hypot(dx, dz);
        double allowed = Math.min(Math.max(rs * 2.0, 0.6), 6.0);
        if (h > allowed) {
            dx = dx / h * allowed;
            dz = dz / h * allowed;
        }
        dbgSpeed = Math.hypot(dx, dz);

        double[] sv = slide(mc, boat, dx, dz);
        dx = sv[0];
        dz = sv[1];
        double vx = dx / decay;
        double vz = dz / decay;
        double vy = ghostWalls ? (nx.y() - by) : boat.getVelocity().y;

        lastX = bx; lastZ = bz; lastCx = vx; lastCz = vz;
        hasLast = true;
        boat.setVelocity(vx, vy, vz);
        boat.setYaw(nx.yaw());
        boat.setInputs(false, false, false, false);
    }
}
