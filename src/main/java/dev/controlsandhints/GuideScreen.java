package dev.controlsandhints;

import static dev.controlsandhints.Text.*;
import static dev.controlsandhints.ControlsAndHintsMod.HINTS;

import dev.controlsandhints.api.Hint;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

final class GuideScreen extends Screen {
    private final Screen parent;
    private final List<Hint.Group> groups = new ArrayList<>();
    private EditBox search;
    private Button category;
    private Component empty = t("no_results");
    private String query = "";
    private Hint.Group group;
    private int offset;
    private int pageSize;
    private boolean rebuilding;

    GuideScreen(Screen parent) {
        super(t("guide"));
        this.parent = parent;
    }

    @Override protected void init() {
        rebuilding = true;
        int w = Math.min(420, width - 16), x = (width - w) / 2;
        var catalog = HINTS.catalog(minecraft);
        groups.clear();
        for (Hint.Group candidate : Hint.Group.values()) {
            if (catalog.stream().anyMatch(h -> h.group() == candidate)) groups.add(candidate);
        }
        int top = screenTop();
        search = new EditBox(font, x, top + 17, w / 2 - 2, 20, t("search"));
        search.setHint(t("search"));
        search.setValue(query);
        search.setResponder(value -> {
            if (rebuilding) return;
            query = value;
            offset = 0;
            refreshRows();
        });
        addRenderableWidget(search);
        category = addRenderableWidget(Button.builder(groupLabel(), b -> {
            int index = groups.indexOf(group);
            group = index + 1 >= groups.size() ? null : groups.get(index + 1);
            category.setMessage(groupLabel());
            offset = 0;
            refreshRows();
        }).bounds(x + w / 2 + 2, top + 17, w - w / 2 - 2, 20).build());
        setInitialFocus(search);
        pageSize = Math.max(1, (height - 98 - top) / 23);
        rebuilding = false;
        populate();
    }

    private Component groupLabel() { return t(group == null ? "all_groups" : "group." + lower(group)); }

    private void refreshRows() {

        int cursor = search.getCursorPosition();
        boolean focused = getFocused() == search;
        clearWidgets();
        init();
        if (!focused) setFocused(null);

        search.setCursorPosition(cursor);
    }

    private void populate() {
        int w = Math.min(420, width - 16), x = (width - w) / 2;
        List<Hint> matches = HINTS.catalog(minecraft).stream()
            .filter(h -> group == null || h.group() == group)
            .filter(h -> matches(h, query.toLowerCase(Locale.ROOT).trim()))
            .sorted(Comparator.comparing(Hint::group).thenComparing(h -> h.title().getString()))
            .toList();
        offset = Math.clamp(offset, 0, Math.max(0, matches.size() - pageSize));
        empty = matches.isEmpty() ? t("no_results") : null;
        int end = Math.min(offset + pageSize, matches.size());
        for (int i = offset; i < end; i++) {
            Hint hint = matches.get(i);
            int y = screenTop() + 41 + (i - offset) * 23;
            String keys = keys(hint);
            boolean conflict = HINTS.bindings.conflicts(hint);
            Component full = t("guide.row", keys, hint.title(), conflict ? " ⚠" : "");
            Component tooltip = t("guide.details", hint.title(), keys, hint.description(),
                t("group." + lower(hint.group())), conflict ? t("conflict") : Component.empty());
            String label = full.getString();
            if (font.width(label) > w - 77) label = font.plainSubstrByWidth(label, w - 84) + "…";
            addRenderableWidget(Button.builder(Component.literal(label), b -> minecraft.setScreen(new net.minecraft.client.gui.screens.AlertScreen(() -> minecraft.setScreen(this), hint.title(), tooltip))).bounds(x, y, w - 67, 20)
                .tooltip(Tooltip.create(tooltip)).build());
            addRenderableWidget(Button.builder(hiddenLabel(hint), b -> {
                Set<String> hidden = Settings.current.hidden;
                String id = hint.id().toString();
                if (!hidden.remove(id)) hidden.add(id);
                b.setMessage(hiddenLabel(hint));
                Settings.save();
            }).bounds(x + w - 64, y, 64, 20).build());
        }
        int bottom = height - 49;
        Button prev = addRenderableWidget(Button.builder(Component.literal("▲"), b -> scroll(-pageSize))
            .bounds(x, bottom, 30, 20).build());
        Button next = addRenderableWidget(Button.builder(Component.literal("▼"), b -> scroll(pageSize))
            .bounds(x + w - 30, bottom, 30, 20).build());
        prev.active = offset > 0;
        next.active = end < matches.size();
        int half = (w - 8) / 3;
        addRenderableWidget(Button.builder(t("controls"), b -> Integrations.openControls(this)).bounds(x, height - 25, half, 20).build());
        addRenderableWidget(Button.builder(t("settings"), b -> minecraft.setScreen(new SettingsScreen(this)))
            .bounds(x + half + 4, height - 25, half, 20).build());
        addRenderableWidget(Button.builder(t("done"), b -> onClose()).bounds(x + 2 * (half + 4), height - 25, half, 20).build());
    }

    private String keys(Hint hint) {
        return HINTS.bindings.labels(hint, true).stream().map(Component::getString)
            .collect(java.util.stream.Collectors.joining(hint.inputMode().separator()));
    }

    private boolean matches(Hint hint, String term) {
        return hint.title().getString().toLowerCase(Locale.ROOT).contains(term) ||
            hint.description().getString().toLowerCase(Locale.ROOT).contains(term) ||
            keys(hint).toLowerCase(Locale.ROOT).contains(term);
    }

    private Component hiddenLabel(Hint hint) {
        return t(Settings.current.hidden.contains(hint.id().toString()) ? "show" : "hide");
    }

    private void scroll(int delta) {
        offset = Math.max(0, offset + delta);
        refreshRows();
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical != 0) scroll(vertical > 0 ? -1 : 1);
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_PAGE_UP) {
            scroll(key == GLFW.GLFW_KEY_PAGE_DOWN ? pageSize : -pageSize);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }

    @Override public void render(GuiGraphics g, int x, int y, float delta) {
        super.render(g, x, y, delta);
        g.drawCenteredString(font, title, width / 2, screenTop(), 0xFFFFFFFF);
        if (empty != null) g.drawCenteredString(font, empty, width / 2, height / 2, 0xFFCCCCCC);
    }
}
