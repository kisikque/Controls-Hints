package dev.controlsandhints;

import static dev.controlsandhints.Text.*;
import static dev.controlsandhints.ControlsAndHintsMod.HINTS;

import dev.controlsandhints.api.Hint;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class WelcomeScreen extends Screen {
    private final Screen parent;
    private final List<Component> actions = new ArrayList<>();
    private int panelTop, optionsTop, buttonsTop, visibleActions;

    WelcomeScreen(Screen parent) {
        super(t("name"));
        this.parent = parent;
    }

    @Override protected void init() {
        int w = Math.min(350, width - 16), x = (width - w) / 2;
        Settings cfg = Settings.current;
        buildPreview();
        int welcomeLines = font.split(t("welcome"), w - 10).size();
        int contentHeight = 140 + welcomeLines * 10;
        visibleActions = Math.clamp((height - screenTop() - contentHeight - 8) / 10, 0, actions.size());
        panelTop = Math.max(screenTop(), (height - contentHeight - 10 * visibleActions) / 2);
        optionsTop = panelTop + 28 + 10 * welcomeLines;
        buttonsTop = optionsTop + 47 + 10 * visibleActions;
        int y = optionsTop;
        addRenderableWidget(Button.builder(obvious(), button -> {
            cfg.obvious = !cfg.obvious;
            button.setMessage(obvious());
            Settings.save();
        }).bounds(x, y, w, 20).tooltip(net.minecraft.client.gui.components.Tooltip.create(t("obvious.desc"))).build());
        int gap = 4, half = (w - gap) / 2;
        addRenderableWidget(Button.builder(t("mode." + lower(cfg.mode)), button -> {
            cfg.mode = next(cfg.mode);
            button.setMessage(t("mode." + lower(cfg.mode)));
            Settings.save();
        }).bounds(x, y + 22, half, 20).build());
        addRenderableWidget(Button.builder(t("position." + lower(cfg.position)), button -> {
            cfg.position = next(cfg.position);
            button.setMessage(t("position." + lower(cfg.position)));
            Settings.save();
        }).bounds(x + half + gap, y + 22, half, 20).build());
        int bottom = buttonsTop;
        addRenderableWidget(Button.builder(t("controls"), b -> Integrations.openControls(this)).bounds(x, bottom, half, 20).build());
        addRenderableWidget(Button.builder(t("guide"), b -> minecraft.setScreen(new GuideScreen(this)))
            .bounds(x + half + gap, bottom, half, 20).build());
        addRenderableWidget(Button.builder(t("continue"), b -> onClose()).bounds(x, bottom + 22, half, 20).build());
        addRenderableWidget(Button.builder(t("never"), b -> finish()).bounds(x + half + gap, bottom + 22, half, 20).build());
        addRenderableWidget(Button.builder(t("start"), b -> finish()).bounds(x, bottom + 44, w, 20).build());
    }

    private void buildPreview() {
        actions.clear();
        var catalog = HINTS.catalog(minecraft);
        for (String id : List.of("move", "inventory", "break")) {
            catalog.stream().filter(hint -> hint.id().equals(id(id))).findFirst().ifPresent(this::addAction);
        }
        catalog.stream().filter(hint -> (hint.kind() == Hint.Kind.CONTEXTUAL || hint.kind() == Hint.Kind.MODDED)
            && HINTS.available(hint, minecraft)).limit(3).forEach(this::addAction);
    }

    private void addAction(Hint hint) {
        String keys = HINTS.bindings.labels(hint, true).stream().map(Component::getString)
            .collect(java.util.stream.Collectors.joining(hint.inputMode().separator()));
        actions.add(t("welcome.action", keys, hint.title()));
    }

    private Component obvious() { return t("option", t("obvious"), t(Settings.current.obvious ? "on" : "off")); }

    private void finish() {
        Settings.current.welcomed = true;
        Settings.save();
        onClose();
    }

    @Override public void onClose() { minecraft.setScreen(parent); }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g, mouseX, mouseY, delta);
        int w = Math.min(350, width - 16);
        int x = (width - w) / 2 - 5;
        int panelHeight = buttonsTop - panelTop + 69;
        g.fill(x, panelTop, x + w + 10, panelTop + panelHeight, 0xDD181818);
        g.renderOutline(x, panelTop, w + 10, panelHeight, 0xFF767676);
        g.drawCenteredString(font, title, width / 2, panelTop + 7, 0xFFFFFFFF);
        int y = panelTop + 21;
        for (var line : font.split(t("welcome"), w - 10)) {
            g.drawCenteredString(font, line, width / 2, y, 0xFFDDDDDD);
            y += 10;
        }
        y = optionsTop + 44;
        for (int i = 0; i < visibleActions; i++) {
            String action = font.plainSubstrByWidth(actions.get(i).getString(), w - 10);
            g.drawCenteredString(font, action, width / 2, y, 0xFFCCCCCC);
            y += 10;
        }
        for (var child : children()) {
            if (child instanceof Button button) button.render(g, mouseX, mouseY, delta);
        }
    }

    static <E extends Enum<E>> E next(E current) {
        E[] values = current.getDeclaringClass().getEnumConstants();
        return values[(current.ordinal() + 1) % values.length];
    }
}
