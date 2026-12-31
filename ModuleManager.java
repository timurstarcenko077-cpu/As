package dev.wrench.core;

import dev.wrench.WrenchClient;
import dev.wrench.config.ProfileManager;
import dev.wrench.module.client.ClickGuiModule;
import dev.wrench.module.client.InterfaceModule;
import dev.wrench.module.combat.AutoTotem;
import dev.wrench.module.combat.KillAura;
import dev.wrench.module.combat.TriggerBot;
import dev.wrench.module.movement.Fly;
import dev.wrench.module.movement.NoFall;
import dev.wrench.module.movement.NoSlow;
import dev.wrench.module.movement.Sprint;
import dev.wrench.module.movement.Velocity;
import dev.wrench.module.player.AutoBuff;
import dev.wrench.module.visual.ChestEsp;
import dev.wrench.module.visual.Crosshair;
import dev.wrench.module.visual.Esp;
import dev.wrench.module.visual.Fullbright;
import dev.wrench.module.visual.ItemEsp;
import dev.wrench.module.visual.NoWeather;
import dev.wrench.module.visual.OreEsp;
import dev.wrench.module.visual.TargetEsp;
import dev.wrench.module.visual.TargetHudModule;
import dev.wrench.render.Overlay;
import dev.wrench.rotation.RotationEngine;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ModuleManager {
    private static final List<Module> MODULES = new ArrayList<>();

    public static KillAura killAura;
    public static ClickGuiModule clickGui;
    public static TargetHudModule targetHud;
    public static AutoBuff autoBuff;

    // GLFW_KEY_LAST = 348 -> 349 элементов
    private static final int KEY_COUNT = GLFW.GLFW_KEY_LAST + 1;
    private static final boolean[] HELD = new boolean[KEY_COUNT];
    private static final boolean[] LATCH = new boolean[KEY_COUNT];

    private ModuleManager() {}

    public static List<Module> all() {
        return Collections.unmodifiableList(MODULES);
    }

    public static KillAura killAura() { return killAura; }
    public static ClickGuiModule clickGui() { return clickGui; }
    public static TargetHudModule targetHud() { return targetHud; }
    public static AutoBuff autoBuff() { return autoBuff; }

    private static Module register(Module m) {
        MODULES.add(m);
        return m;
    }

    public static void init() {
        if (!MODULES.isEmpty()) return;

        register(new InterfaceModule());
        clickGui = (ClickGuiModule) register(new ClickGuiModule());
        killAura = (KillAura) register(new KillAura());
        register(new AutoTotem());
        register(new TriggerBot());
        register(new Esp());
        register(new TargetEsp(killAura));
        register(new ItemEsp());
        register(new ChestEsp());
        register(new OreEsp());
        targetHud = (TargetHudModule) register(new TargetHudModule(killAura));
        register(new Sprint());
        autoBuff = (AutoBuff) register(new AutoBuff());
        register(new NoSlow());
        register(new Fly());
        register(new NoFall());
        register(new Velocity());
        register(new Fullbright());
        register(new Crosshair());
        register(new NoWeather());

        ClientTickEvents.START_CLIENT_TICK.register(ModuleManager::preTick);
        ClientTickEvents.END_CLIENT_TICK.register(ModuleManager::tick);

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.of("wrench", "overlay"),
                (context, tickCounter) -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    sampleKeys(mc);
                    if (mc.player == null) return;
                    Overlay.partial = tickCounter.getTickProgress(false);
                    Overlay.updateFov(mc);
                    for (Module m : MODULES) {
                        if (m.isEnabled()) guarded(m, () -> m.onHud(context, mc));
                    }
                });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ProfileManager.onJoin(client));

        ProfileManager.load("default");
    }

    public static void resetAll() {
        for (Module m : MODULES) m.resetToDefaults();
    }

    private static void preTick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) {
            RotationEngine.clearSilent();
            return;
        }
        for (Module m : MODULES) {
            if (m.isEnabled()) guarded(m, () -> m.onPreTick(mc));
        }
    }

    private static void tick(MinecraftClient mc) {
        sampleKeys(mc);
        processKeys(mc);
        if (mc.player == null || mc.world == null) return;
        for (Module m : MODULES) {
            if (m.isEnabled()) guarded(m, () -> m.onTick(mc));
        }
    }

    /** Безопасная проверка: код клавиши должен быть валидным индексом массива. */
    private static boolean validKey(int key) {
        return key >= 0 && key < KEY_COUNT;
    }

    private static void sampleKeys(MinecraftClient mc) {
        long window = mc.getWindow().getHandle();
        boolean noScreen = mc.currentScreen == null;

        for (Module m : MODULES) {
            sampleKey(window, m.getKey(), noScreen);
        }
        sampleKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT, noScreen); // 344, ClickGUI

        if (autoBuff != null) {
            for (int k : AutoBuff.BIND_KEYS) {
                sampleKey(window, k, noScreen);
            }
        }
    }

    private static void sampleKey(long window, int key, boolean noScreen) {
        if (!validKey(key)) return;
        boolean down = GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
        if (down && !HELD[key] && noScreen) {
            LATCH[key] = true;
        }
        HELD[key] = down;
    }

    private static void processKeys(MinecraftClient mc) {
        if (mc.currentScreen == null) {
            for (Module m : MODULES) {
                int key = m.getKey();
                if (validKey(key) && LATCH[key]) m.toggle();
            }

            if (LATCH[GLFW.GLFW_KEY_RIGHT_SHIFT]) clickGui.toggle();

            if (autoBuff != null) {
                for (int key : AutoBuff.BIND_KEYS) {
                    if (!validKey(key)) continue;          // <-- был краш: LATCH[-1]
                    if (LATCH[key]) autoBuff.handleBind(mc, key);
                }
            }
        }
        java.util.Arrays.fill(LATCH, false);
    }

    private static void guarded(Module m, Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            try {
                WrenchClient.LOGGER.error("Module {} failed and was disabled", m.name, t);
                m.setEnabled(false);
            } catch (Throwable ignored) {
            }
        }
    }
}
