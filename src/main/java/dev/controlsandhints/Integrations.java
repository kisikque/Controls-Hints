package dev.controlsandhints;

import static dev.controlsandhints.Text.*;
import static dev.controlsandhints.api.Hint.Group.*;
import static dev.controlsandhints.api.Hint.Priority.*;

import com.mojang.logging.LogUtils;
import dev.controlsandhints.api.ControlsAndHints;
import dev.controlsandhints.api.Hint;
import java.lang.reflect.*;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

final class Integrations {
    private static Constructor<?> studious;
    private static final String IRON = "io.redspace.ironsspellbooks.";

    static void register() {
        load("studiouskeybinds", () -> studious = Class.forName(
            "com.studiousgoose.keybinds.client.KeyboardScreen").getConstructor(Screen.class));
        load("irons_spellbooks", Integrations::iron);
        load("sophisticatedbackpacks", Integrations::backpacks);
        load("puffish_skills", () -> add("skills", "skills", "key.puffish_skills.open", DEVELOPMENT, LOW, mc -> true));
        load("ftbquests", Integrations::quests);
    }

    static void openControls(Screen parent) {
        Minecraft mc = Minecraft.getInstance();
        if (studious != null) {
            try {
                mc.setScreen((Screen) studious.newInstance(parent));
                return;
            } catch (ReflectiveOperationException | LinkageError e) {
                LogUtils.getLogger().warn("Could not open Studious Keybinds", e);
                studious = null;
            }
        }
        mc.setScreen(new ControlsScreen(parent, mc.options));
    }

    private static void quests() throws ReflectiveOperationException {
        Class<?> questFile = Class.forName("dev.ftb.mods.ftbquests.client.ClientQuestFile");
        Method exists = questFile.getMethod("exists");
        Method instance = questFile.getMethod("getInstance");
        Method isDisabled = questFile.getMethod("isDisableGui");
        Method canEdit = questFile.getMethod("canEdit");
        add("quests", "quests", "key.ftbquests.quests", QUESTS, LOW, mc -> {
            if (!(boolean) call(exists, null)) return false;
            Object file = call(instance, null);
            return file != null && (!(boolean) call(isDisabled, file) || (boolean) call(canEdit, file));
        });
    }

    private static void backpacks() throws ReflectiveOperationException {
        String name = "net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider";
        Class<?> provider = Class.forName(name);
        Class<?> consumer = Class.forName(name + "$BackpackInventorySlotConsumer");
        Method getter = provider.getMethod("get");
        Method find = provider.getMethod("runOnBackpacks", Player.class, consumer);
        Object accept = Proxy.newProxyInstance(consumer.getClassLoader(), new Class<?>[]{consumer}, (self, method, args) ->
            switch (method.getName()) {
                case "accept" -> true;
                case "toString" -> "Controls & Hints backpack probe";
                case "hashCode" -> System.identityHashCode(self);
                case "equals" -> self == args[0];
                default -> throw new UnsupportedOperationException(method.toString());
            });
        add("backpack", "backpack", "key.sophisticatedbackpacks.open_backpack", INVENTORY, HIGH,
            mc -> Boolean.TRUE.equals(call(find, call(getter, null), mc.player, accept)));
    }

    private static void iron() throws ReflectiveOperationException {
        Class<?> client = Class.forName(IRON + "player.ClientMagicData");
        Method manager = client.getMethod("getSpellSelectionManager");
        Class<?> spells = manager.getReturnType();
        Method count = spells.getMethod("getSpellCount");
        Method selected = spells.getMethod("getSelectedSpellData");
        Method slot = spells.getMethod("getSpellSlot", int.class);
        Field slotData = slot.getReturnType().getField("spellData");
        Class<?> data = selected.getReturnType();
        Object empty = data.getField("EMPTY").get(null);
        Method spellOf = data.getMethod("getSpell");
        Method cooldown = client.getMethod("getCooldownPercent", spellOf.getReturnType());
        Method casting = client.getMethod("isCasting");
        Predicate<Minecraft> hasSpells = mc -> {
            Object current = call(manager, null);
            return current != null && (int) call(count, current) > 0;
        };
        String key = "key.irons_spellbooks.";
        add("cast", "cast", key + "spellbook_cast", MAGIC, HIGH, mc -> {
            Object current = call(manager, null);
            return current != null && canCast(call(selected, current), empty, spellOf, cooldown, casting);
        });
        add("wheel", "wheel", key + "spell_wheel", MAGIC, MEDIUM, hasSpells);
        add("wheel_toggle", "wheel_toggle", key + "spell_wheel_toggle", MAGIC, MEDIUM, hasSpells);
        registerHint("spell_scroll", "spell_scroll", key + "spell_bar_modifier", MAGIC, MEDIUM,
            List.of(Hint.Input.key(key + "spell_bar_modifier"), Hint.Input.gesture(t("wheel"))),
            mc -> {
                Object current = call(manager, null);
                return current != null && (int) call(count, current) > 1;
            });
        for (int i = 0; i < 15; i++) {
            int index = i;
            add("quick_" + (i + 1), "quick_" + (i + 1), key + "spell_quick_cast_" + (i + 1), MAGIC, LOW, mc -> {
                Object current = call(manager, null);
                Object option = current == null ? null : call(slot, current, index);
                if (option == null) return false;
                try {
                    return canCast(slotData.get(option), empty, spellOf, cooldown, casting);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        Class<?> wheel = Class.forName(IRON + "gui.overlays.SpellWheelOverlay");
        Field instance = wheel.getField("instance");
        Field active = wheel.getField("active");
        ControlsAndHints.suppressWhen(mc -> {
            try {
                Object overlay = instance.get(null);
                return overlay != null && active.getBoolean(overlay);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static boolean canCast(Object data, Object empty, Method spell, Method cooldown, Method casting) {
        return data != null && data != empty && !(boolean) call(casting, null)
            && (float) call(cooldown, null, call(spell, data)) <= 0;
    }

    private static void add(String id, String action, String key, Hint.Group group, Hint.Priority priority,
                            Predicate<Minecraft> available) {
        registerHint(id, action, key, group, priority, List.of(Hint.Input.key(key)), available);
    }

    private static void registerHint(String id, String action, String key, Hint.Group group, Hint.Priority priority,
                                     List<Hint.Input> inputs, Predicate<Minecraft> available) {
        Component fallback = id.startsWith("quick_") ? t("quick", id.substring(6)) : t("hint." + id);
        Component label = id.equals("spell_scroll") ? fallback : Text.preferTranslation(key, fallback);
        ControlsAndHints.register(new Hint(id(id), id(action), label,
            t(id.startsWith("quick_") ? "quick.desc" : "hint." + id + ".desc"),
            Hint.Kind.MODDED, group, priority, 0, inputs, available, ItemStack.EMPTY));
    }

    private static Object call(Method method, Object receiver, Object... arguments) {
        try {
            return method.invoke(receiver, arguments);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(method.toString(), e);
        }
    }

    private static void load(String mod, Loader loader) {
        if (!ModList.get().isLoaded(mod)) return;
        try {
            loader.run();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LogUtils.getLogger().warn("Could not initialize Controls & Hints adapter for {}", mod, e);
        }
    }

    @FunctionalInterface
    private interface Loader { void run() throws ReflectiveOperationException; }
}
