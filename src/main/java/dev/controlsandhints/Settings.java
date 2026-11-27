package dev.controlsandhints;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import dev.controlsandhints.api.Hint.Kind;
import java.nio.file.*;
import java.util.HashSet;
import java.util.Set;
import net.neoforged.fml.loading.FMLPaths;

final class Settings {
    enum Mode { CONTEXT, TIMED, OFF }
    enum Position { BOTTOM_RIGHT, BOTTOM_LEFT, TOP_RIGHT, TOP_LEFT, CUSTOM }
    enum Align { LEFT, RIGHT }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("controlsandhints.json");
    private static final java.util.concurrent.Executor WRITER = new java.util.concurrent.ThreadPoolExecutor(
        0, 1, 1, java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<>(),
        task -> new Thread(task, "Controls & Hints config"));

    static Settings current = load();

    boolean welcomed;
    boolean obvious;
    boolean jokes = true;
    boolean jokeSeen;
    Mode mode = Mode.CONTEXT;
    Position position = Position.BOTTOM_RIGHT;
    Align align = Align.LEFT;
    double x = 0.85, y = 0.75, scale = 1, opacity = 0.65;
    int spacing = 2, rows = 5, animation = 180, duration = 5, cooldown = 15;
    boolean icons = true, panel = true, showUnbound, diagnostics;
    Set<String> hidden = new HashSet<>();
    Set<Kind> categories = new HashSet<>();

    private static Settings load() {
        if (!Files.isRegularFile(FILE)) return new Settings();
        try (var reader = Files.newBufferedReader(FILE)) {
            Settings loaded = GSON.fromJson(reader, Settings.class);
            if (loaded != null) {
                loaded.normalize();
                return loaded;
            }
        } catch (Exception error) {
            LogUtils.getLogger().warn("Could not load {}", FILE, error);
        }
        return new Settings();
    }

    static void save() {
        String snapshot = GSON.toJson(current);
        WRITER.execute(() -> {
            Path temporary = FILE.resolveSibling(FILE.getFileName() + ".tmp");
            try {
                Files.createDirectories(FILE.getParent());
                Files.writeString(temporary, snapshot);
                try {
                    Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception error) {
                LogUtils.getLogger().warn("Could not save {}", FILE, error);
            }
        });
    }

    void resetPosition() {
        position = Position.BOTTOM_RIGHT;
        x = 0.85;
        y = 0.75;
    }

    private void normalize() {
        if (mode == null) mode = Mode.CONTEXT;
        if (position == null) position = Position.BOTTOM_RIGHT;
        if (align == null) align = Align.LEFT;
        if (hidden == null) hidden = new HashSet<>();
        if (categories == null) categories = new HashSet<>();
        x = clamp(x, 0, 1, 0.85);
        y = clamp(y, 0, 1, 0.75);
        scale = clamp(scale, 0.5, 2, 1);
        opacity = clamp(opacity, 0, 1, 0.65);
        spacing = Math.clamp(spacing, 0, 12);
        rows = Math.clamp(rows, 1, 12);
        animation = Math.clamp(animation, 0, 1000);
        duration = Math.clamp(duration, 1, 60);
        cooldown = Math.clamp(cooldown, 0, 120);
    }

    private static double clamp(double value, double low, double high, double fallback) {
        return Double.isFinite(value) ? Math.clamp(value, low, high) : fallback;
    }
}
