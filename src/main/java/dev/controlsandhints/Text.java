package dev.controlsandhints;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class Text {
    static Component t(String key, Object... args) { return Component.translatable("controlsandhints." + key, args); }
    static Component preferTranslation(String key, Component fallback) {
        // A translated component argument allows the fallback to keep following language changes.
        return Component.translatableWithFallback(key, "%s", fallback);
    }

    static int screenTop() {
        // FancyMenu may show its editor toolbar above otherwise vanilla screens.
        return net.neoforged.fml.ModList.get().isLoaded("fancymenu") ? 23 : 10;
    }

    static String lower(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }
    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("controlsandhints", path); }
}
