package dev.controlsandhints;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = "controlsandhints", dist = Dist.CLIENT)
public final class ControlsAndHintsMod {
    static final HintManager HINTS = new HintManager();
    private final HintRenderer renderer = new HintRenderer();
    private final KeyMapping guide = key("guide", GLFW.GLFW_KEY_F8);
    private final KeyMapping show = key("show", GLFW.GLFW_KEY_F6);
    private ClientLevel level;
    private ClientPacketListener connection;
    private boolean welcomeOffered;
    private long manualUntil;
    private boolean ready;

    public ControlsAndHintsMod(IEventBus modBus, ModContainer container) {
        modBus.addListener(this::registerKeys);
        modBus.addListener(this::setup);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::render);
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new SettingsScreen(parent));
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.controlsandhints." + name, KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, code, "controlsandhints.name");
    }

    private void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(guide);
        event.register(show);
    }

    private void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            VanillaHints.register();
            Integrations.register();
            JsonRules.load();
            ready = true;
        });
    }

    private void tick(ClientTickEvent.Post event) {
        if (!ready) return;
        Minecraft mc = Minecraft.getInstance();
        if (level != mc.level) {
            level = mc.level;
            manualUntil = 0;
            renderer.clear();
        }
        if (connection != mc.getConnection()) {
            connection = mc.getConnection();
            welcomeOffered = false;
        }
        long now = Util.getMillis();
        if (mc.level != null && mc.player != null && mc.screen == null && mc.getOverlay() == null) {
            if (!Settings.current.welcomed && !welcomeOffered && mc.player.tickCount > 5) {
                welcomeOffered = true;
                mc.setScreen(new WelcomeScreen(null));
            } else if (guide.consumeClick()) {
                while (guide.consumeClick()) {}
                mc.setScreen(new GuideScreen(null));
            } else if (show.consumeClick()) {
                while (show.consumeClick()) {}
                manualUntil = now + Settings.current.duration * 1000L;
                HINTS.invalidate();
            }
        } else {
            while (guide.consumeClick()) {}
            while (show.consumeClick()) {}
        }
        HINTS.update(mc, now, now < manualUntil);
    }

    private void render(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ready || HINTS.suppressed() || mc.screen != null || mc.getOverlay() != null || mc.options.hideGui) {
            renderer.clear();
            return;
        }
        long now = Util.getMillis();
        renderer.render(event.getGuiGraphics(), mc.font, HINTS.rows(), HINTS.joke(now), now);
    }
}
