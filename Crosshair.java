package dev.wrench.module.visual;

import dev.wrench.core.Category;
import dev.wrench.core.Module;
import dev.wrench.core.setting.BoolSetting;
import dev.wrench.core.setting.ModeSetting;
import dev.wrench.core.setting.NumberSetting;
import dev.wrench.gui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

/** Custom center-screen crosshair overlay. */
public final class Crosshair extends Module {
    private final ModeSetting style = add(new ModeSetting("Style", "Plus", "Plus", "Dot", "Gap", "Square"));
    private final NumberSetting size = add(new NumberSetting("Size", 5, 2, 12, 1));
    private final NumberSetting thickness = add(new NumberSetting("Thickness", 1, 1, 4, 1));
    private final NumberSetting gap = add(new NumberSetting("Gap", 3, 0, 8, 1));
    private final BoolSetting dynamic = add(new BoolSetting("Dynamic", false));
    private final BoolSetting outline = add(new BoolSetting("Outline", true));

    public Crosshair() { super("Crosshair", Category.VISUAL, GLFW.GLFW_KEY_UNKNOWN); }
    @Override public String suffix() { return style.get(); }

    @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
        if (mc.player == null || mc.options.hudHidden || mc.currentScreen != null) return;
        int cx = ctx.getScaledWindowWidth() / 2;
        int cy = ctx.getScaledWindowHeight() / 2;
        int s = size.i();
        int t = thickness.i();
        int g = gap.i();
        if (dynamic.on() && mc.player.isSprinting()) g += 2;
        int color = Theme.accent(0.15f);
        switch (style.get()) {
            case "Dot" -> rect(ctx, cx, cy, Math.max(2, t + 1), Math.max(2, t + 1), color);
            case "Square" -> {
                rect(ctx, cx - s, cy - s, s * 2 + 1, t, color);
                rect(ctx, cx - s, cy + s - t + 1, s * 2 + 1, t, color);
                rect(ctx, cx - s, cy - s, t, s * 2 + 1, color);
                rect(ctx, cx + s - t + 1, cy - s, t, s * 2 + 1, color);
            }
            default -> {
                rect(ctx, cx - s - g, cy - t / 2, s, t, color);
                rect(ctx, cx + g + 1, cy - t / 2, s, t, color);
                rect(ctx, cx - t / 2, cy - s - g, t, s, color);
                rect(ctx, cx - t / 2, cy + g + 1, t, s, color);
            }
        }
    }

    private void rect(DrawContext ctx, int x, int y, int w, int h, int color) {
        if (outline.on()) ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xB0000000);
        ctx.fill(x, y, x + w, y + h, color);
    }
}
