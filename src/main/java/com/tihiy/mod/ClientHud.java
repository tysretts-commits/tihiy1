package com.tihiy.mod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Карта и цель в правом верхнем углу. */
public class ClientHud {
    private static String goal = "";
    private static int targetX, targetZ;

    public static void update(String newGoal, int x, int z) {
        goal = newGoal;
        targetX = x;
        targetZ = z;
    }

    public static void clear() {
        goal = "";
    }

    public static void render(GuiGraphics g, int width) {
        Minecraft mc = Minecraft.getInstance();
        if (goal.isEmpty() || mc.player == null || mc.options.hideGui) return;
        int size = 90, left = width - size - 6, top = 6;
        int cx = left + size / 2, cz = top + size / 2;
        g.fill(left - 2, top - 2, left + size + 2, top + size + 2, 0xFF5A4630);
        g.fill(left, top, left + size, top + size, 0xFF1C2A1C);

        // цель (1 пиксель = 2 блока, прижимается к краю)
        int tx = cx + clamp((int) ((targetX - mc.player.getX()) / 2), size / 2 - 4);
        int tz = cz + clamp((int) ((targetZ - mc.player.getZ()) / 2), size / 2 - 4);
        g.fill(tx - 3, tz - 3, tx + 4, tz + 4, 0xFFFFC020);

        // персонаж и направление взгляда
        double yaw = Math.toRadians(mc.player.getYRot());
        g.fill(cx - 2, cz - 2, cx + 3, cz + 3, 0xFFFFFFFF);
        for (int i = 3; i <= 9; i++) {
            int x = cx + (int) Math.round(-Math.sin(yaw) * i);
            int z = cz + (int) Math.round(Math.cos(yaw) * i);
            g.fill(x, z, x + 1, z + 1, 0xFFFF5050);
        }
        g.drawWordWrap(mc.font, Component.literal("Цель: " + goal), left, top + size + 6, size, 0xFFFFFF);
    }

    private static int clamp(int value, int limit) {
        return Math.max(-limit, Math.min(limit, value));
    }
}
