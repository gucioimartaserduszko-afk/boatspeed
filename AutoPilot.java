package pl.boatspeed;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * AUTO: bez nagrywania. Co tick czytamy bloki wokół łódki (siatka z marginesem na szerokość łódki),
 * wyznaczamy środek drogi, jedziemy po nim i rysujemy trasę jako cienką linię.
 * Kierunki liczymy jako kąt a w płaszczyźnie XZ: wektor = (cos a, sin a).
 */
public class AutoPilot {
    public static boolean active = false;
    public static double curSpeed = 0;
    public static double maxTurnDeg = 14;   // jak szybko wolno skręcać (°/tick) - suwak w menu
    public static double cornerSlow = 0.7;  // jak mocno zwalniać w zakrętach (0-1) - suwak w menu
    public static double wallMargin = 0.85; // odstęp od ściany (bloki) - suwak w menu; łódka ma ~0.69 połowy szerokości
    /** Wyznaczona trasa przed łódką (do rysowania linii). */
    public static final List<BoatSpeedMod.Frame> path = new ArrayList<>();

    private static final int STEPS = 24;       // ile odcinków trasy przed łódką
    private static final double STEP = 2.0;    // długość odcinka (bloki)
    private static final double MAXR = 24.0;   // zasięg promieni
    private static final double RAY_STEP = 0.5;

    // siatka bloków wokół łódki, liczona leniwie (0 = nieznane, 1 = wolne, 2 = zablokowane)
    private static final int R = 32, N = 2 * R + 1;
    private static final byte[] grid = new byte[N * N];
    private static ClientWorld world;
    private static int gx0, gz0, gy;

    private static double heading = 0;
    private static double lastX, lastZ;
    private static int stuck = 0, noRoad = 0, recover = 0, recoveries = 0, calm = 0, logCool = 0;
    private static double tgtSpeed = 0, angT = 0;

    /** Wpis do zakładki Historia (nie częściej niż co sekundę), żeby było widać, dlaczego AUTO zwolniło. */
    private static void note(String s) {
        if (logCool == 0) {
            BoatSpeedMod.log("AUTO: " + s);
            logCool = 20;
        }
    }

    /** Pozwala botowi (RaceBot) wstrzymać wykrywanie "utknięcia" na czas odliczania przed startem. */
    public static int grace = 0;

