package pl.boatspeed;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * AUTO (legit): czytamy bloki wokół łódki, wyznaczamy środek drogi i JEDZIEMY NACISKAJĄC PRAWDZIWE KLAWISZE
 * (W/A/D/S) jak gracz. Prędkość i skręt wynikają z normalnej fizyki łódki, więc serwer nie widzi nielegalnych ruchów
 * (wcześniej ustawiana na sztywno prędkość była cofana na wodzie i szkle, gdzie łódka naturalnie jedzie wolniej).
 * Kierunki w płaszczyźnie XZ: kąt a, wektor = (cos a, sin a); yaw łódki = a - 90°.
 */
public class AutoPilot {
    public static boolean active = false;
    public static double curSpeed = 0;
    public static double maxTurnDeg = 14;   // (zachowane w zapisie ustawień; sterowanie idzie klawiszami)
    public static double cornerSlow = 0.45; // jak mocno zwalniać w zakrętach (0-1)
    public static double maxSpeed = 4.0;    // limit prędkości w b/tick (0-4); 4 = tyle, ile pozwala fizyka łódki
    public static int bumps = 0;            // ile razy uderzyliśmy w ścianę
    public static boolean autoPowerup = true; // sam używa zebranego power-upu (Shift), gdy coś masz
    private static int powerupCd = 0;
    public static double wallMargin = 0.85; // odstęp od ściany (bloki)
    public static double steerDead = 3.0;   // martwa strefa skrętu (stopnie) - większa = spokojniej
    public static boolean ignoreFloor = true; // nie sprawdzaj podłoża (woda/szkło/lód - liczą się tylko ściany)
    public static int grace = 0;            // wstrzymaj wykrywanie "utknięcia" (odliczanie przed startem)
    public static int launch = 0;           // ticki "jedź prosto" tuż po wejściu do łódki
    /** Wyznaczona trasa przed łódką (do rysowania linii). */
    public static final List<BoatSpeedMod.Frame> path = new ArrayList<>();

    private static final int STEPS = 24;
    private static final double STEP = 2.0;
    private static final double MAXR = 24.0;
    private static final double RAY_STEP = 0.5;

    private static final int R = 32, N = 2 * R + 1;
    private static final byte[] grid = new byte[N * N];
    private static ClientWorld world;
    private static int gx0, gz0, gy;
    private static int gcx, gcz, gAge = 999, gLastY = Integer.MIN_VALUE;
    private static double gby;

    private static double heading = 0, lastForwardHeading = 0;
    private static boolean hasForwardHeading = false;
    private static float lastYaw = 0;
    private static boolean ourBack = false, keysHeld = false;
    private static int rivalDisagree = 0;
    private static boolean lastHit = false;
    private static int stuck = 0, noRoad = 0, reverse = 0, recoveries = 0, calm = 0, logCool = 0;

    private static void note(String s) {
        if (logCool == 0) {
            BoatSpeedMod.log("AUTO: " + s);
            logCool = 20;
        }
    }

    // ---------- start / stop ----------

