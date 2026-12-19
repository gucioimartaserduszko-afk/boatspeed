package pl.boatspeed;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

public class BoatSpeedScreen extends Screen {
    private ButtonWidget speedBtn, ghostBtn, recBtn, followBtn;

    public BoatSpeedScreen() {
        super(Text.literal("Boat Speed"));
    }

    private static Text label(String name, boolean on) {
        return Text.literal(name + ": " + (on ? "ON" : "OFF"));
    }

    private void refresh() {
        speedBtn.setMessage(label("Boat Speed", BoatSpeedMod.speedEnabled));
        ghostBtn.setMessage(label("Brak kolizji ze ścianami", BoatSpeedMod.ghostWalls));
        recBtn.setMessage(Text.literal(BoatSpeedMod.recording
                ? "Stop nagrywania (" + BoatSpeedMod.frameCount() + ")"
                : "Record (nagraj trasę)"));
        followBtn.setMessage(label("Follow (pętla)", BoatSpeedMod.following));
    }

    @Override
    protected void init() {
        int cx = width / 2 - 110;
        int y = height / 2 - 70;

        speedBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
            BoatSpeedMod.speedEnabled = !BoatSpeedMod.speedEnabled;
            refresh();
        }).dimensions(cx, y, 220, 20).build());

        addDrawableChild(new SpeedSlider(cx, y + 24, 220, 20));

        ghostBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
            BoatSpeedMod.ghostWalls = !BoatSpeedMod.ghostWalls;
            refresh();
        }).dimensions(cx, y + 48, 220, 20).build());

        recBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
            BoatSpeedMod.toggleRecord();
            refresh();
        }).dimensions(cx, y + 72, 220, 20).build());

        followBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
            BoatSpeedMod.toggleFollow();
            refresh();
        }).dimensions(cx, y + 96, 220, 20).build());

        refresh();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 95, 0xFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static class SpeedSlider extends SliderWidget {
        SpeedSlider(int x, int y, int w, int h) {
            super(x, y, w, h, Text.empty(),
                    (BoatSpeedMod.speed - BoatSpeedMod.MIN_SPEED) / (BoatSpeedMod.MAX_SPEED - BoatSpeedMod.MIN_SPEED));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(String.format("Prędkość: %.2f bloków/tick", BoatSpeedMod.speed)));
        }

        @Override
        protected void applyValue() {
            BoatSpeedMod.speed = BoatSpeedMod.MIN_SPEED
                    + (BoatSpeedMod.MAX_SPEED - BoatSpeedMod.MIN_SPEED) * this.value;
        }
    }
}
