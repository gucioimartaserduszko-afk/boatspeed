package pl.boatspeed;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/** Menu shooters.mods: ciemne okno z lewym paskiem (Przedmioty / Ustawienia / Historia / Configi). */
public class ShootersScreen extends Screen {
    private static final int C_BG = 0xFF0B0B0B, C_SIDE = 0xFF080808, C_LINE = 0xFF1C1C1C, C_BORDER = 0xFF262626;
    private static final int C_CARD = 0xFF141414, C_CARD_H = 0xFF1B1B1B, C_SEL = 0xFF232323;
    private static final int C_TEXT = 0xFFEDEDED, C_DIM = 0xFF8A8A8A, C_GREEN = 0xFF4ADE80, C_RED = 0xFFFF6B6B;

    private static final int SW = 96, HH = 36, LW = 140, ROW = 26, CARD_H = 44;
    private static final String[] NAV = {"Przedmioty", "Ustawienia", "Historia", "Configi"};
    private static final String[] FEAT = {"AUTO", "Boat Speed", "Noclip", "Trail", "Follow", "Nagrywanie"};
    private static final String[] DESC = {
            "Czyta ściany przed łódką i sam jedzie środkiem drogi.",
            "Stała prędkość po przytrzymaniu W.",
            "Łódka przelatuje przez ściany.",
            "Cienka linia pokazuje trasę (nagraną albo z AUTO).",
            "Jedzie w pętli po trasie wybranej w Configach.",
            "Nagrywa trasę, którą jedziesz (trafia do Configów)."};

    private int x0, y0, W, H;
    private int page = 0, feat = 0;
    private int featScroll = 0, cfgScroll = 0, histScroll = 0;
    private int renameIdx = -1;
    private String renameBuf = "";
    private Card dragCard = null;

    public ShootersScreen() {
        this(0);
    }

    /** @param startPage 0 Przedmioty, 1 Ustawienia, 2 Historia, 3 Configi */
    public ShootersScreen(int startPage) {
        super(Text.literal("shooters.mods"));
        this.page = startPage;
    }

