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
    private static final int CELLS = 44;
    private static final int SIZE = CELLS * 3;
    private static final int[][] map = new int[CELLS][CELLS];
    private static long sampled;
    private static final net.minecraft.resources.ResourceLocation FACE =
            new net.minecraft.resources.ResourceLocation(TihiyMod.ID, "textures/entity/tihiy.png");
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
            cinema(g, mc, width, height);
            return;
        }
        if (goal.isEmpty() || mc.options.hideGui) return;
        prompt(g, mc, width, height);

        int left = width - SIZE - 8, top = 8;
        int cx = left + SIZE / 2, cz = top + SIZE / 2;
        g.fill(left - 3, top - 3, left + SIZE + 3, top + SIZE + 3, 0xFF2B1D10);
        g.fill(left - 2, top - 2, left + SIZE + 2, top + SIZE + 2, 0xFF8A6A3C);
        g.fill(left, top, left + SIZE, top + SIZE, 0xFF17251A);
        if (System.currentTimeMillis() - sampled > 400) sample(mc);
        for (int i = 0; i < CELLS; i++) {
            for (int j = 0; j < CELLS; j++) {
                g.fill(left + i * 3, top + j * 3, left + i * 3 + 3, top + j * 3 + 3, map[i][j]);
            }
        }

        BlockPos o = Prologue.ORIGIN;
        if (Math.abs(mc.player.getX() - o.getX()) < 300) {
            label(g, mc, "Дом", o.getX() + 95, o.getZ() - 5, left, top);
            label(g, mc, "Деревня", Prologue.VILLAGE.getX(), Prologue.VILLAGE.getZ(), left, top);
        }

        int tx = clamp(sx(mc, cx, targetX), left + 4, left + SIZE - 5);
        int tz = clamp(sz(mc, cz, targetZ), top + 4, top + SIZE - 5);
        dot(g, tx, tz, System.currentTimeMillis() / 400 % 2 == 0 ? 4 : 3, 0xFFFFC020);

        if (goal.startsWith("Бежать")) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof TihiyEntity)) continue;
                int hx = clamp(sx(mc, cx, e.getX()), left + 7, left + SIZE - 7);
                int hz = clamp(sz(mc, cz, e.getZ()), top + 7, top + SIZE - 7);
                dot(g, hx, hz, 7, 0xFFE02020);
                g.blit(FACE, hx - 6, hz - 6, 12, 12, 8, 8, 8, 8, 64, 64);
            }
        }

        double yaw = Math.toRadians(mc.player.getYRot());
        dot(g, cx, cz, 2, 0xFFFFFFFF);
        for (int i = 3; i <= 10; i++) {
            dot(g, cx + (int) Math.round(-Math.sin(yaw) * i), cz + (int) Math.round(Math.cos(yaw) * i), 0, 0xFFFFFFFF);
        }
        g.drawString(mc.font, "С", cx - 2, top + 3, 0xFFFFFF);

        int meters = (int) Math.hypot(targetX - mc.player.getX(), targetZ - mc.player.getZ());
        g.drawWordWrap(mc.font, Component.literal(goal + " (" + meters + " м)"), left, top + SIZE + 7, SIZE, 0xFFE9B0);
    }

    private static void cinema(GuiGraphics g, Minecraft mc, int width, int height) {
        int t = ClientEvents.time;
        g.fill(0, 0, width, height / 8, 0xFF000000);
        g.fill(0, height - height / 8, width, height, 0xFF000000);
        String caption = "";
        if (ClientEvents.type == 1) {
            if (t > 80 && t < 110) {
                int alpha = t < 90 ? (t - 80) * 25 : t < 98 ? 255 : (110 - t) * 21;
                g.fill(0, 0, width, height, Math.max(0, Math.min(255, alpha)) << 24);
            }
            if (t > 110) caption = "Он стоит над вами.";
        } else if (t > 40) {
            caption = "Он медленно проводит ножом по горлу. Вы следующие.";
        }
        g.drawCenteredString(mc.font, caption, width / 2, height - height / 16 - 4, 0xFF6060);
    }

    /** Снимает вид сверху: деревья, тропу, дома. */
    private static void sample(Minecraft mc) {
        sampled = System.currentTimeMillis();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int floor = Prologue.ORIGIN.getY();
        boolean prologue = Math.abs(mc.player.getX() - Prologue.ORIGIN.getX()) < 300;
        for (int i = 0; i < CELLS; i++) {
            for (int j = 0; j < CELLS; j++) {
                int x = (int) Math.floor(mc.player.getX()) + (i - CELLS / 2) * 2;
                int z = (int) Math.floor(mc.player.getZ()) + (j - CELLS / 2) * 2;
                int top = prologue ? floor + 11
                        : mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                int color = 0xFF101510;
                for (int y = top; y >= top - 14; y--) {
                    var state = mc.level.getBlockState(pos.set(x, y, z));
                    if (state.isAir() || state.is(Blocks.BARRIER) || state.is(Blocks.LIGHT)) continue;
                    color = 0xFF000000 | state.getMapColor(mc.level, pos).col;
                    if (state.is(net.minecraft.tags.BlockTags.LEAVES)) color = 0xFF17401F;
                    else if (state.is(Blocks.DIRT_PATH) || state.is(Blocks.COARSE_DIRT)) color = 0xFFD2B070;
                    else if (state.is(Blocks.DARK_OAK_PLANKS) || state.is(Blocks.DARK_OAK_SLAB)) color = 0xFF9A4A3A;
                    break;
                }
                map[i][j] = color;
            }
        }
    }

    private static void label(GuiGraphics g, Minecraft mc, String text, int x, int z, int left, int top) {
        int px = sx(mc, left + SIZE / 2, x), pz = sz(mc, top + SIZE / 2, z);
        if (px > left + 18 && px < left + SIZE - 18 && pz > top + 8 && pz < top + SIZE - 8) {
            g.drawCenteredString(mc.font, text, px, pz - 4, 0xFFFFFF);
        }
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
        return cx + (int) ((x - mc.player.getX()) * 1.5);
    }

    private static int sz(Minecraft mc, int cz, double z) {
        return cz + (int) ((z - mc.player.getZ()) * 1.5);
    }

    private static void dot(GuiGraphics g, int x, int z, int r, int color) {
        g.fill(x - r, z - r, x + r + 1, z + r + 1, color);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
