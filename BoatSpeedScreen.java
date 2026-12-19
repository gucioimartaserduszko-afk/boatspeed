package pl.boatspeed;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class BoatSpeedScreen extends Screen {
    private static final int W = 360, H = 314;
    private static final int CW = 220, GAP = 6; // panel konfigów obok głównego
    private static final int CFG_TOP = 64, ROWH = 24;

    private static final int BG = 0xE51D2022;
    private static final int BORDER = 0xFF111416;
    private static final int ACCENT = 0xFF28A9D4;
    private static final int ACCENT_L = 0xFF62D4F5;
    private static final int OFF = 0xFF41494B;
    private static final int ROW = 0xB52A3031;
    private static final int ROW_H = 0xE53B4648;
    private static final int TEXT = 0xFFF0F2F2;
    private static final int DIM = 0xFF9AA5A7;

    // pozycje Y względem górnej krawędzi panelu
    private static final int Y_SPEED = 44, Y_SLIDER = 74, Y_GHOST = 112, Y_TRAIL = 142, Y_LAPS = 172,
            Y_SECTION = 210, Y_REC = 224, Y_FOLLOW = 256, Y_INFO = 290;

    private int px, py;
    private boolean drag = false;
    private int cfgScroll = 0;
    private int renameIdx = -1;
    private String renameBuf = "";

    public BoatSpeedScreen() {
        super(Text.literal("Boat Speed"));
    }

    @Override
    protected void init() {
        px = (width - (W + GAP + CW)) / 2;
        py = (height - H) / 2;
        if (BoatSpeedMod.pendingRename && !BoatSpeedMod.configs.isEmpty()) {
            BoatSpeedMod.pendingRename = false;
            renameIdx = BoatSpeedMod.configs.size() - 1;
            renameBuf = "";
            cfgScroll = Math.max(0, renameIdx - visibleRows() + 1);
        }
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
        int x = px + 98, w = W - 112, h = 24;
        rounded(c, x, y, w, h, in(mx, my, x, y, w, h) ? ROW_H : ROW);
        c.drawTextWithShadow(textRenderer, label, x + 10, y + 8, TEXT);
        int sx = x + w - 46, sy = y + 5;
        rounded(c, sx, sy, 34, 14, on ? ACCENT : OFF);
        int kx = on ? sx + 22 : sx + 2;
        rounded(c, kx, sy + 2, 10, 10, 0xFFFFFFFF);
    }

    private void button(DrawContext c, int mx, int my, int y, String label, int color, int hover, boolean enabled) {
        int x = px + 98, w = W - 112, h = 26;
        int col = !enabled ? OFF : (in(mx, my, x, y, w, h) ? hover : color);
        rounded(c, x, y, w, h, col);
        c.drawCenteredTextWithShadow(textRenderer, label, px + 98 + (W - 112) / 2, y + 9, enabled ? 0xFFFFFFFF : DIM);
    }

    private int sliderTrackX() { return px + 108; }
    private int sliderTrackW() { return W - 132; }

    private void setSliderFromMouse(double mx) {
        double t = (mx - sliderTrackX()) / sliderTrackW();
        t = Math.max(0.0, Math.min(1.0, t));
        double v = BoatSpeedMod.MIN_SPEED + (BoatSpeedMod.MAX_SPEED - BoatSpeedMod.MIN_SPEED) * t;
        BoatSpeedMod.speed = Math.round(v * 20.0) / 20.0; // krok 0.05
    }

    // ---------- render ----------

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        c.fill(0, 0, width, height, 0x50000000);

        rounded(c, px - 2, py - 2, W + 4, H + 4, BORDER);
        rounded(c, px, py, W, H, BG);

        c.fill(px + 2, py + 2, px + W - 2, py + 34, 0xFF252A2C);
        c.fill(px + 2, py + 33, px + W - 2, py + 34, ACCENT);
        c.fill(px + 12, py + 9, px + 28, py + 25, ACCENT);
        c.drawCenteredTextWithShadow(textRenderer, "B", px + 20, py + 12, 0xFFFFFFFF);
        c.drawTextWithShadow(textRenderer, "BOAT SPEED", px + 36, py + 12, 0xFFFFFFFF);
        c.drawTextWithShadow(textRenderer, "×", px + W - 18, py + 11, TEXT);

        // lewy pasek nawigacji w stylu Badlion Client
        c.fill(px + 2, py + 35, px + 88, py + H - 2, 0xB51A1E20);
        rounded(c, px + 8, py + 46, 74, 24, ACCENT);
        c.drawCenteredTextWithShadow(textRenderer, "Opcje", px + 45, py + 54, 0xFFFFFFFF);
        c.drawCenteredTextWithShadow(textRenderer, "Boat Speed", px + 45, py + 83, TEXT);
        c.drawCenteredTextWithShadow(textRenderer, "Trasy", px + 45, py + 103, DIM);
        c.drawTextWithShadow(textRenderer, "PRAWY SHIFT", px + 10, py + H - 18, DIM);

        toggleRow(c, mx, my, py + Y_SPEED, "Boat Speed", BoatSpeedMod.speedEnabled);

        // suwak
        int sx = px + 98, sy = py + Y_SLIDER, sw = W - 112, sh = 32;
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
        int lx = px + 98, ly = py + Y_LAPS, lw = W - 112;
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
        c.drawTextWithShadow(textRenderer, "NAGRYWANIE", px + 100, py + Y_SECTION, DIM);
        c.fill(px + 100 + textRenderer.getWidth("NAGRYWANIE") + 6, py + Y_SECTION + 4, px + W - 16, py + Y_SECTION + 5, OFF);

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
                ? "Trasa: " + BoatSpeedMod.fmt(BoatSpeedMod.frameCount() * 50L)
                : "Brak nagrania";
        c.drawCenteredTextWithShadow(textRenderer, info, px + 98 + (W - 112) / 2, py + Y_INFO, DIM);

        renderConfigs(c, mx, my);
    }

    // ---------- panel konfigów ----------

    private int cx() { return px + W + GAP; }
    private int visibleRows() { return (H - CFG_TOP - 28) / ROWH; }

    private void drawX(DrawContext c, int cx, int cy, int color) {
        for (int i = -3; i <= 3; i++) {
            c.fill(cx + i, cy + i, cx + i + 2, cy + i + 1, color);
            c.fill(cx + i, cy - i, cx + i + 2, cy - i + 1, color);
        }
    }

    private void drawPlay(DrawContext c, int cx, int cy, int color) {
        for (int k = 0; k < 5; k++) {
            int half = 4 - k;
            c.fill(cx - 2 + k, cy - half, cx - 1 + k, cy + half + 1, color);
        }
    }

    private void drawPencil(DrawContext c, int cx, int cy, int color) {
        for (int i = 0; i <= 6; i++) {
            c.fill(cx - 4 + i, cy + 3 - i, cx - 2 + i, cy + 4 - i, color);
        }
        c.fill(cx + 2, cy - 5, cx + 5, cy - 2, 0xFFFF8FB0); // gumka
        c.fill(cx - 5, cy + 4, cx - 3, cy + 5, DIM);         // czubek
    }

    private void renderConfigs(DrawContext c, int mx, int my) {
        int x0 = cx();
        rounded(c, x0 - 2, py - 2, CW + 4, H + 4, BORDER);
        rounded(c, x0, py, CW, H, BG);
        c.fill(x0 + 2, py + 2, x0 + CW - 2, py + 32, 0xFF252A2C);
        c.fill(x0 + 2, py + 32, x0 + CW - 2, py + 34, ACCENT_L);
        c.drawCenteredTextWithShadow(textRenderer, "KONFIGI (" + BoatSpeedMod.configs.size() + ")", x0 + CW / 2, py + 12, 0xFFFFFFFF);

        // przełącznik cząsteczek (zapasowy ślad trasy)
        int tx = x0 + 8, ty = py + 38, tw = CW - 16, th = 20;
        rounded(c, tx, ty, tw, th, in(mx, my, tx, ty, tw, th) ? ROW_H : ROW);
        c.drawTextWithShadow(textRenderer, "Cząsteczki trasy", tx + 8, ty + 6, TEXT);
        int sx = tx + tw - 40, sy = ty + 3;
        boolean on = BoatSpeedMod.showParticles;
        rounded(c, sx, sy, 32, 14, on ? ACCENT : OFF);
        rounded(c, on ? sx + 20 : sx + 2, sy + 2, 10, 10, 0xFFFFFFFF);

        java.util.List<BoatSpeedMod.Cfg> list = BoatSpeedMod.configs;
        int vis = visibleRows();
        cfgScroll = Math.max(0, Math.min(cfgScroll, Math.max(0, list.size() - vis)));

        if (list.isEmpty()) {
            c.drawCenteredTextWithShadow(textRenderer, "Brak zapisanych tras", x0 + CW / 2, py + CFG_TOP + 20, DIM);
            c.drawCenteredTextWithShadow(textRenderer, "Nagraj trasę (REC),", x0 + CW / 2, py + CFG_TOP + 40, DIM);
            c.drawCenteredTextWithShadow(textRenderer, "zapisze się tutaj", x0 + CW / 2, py + CFG_TOP + 52, DIM);
        }

        for (int r = 0; r < vis; r++) {
            int i = cfgScroll + r;
            if (i >= list.size()) break;
            int rx = x0 + 8, ry = py + CFG_TOP + r * ROWH, rw = CW - 16, rh = ROWH - 3;
            boolean active = i == BoatSpeedMod.activeCfg;
            boolean hover = in(mx, my, rx, ry, rw, rh);
            if (i == renameIdx) {
                rounded(c, rx, ry, rw, rh, ACCENT);
                rounded(c, rx + 1, ry + 1, rw - 2, rh - 2, 0xFF0B0418);
                boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
                if (renameBuf.isEmpty()) {
                    c.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(list.get(i).name, rw - 20), rx + 6, ry + 6, DIM);
                    if (blink) c.fill(rx + 5, ry + 4, rx + 6, ry + rh - 4, 0xFFFFFFFF);
                } else {
                    String shown = textRenderer.trimToWidth(renameBuf, rw - 20);
                    c.drawTextWithShadow(textRenderer, shown, rx + 6, ry + 6, 0xFFFFFFFF);
                    if (blink) {
                        int cxp = rx + 6 + textRenderer.getWidth(shown);
                        c.fill(cxp, ry + 4, cxp + 1, ry + rh - 4, 0xFFFFFFFF);
                    }
                }
                continue;
            }
            rounded(c, rx, ry, rw, rh, active ? 0xFF3A1F6B : (hover ? ROW_H : ROW));
            if (active) c.fill(rx, ry + 1, rx + 2, ry + rh - 1, ACCENT_L);
            c.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(list.get(i).name, rw - 74), rx + 8, ry + 6,
                    active ? 0xFFFFFFFF : TEXT);
            int ppx = rx + rw - 57, pxx = rx + rw - 38, xxx = rx + rw - 19, by = ry + 1;
            boolean hg = in(mx, my, ppx, by, 17, 17);
            boolean hp = in(mx, my, pxx, by, 17, 17), hx = in(mx, my, xxx, by, 17, 17);
            drawPlay(c, ppx + 8, by + 8, hg ? 0xFFFFFFFF : 0xFF7CFC9A);
            drawPencil(c, pxx + 8, by + 8, hp ? 0xFFFFFFFF : ACCENT_L);
            drawX(c, xxx + 8, by + 8, hx ? 0xFFFF5C84 : DIM);
        }

        String hint = renameIdx >= 0 ? "Enter = zapisz   Esc = anuluj" : "Klik = wybierz   zielony = jedź";
        c.drawCenteredTextWithShadow(textRenderer, hint, x0 + CW / 2, py + H - 16, DIM);
    }

    private void commitRename() {
        if (renameIdx >= 0) BoatSpeedMod.renameConfig(renameIdx, renameBuf);
        renameIdx = -1;
        renameBuf = "";
    }

    /** @return true gdy kliknięcie zostało obsłużone przez panel konfigów */
    private boolean clickConfigs(double mx, double my) {
        int x0 = cx();
        if (!in(mx, my, x0, py, CW, H)) {
            if (renameIdx >= 0) { commitRename(); return true; }
            return false;
        }
        // przełącznik cząsteczek
        if (in(mx, my, x0 + 8, py + 38, CW - 16, 20)) {
            if (renameIdx >= 0) commitRename();
            BoatSpeedMod.showParticles = !BoatSpeedMod.showParticles;
            return true;
        }
        int vis = visibleRows();
        for (int r = 0; r < vis; r++) {
            int i = cfgScroll + r;
            if (i >= BoatSpeedMod.configs.size()) break;
            int rx = x0 + 8, ry = py + CFG_TOP + r * ROWH, rw = CW - 16, rh = ROWH - 3;
            if (!in(mx, my, rx, ry, rw, rh)) continue;
            if (i == renameIdx) return true; // klik w pole nazwy
            if (renameIdx >= 0) commitRename();
            int ppx = rx + rw - 57, pxx = rx + rw - 38, xxx = rx + rw - 19, by = ry + 1;
            if (in(mx, my, ppx, by, 17, 17)) {
                // UŻYJ: wybierz trasę i od razu jedź (trzeba siedzieć w łódce)
                BoatSpeedMod.selectConfig(i);
                BoatSpeedMod.toggleFollow();
                if (BoatSpeedMod.following) close();
            } else if (in(mx, my, xxx, by, 17, 17)) {
                BoatSpeedMod.deleteConfig(i);
            } else if (in(mx, my, pxx, by, 17, 17)) {
                renameIdx = i;
                renameBuf = BoatSpeedMod.configs.get(i).name;
            } else {
                BoatSpeedMod.selectConfig(i);
            }
            return true;
        }
        if (renameIdx >= 0) commitRename();
        return true;
    }

    // ---------- myszka / klawisze ----------

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && clickConfigs(mx, my)) return true;
        if (button == 0) {
            int x = px + 98, w = W - 112;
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
    public boolean charTyped(char chr, int modifiers) {
        if (renameIdx >= 0) {
            if (chr >= 32 && chr != 127 && renameBuf.length() < 24) renameBuf += chr;
            return true;
        }
        return super.charTyped(chr, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (in(mx, my, cx(), py, CW, H)) {
            cfgScroll -= (int) Math.signum(vertical);
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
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
        if (renameIdx >= 0) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                renameIdx = -1;
                renameBuf = "";
            } else if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                commitRename();
            } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !renameBuf.isEmpty()) {
                renameBuf = renameBuf.substring(0, renameBuf.length() - 1);
            }
            return true; // podczas pisania nic innego (też Prawy Shift) nie zamyka menu
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
