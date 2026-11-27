package dev.controlsandhints;

import static dev.controlsandhints.Text.*;
import static dev.controlsandhints.ControlsAndHintsMod.HINTS;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;

final class PositionScreen extends Screen {
    private final Screen parent;
    private final HintRenderer renderer = new HintRenderer();
    private List<HintManager.Row> sample = List.of();
    private boolean dragging;

    PositionScreen(Screen parent) {
        super(t("move_panel"));
        this.parent = parent;
    }

    @Override protected void init() {
        Settings cfg = Settings.current;
        sample = HINTS.catalog(minecraft).stream()
            .filter(h -> h.id().equals(id("shield")) || h.id().equals(id("inventory")) || h.id().equals(id("dismount")))
            .limit(cfg.rows)
            .map(h -> new HintManager.Row(h, HINTS.bindings.labels(h, true))).toList();
        addRenderableWidget(Button.builder(t("done"), b -> onClose()).bounds(width / 2 - 65, height - 26, 130, 20).build());
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        if (button != 0) return false;
        dragging = true;
        move(x, y);
        return true;
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!dragging || button != 0) return super.mouseDragged(x, y, button, dx, dy);
        move(x, y);
        return true;
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (dragging && button == 0) {
            dragging = false;
            Settings.save();
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    private void move(double x, double y) {
        Settings cfg = Settings.current;
        cfg.position = Settings.Position.CUSTOM;
        cfg.x = Math.clamp(x / width, 0, 1);
        cfg.y = Math.clamp((y - 23) / Math.max(1, height - 49), 0, 1);
    }

    @Override public void onClose() {
        Settings.save();
        minecraft.setScreen(parent);
    }

    @Override public void render(GuiGraphics g, int x, int y, float delta) {
        super.render(g, x, y, delta);
        g.drawCenteredString(font, t("position.help"), width / 2, screenTop(), 0xFFFFFFFF);
        if (!sample.isEmpty()) renderer.preview(g, font, sample);
    }
}