    public static void toggle() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (active) {
            stop(mc, "AUTO wyłączony");
            return;
        }
        begin(mc, true);
    }

    public static boolean begin(MinecraftClient mc, boolean announce) {
        if (!License.require(mc)) return false;
        AbstractBoatEntity boat = null;
        if (mc.player != null && mc.player.getVehicle() instanceof AbstractBoatEntity b) boat = b;
        if (boat == null) {
            if (announce) BoatSpeedMod.msg(mc, "Najpierw wsiądź do łódki");
            return false;
        }
        if (BoatSpeedMod.recording) BoatSpeedMod.toggleRecord();
        BoatSpeedMod.following = false;
        lastYaw = boat.getYaw();
        bumps = 0;
        rivalDisagree = 0;
        lastHit = false;
        lastForwardHeading = Math.toRadians(boat.getYaw()) + Math.PI / 2;
        hasForwardHeading = true;
        stuck = 0;
        noRoad = 0;
        reverse = 0;
        recoveries = 0;
        calm = 0;
        path.clear();
        active = true;
        if (announce) BoatSpeedMod.msg(mc, "AUTO włączony (S = hamulec i wyłączenie)");
        return true;
    }

    public static void stop(MinecraftClient mc, String message) {
        active = false;
        path.clear();
        curSpeed = 0;
        releaseKeys(mc);
        if (message != null) BoatSpeedMod.msg(mc, message);
    }

    private static void apply(MinecraftClient mc, boolean f, boolean b, boolean l, boolean r) {
        mc.options.forwardKey.setPressed(f);
        mc.options.backKey.setPressed(b);
        mc.options.leftKey.setPressed(l);
        mc.options.rightKey.setPressed(r);
        ourBack = b;
        keysHeld = true;
    }

    private static void releaseKeys(MinecraftClient mc) {
        if (!keysHeld) return;
        mc.options.forwardKey.setPressed(false);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        ourBack = false;
        keysHeld = false;
    }

    // ---------- czytanie świata (siatka) ----------

    /** Siatka jest używana ponownie przez kilka ticków; przebudowa gdy łódka odjedzie. Poziom stabilny (bez skakania na wodzie). */
    private static void beginGrid(ClientWorld w, double bx, double by, double bz) {
        int ix = (int) Math.floor(bx), iz = (int) Math.floor(bz);
        int yy = (int) Math.floor(by + 0.5);
        gby = by;
        if (world != w || Math.abs(ix - gcx) > 8 || Math.abs(iz - gcz) > 8 || yy != gLastY || ++gAge > 40) {
            world = w;
            gcx = ix;
            gcz = iz;
            gx0 = ix - R;
            gz0 = iz - R;
            gy = yy;
            gLastY = yy;
            gAge = 0;
            Arrays.fill(grid, (byte) 0);
        }
    }

    private static boolean computeBlocked(int ix, int iz) {
        BlockPos p = new BlockPos(ix, gy, iz);
        BlockState st = world.getBlockState(p);
        VoxelShape sh = st.getCollisionShape(world, p);
        if (!sh.isEmpty()) {
            double top = gy + sh.getMax(Direction.Axis.Y);
            if (top > gby + 0.06) return true; // ściana
        }
        if (ignoreFloor) return false;
        BlockPos f1 = new BlockPos(ix, gy - 1, iz);
        BlockState s1 = world.getBlockState(f1);
        if (!s1.getCollisionShape(world, f1).isEmpty() || !s1.getFluidState().isEmpty()) return false;
        BlockPos f2 = new BlockPos(ix, gy - 2, iz);
        BlockState s2 = world.getBlockState(f2);
        return s2.getCollisionShape(world, f2).isEmpty() && s2.getFluidState().isEmpty();
    }

    private static boolean cellBlocked(int ix, int iz) {
        int ci = ix - gx0, cj = iz - gz0;
        if (ci < 0 || cj < 0 || ci >= N || cj >= N) return true;
        int idx = ci * N + cj;
        byte g = grid[idx];
        if (g == 0) {
            g = computeBlocked(ix, iz) ? (byte) 2 : (byte) 1;
            grid[idx] = g;
        }
        return g == 2;
    }

    private static boolean pointFree(double x, double z, double m) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        if (cellBlocked(ix, iz)) return false;
        double fx = x - ix, fz = z - iz;
        boolean l = fx < m, r = 1 - fx < m, d = fz < m, u = 1 - fz < m;
        if (l && cellBlocked(ix - 1, iz)) return false;
        if (r && cellBlocked(ix + 1, iz)) return false;
        if (d && cellBlocked(ix, iz - 1)) return false;
        if (u && cellBlocked(ix, iz + 1)) return false;
        if (l && d && cellBlocked(ix - 1, iz - 1)) return false;
        if (r && d && cellBlocked(ix + 1, iz - 1)) return false;
        if (l && u && cellBlocked(ix - 1, iz + 1)) return false;
        if (r && u && cellBlocked(ix + 1, iz + 1)) return false;
        return true;
    }

    private static double ray(double x, double z, double ang, double max, double m) {
        double dx = Math.cos(ang), dz = Math.sin(ang);
        for (double d = RAY_STEP; d <= max; d += RAY_STEP) {
            if (!pointFree(x + dx * d, z + dz * d, m)) return d - RAY_STEP;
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

    private static void plan(double bx, double by, double bz, double a0, double m) {
        path.clear();
        path.add(new BoatSpeedMod.Frame(bx, by, bz, 0f));
        double x = bx, z = bz, a = a0;
        double fan = Math.toRadians(6);
        for (int s = 0; s < STEPS; s++) {
            double bestScore = -1e9, bestAng = a;
            for (int k = -5; k <= 5; k++) {
                double ang = a + k * fan;
                double clear = ray(x, z, ang, MAXR, m);
                double sideL = ray(x, z, ang + Math.PI / 2, 3.5, m * 0.72);
                double sideR = ray(x, z, ang - Math.PI / 2, 3.5, m * 0.72);
                double centered = Math.min(sideL, sideR);
                double score = clear + centered * 0.35 - Math.abs(k) * 0.95;
                if (score > bestScore) {
                    bestScore = score;
                    bestAng = ang;
                }
            }
            a = a + 0.6 * (bestAng - a);

            double dl = ray(x, z, a + Math.PI / 2, 6.0, m);
            double dr = ray(x, z, a - Math.PI / 2, 6.0, m);
            double off = 0;
            if (dl < 6.0 || dr < 6.0) off = clamp((dl - dr) * 0.5, -1.0, 1.0) * 0.6;

            double nx = x + Math.cos(a) * STEP + Math.cos(a + Math.PI / 2) * off;
            double nz = z + Math.sin(a) * STEP + Math.sin(a + Math.PI / 2) * off;
            if (!pointFree(nx, nz, m)) break;
            x = nx;
            z = nz;
            path.add(new BoatSpeedMod.Frame(x, by, z, 0f));
        }
    }

    private static double bestOpenDirection(double bx, double bz, double m) {
        double best = -1, bestAng = heading;
        for (int i = 0; i < 24; i++) {
            double ang = i * (Math.PI * 2 / 24);
            double clear = ray(bx, bz, ang, 12.0, m);
            double score = clear - Math.abs(wrap(ang - heading)) * 0.8;
            if (score > best) {
                best = score;
                bestAng = ang;
            }
        }
        return bestAng;
    }

    // ---------- jazda (klawiszami) ----------

    public static void tick(MinecraftClient mc, AbstractBoatEntity boat) {
        if (!ourBack && mc.options.backKey.isPressed()) {
            stop(mc, "AUTO wyłączony (hamulec)");
            return;
        }
        ClientWorld w = mc.world;
        if (w == null) return;
        if (logCool > 0) logCool--;
        if (grace > 0) grace--;

        double bx = boat.getX(), by = boat.getY(), bz = boat.getZ();
        beginGrid(w, bx, by, bz);
        Vec3d vel = boat.getVelocity();
        double v = Math.hypot(vel.x, vel.z);
        curSpeed = v;

        float yaw = boat.getYaw();
        double boatHeading = Math.toRadians(yaw) + Math.PI / 2.0;
        if (!hasForwardHeading) {
            lastForwardHeading = boatHeading;
            hasForwardHeading = true;
        }

        // Utrzymuj kierunek jazdy do przodu, nawet gdy serwer chwilowo obróci yaw po kolizji.
        if (v > 0.10) {
            double velocityHeading = Math.atan2(vel.z, vel.x);
            if (Math.abs(wrap(velocityHeading - boatHeading)) < Math.toRadians(75)
                    && Math.abs(wrap(velocityHeading - lastForwardHeading)) < Math.toRadians(100)) {
                lastForwardHeading += clamp(wrap(velocityHeading - lastForwardHeading),
                        -Math.toRadians(4), Math.toRadians(4));
            }
        }
        double yawJump = Math.abs(wrap(boatHeading - lastForwardHeading));
        boolean wrongWay = yawJump > Math.toRadians(100);
        heading = (wrongWay || (v < 0.08 && yawJump > Math.toRadians(48)))
                ? lastForwardHeading : boatHeading;

        double planHeading = heading;
        if (v > 0.35) {
            double vh = Math.atan2(vel.z, vel.x);
            if (Math.abs(wrap(vh - heading)) < Math.toRadians(70)) planHeading = vh;
        }

        // Duży margines bezpieczeństwa rośnie wraz z prędkością i po wykrytym uderzeniu.
        double bumpPad = Math.min(0.6, bumps * 0.06);
        double margin = clamp(wallMargin + 0.30 + v * 0.55 + bumpPad, 1.2, 3.0);
        plan(bx, by, bz, planHeading, margin);
        if (path.size() < 4) plan(bx, by, bz, planHeading, margin * 0.6);
        if (path.size() < 4) plan(bx, by, bz, planHeading, margin * 0.45);

        int n = path.size();
        double target = Math.min(BoatSpeedMod.speed, maxSpeed);
        double desired = heading;
        double ahead = ray(bx, bz, planHeading, MAXR, margin);

        if (n >= 3) {
            noRoad = 0;
            double look = clamp(v * 6.0 + 3.0, 4.0, 16.0);
            int idx = (int) clamp(Math.round(look / STEP), 1, n - 1);
            BoatSpeedMod.Frame t = path.get(idx);
            desired = Math.atan2(t.z() - bz, t.x() - bx);

            double curvature = Math.abs(wrap(desired - heading));
            int far = Math.min(n - 1, idx * 2);
            if (far > idx) {
                BoatSpeedMod.Frame p1 = path.get(idx), p2 = path.get(far);
                curvature = Math.max(curvature, Math.abs(wrap(
                        Math.atan2(p2.z() - p1.z(), p2.x() - p1.x()) - heading)));
            }
            target *= clamp(1.0 - curvature / (Math.PI / 2.0) * cornerSlow, 0.55, 1.0);

            // Ograniczenie prędkości przed zakrętem z wyprzedzeniem.
            double distAlong = 0.0;
            for (int i = 1; i + 2 < n; i++) {
                BoatSpeedMod.Frame p0 = path.get(i - 1), p1 = path.get(i);
                BoatSpeedMod.Frame p2 = path.get(i + 1), p3 = path.get(i + 2);
                distAlong += Math.hypot(p1.x() - p0.x(), p1.z() - p0.z());
                double a1 = Math.atan2(p1.z() - p0.z(), p1.x() - p0.x());
                double a2 = Math.atan2(p3.z() - p2.z(), p3.x() - p2.x());
                double turn = Math.abs(wrap(a2 - a1));
                if (turn > 0.05) {
                    double radius = (3.0 * STEP) / turn;
                    double curveLimit = Math.max(0.35, Math.sqrt((0.045 - 0.032 * cornerSlow) * radius));
                    target = Math.min(target, curveLimit * Math.exp(0.02 * distAlong));
                }
            }
            if (ahead < 9.0) target = Math.min(target, 0.26 * Math.exp(0.028 * ahead) + 0.04);
        } else {
            target = Math.min(target, 0.35);
            if (grace == 0 && ++noRoad > 40) {
                note("ciasny odcinek, wybieram wolny kierunek bez cofania");
                desired = bestOpenDirection(bx, bz, margin * 0.75);
                target = Math.min(target, 0.25);
                noRoad = 0;
            }
        }

        // Przy bardzo bliskiej przeszkodzie najpierw skręć w stronę wolnej przestrzeni.
        if (ahead < 3.6 && n < 4) {
            desired = bestOpenDirection(bx, bz, margin * 0.75);
            target = Math.min(target, 0.20);
        }

        // Skręt ograniczony na tick, aby uniknąć szarpania i nagłych zmian kierunku.
        double maxTurn = Math.toRadians(maxTurnDeg);
        heading += clamp(wrap(desired - heading), -maxTurn, maxTurn);
        double yawOut = Math.toDegrees(heading - Math.PI / 2.0);
        boat.setYaw((float) yawOut);

        // Bez cofania: ustawiamy wektor wyłącznie w kierunku jazdy do przodu.
        // Zachowujemy prędkość pionową, żeby nie psuć fizyki wody/terenu.
        double vx = Math.cos(heading) * target;
        double vz = Math.sin(heading) * target;
        double vy = BoatSpeedMod.ghostWalls ? 0.0 : vel.y;
        boat.setVelocity(vx, vy, vz);
        curSpeed = target;

        if (boat.horizontalCollision) {
            if (!lastHit) {
                bumps++;
                note("wykryto kontakt ze ścianą (" + bumps + "), koryguję tor");
                lastForwardHeading = heading;
            }
            lastHit = true;
        } else {
            lastHit = false;
        }
        releaseKeys(mc);
    }
}
