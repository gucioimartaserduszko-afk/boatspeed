package pl.boatspeed;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * AUTO: bez nagrywania. Co tick skanujemy bloki przed łódką (wachlarz promieni), wyznaczamy środek drogi
 * (omijamy ściany, centrujemy między nimi), jedziemy po tej trasie i rysujemy ją jako cienką linię.
 * Kierunki liczymy jako kąt a w płaszczyźnie XZ: wektor = (cos a, sin a).
 */
public class AutoPilot {
    public static boolean active = false;
    public static double curSpeed = 0;
    public static double maxTurnDeg = 14;   // jak szybko wolno skręcać (°/tick) - suwak w menu
    public static double cornerSlow = 0.7;  // jak mocno zwalniać w zakrętach (0-1) - suwak w menu
    /** Wyznaczona trasa przed łódką (do rysowania linii). */
    public static final List<BoatSpeedMod.Frame> path = new ArrayList<>();

    private static final int STEPS = 24;       // ile odcinków trasy przed łódką
    private static final double STEP = 2.0;    // długość odcinka (bloki)
    private static final double MAXR = 24.0;   // zasięg promieni
    private static final double RAY_STEP = 0.75;

    private static double heading = 0;
    private static double lastX, lastZ;
    private static int stuck = 0, noRoad = 0;

