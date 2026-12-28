package com.tihiy.mod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Карта, цель, подсказка на E и полосы в сценах. */
public class ClientHud {
    private static final int SIZE = 110;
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

    public static void render(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (ClientEvents.scene > 0) {
            g.fill(0, 0, width, height / 8, 0xFF000000);
            g.fill(0, height - height / 8, width, height, 0xFF000000);
            return;
        }
        if (goal.isEmpty() || mc.options.hideGui) return;
        prompt(g, mc, width, height);

        int left = width - SIZE - 8, top = 8;
        int cx = left + SIZE / 2, cz = top + SIZE / 2;
        g.fill(left - 3, top - 3, left + SIZE + 3, top + SIZE + 3, 0xFF2B1D10);
        g.fill(left - 2, top - 2, left + SIZE + 2, top + SIZE + 2, 0xFF8A6A3C);
        g.fill(left, top, left + SIZE, top + SIZE, 0xFF17251A);
        g.enableScissor(left, top, left + SIZE, top + SIZE);
        BlockPos o = Prologue.ORIGIN;
        if (Math.abs(mc.player.getX() - o.getX()) < 200) {
            area(g, mc, cx, cz, -45, -1, 82, 2, 0xFF7A5C3A);    // тропа
            area(g, mc, cx, cz, 82, -17, 109, 8, 0xFF555560);   // дом
            for (int x : new int[]{-44, -36, -28}) {             // деревня
                area(g, mc, cx, cz, x, -9, x + 6, -3, 0xFFB08850);
                area(g, mc, cx, cz, x, 4, x + 6, 10, 0xFFB08850);
            }
        }
        if (goal.startsWith("Бежать")) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof TihiyEntity) dot(g, sx(mc, cx, e.getX()), sz(mc, cz, e.getZ()), 3, 0xFFE02020);
            }
        }
        g.disableScissor();

        int tx = clamp(sx(mc, cx, targetX), left + 4, left + SIZE - 5);
        int tz = clamp(sz(mc, cz, targetZ), top + 4, top + SIZE - 5);
        dot(g, tx, tz, System.currentTimeMillis() / 400 % 2 == 0 ? 4 : 3, 0xFFFFC020);

        double yaw = Math.toRadians(mc.player.getYRot());
        dot(g, cx, cz, 2, 0xFFFFFFFF);
        for (int i = 3; i <= 9; i++) {
            dot(g, cx + (int) Math.round(-Math.sin(yaw) * i), cz + (int) Math.round(Math.cos(yaw) * i), 0, 0xFFFFFFFF);
        }
        g.drawString(mc.font, "С", cx - 2, top + 3, 0xD0C8B0);

        int meters = (int) Math.hypot(targetX - mc.player.getX(), targetZ - mc.player.getZ());
        g.drawWordWrap(mc.font, Component.literal(goal + " (" + meters + " м)"), left, top + SIZE + 7, SIZE, 0xFFE9B0);
    }

    private static void prompt(GuiGraphics g, Minecraft mc, int width, int height) {
        if (mc.screen != null || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return;
        Block block = mc.level.getBlockState(hit.getBlockPos()).getBlock();
        String text = block instanceof LecternBlock ? "прочитать"
                : block instanceof DoorBlock || block instanceof ChestBlock || block instanceof BarrelBlock ? "открыть"
                : block instanceof Furniture.Piece ? "осмотреть" : null;
        if (text != null) g.drawCenteredString(mc.font, "[E] " + text, width / 2, height / 2 + 14, 0xFFFFFF);
    }

    private static int sx(Minecraft mc, int cx, double x) {
        return cx + (int) ((x - mc.player.getX()) / 1.5);
    }

    private static int sz(Minecraft mc, int cz, double z) {
        return cz + (int) ((z - mc.player.getZ()) / 1.5);
    }

    private static void area(GuiGraphics g, Minecraft mc, int cx, int cz, int x1, int z1, int x2, int z2, int color) {
        BlockPos o = Prologue.ORIGIN;
        g.fill(sx(mc, cx, o.getX() + x1), sz(mc, cz, o.getZ() + z1),
                sx(mc, cx, o.getX() + x2), sz(mc, cz, o.getZ() + z2), color);
    }

    private static void dot(GuiGraphics g, int x, int z, int r, int color) {
        g.fill(x - r, z - r, x + r + 1, z + r + 1, color);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
