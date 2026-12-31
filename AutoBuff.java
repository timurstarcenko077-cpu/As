package dev.wrench.module.player;

import dev.wrench.core.Category;
import dev.wrench.core.Module;
import dev.wrench.core.setting.BoolSetting;
import dev.wrench.core.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

public class AutoBuff extends Module {
    // Раньше тут везде было -1 (и поэтому падало). Поставь свои клавиши,
    // -1 = бинд отключён (теперь безопасно).
    public static final int KEY_STRENGTH        = GLFW.GLFW_KEY_Z;
    public static final int KEY_SPEED           = GLFW.GLFW_KEY_X;
    public static final int KEY_FIRE_RESISTANCE = GLFW.GLFW_KEY_C;
    public static final int KEY_FULL_USE        = GLFW.GLFW_KEY_V;

    public static final int[] BIND_KEYS = {
            KEY_STRENGTH, KEY_SPEED, KEY_FIRE_RESISTANCE, KEY_FULL_USE
    };

    private final BoolSetting strength;
    private final BoolSetting speed;
    private final BoolSetting fireResistance;
    private final NumberSetting delay;

    private int restoreSlot = -1;
    private int waitTicks;

    public AutoBuff() {
        super("AutoBuff", Category.PLAYER, -1);
        strength       = (BoolSetting) add(new BoolSetting("Strength", true));
        speed          = (BoolSetting) add(new BoolSetting("Speed", true));
        fireResistance = (BoolSetting) add(new BoolSetting("Fire Resistance", true));
        // дефолт 8, мин 2, макс 30, шаг 1
        delay          = (NumberSetting) add(new NumberSetting("Delay (ticks)", 8, 2, 30, 1));
    }

    /** Вызывается из ModuleManager при нажатии бинда. */
    public void handleBind(MinecraftClient mc, int key) {
        if (key < 0) return;
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return;

        if (key == KEY_STRENGTH) {
            usePotion(mc, StatusEffects.STRENGTH);
        } else if (key == KEY_SPEED) {
            usePotion(mc, StatusEffects.SPEED);
        } else if (key == KEY_FIRE_RESISTANCE) {
            usePotion(mc, StatusEffects.FIRE_RESISTANCE);
        } else if (key == KEY_FULL_USE) {
            if (!usePotion(mc, StatusEffects.STRENGTH)
                    && !usePotion(mc, StatusEffects.SPEED)) {
                usePotion(mc, StatusEffects.FIRE_RESISTANCE);
            }
        }
    }

    @Override
    public void onEnable() {
        restoreSlot = -1;
        waitTicks = 0;
    }

    @Override
    public void onDisable() {
        restoreSelectedSlot();
        waitTicks = 0;
    }

    @Override
    public void onTick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null
                || mc.interactionManager == null || mc.currentScreen != null) return;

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

        if (strength.on() && !mc.player.hasStatusEffect(StatusEffects.STRENGTH)
                && usePotion(mc, StatusEffects.STRENGTH)) return;

        if (speed.on() && !mc.player.hasStatusEffect(StatusEffects.SPEED)
                && usePotion(mc, StatusEffects.SPEED)) return;

        if (fireResistance.on() && !mc.player.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)) {
            usePotion(mc, StatusEffects.FIRE_RESISTANCE);
        }
    }

    private boolean usePotion(MinecraftClient mc, RegistryEntry<StatusEffect> effect) {
        int slot = findPotionSlot(mc, effect);
        if (slot < 0) return false;

        restoreSlot = mc.player.getInventory().getSelectedSlot();
        mc.player.getInventory().setSelectedSlot(slot);
        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        return true;
    }

    private int findPotionSlot(MinecraftClient mc, RegistryEntry<StatusEffect> effect) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isOf(Items.POTION)) continue;

            PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
            if (contents == null) continue;

            for (StatusEffectInstance inst : contents.getEffects()) {
                if (inst.getEffectType().equals(effect)) return i;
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
