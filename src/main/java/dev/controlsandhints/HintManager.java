package dev.controlsandhints;

import com.mojang.logging.LogUtils;
import dev.controlsandhints.api.ControlsAndHints;
import dev.controlsandhints.api.Hint;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.multiplayer.ClientLevel;

final class HintManager {
    record Row(Hint hint, List<Component> keys) {}
    enum State { UNAVAILABLE, AVAILABLE, DISPLAYED, SUPPRESSED, HIDDEN }
    private static final long GRACE = 160;
    private static final Comparator<Hint> SPECIFIC = Comparator.comparingInt(Hint::specificity)
        .thenComparing(Hint::priority);
    private static final Comparator<Hint> ORDER = Comparator.comparing(Hint::priority).reversed()
        .thenComparing(Comparator.comparingInt(Hint::specificity).reversed());

    final Bindings bindings = new Bindings();
    private final Set<ResourceLocation> failed = new HashSet<>();
    private final Set<Predicate<Minecraft>> failedSuppressors = new HashSet<>();
    private final Map<ResourceLocation, Long> seen = new HashMap<>();
    private final Map<ResourceLocation, Long> shown = new HashMap<>();
    private final Map<ResourceLocation, Long> expires = new HashMap<>();
    private final Map<ResourceLocation, State> states = new HashMap<>();
    private List<Hint> catalog = List.of();
    private List<Row> rows = List.of();
    private ClientLevel level;
    private Settings.Mode mode;
    private boolean suppressed, wasObvious;
    private long nextScan, jokeUntil;
    private Component joke;
    private long scans, nanos, nextDiagnostic;

    List<Hint> catalog(Minecraft mc) {
        bindings.refresh(mc);
        List<Hint> registered = ControlsAndHints.hints();
        if (!catalog.equals(registered)) catalog = registered;
        for (Hint hint : catalog) {
            if (!bindings.exists(hint) && failed.add(hint.id())) {
                LogUtils.getLogger().warn("Controls & Hints binding missing for {}", hint.id());
            }
        }
        return catalog.stream().filter(bindings::exists).toList();
    }