    public static void toggle() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (active) {
            stop(mc, "AUTO wyłączony");
            return;
        }
        begin(mc, true);
    }

    public static boolean begin(MinecraftClient mc, boolean announce) {
        AbstractBoatEntity boat = null;
        if (mc.player != null && mc.player.getVehicle() instanceof AbstractBoatEntity b) boat = b;
        if (boat == null) {
            if (announce) say(mc, "Najpierw wsiądź do łódki");
            return false;
        }
        if (BoatSpeedMod.recording) BoatSpeedMod.toggleRecord();
        BoatSpeedMod.following = false;
        Vec3d v = boat.getVelocity();
        double hs = Math.hypot(v.x, v.z);
        heading = hs > 0.15 ? Math.atan2(v.z, v.x) : Math.toRadians(boat.getYaw()) + Math.PI / 2;
        curSpeed = hs;
        tgtSpeed = hs;
        angT = heading;
        lastX = boat.getX();
        lastZ = boat.getZ();
        stuck = 0;
        noRoad = 0;
        recover = 0;
        recoveries = 0;
        calm = 0;
        path.clear();
        active = true;
        if (announce) say(mc, "AUTO włączony (S = hamulec i wyłączenie)");
        return true;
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

    // ---------- czytanie świata (siatka) ----------

    private static int gcx, gcz, gAge = 999, gLastY = Integer.MIN_VALUE;
    private static double gby;

    /** Siatka jest używana ponownie przez kilka ticków (mniej odczytów świata), przebudowa gdy łódka odjedzie. */
    private static void beginGrid(ClientWorld w, double bx, double by, double bz) {
        int ix = (int) Math.floor(bx), iz = (int) Math.floor(bz);
        int yy = (int) Math.floor(by + 0.1);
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
            // blok na wysokości łódki: ściana, chyba że to płyta/dywan, po którym jedziemy (górna krawędź nie wyżej niż łódka)
            double top = gy + sh.getMax(Direction.Axis.Y);
            return top > gby + 0.06;
        }
        BlockPos f1 = new BlockPos(ix, gy - 1, iz);
        BlockState s1 = world.getBlockState(f1);
        if (!s1.getCollisionShape(world, f1).isEmpty() || !s1.getFluidState().isEmpty()) return false;
        BlockPos f2 = new BlockPos(ix, gy - 2, iz);
        BlockState s2 = world.getBlockState(f2);
        return s2.getCollisionShape(world, f2).isEmpty() && s2.getFluidState().isEmpty(); // brak podłoża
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

    /** Czy łódka (kwadrat o połowie szerokości m) może stać w punkcie (x,z). */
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
        double fan = Math.toRadians(10);
        for (int s = 0; s < STEPS; s++) {
            double bestScore = -1e9, bestAng = a;
            for (int k = -4; k <= 4; k++) {
                double ang = a + k * fan;
                double clear = ray(x, z, ang, MAXR, m);
                double score = clear - Math.abs(k) * 0.8;
                if (score > bestScore) {
                    bestScore = score;
                    bestAng = ang;
                }
            }
            a = a + 0.6 * (bestAng - a);

            // centrowanie między ścianami (lewo = a + 90°, prawo = a - 90°)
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

    /** Kierunek z największą wolną przestrzenią w pełnym okręgu (gdy utknęliśmy). */
    private static double bestOpenDirection(double bx, double bz, double m) {
        double best = -1, bestAng = heading;
        for (int i = 0; i < 24; i++) {
            double ang = i * (Math.PI * 2 / 24);
            double clear = ray(bx, bz, ang, 12.0, m);
            // lekko preferuj kierunek, w którym jechaliśmy
            double score = clear - Math.abs(wrap(ang - heading)) * 0.8;
            if (score > best) {
                best = score;
                bestAng = ang;
            }
        }
        return bestAng;
    }

    // ---------- jazda ----------

    public static void tick(MinecraftClient mc, AbstractBoatEntity boat) {
        if (mc.options.backKey.isPressed()) {
            stop(mc, "AUTO wyłączony (hamulec)");
            return;
        }
        ClientWorld w = mc.world;
        if (w == null) return;
        if (logCool > 0) logCool--;
        if (grace > 0) grace--;
        double bx = boat.getX(), by = boat.getY(), bz = boat.getZ();
        beginGrid(w, bx, by, bz);

        // wykrycie cofnięcia łódki przez serwer (rubber-band): zwolnij, zamiast pędzić dalej
        double progress = (bx - lastX) * Math.cos(heading) + (bz - lastZ) * Math.sin(heading);
        if (progress < -0.8) {
            curSpeed = Math.min(curSpeed, 0.3);
            tgtSpeed = Math.min(tgtSpeed, 0.3);
            note("serwer cofnął łódkę");
        }

        double m = wallMargin;
        plan(bx, by, bz, heading, m);
        if (path.size() < 4) plan(bx, by, bz, heading, m * 0.6);   // wąsko: poluzuj margines
        if (path.size() < 4) plan(bx, by, bz, heading, m * 0.45);
        int n = path.size();

        double target = BoatSpeedMod.speed;
        double ang = heading;
        double ahead = MAXR;

        if (recover > 0) {
            // odzyskiwanie: skręć w stronę najbardziej otwartej przestrzeni i jedź powoli
            recover--;
            ang = bestOpenDirection(bx, bz, m * 0.6);
            target = Math.min(target, 0.35);
        } else if (n >= 3) {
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

            // hamowanie zależne od wolnej drogi przed łódką
            ahead = ray(bx, bz, heading, MAXR, m * 0.8);
            target = Math.min(target, 0.07 * ahead + 0.25);
        } else {
            // prawie brak drogi: tryb odzyskiwania
            if (grace == 0 && ++noRoad > 3) {
                note("brak drogi, odzyskuję");
                recover = 25;
                if (++recoveries > 6) {
                    stop(mc, "AUTO: nie znajduję drogi");
                    return;
                }
            }
            target = 0.2;
        }

        // wygładzanie: cel prędkości i kierunku nie skacze z ticka na tick (to dawało szarpanie)
        tgtSpeed += (target - tgtSpeed) * (target < tgtSpeed ? 0.5 : 0.2);
        angT += wrap(ang - angT) * 0.6;
        double maxTurn = Math.toRadians(maxTurnDeg) * clamp(1.3 - curSpeed * 0.4, 0.5, 1.0);
        heading += clamp(wrap(angT - heading), -maxTurn, maxTurn);
        double brake = ahead < 4.0 ? 0.35 : 0.10;
        curSpeed = Math.max(0, curSpeed + clamp(tgtSpeed - curSpeed, -brake, 0.07));

        double vx = Math.cos(heading) * curSpeed;
        double vz = Math.sin(heading) * curSpeed;
        double vy = BoatSpeedMod.ghostWalls ? 0.0 : boat.getVelocity().y;
        boat.setVelocity(vx, vy, vz);
        boat.setYaw((float) Math.toDegrees(heading - Math.PI / 2));
        boat.setInputs(false, false, false, false);

        double moved = Math.hypot(bx - lastX, bz - lastZ);
        lastX = bx;
        lastZ = bz;
        if (curSpeed > 0.25 && moved < 0.05 && grace == 0) {
            if (++stuck > 12) {
                stuck = 0;
                note("łódka stoi, odzyskuję");
                recover = 25;
                if (++recoveries > 6) {
                    stop(mc, "AUTO: łódka utknęła");
                    return;
                }
            }
            calm = 0;
        } else {
            stuck = 0;
            if (++calm > 100) {
                calm = 0;
                recoveries = 0;
            }
        }
    }
}
