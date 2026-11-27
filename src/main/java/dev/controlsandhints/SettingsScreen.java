package dev.controlsandhints;

import static dev.controlsandhints.Text.*;

import dev.controlsandhints.api.Hint;
import java.util.function.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class SettingsScreen extends Screen {
    private final Screen parent;
    private int page;
    private int index;
    private int columns, columnWidth, rows, left, yStart, maxEntries;

    SettingsScreen(Screen parent) {
        super(t("settings"));
        this.parent = parent;
    }

    @Override protected void init() {
        index = 0;
        columns = width >= 305 ? 2 : 1;
        columnWidth = Math.min(190, (width - 22) / columns);
        rows = Math.max(1, (height - 54 - screenTop()) / 24);
        maxEntries = columns * rows;
        left = (width - columnWidth * columns) / 2;
        yStart = screenTop() + 18;
        int bottom = height - 26;
        int w = Math.min(162, width - 80);
        addRenderableWidget(Button.builder(Component.literal("◀"), b -> change(-1)).bounds(width / 2 - w / 2 - 31, bottom, 28, 20).build());
        addRenderableWidget(Button.builder(t("done"), b -> onClose()).bounds(width / 2 - w / 2, bottom, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("▶"), b -> change(1)).bounds(width / 2 + w / 2 + 3, bottom, 28, 20).build());

        Settings cfg = Settings.current;
        cycle("mode", () -> cfg.mode, value -> cfg.mode = value);
        bool("obvious", () -> cfg.obvious, value -> cfg.obvious = value);
        bool("jokes", () -> cfg.jokes, value -> cfg.jokes = value);
        bool("show_unbound", () -> cfg.showUnbound, value -> cfg.showUnbound = value);
        slider("duration", 1, 60, 1, cfg.duration, value -> cfg.duration = (int) value);
        slider("cooldown", 0, 120, 1, cfg.cooldown, value -> cfg.cooldown = (int) value);
        cycle("position", () -> cfg.position, value -> cfg.position = value);
        cycle("align", () -> cfg.align, value -> cfg.align = value);
        slider("scale", 50, 200, 5, cfg.scale * 100, value -> cfg.scale = value / 100);
        slider("opacity", 0, 100, 5, cfg.opacity * 100, value -> cfg.opacity = value / 100);
        slider("spacing", 0, 12, 1, cfg.spacing, value -> cfg.spacing = (int) value);
        slider("rows", 1, 12, 1, cfg.rows, value -> cfg.rows = (int) value);
        slider("animation", 0, 1000, 25, cfg.animation, value -> cfg.animation = (int) value);
        bool("icons", () -> cfg.icons, value -> cfg.icons = value);
        bool("panel", () -> cfg.panel, value -> cfg.panel = value);
        bool("diagnostics", () -> cfg.diagnostics, value -> cfg.diagnostics = value);
        for (Hint.Kind kind : Hint.Kind.values()) {
            bool("kind." + lower(kind), () -> !cfg.categories.contains(kind), value -> {
                if (value) cfg.categories.remove(kind);
                else cfg.categories.add(kind);
            });
        }
        action("move_panel", () -> minecraft.setScreen(new PositionScreen(this)));
        action("guide", () -> minecraft.setScreen(new GuideScreen(this)));
        action("controls", () -> Integrations.openControls(this));
        action("reset_position", () -> {
            cfg.resetPosition();
            changed();
        });
        action("tutorial", () -> minecraft.setScreen(new WelcomeScreen(this)));
        action("reset_tutorial", () -> {
            cfg.welcomed = false;
            changed();
            minecraft.setScreen(new WelcomeScreen(this));
        });
        action("reset_hints", () -> confirm("reset_hints", () -> {
            cfg.hidden.clear();
            cfg.categories.clear();
            cfg.obvious = false;
            cfg.jokes = true;
            cfg.mode = Settings.Mode.CONTEXT;
            cfg.showUnbound = false;
            cfg.duration = 5;
            cfg.cooldown = 15;
        }));
        action("reset_all", () -> confirm("reset_all", () -> Settings.current = new Settings()));
    }

    private void change(int direction) {
        page = Math.floorMod(page + direction, pageCount());
        rebuildWidgets();
    }

    private int pageCount() { return Math.max(1, (index + maxEntries - 1) / maxEntries); }

    private void changed() {
        Settings.save();
        rebuildWidgets();
    }

    private void confirm(String key, Runnable reset) {
        minecraft.setScreen(new ConfirmScreen(ok -> {
            if (ok) {
                reset.run();
                Settings.save();
            }
            minecraft.setScreen(this);
        }, t(key), t("reset.confirm")));
    }

    private void action(String key, Runnable run) {
        place((x, y, w) -> Button.builder(t(key), b -> run.run()).bounds(x, y, w, 20).build());
    }

    private void bool(String key, BooleanSupplier get, Consumer<Boolean> set) {
        place((x, y, w) -> {
            Button.Builder button = Button.builder(toggle(key, get.getAsBoolean()), b -> {
                set.accept(!get.getAsBoolean());
                b.setMessage(toggle(key, get.getAsBoolean()));
                Settings.save();
            }).bounds(x, y, w, 20);
            if (key.equals("obvious")) button.tooltip(Tooltip.create(t("obvious.desc")));
            return button.build();
        });
    }

    private Component toggle(String key, boolean value) { return t("option", t(key), t(value ? "on" : "off")); }

    private <E extends Enum<E>> void cycle(String key, Supplier<E> get, Consumer<E> set) {
        place((x, y, w) -> Button.builder(t(key + "." + lower(get.get())), b -> {
            set.accept(WelcomeScreen.next(get.get()));
            b.setMessage(t(key + "." + lower(get.get())));
            Settings.save();
        }).bounds(x, y, w, 20).build());
    }

    private void slider(String key, int min, int max, int step, double initial, DoubleConsumer set) {
        place((x, y, w) -> new AbstractSliderButton(x, y, w, 20, t("number." + key, Math.round(initial)),
            (initial - min) / (max - min)) {
            private long last = Math.round(initial);
            private long current() { return min + Math.round(value * (max - min) / step) * step; }
            @Override protected void updateMessage() { setMessage(t("number." + key, current())); }
            @Override protected void applyValue() {
                long next = current();
                if (last == next) return;
                last = next;
                set.accept(next);
                Settings.save();
            }
        });
    }

    private void place(Widget factory) {
        int cell = index++ - page * maxEntries;
        if (cell < 0 || cell >= maxEntries) return;
        addRenderableWidget(factory.make(left + cell % columns * columnWidth + 2,
            yStart + cell / columns * 24, columnWidth - 4));
    }

    @Override public void resize(net.minecraft.client.Minecraft mc, int w, int h) {
        page = 0;
        super.resize(mc, w, h);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, t("settings.page", title, page + 1, pageCount()), width / 2, screenTop(), 0xFFFFFFFF);
    }

    @FunctionalInterface
    private interface Widget { AbstractWidget make(int x, int y, int width); }
}