    void update(Minecraft mc, long now, boolean manual) {
        if (level != mc.level || mode != Settings.current.mode || wasObvious != Settings.current.obvious) {
            level = mc.level;
            mode = Settings.current.mode;
            wasObvious = Settings.current.obvious;
            seen.clear();
            shown.clear();
            expires.clear();
            rows = List.of();
            nextScan = 0;
            jokeUntil = 0;
        }
        boolean blocked = mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null ||
            mc.options.hideGui || mc.isPaused() || !mc.player.isAlive();
        if (blocked) {
            suppress();
            return;
        }
        if (!manual && mode == Settings.Mode.OFF) {
            rows = List.of();
            suppressed = false;
            return;
        }
        if (now < nextScan) return;
        nextScan = now + 100;
        for (var condition : ControlsAndHints.suppressors()) {
            if (failedSuppressors.contains(condition)) continue;
            try {
                if (condition.test(mc)) {
                    suppress();
                    return;
                }
            } catch (RuntimeException | LinkageError ex) {
                failedSuppressors.add(condition);
                LogUtils.getLogger().warn("Controls & Hints suppression adapter failed", ex);
            }
        }
        suppressed = false;
        long start = System.nanoTime();
        Settings cfg = Settings.current;
        Map<ResourceLocation, Hint> candidates = new LinkedHashMap<>();
        for (Hint hint : catalog(mc)) {
            if (hidden(hint)) {
                states.put(hint.id(), State.HIDDEN);
                continue;
            }
            if (mc.player.isSpectator() || !bindings.bound(hint, cfg.showUnbound)) {
                states.put(hint.id(), State.UNAVAILABLE);
                continue;
            }
            boolean available = available(hint, mc);
            states.put(hint.id(), available ? State.AVAILABLE : State.UNAVAILABLE);
            if (available) candidates.merge(hint.action(), hint, (a, b) -> SPECIFIC.compare(a, b) >= 0 ? a : b);
        }
        seen.entrySet().removeIf(entry -> now - entry.getValue() > GRACE && !candidates.containsKey(entry.getKey()));
        List<Row> next = new ArrayList<>();
        List<Hint> ordered = candidates.values().stream().sorted(ORDER).toList();
        for (Hint hint : ordered) {
            var action = hint.action();
            Long previous = seen.put(action, now);
            List<Component> keys = bindings.labels(hint, cfg.showUnbound);
            if (keys.isEmpty()) continue;
            if (mode == Settings.Mode.TIMED && previous == null) {
                long last = shown.getOrDefault(action, Long.MIN_VALUE / 2);
                if (now - last >= cfg.cooldown * 1000L && next.size() < cfg.rows && fits(next, hint)) {
                    expires.put(action, now + cfg.duration * 1000L);
                    shown.put(action, now);
                }
            }
            boolean visible = manual || mode == Settings.Mode.CONTEXT ||
                (mode == Settings.Mode.TIMED && now < expires.getOrDefault(action, 0L));
            if (visible && next.size() < cfg.rows && fits(next, hint)) {
                states.put(hint.id(), State.DISPLAYED);
                next.add(new Row(hint, keys));
            }
        }
        // Keep a recently lost row through a single missed context scan.
        if (mode != Settings.Mode.OFF || manual) {
            for (Row row : rows) {
                ResourceLocation action = row.hint.action();
                if (next.size() >= cfg.rows) break;
                if (!candidates.containsKey(action) && seen.containsKey(action) && !hidden(row.hint) &&
                    (manual || mode == Settings.Mode.CONTEXT || now < expires.getOrDefault(action, 0L))) {
                    next.add(row);
                    states.put(row.hint.id(), State.DISPLAYED);
                }
            }
        }
        rows = List.copyOf(next);
        if (cfg.jokes && !cfg.jokeSeen && rows.stream().anyMatch(row -> row.hint.id().equals(Text.id("move"))) &&
            !mc.options.keyUp.isUnbound()) {
            cfg.jokeSeen = true;
            joke = Text.t("joke", mc.options.keyUp.getTranslatedKeyMessage());
            jokeUntil = now + 4000;
            Settings.save();
        }
        if (cfg.diagnostics) {
            scans++;
            nanos += System.nanoTime() - start;
            if (now >= nextDiagnostic) {
                LogUtils.getLogger().info("Controls & Hints: {} definitions, {} rows, {} µs/scan over {} scans",
                    catalog.size(), rows.size(), nanos / scans / 1000, scans);
                nextDiagnostic = now + 10000;
                scans = nanos = 0;
            }
        }
    }

    private static boolean fits(List<Row> rows, Hint hint) {
        return hint.kind() != Hint.Kind.BASIC || rows.stream().filter(row -> row.hint.kind() == Hint.Kind.BASIC).count() < 2;
    }

    boolean available(Hint hint, Minecraft mc) {
        if (mc.player == null || mc.level == null) return false;
        try {
            return hint.available().test(mc);
        } catch (RuntimeException | LinkageError ex) {
            if (failed.add(hint.id())) LogUtils.getLogger().warn("Controls & Hints predicate failed for {}", hint.id(), ex);
            return false;
        }
    }

    static boolean hidden(Hint hint) {
        Settings cfg = Settings.current;
        return (!cfg.obvious && hint.kind() == Hint.Kind.BASIC) || cfg.categories.contains(hint.kind()) ||
            cfg.hidden.contains(hint.id().toString());
    }

    private void suppress() {
        if (!suppressed) {
            rows.forEach(row -> states.put(row.hint.id(), State.SUPPRESSED));
            rows = List.of();
            nextScan = 0;
        }
        suppressed = true;
    }

    void invalidate() { nextScan = 0; }
    boolean suppressed() { return suppressed; }
    List<Row> rows() { return rows; }
    Component joke(long now) { return !suppressed && Settings.current.jokes && now < jokeUntil ? joke : null; }
}
