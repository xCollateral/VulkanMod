package net.vulkanmod.config.gui.util;

import net.vulkanmod.vulkan.util.ColorUtil;

public class VGuiConstants {
    public static final int COLOR_WHITE = ColorUtil.ARGB.pack(1f, 1f, 1f, 1f);
    public static final int COLOR_BLACK = ColorUtil.ARGB.pack(0f, 0f, 0f, 1f);
    public static final int COLOR_GRAY = ColorUtil.ARGB.pack(0.6f, 0.6f, 0.6f, 1f);
    // Name kept so every user of it follows the theme: it is the teal theme colour now (same as Riftoptimizer's accent).
    public static final int COLOR_RED = ColorUtil.ARGB.pack(0.35f, 0.8f, 0.72f, 0.8f);
    public static final int COLOR_ACCENT = ColorUtil.ARGB.pack(0.58f, 0.89f, 0.83f, 1f);

    public static final int PAGE_BUTTON_WIDTH = 100;
    public static final int WIDGET_HEIGHT = 20;
    public static final int WIDGET_MARGIN = 5;

}
