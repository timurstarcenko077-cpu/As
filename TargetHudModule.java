
package dev.wrench.module.visual;

import dev.wrench.core.Category;
import dev.wrench.core.Module;
import dev.wrench.core.setting.BoolSetting;
import dev.wrench.core.setting.ModeSetting;
import dev.wrench.core.setting.NumberSetting;
import dev.wrench.gui.Theme;
import dev.wrench.module.combat.KillAura;
import dev.wrench.render.Overlay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class TargetHudModule extends Module {
    private final KillAura killAura;

    private final ModeSetting anchor = add(new ModeSetting(
            "Anchor", "Crosshair", "Crosshair", "Top left", "Bottom"));
    private final NumberSetting offX = add(new NumberSetting("X offset", 0, -300, 300, 1));
    private final NumberSetting offY = add(new NumberSetting("Y offset", 0, -300, 300, 1));
    private final BoolSetting animate = add(new BoolSetting("Animate bar", true));
    private final BoolSetting showDistance = add(new BoolSetting("Distance", true));
    private final BoolSetting items = add(new BoolSetting("Items", true));
    private final NumberSetting scale = add(new NumberSetting("Scale", 0.85, 0.5, 1.5, 0.05));

    private LivingEntity shown;
    private LivingEntity resultTarget;

    private long lastSeen;
    private long lastFrame;
    private long resultUntil;

    private float frac;
    private float trail;

    private boolean editMode;
    private boolean dragging;
    private boolean mouseWasDown;

    private double dragDx;
    private double dragDy;

    private int editX = -1;
    private int editY = -1;

    private String fightResult = "";

    public TargetHudModule(KillAura killAura) {
        super("TargetHUD", Category.VISUAL, GLFW.GLFW_KEY_H);
        this.killAura = killAura;
        enableByDefault();
    }

    public boolean isEditMode() {
        return editMode;
    }

    public void setEditMode(boolean value) {
        editMode = value;
        dragging = false;
        mouseWasDown = false;
    }

    public void setScaleValue(double value) {
        scale.set(value);
    }

    public void setShowDistance(boolean value) {
        showDistance.set(value);
    }

    public void setItems(boolean value) {
        items.set(value);
    }

    public void setAnchorValue(String value) {
        anchor.set(value);
    }

    public void setOffsetX(double value) {
        offX.set(value);
        editX = -1;
    }

    public void setOffsetY(double value) {
        offY.set(value);
        editY = -1;
    }

    private static float healthFraction(float health, float max) {
        if (!Float.isFinite(health) || !Float.isFinite(max) || max <= 0f) {
            return 0f;
        }
        return Math.max(0f, Math.min(1f, health / max));
    }

    private void updateFightResult(LivingEntity target, long now, MinecraftClient mc) {
        if (shown != null && shown == resultTarget && !shown.isAlive()) {
            fightResult = "WIN";
            resultUntil = now + 5000;
            resultTarget = null;
        }

        if (mc.player != null && mc.player.isDead() && shown != null) {
            fightResult = "LOSE";
            resultUntil = now + 5000;
            resultTarget = null;
        }

        if (target != null && target.isAlive() && target != shown) {
            shown = target;
            resultTarget = target;
            fightResult = "";
            frac = healthFraction(target.getHealth(), target.getMaxHealth());
            trail = frac;
        }
    }

    @Override
    public void onHud(DrawContext ctx, MinecraftClient mc) {
        if (mc == null || mc.player == null || mc.getWindow() == null) {
            return;
        }

        long now = System.currentTimeMillis();
        LivingEntity target = killAura == null ? null : killAura.getTarget();

        updateFightResult(target, now, mc);

        if (target != null && target.isAlive()) {
            lastSeen = now;
        }

        if (shown == null && !editMode) {
            return;
        }

        long idle = now - lastSeen;
        float alpha = editMode ? 1f :
                (idle < 500 ? 1f :
                        1f - Math.min(1f, (idle - 500) / 400f));

        if (!editMode && alpha <= 0f) {
            shown = null;
            return;
        }

        LivingEntity entity = shown;

        float goal = entity == null
                ? 0.72f
                : healthFraction(entity.getHealth(), entity.getMaxHealth());

        float dt = lastFrame == 0
                ? 0f
                : Math.min(0.1f, (now - lastFrame) / 1000f);

        lastFrame = now;

        if (animate.on()) {
            frac += (goal - frac) * Math.min(1f, dt * 14f);

            if (trail < frac) {
                trail = frac;
            } else {
                trail += (frac - trail) * Math.min(1f, dt * 3f);
            }
        } else {
            frac = goal;
            trail = goal;
        }

        TextRenderer renderer = mc.textRenderer;

        int screenWidth = ctx.getScaledWindowWidth();
        int screenHeight = ctx.getScaledWindowHeight();

        int width = 178;
        int height = items.on() ? 62 : 46;

        float sc = scale.f();
        int scaledWidth = Math.round(width * sc);
        int scaledHeight = Math.round(height * sc);

        int x;
        int y;

        if (editX >= 0 && editY >= 0) {
            x = editX;
            y = editY;
        } else {
            if (anchor.is("Top left")) {
                x = 8;
                y = 44;
            } else if (anchor.is("Bottom")) {
                x = screenWidth / 2 - scaledWidth / 2;
                y = screenHeight - 100;
            } else {
                x = screenWidth / 2 + 24;
                y = screenHeight / 2 + 16;
            }

            x += offX.i();
            y += offY.i();
        }

        if (editMode) {
            long window = mc.getWindow().getHandle();

            double[] cursorX = new double[1];
            double[] cursorY = new double[1];

            GLFW.glfwGetCursorPos(window, cursorX, cursorY);

            double mouseX = cursorX[0] * screenWidth /
                    Math.max(1.0, mc.getWindow().getWidth());

            double mouseY = cursorY[0] * screenHeight /
                    Math.max(1.0, mc.getWindow().getHeight());

            boolean mouseDown = GLFW.glfwGetMouseButton(
                    window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

            if (mouseDown && !mouseWasDown
                    && mouseX >= x && mouseX <= x + scaledWidth
                    && mouseY >= y && mouseY <= y + scaledHeight) {

                dragging = true;
                dragDx = mouseX - x;
                dragDy = mouseY - y;
            }

            if (dragging && mouseDown) {
                x = Math.max(0, Math.min(screenWidth - scaledWidth,
                        (int) (mouseX - dragDx)));

                y = Math.max(0, Math.min(screenHeight - scaledHeight,
                        (int) (mouseY - dragDy)));

                editX = x;
                editY = y;

                int baseX = anchor.is("Bottom")
                        ? screenWidth / 2 - scaledWidth / 2
                        : anchor.is("Top left") ? 8 : screenWidth / 2 + 24;

                int baseY = anchor.is("Bottom")
                        ? screenHeight - 100
                        : anchor.is("Top left") ? 44 : screenHeight / 2 + 16;

                offX.set((double) (x - baseX));
                offY.set((double) (y - baseY));
            }

            if (!mouseDown) {
                dragging = false;
            }

            mouseWasDown = mouseDown;
        }

        var matrices = ctx.getMatrices();

        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(sc, sc);

        int accent = Theme.accent(0f);
        int white = Theme.withAlpha(0xFFFFFFFF, alpha);

        Overlay.rounded(ctx, -1, -1, width + 2, height + 2,
                7, Theme.withAlpha(accent, 0.40f * alpha));

        Overlay.rounded(ctx, 0, 0, width, height,
                6, Theme.withAlpha(0xFF0E0E16, 0.90f * alpha));

        Overlay.rounded(ctx, 6, 6, 34, 34,
                4, Theme.withAlpha(0xFF22222E, alpha));

        if (entity != null) {
            Overlay.head(ctx, mc, entity, 7, 7, 32, white);
        } else {
            Overlay.rounded(ctx, 7, 7, 32, 32,
                    4, Theme.withAlpha(0xFF343448, alpha));

            ctx.drawText(renderer, "?", 20, 19, white, true);
        }

        int textX = 46;
        int textWidth = width - 52;

        String name = entity == null
                ? "Target preview"
                : entity.getName().getString();

        ctx.drawText(renderer,
                renderer.trimToWidth(name, textWidth - 40),
                textX, 8, white, true);

        if (now < resultUntil && !fightResult.isEmpty()) {
            int color = fightResult.equals("WIN")
                    ? 0xFF55FF88
                    : 0xFFFF5566;

            ctx.drawText(renderer, fightResult,
                    width - 7 - renderer.getWidth(fightResult),
                    34, Theme.withAlpha(color, alpha), true);
        }

        if (showDistance.on()) {
            String distance = entity == null
                    ? "3.4m"
                    : String.format(Locale.ROOT,
                            "%.1fm", mc.player.distanceTo(entity));

            ctx.drawText(renderer, distance,
                    width - 7 - renderer.getWidth(distance),
                    8, Theme.withAlpha(0xFFA0A0B0, alpha), true);
        }

        int barY = 21;
        int healthColor = Theme.lerp(0xFFFF5566, 0xFF55FF88, frac);

        Overlay.rounded(ctx, textX, barY, textWidth, 8,
                3, Theme.withAlpha(0xFF2A2A38, alpha));

        int trailWidth = Math.max(0, Math.round(textWidth * trail));
        int fillWidth = Math.max(0, Math.round(textWidth * frac));

        if (trail > frac + 0.005f) {
            Overlay.rounded(ctx, textX, barY,
                    trailWidth, 8, 3,
                    Theme.withAlpha(0xFFFF5566, 0.55f * alpha));
        }

        if (fillWidth > 0) {
            Overlay.rounded(ctx, textX, barY,
                    fillWidth, 8, 3,
                    Theme.withAlpha(healthColor, alpha));
        }

        String hp = entity == null
                ? "14.4 / 20.0 HP"
                : String.format(Locale.ROOT, "%.1f / %.1f HP",
                        entity.getHealth(), entity.getMaxHealth());

        ctx.drawText(renderer, hp, textX, barY + 12,
                Theme.withAlpha(0xFFD8D8E4, alpha), true);

        if (items.on() && entity != null) {
            Overlay.items(ctx, entity, width / 2, height - 18, 0.9f);
        }

        matrices.popMatrix();

        if (editMode) {
            ctx.drawText(renderer,
                    "TARGET HUD EDIT | drag with LMB | .hud done to save",
                    Math.max(4, x), Math.max(4, y - 12),
                    Theme.accent(0f), true);
        }
    }
}
