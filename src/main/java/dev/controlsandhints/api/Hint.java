package dev.controlsandhints.api;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Client-side registration. Predicates must be fast, observational and safe on the client thread. */
public record Hint(ResourceLocation id, ResourceLocation action, Component title, Component description,
                   Kind kind, Group group, Priority priority, int specificity, List<Input> inputs,
                   Predicate<Minecraft> available, ItemStack icon, InputMode inputMode) {
    public Hint(ResourceLocation id, ResourceLocation action, Component title, Component description,
                Kind kind, Group group, Priority priority, int specificity, List<Input> inputs,
                Predicate<Minecraft> available, ItemStack icon) {
        this(id, action, title, description, kind, group, priority, specificity, inputs,
            available, icon, InputMode.COMBINATION);
    }
    public Hint {
        Objects.requireNonNull(id);
        Objects.requireNonNull(action);
        Objects.requireNonNull(title);
        Objects.requireNonNull(description);
        Objects.requireNonNull(kind);
        Objects.requireNonNull(group);
        Objects.requireNonNull(priority);
        Objects.requireNonNull(available);
        Objects.requireNonNull(inputMode);
        inputs = List.copyOf(inputs);
        if (inputs.isEmpty()) throw new IllegalArgumentException("At least one input is required");
        icon = icon == null ? ItemStack.EMPTY : icon.copy();
    }

    public enum Kind { BASIC, CONTEXTUAL, MODDED, SYSTEM }
    public enum Group { MAIN, INTERACTION, COMBAT, MAGIC, INVENTORY, TRAVEL, DEVELOPMENT, QUESTS, OTHER }
    public enum Priority { BASIC, LOW, MEDIUM, HIGH }
    public enum InputMode {
        COMBINATION("+"), ALTERNATIVES("/");

        private final String symbol;
        InputMode(String symbol) { this.symbol = symbol; }
        public String symbol() { return symbol; }
        public String separator() { return " " + symbol + " "; }
    }

    /** One binding, combination part or wheel gesture supplied by the action's owner. */
    public record Input(String mapping, Component gesture) {
        public Input {
            if ((mapping == null) == (gesture == null) || (mapping != null && mapping.isBlank())) {
                throw new IllegalArgumentException("Provide exactly one mapping or gesture");
            }
        }
        public static Input key(String name) { return new Input(name, null); }
        public static Input gesture(Component text) { return new Input(null, Objects.requireNonNull(text)); }
    }
}
