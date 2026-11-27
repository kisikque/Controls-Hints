package dev.controlsandhints;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import dev.controlsandhints.api.ControlsAndHints;
import dev.controlsandhints.api.Hint;
import java.nio.file.*;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.fml.loading.FMLPaths;

final class JsonRules {
    /** Read once at client setup, outside of world ticks. */
    static void load() {
        Path folder = FMLPaths.CONFIGDIR.get().resolve("controlsandhints/rules");
        if (!Files.isDirectory(folder)) return;
        try (var files = Files.list(folder)) {
            files.filter(path -> path.toString().endsWith(".json")).sorted().forEach(JsonRules::loadFile);
        } catch (Exception ex) {
            LogUtils.getLogger().warn("Could not list {}", folder, ex);
        }
    }

    private static void loadFile(Path path) {
        try (var reader = Files.newBufferedReader(path)) {
            JsonElement root = JsonParser.parseReader(reader);
            Iterable<JsonElement> definitions = root.isJsonArray() ? root.getAsJsonArray() : List.of(root);
            int index = 0;
            for (JsonElement element : definitions) {
                String id = path.getFileName() + "#" + ++index;
                try {
                    JsonObject rule = element.getAsJsonObject();
                    id = required(rule, "id");
                    register(rule, ResourceLocation.parse(id));
                } catch (RuntimeException ex) {
                    LogUtils.getLogger().warn("Invalid Controls & Hints rule {} in {}: {}", id, path, ex.toString());
                }
            }
        } catch (Exception ex) {
            LogUtils.getLogger().warn("Invalid Controls & Hints file {}", path, ex);
        }
    }

    private static void register(JsonObject rule, ResourceLocation id) {
        String binding = required(rule, "binding");
        String title = value(rule, "title", binding);
        Component label = rule.has("translation")
            ? Component.translatableWithFallback(required(rule, "translation"), title)
            : rule.has("title") ? Component.literal(title) : Component.translatable(binding);
        JsonObject condition = rule.getAsJsonObject("when");
        if (condition == null || condition.size() == 0 ||
            !condition.keySet().stream().allMatch(List.of("item", "slot", "block")::contains) ||
            (condition.has("slot") && !condition.has("item"))) throw new IllegalArgumentException("Invalid when object");
        Predicate<Minecraft> available = mc -> true;
        if (condition.has("item")) {
            var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(required(condition, "item"))).orElseThrow();
            String slot = value(condition, "slot", "hand");
            if (slot.equals("hand")) {
                available = mc -> mc.player.getMainHandItem().is(item) || mc.player.getOffhandItem().is(item);
            } else {
                EquipmentSlot equipment = Arrays.stream(EquipmentSlot.values())
                    .filter(candidate -> candidate.getName().equals(slot)).findFirst().orElseThrow();
                available = mc -> mc.player.getItemBySlot(equipment).is(item);
            }
        }
        if (condition.has("block")) {
            var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(required(condition, "block"))).orElseThrow();
            available = available.and(mc -> mc.hitResult instanceof BlockHitResult hit &&
                hit.getType() == HitResult.Type.BLOCK && mc.level.getBlockState(hit.getBlockPos()).is(block));
        }
        ItemStack icon = rule.has("icon") ? new ItemStack(BuiltInRegistries.ITEM
            .getOptional(ResourceLocation.parse(required(rule, "icon"))).orElseThrow()) : ItemStack.EMPTY;
        ControlsAndHints.register(new Hint(id, ResourceLocation.parse(value(rule, "action", id.toString())),
            label,
            Component.literal(value(rule, "description", title)),
            Hint.Kind.valueOf(value(rule, "kind", "MODDED").toUpperCase(Locale.ROOT)),
            Hint.Group.valueOf(value(rule, "group", "OTHER").toUpperCase(Locale.ROOT)),
            Hint.Priority.valueOf(value(rule, "priority", "MEDIUM").toUpperCase(Locale.ROOT)),
            rule.has("specificity") ? rule.get("specificity").getAsInt() : 0,
            List.of(Hint.Input.key(binding)), available, icon));
    }

    private static String required(JsonObject object, String key) {
        String result = value(object, key, "");
        if (result.isBlank()) throw new IllegalArgumentException("Missing " + key);
        return result;
    }

    private static String value(JsonObject object, String key, String fallback) {
        if (!object.has(key)) return fallback;
        if (!object.get(key).isJsonPrimitive() || !object.getAsJsonPrimitive(key).isString()) {
            throw new IllegalArgumentException("Expected string: " + key);
        }
        return object.get(key).getAsString();
    }
}
