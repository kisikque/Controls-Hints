package dev.controlsandhints;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class HintRenderer {
    private List<HintManager.Row> displayed = List.of();
    private long last;
    private float alpha, width, height;

    void clear() {
        displayed = List.of();
        alpha = width = height = 0;
    }

    void render(GuiGraphics g, Font font, List<HintManager.Row> rows, Component joke, long now) {
        Settings cfg = Settings.current;
        float step = cfg.animation == 0 ? 1 : Math.clamp((now - last) / (float) cfg.animation, 0, 1);
        last = now;
        if (!rows.isEmpty()) displayed = rows;
        alpha = Math.clamp(alpha + (rows.isEmpty() ? -step : step), 0, 1);
        if (alpha > 0 && !displayed.isEmpty()) draw(g, font, displayed, cfg, step);
        else displayed = List.of();
        if (joke != null) {
            int center = g.guiWidth() / 2;
            int y = Math.max(5, g.guiHeight() - 67);
            int half = font.width(joke) / 2;
            g.fill(center - half - 4, y - 3, center + half + 5, y + font.lineHeight + 3, 0xB0000000);
            g.drawCenteredString(font, joke, center, y, 0xFFFFFFFF);
        }
    }

    void preview(GuiGraphics g, Font font, List<HintManager.Row> rows) {
        alpha = 1;
        draw(g, font, rows, Settings.current, 1);
    }

    private void draw(GuiGraphics g, Font font, List<HintManager.Row> rows, Settings cfg, float step) {
        int screenWidth = g.guiWidth(), screenHeight = g.guiHeight();
        float scale = (float) cfg.scale;
        int maxWidth = Math.max(40, (int) (screenWidth / scale) - 12);
        int targetWidth = 0;
        int rowHeight = 16 + cfg.spacing;
        for (var row : rows) targetWidth = Math.max(targetWidth, naturalWidth(font, row, cfg));
        targetWidth = Math.min(maxWidth, targetWidth + 8);
        width = ease(width, targetWidth, step);
        int w = Math.round(width);
        boolean bottomCorner = cfg.position == Settings.Position.BOTTOM_RIGHT || cfg.position == Settings.Position.BOTTOM_LEFT;
        boolean overlapsHotbar = screenWidth - Math.max(w, targetWidth) * scale - 6 < screenWidth / 2f + 104;
        int clearance = bottomCorner && overlapsHotbar ? 48 : 0;
        int logicalHeight = (int) ((screenHeight - clearance) / scale);
        int capacity = Math.max(1, (logicalHeight - 14) / rowHeight);
        int count = Math.min(rows.size(), capacity);
        int targetHeight = count * rowHeight + 6 - cfg.spacing;
        height = ease(height, targetHeight, step);
        int h = Math.min(Math.round(height), Math.max(targetHeight, logicalHeight - 12));
        int extentX = Math.max(0, screenWidth - (int) Math.ceil(w * scale) - 12);
        int extentY = Math.max(0, screenHeight - (int) Math.ceil(h * scale) - 12);
        int x = 6 + switch (cfg.position) {
            case TOP_RIGHT, BOTTOM_RIGHT -> extentX;
            case TOP_LEFT, BOTTOM_LEFT -> 0;
            case CUSTOM -> (int) Math.round(cfg.x * extentX);
        };
        int y = 6 + switch (cfg.position) {
            case BOTTOM_RIGHT, BOTTOM_LEFT -> Math.max(0, extentY - clearance);
            case TOP_RIGHT, TOP_LEFT -> 0;
            case CUSTOM -> (int) Math.round(cfg.y * extentY);
        };
        g.enableScissor(x, y, x + (int) Math.ceil(w * scale), y + (int) Math.ceil(h * scale));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        if (cfg.panel) {
            g.fill(0, 0, w, h, tint(0x101013, (float) (cfg.opacity * alpha)));
            g.renderOutline(0, 0, w, h, tint(0x757578, (float) (cfg.opacity * alpha)));
        }
        if (alpha >= 0.025f) {
            for (int i = 0; i < count; i++) drawRow(g, font, rows.get(i), cfg, w, 3 + i * rowHeight);
        }
        g.pose().popPose();
        g.disableScissor();
    }

    private void drawRow(GuiGraphics g, Font font, HintManager.Row row, Settings cfg, int w, int y) {
        int icon = iconWidth(row, cfg);
        int x = cfg.align == Settings.Align.RIGHT ? Math.max(4, w - naturalWidth(font, row, cfg) - 4) : 4;
        int available = Math.max(0, w - x - 4 - icon);
        int actionWidth = Math.min(font.width(row.hint().title()), Math.max(0, available * 2 / 5 - 3));
        int labelWidth = available - actionWidth;
        List<Component> keys = row.keys();
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) {
                g.drawString(font, row.hint().inputMode().symbol(), x, y + 4, tint(0xBBBBBB, alpha));
                x += 9;
                labelWidth -= 9;
            }
            int parts = keys.size() - i;
            int box = Math.min(font.width(keys.get(i)) + 6, (labelWidth - (parts - 1) * 9) / parts);
            if (box < 8) break;
            g.fill(x, y + 1, x + box, y + 14, tint(0x232326, alpha * 0.92f));
            g.renderOutline(x, y + 1, box, 13, tint(0x747477, alpha));
            g.drawString(font, clipped(font, keys.get(i), box - 6), x + 3, y + 4, tint(0xFFFFFF, alpha));
            x += box;
            labelWidth -= box;
        }
        if (icon > 0 && alpha > 0.9f) g.renderItem(row.hint().icon(), x + 3, y);
        x += icon + 4;
        g.drawString(font, clipped(font, row.hint().title(), w - x - 4), x, y + 4, tint(0xEEEEEE, alpha));
    }

    private static String clipped(Font font, Component text, int limit) {
        String value = text.getString();
        if (limit <= 0) return "";
        if (font.width(value) <= limit) return value;
        return font.plainSubstrByWidth(value, Math.max(0, limit - font.width("…"))) + "…";
    }

    private static int naturalWidth(Font font, HintManager.Row row, Settings cfg) {
        int keys = row.keys().stream().mapToInt(key -> font.width(key) + 6).sum() + 9 * (row.keys().size() - 1);
        return keys + iconWidth(row, cfg) + 4 + font.width(row.hint().title());
    }

    private static int iconWidth(HintManager.Row row, Settings cfg) {
        return cfg.icons && !row.hint().icon().isEmpty() ? 19 : 0;
    }

    private static float ease(float current, int target, float step) {
        return current == 0 || Math.abs(current - target) < 0.5f ? target : current + (target - current) * step;
    }

    private static int tint(int color, float alpha) { return (Math.round(alpha * 255) << 24) | color; }
}
