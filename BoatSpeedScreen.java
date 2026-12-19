package pl.boatspeed;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class BoatSpeedScreen extends Screen {
    private static final int W = 260, H = 314;

    private static final int BG = 0xF0150B26;
    private static final int BORDER = 0xFF9D4EDD;
    private static final int ACCENT = 0xFF9D4EDD;
    private static final int ACCENT_L = 0xFFC77DFF;
    private static final int OFF = 0xFF3C2A5C;
    private static final int ROW = 0xFF21123D;
    private static final int ROW_H = 0xFF2D1A52;
    private static final int TEXT = 0xFFEBDDFF;
    private static final int DIM = 0xFF9C86C4;

    // pozycje Y względem górnej krawędzi panelu
    private static final int Y_SPEED = 44, Y_SLIDER = 74, Y_GHOST = 112, Y_TRAIL = 142, Y_LAPS = 172,
            Y_SECTION = 210, Y_REC = 224, Y_FOLLOW = 256, Y_INFO = 290;

    private int px, py;
    private boolean drag = false;

    public BoatSpeedScreen() {
        super(Text.literal("Boat Speed"));
    }

    @Override
    protected void init() {
        px = (width - W) / 2;
        py = (height - H) / 2;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ---------- pomocnicze rysowanie ----------

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void rounded(DrawContext c, int x, int y, int w, int h, int color) {
        c.fill(x + 1, y, x + w - 1, y + h, color);
        c.fill(x, y + 1, x + w, y + h - 1, color);
    }

    private void toggleRow(DrawContext c, int mx, int my, int y, String label, boolean on) {
        int x = px + 14, w = W - 28, h = 24;
        rounded(c, x, y, w, h, in(mx, my, x, y, w, h) ? ROW_H : ROW);
        c.drawTextWithShadow(textRenderer, label, x + 10, y + 8, TEXT);
        int sx = x + w - 46, sy = y + 5;
        rounded(c, sx, sy, 34, 14, on ? ACCENT : OFF);
        int kx = on ? sx + 22 : sx + 2;
        rounded(c, kx, sy + 2, 10, 10, 0xFFFFFFFF);
    }

    private void button(DrawContext c, int mx, int my, int y, String label, int color, int hover, boolean enabled) {
        int x = px + 14, w = W - 28, h = 26;
        int col = !enabled ? OFF : (in(mx, my, x, y, w, h) ? hover : color);
        rounded(c, x, y, w, h, col);
        c.drawCenteredTextWithShadow(textRenderer, label, px + W / 2, y + 9, enabled ? 0xFFFFFFFF : DIM);
    }

    private int sliderTrackX() { return px + 24; }
    private int sliderTrackW() { return W - 48; }

    private void setSliderFromMouse(double mx) {
        double t = (mx - sliderTrackX()) / sliderTrackW();
        t = Math.max(0.0, Math.min(1.0, t));
        double v = BoatSpeedMod.MIN_SPEED + (BoatSpeedMod.MAX_SPEED - BoatSpeedMod.MIN_SPEED) * t;
        BoatSpeedMod.speed = Math.round(v * 20.0) / 20.0; // krok 0.05
    }

    // ---------- render ----------

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        c.fillGradient(0, 0, width, height, 0xC00B0418, 0xC01A0836);

        rounded(c, px - 2, py - 2, W + 4, H + 4, BORDER);
        rounded(c, px, py, W, H, BG);

        c.fillGradient(px + 2, py + 2, px + W - 2, py + 32, 0xFF5A189A, 0xFF3C096C);
        c.fill(px + 2, py + 32, px + W - 2, py + 34, ACCENT_L);
        c.drawCenteredTextWithShadow(textRenderer, "BOAT SPEED", px + W / 2, py + 12, 0xFFFFFFFF);

        toggleRow(c, mx, my, py + Y_SPEED, "Boat Speed", BoatSpeedMod.speedEnabled);

        // suwak
        int sx = px + 14, sy = py + Y_SLIDER, sw = W - 28, sh = 32;
        rounded(c, sx, sy, sw, sh, ROW);
        c.drawTextWithShadow(textRenderer, "Prędkość", sx + 10, sy + 6, TEXT);
        String val = String.format("%.2f b/tick", BoatSpeedMod.speed);
        c.drawTextWithShadow(textRenderer, val, sx + sw - 10 - textRenderer.getWidth(val), sy + 6, ACCENT_L);
        int tx = sliderTrackX(), tw = sliderTrackW(), ty = sy + 21;
        rounded(c, tx, ty, tw, 5, OFF);
        double t = (BoatSpeedMod.speed - BoatSpeedMod.MIN_SPEED) / (BoatSpeedMod.MAX_SPEED - BoatSpeedMod.MIN_SPEED);
        int fill = (int) (tw * t);
        rounded(c, tx, ty, Math.max(fill, 2), 5, ACCENT);
        rounded(c, tx + fill - 3, ty - 4, 7, 13, 0xFFFFFFFF);

        toggleRow(c, mx, my, py + Y_GHOST, "Noclip (przez ściany)", BoatSpeedMod.ghostWalls);

        toggleRow(c, mx, my, py + Y_TRAIL, "Trail (ślad trasy)", BoatSpeedMod.showTrail);

        // okrążenia
        int lx = px + 14, ly = py + Y_LAPS, lw = W - 28;
        rounded(c, lx, ly, lw, 24, ROW);
        c.drawTextWithShadow(textRenderer, "Okrążenia", lx + 10, ly + 8, TEXT);
        int bxm = lx + lw - 74, bxp = lx + lw - 24;
        rounded(c, bxm, ly + 4, 16, 16, in(mx, my, bxm, ly + 4, 16, 16) ? ACCENT : OFF);
        rounded(c, bxp, ly + 4, 16, 16, in(mx, my, bxp, ly + 4, 16, 16) ? ACCENT : OFF);
        c.drawCenteredTextWithShadow(textRenderer, "-", bxm + 8, ly + 8, TEXT);
        c.drawCenteredTextWithShadow(textRenderer, "+", bxp + 8, ly + 8, TEXT);
        c.drawCenteredTextWithShadow(textRenderer,
                BoatSpeedMod.lapTarget == 0 ? "∞" : String.valueOf(BoatSpeedMod.lapTarget),
                (bxm + 16 + bxp) / 2, ly + 8, ACCENT_L);

        // sekcja nagrywania
        c.drawTextWithShadow(textRenderer, "NAGRYWANIE", px + 16, py + Y_SECTION, DIM);
        c.fill(px + 16 + textRenderer.getWidth("NAGRYWANIE") + 6, py + Y_SECTION + 4, px + W - 16, py + Y_SECTION + 5, OFF);

        String recLabel = BoatSpeedMod.recording
                ? "STOP   " + BoatSpeedMod.fmt(BoatSpeedMod.recordingElapsedMs())
                : "REC   Nagraj trasę";
        button(c, mx, my, py + Y_REC, recLabel,
                BoatSpeedMod.recording ? 0xFFC0305A : 0xFF6A2FB5,
                BoatSpeedMod.recording ? 0xFFE0406A : 0xFF8244D6, true);

        boolean canFollow = BoatSpeedMod.following || BoatSpeedMod.frameCount() >= 10;
        button(c, mx, my, py + Y_FOLLOW,
                BoatSpeedMod.following ? "STOP FOLLOW" : "FOLLOW   (jedź w pętli)",
                BoatSpeedMod.following ? ACCENT : 0xFF4C2A85,
                BoatSpeedMod.following ? ACCENT_L : 0xFF6A3BB0, canFollow);

        String info = BoatSpeedMod.frameCount() > 0
                ? "Nagranie: " + BoatSpeedMod.fmt(BoatSpeedMod.frameCount() * 50L)
                : "Brak nagrania";
        c.drawCenteredTextWithShadow(textRenderer, info, px + W / 2, py + Y_INFO, DIM);
    }

    // ---------- myszka / klawisze ----------

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            int x = px + 14, w = W - 28;
            if (in(mx, my, x, py + Y_SPEED, w, 24)) {
                BoatSpeedMod.speedEnabled = !BoatSpeedMod.speedEnabled;
                return true;
            }
            if (in(mx, my, x, py + Y_SLIDER, w, 32)) {
                drag = true;
                setSliderFromMouse(mx);
                return true;
            }
            if (in(mx, my, x, py + Y_GHOST, w, 24)) {
                BoatSpeedMod.ghostWalls = !BoatSpeedMod.ghostWalls;
                return true;
            }
            if (in(mx, my, x, py + Y_TRAIL, w, 24)) {
                BoatSpeedMod.showTrail = !BoatSpeedMod.showTrail;
                return true;
            }
            if (in(mx, my, x, py + Y_LAPS, w, 24)) {
                int bxm = x + w - 74, bxp = x + w - 24;
                if (in(mx, my, bxm, py + Y_LAPS + 4, 16, 16)) {
                    BoatSpeedMod.lapTarget = Math.max(0, BoatSpeedMod.lapTarget - 1);
                } else if (in(mx, my, bxp, py + Y_LAPS + 4, 16, 16)) {
                    BoatSpeedMod.lapTarget = Math.min(99, BoatSpeedMod.lapTarget + 1);
                }
                return true;
            }
            if (in(mx, my, x, py + Y_REC, w, 26)) {
                BoatSpeedMod.toggleRecord();
                if (BoatSpeedMod.recording) close(); // zamknij menu, żeby od razu jechać
                return true;
            }
            if (in(mx, my, x, py + Y_FOLLOW, w, 26)) {
                if (BoatSpeedMod.following || BoatSpeedMod.frameCount() >= 10) BoatSpeedMod.toggleFollow();
                if (BoatSpeedMod.following) close(); // zamknij menu, łódka jedzie sama
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag) {
            setSliderFromMouse(mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        drag = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
