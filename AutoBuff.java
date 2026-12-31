package dev.wrench.module.player;

import dev.wrench.core.Category;
import dev.wrench.core.Module;
import dev.wrench.core.setting.BoolSetting;
import dev.wrench.core.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/** Uses matching drinkable potions already present in the hotbar. */
public final class AutoBuff extends Module {
    public static final int KEY_STRENGTH = GLFW.GLFW_KEY_KP_7;
    public static final int KEY_SPEED = GLFW.GLFW_KEY_KP_8;
    public static final int KEY_FIRE_RESISTANCE = GLFW.GLFW_KEY_KP_9;
    public static final int KEY_FULL_USE = GLFW.GLFW_KEY_KP_0;

    private final BoolSetting strength = add(new BoolSetting("Strength", true));
    private final BoolSetting speed = add(new BoolSetting("Speed", true));
    private final BoolSetting fireResistance = add(new BoolSetting("Fire resistance", true));
    private final NumberSetting delay = add(new NumberSetting("Delay ticks", 5, 2, 20, 1));
    private final Deque<String> queue = new ArrayDeque<>();
    private int waitTicks;
    private int restoreSlot = -1;
    private int restoreIn;

    public AutoBuff() {
        super("AutoBuff", Category.PLAYER, GLFW.GLFW_KEY_UNKNOWN);
        delay.visibleWhen(() -> true);
    }

    public void handleBind(MinecraftClient mc, int key) {
        if (!isEnabled() || mc.player == null || mc.currentScreen != null) return;
        if (key == KEY_STRENGTH && strength.on()) enqueue("strength");
        else if (key == KEY_SPEED && speed.on()) enqueue("speed");
        else if (key == KEY_FIRE_RESISTANCE && fireResistance.on()) enqueue("fire resistance");
        else if (key == KEY_FULL_USE) {
            queue.clear();
            if (strength.on()) queue.add("strength");
            if (speed.on()) queue.add("speed");
            if (fireResistance.on()) queue.add("fire resistance");
            waitTicks = 0;
        }
    }

    private void enqueue(String effect) {
        queue.remove(effect);
        queue.addFirst(effect);
        waitTicks = 0;
    }

    @Override
    public void onTick(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.interactionManager == null || mc.currentScreen != null) return;
        if (restoreIn > 0 && --restoreIn == 0 && restoreSlot >= 0) {
            player.getInventory().selectedSlot = restoreSlot;
            restoreSlot = -1;
        }
        if (queue.isEmpty()) return;
        if (waitTicks-- > 0) return;

        String wanted = queue.removeFirst();
        int slot = findPotion(player, wanted);
        if (slot >= 0) {
            if (restoreSlot < 0) restoreSlot = player.getInventory().selectedSlot;
            player.getInventory().selectedSlot = slot;
            mc.interactionManager.interactItem(player, Hand.MAIN_HAND);
            restoreIn = 2;
        }
        waitTicks = delay.i();
    }

    private int findPotion(ClientPlayerEntity player, String wanted) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (!stack.isOf(Items.POTION)) continue;
            PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
            if (contents == null) continue;
            for (StatusEffectInstance effect : contents.getEffects()) {
                String key = effect.getEffectType().value().getTranslationKey().toLowerCase(Locale.ROOT);
                if (key.endsWith("." + wanted.replace(' ', '_')) || key.contains(wanted.replace(' ', "_"))) return slot;
            }
        }
        return -1;
    }
}