    @Override
    protected void init() {
        W = Math.min(440, width - 16);
        H = Math.min(256, height - 16);
        x0 = (width - W) / 2;
        y0 = (height - H) / 2;
        if (BoatSpeedMod.pendingRename && !BoatSpeedMod.configs.isEmpty()) {
            BoatSpeedMod.pendingRename = false;
            page = 3;
            renameIdx = BoatSpeedMod.configs.size() - 1;
            renameBuf = "";
            cfgScroll = Math.max(0, renameIdx - listRows() + 1);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        BoatSpeedMod.saveSettings();
        super.removed();
    }

    // ---------- geometria ----------

    private int cx() { return x0 + SW + 1; }
    private int cw() { return W - SW - 1; }
    private int cy() { return y0 + HH; }
    private int ch() { return H - HH; }
    private int listRows() { return Math.max(1, (ch() - 34 - 20) / (ROW + 2)); }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---------- rysowanie podstawowe ----------

    private static void rr(DrawContext c, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            c.fill(x, y, x + w, y + h, color);
            return;
        }
        c.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            c.fill(x + inset, y + h - 1 - i, x + w - inset, y + h - i, color);
        }
    }

    private static void bordered(DrawContext c, int x, int y, int w, int h, int r, int fill, int border) {
        rr(c, x, y, w, h, r, border);
        rr(c, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
    }

    private void text(DrawContext c, String s, int x, int y, int color) {
        c.drawTextWithShadow(textRenderer, s, x, y, color);
    }

    private void textR(DrawContext c, String s, int right, int y, int color) {
        c.drawTextWithShadow(textRenderer, s, right - textRenderer.getWidth(s), y, color);
    }

    private void drawSwitch(DrawContext c, int x, int y, boolean on) {
        if (on) {
            rr(c, x, y, 28, 14, 7, 0xFFEDEDED);
            rr(c, x + 15, y + 2, 10, 10, 5, 0xFF111111);
        } else {
            rr(c, x, y, 28, 14, 7, 0xFF3A3A3A);
            rr(c, x + 1, y + 1, 26, 12, 6, 0xFF151515);
            rr(c, x + 3, y + 3, 8, 8, 4, 0xFF7A7A7A);
        }
    }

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

    private void drawStop(DrawContext c, int cx, int cy, int color) {
        c.fill(cx - 3, cy - 3, cx + 4, cy + 4, color);
    }

    private void drawPencil(DrawContext c, int cx, int cy, int color) {
        for (int i = 0; i <= 6; i++) {
            c.fill(cx - 4 + i, cy + 3 - i, cx - 2 + i, cy + 4 - i, color);
        }
        c.fill(cx + 2, cy - 5, cx + 5, cy - 2, 0xFFFF8FB0);
        c.fill(cx - 5, cy + 4, cx - 3, cy + 5, C_DIM);
    }

    private void iconBox(DrawContext c, int x, int y, int col) {
        c.fill(x, y, x + 9, y + 1, col);
        c.fill(x, y + 8, x + 9, y + 9, col);
        c.fill(x, y, x + 1, y + 9, col);
        c.fill(x + 8, y, x + 9, y + 9, col);
        c.fill(x + 1, y + 3, x + 8, y + 4, col);
    }

    private void iconGear(DrawContext c, int x, int y, int col) {
        c.fill(x, y + 1, x + 9, y + 2, col);
        c.fill(x, y + 4, x + 9, y + 5, col);
        c.fill(x, y + 7, x + 9, y + 8, col);
        c.fill(x + 5, y, x + 7, y + 3, col);
        c.fill(x + 2, y + 3, x + 4, y + 6, col);
        c.fill(x + 6, y + 6, x + 8, y + 9, col);
    }

    private void iconClock(DrawContext c, int x, int y, int col) {
        int cx = x + 4, cy = y + 4;
        for (int a = 0; a < 360; a += 20) {
            int px = cx + (int) Math.round(4.2 * Math.cos(Math.toRadians(a)));
            int py = cy + (int) Math.round(4.2 * Math.sin(Math.toRadians(a)));
            c.fill(px, py, px + 1, py + 1, col);
        }
        c.fill(cx, cy - 3, cx + 1, cy + 1, col);
        c.fill(cx, cy, cx + 3, cy + 1, col);
    }

    private void iconFolder(DrawContext c, int x, int y, int col) {
        c.fill(x, y + 1, x + 4, y + 2, col);
        c.fill(x, y + 2, x + 9, y + 3, col);
        c.fill(x, y + 8, x + 9, y + 9, col);
        c.fill(x, y + 2, x + 1, y + 9, col);
        c.fill(x + 8, y + 2, x + 9, y + 9, col);
    }

    // ---------- model kart (przełączniki, suwaki...) ----------

    private static class Card {
        String label;
        int kind; // 0 przełącznik, 1 suwak, 2 stepper, 3 info
        Supplier<String> sub = () -> "";
        BooleanSupplier getB;
        Consumer<Boolean> setB;
        DoubleSupplier getD;
        DoubleConsumer setD;
        double min, max, step;
        Supplier<String> valText = () -> "";
        Runnable inc, dec;
        int x, y, w, h;
    }

    private static Card toggle(String label, Supplier<String> sub, BooleanSupplier g, Consumer<Boolean> s) {
        Card k = new Card();
        k.label = label;
        k.kind = 0;
        k.sub = sub;
        k.getB = g;
        k.setB = s;
        return k;
    }

    private static Card slider(String label, DoubleSupplier g, DoubleConsumer s, double min, double max, double step,
                               Supplier<String> txt) {
        Card k = new Card();
        k.label = label;
        k.kind = 1;
        k.getD = g;
        k.setD = s;
        k.min = min;
        k.max = max;
        k.step = step;
        k.valText = txt;
        return k;
    }

    private static Card stepper(String label, Supplier<String> txt, Runnable dec, Runnable inc) {
        Card k = new Card();
        k.label = label;
        k.kind = 2;
        k.valText = txt;
        k.dec = dec;
        k.inc = inc;
        return k;
    }

    private static Card info(String label, Supplier<String> txt) {
        Card k = new Card();
        k.label = label;
        k.kind = 3;
        k.valText = txt;
        return k;
    }

    private static Card speedSlider() {
        return slider("Prędkość", () -> BoatSpeedMod.speed, v -> BoatSpeedMod.speed = v,
                BoatSpeedMod.MIN_SPEED, BoatSpeedMod.MAX_SPEED, 0.05,
                () -> String.format("%.2f b/tick", BoatSpeedMod.speed));
    }

    private static Card lapsStepper() {
        return stepper("Okrążenia",
                () -> BoatSpeedMod.lapTarget == 0 ? "∞" : String.valueOf(BoatSpeedMod.lapTarget),
                () -> BoatSpeedMod.lapTarget = Math.max(0, BoatSpeedMod.lapTarget - 1),
                () -> BoatSpeedMod.lapTarget = Math.min(99, BoatSpeedMod.lapTarget + 1));
    }

    private static Card trailToggle() {
        return toggle("Linia trasy", () -> "cienka linia", () -> BoatSpeedMod.showTrail, v -> BoatSpeedMod.showTrail = v);
    }

    private static String activeName() {
        int a = BoatSpeedMod.activeCfg;
        if (a >= 0 && a < BoatSpeedMod.configs.size()) return BoatSpeedMod.configs.get(a).name;
        return "brak trasy";
    }

    private List<Card> cards() {
        List<Card> l = new ArrayList<>();
        if (page == 0) {
            switch (feat) {
                case 0 -> {
                    l.add(toggle("Włączony", () -> AutoPilot.active ? "jedzie sam" : "S = hamulec",
                            () -> AutoPilot.active, v -> { if (v != AutoPilot.active) AutoPilot.toggle(); }));
                    l.add(speedSlider());
                    l.add(slider("Zwrot", () -> AutoPilot.maxTurnDeg, v -> AutoPilot.maxTurnDeg = v, 6, 30, 1,
                            () -> String.format("%.0f°/tick", AutoPilot.maxTurnDeg)));
                    l.add(slider("Zwalnianie w zakrętach", () -> AutoPilot.cornerSlow, v -> AutoPilot.cornerSlow = v,
                            0, 1, 0.05, () -> String.format("%.0f%%", AutoPilot.cornerSlow * 100)));
                }
                case 1 -> {
                    l.add(toggle("Włączony", () -> "przytrzymaj W", () -> BoatSpeedMod.speedEnabled,
                            v -> BoatSpeedMod.speedEnabled = v));
                    l.add(speedSlider());
                }
                case 2 -> l.add(toggle("Włączony", () -> "przez ściany", () -> BoatSpeedMod.ghostWalls,
                        v -> BoatSpeedMod.ghostWalls = v));
                case 3 -> {
                    l.add(trailToggle());
                    l.add(toggle("Cząsteczki", () -> "zapasowy ślad", () -> BoatSpeedMod.showParticles,
                            v -> BoatSpeedMod.showParticles = v));
                }
                case 4 -> {
                    l.add(toggle("Włączony", ShootersScreen::activeName, () -> BoatSpeedMod.following,
                            v -> { if (v != BoatSpeedMod.following) BoatSpeedMod.toggleFollow(); }));
                    l.add(lapsStepper());
                    l.add(info("Trasa", () -> BoatSpeedMod.frameCount() > 0
                            ? BoatSpeedMod.fmt(BoatSpeedMod.frameCount() * 50L) : "brak nagrania"));
                }
                default -> {
                    l.add(toggle("Nagrywanie", () -> BoatSpeedMod.recording
                                    ? BoatSpeedMod.fmt(BoatSpeedMod.recordingElapsedMs()) : "gotowe",
                            () -> BoatSpeedMod.recording, v -> { if (v != BoatSpeedMod.recording) BoatSpeedMod.toggleRecord(); }));
                    l.add(info("Zapis", () -> "po stopie w Configach"));
                }
            }
        } else if (page == 1) {
            l.add(speedSlider());
            l.add(lapsStepper());
            l.add(toggle("Noclip", () -> "przez ściany", () -> BoatSpeedMod.ghostWalls, v -> BoatSpeedMod.ghostWalls = v));
            l.add(trailToggle());
            l.add(toggle("Cząsteczki", () -> "zapasowy ślad", () -> BoatSpeedMod.showParticles,
                    v -> BoatSpeedMod.showParticles = v));
        }
        int gx = cardsX(), gy = cardsY(), gw = cardsW(), cwid = (gw - 6) / 2;
        for (int i = 0; i < l.size(); i++) {
            Card k = l.get(i);
            k.x = gx + (i % 2) * (cwid + 6);
            k.y = gy + (i / 2) * (CARD_H + 6);
            k.w = cwid;
            k.h = CARD_H;
        }
        return l;
    }

    private int cardsX() { return page == 0 ? cx() + LW + 14 : cx() + 8; }
    private int cardsW() { return page == 0 ? cw() - LW - 22 : cw() - 16; }
    private int cardsY() { return cy() + (page == 0 ? 38 : 34); }

    private void drawCard(DrawContext c, Card k, int mx, int my) {
        rr(c, k.x, k.y, k.w, k.h, 5, in(mx, my, k.x, k.y, k.w, k.h) ? C_CARD_H : C_CARD);
        switch (k.kind) {
            case 0 -> {
                String sub = k.sub.get();
                text(c, k.label, k.x + 9, k.y + (sub.isEmpty() ? 18 : 11), C_TEXT);
                if (!sub.isEmpty()) text(c, textRenderer.trimToWidth(sub, k.w - 56), k.x + 9, k.y + 24, C_DIM);
                drawSwitch(c, k.x + k.w - 9 - 28, k.y + (k.h - 14) / 2, k.getB.getAsBoolean());
            }
            case 1 -> {
                text(c, textRenderer.trimToWidth(k.label, k.w - 70), k.x + 9, k.y + 7, C_TEXT);
                textR(c, k.valText.get(), k.x + k.w - 9, k.y + 7, C_DIM);
                int tx = k.x + 10, tw = k.w - 20, ty = k.y + k.h - 13;
                double t = (k.getD.getAsDouble() - k.min) / (k.max - k.min);
                t = Math.max(0, Math.min(1, t));
                int fill = (int) (tw * t);
                rr(c, tx, ty, tw, 3, 1, 0xFF2A2A2A);
                rr(c, tx, ty, Math.max(fill, 2), 3, 1, 0xFFEDEDED);
                rr(c, tx + fill - 4, ty - 3, 8, 9, 4, 0xFFFFFFFF);
            }
            case 2 -> {
                text(c, k.label, k.x + 9, k.y + 18, C_TEXT);
                int plusX = k.x + k.w - 9 - 16, minusX = plusX - 16 - 30;
                rr(c, minusX, k.y + 14, 16, 16, 4, 0xFF222222);
                rr(c, plusX, k.y + 14, 16, 16, 4, 0xFF222222);
                c.drawCenteredTextWithShadow(textRenderer, "-", minusX + 8, k.y + 18, C_TEXT);
                c.drawCenteredTextWithShadow(textRenderer, "+", plusX + 8, k.y + 18, C_TEXT);
                c.drawCenteredTextWithShadow(textRenderer, k.valText.get(), (minusX + 16 + plusX) / 2, k.y + 18, C_TEXT);
            }
            default -> {
                text(c, k.label, k.x + 9, k.y + 11, C_TEXT);
                text(c, textRenderer.trimToWidth(k.valText.get(), k.w - 18), k.x + 9, k.y + 24, C_DIM);
            }
        }
    }

    /** @return true gdy kliknięcie dotyczyło karty */
    private boolean clickCard(Card k, double mx, double my) {
        if (!in(mx, my, k.x, k.y, k.w, k.h)) return false;
        switch (k.kind) {
            case 0 -> {
                boolean wasAuto = AutoPilot.active, wasFollow = BoatSpeedMod.following, wasRec = BoatSpeedMod.recording;
                k.setB.accept(!k.getB.getAsBoolean());
                if ((AutoPilot.active && !wasAuto) || (BoatSpeedMod.following && !wasFollow)
                        || (BoatSpeedMod.recording && !wasRec)) close(); // od razu jedziemy
            }
            case 1 -> {
                dragCard = k;
                setSlider(k, mx);
            }
            case 2 -> {
                int plusX = k.x + k.w - 9 - 16, minusX = plusX - 16 - 30;
                if (in(mx, my, minusX, k.y + 14, 16, 16)) k.dec.run();
                else if (in(mx, my, plusX, k.y + 14, 16, 16)) k.inc.run();
            }
            default -> {
            }
        }
        return true;
    }

    private void setSlider(Card k, double mx) {
        double t = (mx - (k.x + 10)) / (k.w - 20);
        t = Math.max(0, Math.min(1, t));
        double v = k.min + (k.max - k.min) * t;
        v = Math.round(v / k.step) * k.step;
        k.setD.accept(Math.max(k.min, Math.min(k.max, v)));
    }

    // ---------- status ----------

    private boolean running() {
        return AutoPilot.active || BoatSpeedMod.following || BoatSpeedMod.recording;
    }

    private String statusLine() {
        if (AutoPilot.active) return String.format("AUTO jedzie  %.2f b/tick", AutoPilot.curSpeed);
        if (BoatSpeedMod.following) return "Follow  " + activeName();
        if (BoatSpeedMod.recording) return "Nagrywanie  " + BoatSpeedMod.fmt(BoatSpeedMod.recordingElapsedMs());
        return "Zatrzymane";
    }

    private void stopAll() {
        if (AutoPilot.active) AutoPilot.toggle();
        if (BoatSpeedMod.following) BoatSpeedMod.toggleFollow();
        if (BoatSpeedMod.recording) BoatSpeedMod.toggleRecord();
    }

    // ---------- render ----------

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        c.fillGradient(0, 0, width, height, 0x90000000, 0xB0000000);

        bordered(c, x0 - 1, y0 - 1, W + 2, H + 2, 9, C_BG, C_BORDER);
        // pasek boczny
        rr(c, x0, y0 + HH, SW, H - HH, 0, C_SIDE);
        c.fill(x0 + SW, y0 + HH, x0 + SW + 1, y0 + H - 1, C_LINE);
        c.fill(x0 + 1, y0 + HH, x0 + W - 1, y0 + HH + 1, C_LINE);

        renderHeader(c, mx, my);
        renderSidebar(c, mx, my);

        switch (page) {
            case 0 -> renderItems(c, mx, my);
            case 1 -> renderSettings(c, mx, my);
            case 2 -> renderHistory(c, mx, my);
            default -> renderConfigs(c, mx, my);
        }

        // stopka
        int fy = y0 + H - 15;
        text(c, statusLine(), cx() + 8, fy, running() ? C_GREEN : C_DIM);
        String right = page == 3
                ? (renameIdx >= 0 ? "Enter = zapisz   Esc = anuluj" : "Klik = wybierz   zielony = jedź")
                : "Zmiany zapisują się automatycznie";
        textR(c, right, x0 + W - 10, fy, 0xFF5A5A5A);
    }

    private void renderHeader(DrawContext c, int mx, int my) {
        rr(c, x0 + 10, y0 + 9, 18, 18, 5, 0xFFEDEDED);
        c.drawCenteredTextWithShadow(textRenderer, "S", x0 + 19, y0 + 14, 0xFF000000);
        text(c, "shooters.mods", x0 + 34, y0 + 8, 0xFFFFFFFF);
        text(c, "łódka  v" + BoatSpeedMod.version(), x0 + 34, y0 + 19, C_DIM);

        int closeX = x0 + W - 10 - 24, by = y0 + 6;
        rr(c, closeX, by, 24, 24, 6, in(mx, my, closeX, by, 24, 24) ? 0xFF262626 : 0xFF161616);
        drawX(c, closeX + 12, by + 12, C_TEXT);

        int startX = closeX - 6 - 64;
        boolean run = running();
        rr(c, startX, by, 64, 24, 6, in(mx, my, startX, by, 64, 24) ? 0xFFFFFFFF : 0xFFEDEDED);
        if (run) drawStop(c, startX + 14, by + 12, 0xFF111111);
        else drawPlay(c, startX + 14, by + 12, 0xFF111111);
        text(c, run ? "Stop" : "Start", startX + 25, by + 8, 0xFF111111);

        int pillW = 128, pillX = startX - 6 - pillW;
        if (pillX > x0 + 124) {
            rr(c, pillX, by, pillW, 24, 6, 0xFF111111);
            rr(c, pillX + 8, by + 10, 4, 4, 2, run ? C_GREEN : 0xFF555555);
            int a = BoatSpeedMod.activeCfg;
            String l1 = AutoPilot.active ? "AUTO" : (a >= 0 && a < BoatSpeedMod.configs.size()
                    ? BoatSpeedMod.configs.get(a).name : "Łódka");
            text(c, textRenderer.trimToWidth(l1, pillW - 24), pillX + 18, by + 3, C_TEXT);
            text(c, textRenderer.trimToWidth(statusLine(), pillW - 24), pillX + 18, by + 13, C_DIM);
        }
    }

    private void renderSidebar(DrawContext c, int mx, int my) {
        text(c, "ŁÓDKA", x0 + 13, y0 + HH + 9, 0xFF5E5E5E);
        for (int i = 0; i < NAV.length; i++) {
            int ix = x0 + 6, iy = y0 + HH + 22 + i * 26, iw = SW - 12;
            boolean sel = i == page;
            if (sel) {
                rr(c, ix, iy, iw, 24, 6, 0xFF1C1C1C);
                c.fill(ix, iy + 6, ix + 2, iy + 18, 0xFFEDEDED);
            } else if (in(mx, my, ix, iy, iw, 24)) {
                rr(c, ix, iy, iw, 24, 6, 0xFF121212);
            }
            int col = sel ? 0xFFFFFFFF : C_DIM;
            switch (i) {
                case 0 -> iconBox(c, ix + 8, iy + 8, col);
                case 1 -> iconGear(c, ix + 8, iy + 8, col);
                case 2 -> iconClock(c, ix + 8, iy + 8, col);
                default -> iconFolder(c, ix + 8, iy + 8, col);
            }
            text(c, NAV[i], ix + 23, iy + 8, col);
        }
    }

    // --- Przedmioty ---

    private boolean featOn(int i) {
        return switch (i) {
            case 0 -> AutoPilot.active;
            case 1 -> BoatSpeedMod.speedEnabled;
            case 2 -> BoatSpeedMod.ghostWalls;
            case 3 -> BoatSpeedMod.showTrail;
            case 4 -> BoatSpeedMod.following;
            default -> BoatSpeedMod.recording;
        };
    }

    private String featSub(int i) {
        return switch (i) {
            case 0 -> AutoPilot.active ? "jedzie sam" : "sam wyznacza trasę";
            case 1 -> String.format("%.2f b/tick", BoatSpeedMod.speed);
            case 2 -> "przez ściany";
            case 3 -> "cienka linia trasy";
            case 4 -> BoatSpeedMod.following ? "jedzie po trasie" : activeName();
            default -> BoatSpeedMod.recording ? BoatSpeedMod.fmt(BoatSpeedMod.recordingElapsedMs()) : "nagraj trasę";
        };
    }

    private void renderItems(DrawContext c, int mx, int my) {
        int lx = cx() + 8, ly = cy() + 8;
        text(c, "Przedmioty", lx, ly, 0xFFFFFFFF);
        text(c, FEAT.length + " funkcji", lx, ly + 11, C_DIM);

        int rows = listRows();
        featScroll = Math.max(0, Math.min(featScroll, Math.max(0, FEAT.length - rows)));
        for (int r = 0; r < rows; r++) {
            int i = featScroll + r;
            if (i >= FEAT.length) break;
            int ry = cy() + 34 + r * (ROW + 2), rw = LW;
            boolean sel = i == feat, on = featOn(i);
            rr(c, lx, ry, rw, ROW, 5, sel ? C_SEL : (in(mx, my, lx, ry, rw, ROW) ? C_CARD_H : C_CARD));
            if (sel) c.fill(lx, ry + 6, lx + 2, ry + ROW - 6, 0xFFEDEDED);
            rr(c, lx + 6, ry + 4, 18, 18, 5, on ? 0xFFEDEDED : 0xFF222222);
            c.drawCenteredTextWithShadow(textRenderer, FEAT[i].substring(0, 1), lx + 15, ry + 9, on ? 0xFF111111 : C_DIM);
            text(c, textRenderer.trimToWidth(featSub(i), rw - 50), lx + 30, ry + 4, C_DIM);
            text(c, FEAT[i], lx + 30, ry + 14, 0xFFFFFFFF);
            if (on) rr(c, lx + rw - 10, ry + 11, 4, 4, 2, C_GREEN);
        }

        int px = cardsX(), pw = cardsW();
        text(c, FEAT[feat], px, cy() + 8, 0xFFFFFFFF);
        text(c, textRenderer.trimToWidth(DESC[feat], pw), px, cy() + 20, C_DIM);
        for (Card k : cards()) drawCard(c, k, mx, my);
    }

    // --- Ustawienia ---

    private void renderSettings(DrawContext c, int mx, int my) {
        text(c, "Ustawienia", cx() + 8, cy() + 8, 0xFFFFFFFF);
        text(c, "ogólne", cx() + 8, cy() + 19, C_DIM);
        for (Card k : cards()) drawCard(c, k, mx, my);
    }

    // --- Historia ---

    private void renderHistory(DrawContext c, int mx, int my) {
        text(c, "Historia", cx() + 8, cy() + 8, 0xFFFFFFFF);
        text(c, BoatSpeedMod.history.size() + " wpisów", cx() + 8, cy() + 19, C_DIM);
        int bw = 56, bx = cx() + cw() - 8 - bw, by = cy() + 8;
        rr(c, bx, by, bw, 18, 5, in(mx, my, bx, by, bw, 18) ? 0xFF262626 : 0xFF1A1A1A);
        c.drawCenteredTextWithShadow(textRenderer, "Wyczyść", bx + bw / 2, by + 5, C_TEXT);

        int rows = Math.max(1, (ch() - 34 - 20) / 12);
        List<String> h = BoatSpeedMod.history;
        histScroll = Math.max(0, Math.min(histScroll, Math.max(0, h.size() - rows)));
        if (h.isEmpty()) text(c, "Brak zdarzeń", cx() + 8, cy() + 38, C_DIM);
        for (int r = 0; r < rows; r++) {
            int i = histScroll + r;
            if (i >= h.size()) break;
            text(c, textRenderer.trimToWidth(h.get(i), cw() - 20), cx() + 10, cy() + 36 + r * 12, r == 0 && histScroll == 0 ? C_TEXT : C_DIM);
        }
    }

    // --- Configi ---

    private void renderConfigs(DrawContext c, int mx, int my) {
        List<BoatSpeedMod.Cfg> list = BoatSpeedMod.configs;
        text(c, "Configi", cx() + 8, cy() + 8, 0xFFFFFFFF);
        text(c, list.size() + " tras", cx() + 8, cy() + 19, C_DIM);
        int bw = 76, bx = cx() + cw() - 8 - bw, by = cy() + 8;
        boolean rec = BoatSpeedMod.recording;
        rr(c, bx, by, bw, 18, 5, in(mx, my, bx, by, bw, 18) ? 0xFF262626 : 0xFF1A1A1A);
        if (rec) drawStop(c, bx + 11, by + 9, C_RED);
        c.drawCenteredTextWithShadow(textRenderer, rec ? "Stop" : "+ Nagraj", bx + bw / 2 + (rec ? 6 : 0), by + 5, C_TEXT);

        int rows = listRows();
        cfgScroll = Math.max(0, Math.min(cfgScroll, Math.max(0, list.size() - rows)));
        if (list.isEmpty()) {
            text(c, "Brak zapisanych tras", cx() + 8, cy() + 40, C_DIM);
            text(c, "Kliknij \"+ Nagraj\" i przejedź trasę.", cx() + 8, cy() + 52, C_DIM);
        }
        for (int r = 0; r < rows; r++) {
            int i = cfgScroll + r;
            if (i >= list.size()) break;
            int rx = cx() + 8, ry = cy() + 34 + r * (ROW + 2), rw = cw() - 16;
            boolean active = i == BoatSpeedMod.activeCfg;
            if (i == renameIdx) {
                bordered(c, rx, ry, rw, ROW, 5, 0xFF0A0A0A, 0xFFEDEDED);
                boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
                if (renameBuf.isEmpty()) {
                    text(c, textRenderer.trimToWidth(list.get(i).name, rw - 20), rx + 8, ry + 9, C_DIM);
                    if (blink) c.fill(rx + 7, ry + 6, rx + 8, ry + ROW - 6, 0xFFFFFFFF);
                } else {
                    String shown = textRenderer.trimToWidth(renameBuf, rw - 20);
                    text(c, shown, rx + 8, ry + 9, 0xFFFFFFFF);
                    if (blink) {
                        int cxp = rx + 8 + textRenderer.getWidth(shown);
                        c.fill(cxp, ry + 6, cxp + 1, ry + ROW - 6, 0xFFFFFFFF);
                    }
                }
                continue;
            }
            boolean hover = in(mx, my, rx, ry, rw, ROW);
            rr(c, rx, ry, rw, ROW, 5, active ? C_SEL : (hover ? C_CARD_H : C_CARD));
            if (active) c.fill(rx, ry + 6, rx + 2, ry + ROW - 6, 0xFFEDEDED);
            String tm = BoatSpeedMod.fmt(list.get(i).frames.size() * 50L);
            int icons = 3 * 20 + 4;
            text(c, textRenderer.trimToWidth(list.get(i).name, rw - icons - 64), rx + 9, ry + 9, active ? 0xFFFFFFFF : C_TEXT);
            textR(c, tm, rx + rw - icons - 4, ry + 9, C_DIM);
            int xx = rx + rw - 22, px2 = xx - 20, gx = px2 - 20, by2 = ry + 4;
            drawPlay(c, gx + 9, by2 + 9, in(mx, my, gx, by2, 18, 18) ? 0xFFFFFFFF : C_GREEN);
            drawPencil(c, px2 + 9, by2 + 9, in(mx, my, px2, by2, 18, 18) ? 0xFFFFFFFF : C_DIM);
            drawX(c, xx + 9, by2 + 9, in(mx, my, xx, by2, 18, 18) ? C_RED : C_DIM);
        }
    }

    private void commitRename() {
        if (renameIdx >= 0) BoatSpeedMod.renameConfig(renameIdx, renameBuf);
        renameIdx = -1;
        renameBuf = "";
    }

    // ---------- kliknięcia ----------

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);

        // koniec edycji nazwy po kliknięciu poza polem
        if (renameIdx >= 0) {
            int r = renameIdx - cfgScroll;
            int rx = cx() + 8, ry = cy() + 34 + r * (ROW + 2), rw = cw() - 16;
            if (page != 3 || !in(mx, my, rx, ry, rw, ROW)) commitRename();
            else return true;
        }

        // nagłówek: zamknij / start
        int closeX = x0 + W - 10 - 24, by = y0 + 6;
        if (in(mx, my, closeX, by, 24, 24)) {
            close();
            return true;
        }
        int startX = closeX - 6 - 64;
        if (in(mx, my, startX, by, 64, 24)) {
            if (running()) {
                stopAll();
            } else {
                AutoPilot.toggle();
                if (AutoPilot.active) close();
            }
            return true;
        }

        // pasek boczny
        for (int i = 0; i < NAV.length; i++) {
            int ix = x0 + 6, iy = y0 + HH + 22 + i * 26, iw = SW - 12;
            if (in(mx, my, ix, iy, iw, 24)) {
                page = i;
                return true;
            }
        }

        switch (page) {
            case 0 -> {
                int lx = cx() + 8;
                int rows = listRows();
                for (int r = 0; r < rows; r++) {
                    int i = featScroll + r;
                    if (i >= FEAT.length) break;
                    int ry = cy() + 34 + r * (ROW + 2);
                    if (in(mx, my, lx, ry, LW, ROW)) {
                        feat = i;
                        return true;
                    }
                }
                for (Card k : cards()) if (clickCard(k, mx, my)) return true;
            }
            case 1 -> {
                for (Card k : cards()) if (clickCard(k, mx, my)) return true;
            }
            case 2 -> {
                int bw = 56, bx = cx() + cw() - 8 - bw, bty = cy() + 8;
                if (in(mx, my, bx, bty, bw, 18)) {
                    BoatSpeedMod.history.clear();
                    return true;
                }
            }
            default -> {
                if (clickConfigs(mx, my)) return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private boolean clickConfigs(double mx, double my) {
        List<BoatSpeedMod.Cfg> list = BoatSpeedMod.configs;
        int bw = 76, bx = cx() + cw() - 8 - bw, bty = cy() + 8;
        if (in(mx, my, bx, bty, bw, 18)) {
            BoatSpeedMod.toggleRecord();
            if (BoatSpeedMod.recording) close();
            return true;
        }
        int rows = listRows();
        for (int r = 0; r < rows; r++) {
            int i = cfgScroll + r;
            if (i >= list.size()) break;
            int rx = cx() + 8, ry = cy() + 34 + r * (ROW + 2), rw = cw() - 16;
            if (!in(mx, my, rx, ry, rw, ROW)) continue;
            int xx = rx + rw - 22, px2 = xx - 20, gx = px2 - 20, by2 = ry + 4;
            if (in(mx, my, gx, by2, 18, 18)) {
                BoatSpeedMod.selectConfig(i);
                BoatSpeedMod.toggleFollow();
                if (BoatSpeedMod.following) close();
            } else if (in(mx, my, px2, by2, 18, 18)) {
                renameIdx = i;
                renameBuf = list.get(i).name;
            } else if (in(mx, my, xx, by2, 18, 18)) {
                BoatSpeedMod.deleteConfig(i);
            } else {
                BoatSpeedMod.selectConfig(i);
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragCard != null) {
            setSlider(dragCard, mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragCard = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        int d = (int) -Math.signum(vertical);
        switch (page) {
            case 0 -> featScroll += d;
            case 2 -> histScroll += d;
            case 3 -> cfgScroll += d;
            default -> {
                return super.mouseScrolled(mx, my, horizontal, vertical);
            }
        }
        return true;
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
