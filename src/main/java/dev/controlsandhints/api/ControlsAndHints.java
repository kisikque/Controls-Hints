package dev.controlsandhints.api;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;

public final class ControlsAndHints {
    private static final List<Hint> HINTS = new CopyOnWriteArrayList<>();
    private static final List<Predicate<Minecraft>> SUPPRESSORS = new CopyOnWriteArrayList<>();

    private ControlsAndHints() {}

    public static synchronized void register(Hint hint) {
        if (HINTS.stream().anyMatch(registered -> registered.id().equals(hint.id()))) {
            LogUtils.getLogger().warn("Duplicate Controls & Hints definition: {}", hint.id());
            return;
        }
        HINTS.add(hint);
    }

    public static void suppressWhen(Predicate<Minecraft> predicate) {
        SUPPRESSORS.add(java.util.Objects.requireNonNull(predicate));
    }

    public static List<Hint> hints() { return List.copyOf(HINTS); }
    public static List<Predicate<Minecraft>> suppressors() { return List.copyOf(SUPPRESSORS); }
}
