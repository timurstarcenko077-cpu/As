package dev.wrench.module.player;

import dev.wrench.core.Category;
import dev.wrench.core.Module;
import dev.wrench.core.setting.BoolSetting;
import dev.wrench.core.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

public final class AutoBuff extends Module {
    public static final int KEY_STRENGTH = GLFW.GLFW_KEY_UNKNOWN;
    public static final int KEY_SPEED = GLFW.GLFW_KEY_UNKNOWN;
    public static final int KEY_FIRE_RESISTANCE = GLFW.GLFW_KEY_UNKNOWN;
    public static final int KEY_FULL_USE = GLFW.GLFW_KEY_UNKNOWN;

    private final BoolSetting strength =
            add(new BoolSetting("Strength", true));
    private final BoolSetting speed =
            add(new BoolSetting("Speed", true));
    private final BoolSetting fireResistance =
            add(new BoolSetting("Fire Resistance", true));
    private final NumberSetting delay =
            add(new NumberSetting("Delay (ticks)", 8, 2, 30, 1));

    private int restoreSlot = -1;
    private int waitTicks;

    public AutoBuff() {
        super("AutoBuff", Category.PLAYER,
                GLFW.GLFW_KEY_UNKNOWN);
    }

    public void handleBind(MinecraftClient mc, int key) {
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return;
        if (key == KEY_STRENGTH) usePotion(mc, StatusEffects.STRENGTH);
        else if (key == KEY_SPEED) usePotion(mc, StatusEffects.SPEED);
        else if (key == KEY_FIRE_RESISTANCE) usePotion(mc, StatusEffects.FIRE_RESISTANCE);
        else if (key == KEY_FULL_USE) {
            if (!usePotion(mc, StatusEffects.STRENGTH)) {
                if (!usePotion(mc, StatusEffects.SPEED)) {
                    usePotion(mc, StatusEffects.FIRE_RESISTANCE);
                }
            }
        }
    }

    @Override
    protected void onEnable() {
        restoreSlot = -1;
        waitTicks = 0;
    }

    @Override
    protected void onDisable() {
        restoreSelectedSlot();
        waitTicks = 0;
    }

    @Override
    public void onTick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null
                || mc.interactionManager == null
                || mc.currentScreen != null) return;

        if (restoreSlot >= 0) {
            if (mc.player.isUsingItem()) return;
            restoreSelectedSlot();
            waitTicks = delay.i();
            return;
        }

        if (mc.player.isUsingItem()) return;

        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        if (strength.on()
                && !mc.player.hasStatusEffect(StatusEffects.STRENGTH)) {
            if (usePotion(mc, StatusEffects.STRENGTH)) return;
        }

        if (speed.on()
                && !mc.player.hasStatusEffect(StatusEffects.SPEED)) {
            if (usePotion(mc, StatusEffects.SPEED)) return;
        }

        if (fireResistance.on()
                && !mc.player.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)) {
            usePotion(mc, StatusEffects.FIRE_RESISTANCE);
        }
    }

    private boolean usePotion(
            MinecraftClient mc,
            RegistryEntry<StatusEffect> wantedEffect) {

        int slot = findPotionSlot(mc, wantedEffect);
        if (slot < 0) return false;

        restoreSlot = mc.player.getInventory().getSelectedSlot();
        mc.player.getInventory().setSelectedSlot(slot);

        mc.interactionManager.interactItem(
                mc.player, Hand.MAIN_HAND);

        return true;
    }

    private int findPotionSlot(
            MinecraftClient mc,
            RegistryEntry<StatusEffect> wantedEffect) {

        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack =
                    mc.player.getInventory().getStack(slot);

            if (!stack.isOf(Items.POTION)) continue;

            PotionContentsComponent contents =
                    stack.get(DataComponentTypes.POTION_CONTENTS);

            if (contents == null) continue;

            for (StatusEffectInstance effect : contents.getEffects()) {
                if (effect.getEffectType().equals(wantedEffect)) {
                    return slot;
                }
            }
        }

        return -1;
    }

    private void restoreSelectedSlot() {
        if (restoreSlot < 0) return;

        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player != null) {
            mc.player.getInventory().setSelectedSlot(restoreSlot);
        }

        restoreSlot = -1;
    }
}
