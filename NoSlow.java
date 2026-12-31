package dev.wrench.module.movement;

import dev.wrench.core.Category;
import dev.wrench.core.Module;
import dev.wrench.core.setting.BoolSetting;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/** Keeps the sprint state while eating; does not override server-side movement rules. */
public final class NoSlow extends Module {
    private final BoolSetting keepSprint = add(new BoolSetting("Keep sprint while eating", true));

    public NoSlow() { super("NoSlow", Category.MOVEMENT, GLFW.GLFW_KEY_UNKNOWN); }

    @Override
    public void onTick(MinecraftClient mc) {
        if (!keepSprint.on() || mc.player == null || !mc.player.isUsingItem()) return;
        if (mc.options.forwardKey.isPressed() && !mc.player.isSneaking()
                && !mc.player.horizontalCollision && mc.player.getHungerManager().getFoodLevel() > 6) {
            mc.player.setSprinting(true);
        }
    }
}
