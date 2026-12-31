package dev.wrench.module.visual;

import dev.wrench.core.Category;
import dev.wrench.core.Module;
import org.lwjgl.glfw.GLFW;

/** Client-side weather visibility hook; does not change server weather. */
public final class NoWeather extends Module {
    private static NoWeather instance;
    public NoWeather() { super("No Weather", Category.VISUAL, GLFW.GLFW_KEY_UNKNOWN); instance = this; }
    public static boolean active() { return instance != null && instance.isEnabled(); }
    @Override public String suffix() { return "Client"; }
}
