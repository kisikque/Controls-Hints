package dev.controlsandhints;

import dev.controlsandhints.api.Hint;
import java.util.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class Bindings {
    private KeyMapping[] indexed;
    private final Map<String, KeyMapping> names = new HashMap<>();

    void refresh(Minecraft minecraft) {
        KeyMapping[] mappings = minecraft.options.keyMappings;
        if (indexed == mappings) return;
        indexed = mappings;
        names.clear();
        for (KeyMapping mapping : mappings) names.putIfAbsent(mapping.getName(), mapping);
    }

    KeyMapping find(String name) { return names.get(name); }

    boolean exists(Hint hint) {
        return hint.inputs().stream().allMatch(input -> input.mapping() == null || find(input.mapping()) != null);
    }

    boolean bound(Hint hint, boolean showUnbound) {
        if (showUnbound) return true;
        for (Hint.Input input : hint.inputs()) {
            if (input.mapping() != null && find(input.mapping()).isUnbound()) return false;
        }
        return true;
    }

    List<Component> labels(Hint hint, boolean unbound) {
        List<Component> labels = new ArrayList<>();
        for (Hint.Input input : hint.inputs()) {
            if (input.gesture() != null) {
                labels.add(input.gesture());
                continue;
            }
            KeyMapping mapping = find(input.mapping());
            if (mapping == null) return List.of();
            if (mapping.isUnbound() && !unbound) return List.of();
            labels.add(mapping.isUnbound() ? Text.t("unbound") : mapping.getTranslatedKeyMessage());
        }
        return labels;
    }

    boolean conflicts(Hint hint) {
        for (Hint.Input input : hint.inputs()) {
            KeyMapping mapping = find(input.mapping());
            if (mapping == null || mapping.isUnbound()) continue;
            for (KeyMapping other : indexed) {
                if (mapping != other && !other.isUnbound() && (mapping.same(other) || other.same(mapping))) return true;
            }
        }
        return false;
    }
}