    public static void toggle() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (active) {
            stop(mc, "AUTO wyłączony");
            return;
        }
        AbstractBoatEntity boat = null;
        if (mc.player != null && mc.player.getVehicle() instanceof AbstractBoatEntity b) boat = b;
        if (boat == null) {
            say(mc, "Najpierw wsiądź do łódki");
            return;
        }
        if (BoatSpeedMod.recording) BoatSpeedMod.toggleRecord();
        BoatSpeedMod.following = false;
        Vec3d v = boat.getVelocity();
        double hs = Math.hypot(v.x, v.z);
        heading = hs > 0.15 ? Math.atan2(v.z, v.x) : Math.toRadians(boat.getYaw()) + Math.PI / 2;
        curSpeed = hs;
        lastX = boat.getX();
        lastZ = boat.getZ();
        stuck = 0;
        noRoad = 0;
        path.clear();
        active = true;
        say(mc, "AUTO włączony (S = hamulec i wyłączenie)");
    }

    public static void stop(MinecraftClient mc, String message) {
        active = false;
        path.clear();
        curSpeed = 0;
        if (message != null) say(mc, message);
    }

    private static void say(MinecraftClient mc, String s) {
        BoatSpeedMod.msg(mc, s);
    }

    // ---------- czytanie świata ----------

    private static boolean solid(ClientWorld w, double x, double y, double z) {
        BlockPos p = BlockPos.ofFloored(x, y, z);
        BlockState st = w.getBlockState(p);
        return !st.getCollisionShape(w, p).isEmpty();
    }

    private static boolean floor(ClientWorld w, double x, double y, double z) {
        BlockPos p = BlockPos.ofFloored(x, y, z);
        BlockState st = w.getBlockState(p);
        return !st.getCollisionShape(w, p).isEmpty() || !st.getFluidState().isEmpty();
    }

    /** Czy łódka (stojąca na wysokości y) może być w punkcie (x,z): brak ściany i jest podłoże. */
    private static boolean free(ClientWorld w, double x, double y, double z) {
        if (solid(w, x, y + 0.3, z) || solid(w, x, y + 0.9, z)) return false;
        return floor(w, x, y - 0.4, z) || floor(w, x, y - 1.4, z);
    }

    private static double ray(ClientWorld w, double x, double y, double z, double ang, double max) {
        double dx = Math.cos(ang), dz = Math.sin(ang);
        for (double d = RAY_STEP; d <= max; d += RAY_STEP) {
            if (!free(w, x + dx * d, y, z + dz * d)) return d - RAY_STEP;
        }
        return max;
    }

    private static double wrap(double a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ---------- wyznaczanie trasy ----------

    private static void plan(ClientWorld w, double bx, double by, double bz, double a0) {
        path.clear();
        path.add(new BoatSpeedMod.Frame(bx, by, bz, 0f));
        double x = bx, z = bz, a = a0;
        double fan = Math.toRadians(10);
        for (int s = 0; s < STEPS; s++) {
            double bestScore = -1e9, bestAng = a;
            for (int k = -4; k <= 4; k++) {
                double ang = a + k * fan;
                double clear = ray(w, x, by, z, ang, MAXR);
                double score = clear - Math.abs(k) * 0.8;
                if (score > bestScore) {
                    bestScore = score;
                    bestAng = ang;
                }
            }
            a = a + 0.6 * (bestAng - a);

            // centrowanie między ścianami (lewo = a + 90°, prawo = a - 90°)
            double dl = ray(w, x, by, z, a + Math.PI / 2, 6.0);
            double dr = ray(w, x, by, z, a - Math.PI / 2, 6.0);
            double off = 0;
            if (dl < 6.0 || dr < 6.0) off = clamp((dl - dr) * 0.5, -1.0, 1.0) * 0.6;

            x += Math.cos(a) * STEP + Math.cos(a + Math.PI / 2) * off;
            z += Math.sin(a) * STEP + Math.sin(a + Math.PI / 2) * off;
            if (!free(w, x, by, z)) break;
            path.add(new BoatSpeedMod.Frame(x, by, z, 0f));
        }
    }

    // ---------- jazda ----------

    public static void tick(MinecraftClient mc, AbstractBoatEntity boat) {
        if (mc.options.backKey.isPressed()) {
            stop(mc, "AUTO wyłączony (hamulec)");
            return;
        }
        ClientWorld w = mc.world;
        if (w == null) return;
        double bx = boat.getX(), by = boat.getY(), bz = boat.getZ();

        plan(w, bx, by, bz, heading);
        int n = path.size();
        double target = BoatSpeedMod.speed;
        double ang = heading;

        if (n >= 2) {
            noRoad = 0;
            double look = clamp(curSpeed * 4.0 + 3.0, 3.0, 10.0);
            int idx = (int) clamp(Math.round(look / STEP), 1, n - 1);
            BoatSpeedMod.Frame t = path.get(idx);
            ang = Math.atan2(t.z() - bz, t.x() - bx);

            // im ostrzejszy zakręt przed nami, tym wolniej
            double curv = Math.abs(wrap(ang - heading));
            int far = Math.min(n - 1, idx * 2);
            if (far > idx) {
                BoatSpeedMod.Frame a1 = path.get(idx), a2 = path.get(far);
                curv = Math.max(curv, Math.abs(wrap(Math.atan2(a2.z() - a1.z(), a2.x() - a1.x()) - heading)));
            }
            target *= clamp(1.0 - curv / (Math.PI / 2) * cornerSlow, 0.3, 1.0);
            if (n < 5) target *= 0.5; // ściana blisko przed nami
        } else {
            target = 0;
            if (++noRoad > 40) {
                stop(mc, "AUTO: brak drogi przed łódką");
                return;
            }
        }

        double maxTurn = Math.toRadians(maxTurnDeg);
        heading += clamp(wrap(ang - heading), -maxTurn, maxTurn);
        curSpeed = Math.max(0, curSpeed + clamp(target - curSpeed, -0.25, 0.08));

        double vx = Math.cos(heading) * curSpeed;
        double vz = Math.sin(heading) * curSpeed;
        double vy = BoatSpeedMod.ghostWalls ? 0.0 : boat.getVelocity().y;
        boat.setVelocity(vx, vy, vz);
        boat.setYaw((float) Math.toDegrees(heading - Math.PI / 2));
        boat.setInputs(false, false, false, false);

        double moved = Math.hypot(bx - lastX, bz - lastZ);
        lastX = bx;
        lastZ = bz;
        if (curSpeed > 0.3 && moved < 0.05) {
            if (++stuck > 30) {
                stop(mc, "AUTO: łódka utknęła");
            }
        } else {
            stuck = 0;
        }
    }
}
