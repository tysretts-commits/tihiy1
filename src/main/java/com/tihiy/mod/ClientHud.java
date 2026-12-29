package com.tihiy.mod;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Маленькая карта, цель, камера телефона и подписи в сценах. */
public class ClientHud {
    private static final int CELLS = 40;
    private static final int SIZE = 80;
    private static Net.Hud data;
    private static DynamicTexture texture;
    private static ResourceLocation textureId;
    private static long sampled;
    private static int originX, originZ;
    private static final ResourceLocation FACE =
            new ResourceLocation(TihiyMod.ID, "textures/entity/tihiy.png");
    private static final ResourceLocation PHONE =
            new ResourceLocation(TihiyMod.ID, "textures/item/phone.png");

    public static void update(Net.Hud next) {
        data = next;
    }

    public static void clear() {
        data = null;
    }

    public static boolean gloom() {
        return data != null && data.gloom();
    }

    public static void render(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (ClientEvents.scene > 0) {
            cinema(g, mc, width, height);
            return;
        }
        if (data == null || mc.options.hideGui) return;
        if (ClientEvents.camera && mc.player.getMainHandItem().is(TihiyMod.PHONE.get())) {
            viewfinder(g, mc, width, height);
            return;
        }
        prompt(g, mc, width, height);

        int left = width - SIZE - 6, top = 6;
        g.fill(left - 2, top - 2, left + SIZE + 2, top + SIZE + 2, 0xFF8A6A3C);
        if (System.currentTimeMillis() - sampled > 1000) sample(mc);
        g.blit(textureId, left, top, SIZE, SIZE, 0, 0, CELLS, CELLS, CELLS, CELLS);

        marker(g, mc, left, top, BlockPos.of(data.house()), 0xFF9A4A3A, 3);
        marker(g, mc, left, top, BlockPos.of(data.village()), 0xFF4A8AD0, 3);
        marker(g, mc, left, top, BlockPos.of(data.home()), 0xFFFF80C0, 3);
        tag(g, mc, left, top, BlockPos.of(data.home()), "Мой дом");
        if (data.goal().contains("Лёв")) tag(g, mc, left, top, BlockPos.of(data.target()), "Лёва");
        marker(g, mc, left, top, BlockPos.of(data.target()), 0xFFFFC020,
                System.currentTimeMillis() / 350 % 2 == 0 ? 4 : 2);

        if (data.goal().startsWith("Бежать")) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof TihiyEntity)) continue;
                int hx = clamp(px(left, e.getX()), left + 6, left + SIZE - 6);
                int hz = clamp(pz(top, e.getZ()), top + 6, top + SIZE - 6);
                g.fill(hx - 6, hz - 6, hx + 6, hz + 6, 0xFFE02020);
                g.blit(FACE, hx - 5, hz - 5, 10, 10, 8, 8, 8, 8, 64, 64);
            }
        }

        int cx = px(left, mc.player.getX()), cz = pz(top, mc.player.getZ());
        double yaw = Math.toRadians(mc.player.getYRot());
        g.fill(cx - 2, cz - 2, cx + 2, cz + 2, 0xFFFFFFFF);
        for (int i = 3; i <= 7; i++) {
            int x = cx + (int) Math.round(-Math.sin(yaw) * i), z = cz + (int) Math.round(Math.cos(yaw) * i);
            g.fill(x, z, x + 1, z + 1, 0xFFFFFFFF);
        }
        BlockPos target = BlockPos.of(data.target());
        int meters = (int) Math.hypot(target.getX() - mc.player.getX(), target.getZ() - mc.player.getZ());
        g.drawWordWrap(mc.font, Component.literal(data.goal() + " (" + meters + " м)\nРозовый: ваш дом"),
                left, top + SIZE + 6, SIZE, 0xFFE9B0);
    }

    private static void viewfinder(GuiGraphics g, Minecraft mc, int width, int height) {
        for (int x : new int[]{20, width - 50}) {
            for (int y : new int[]{20, height - 60}) {
                g.fill(x, y == 20 ? y : y + 19, x + 30, y == 20 ? y + 1 : y + 20, 0xCCFFFFFF);
                int side = x == 20 ? x : x + 29;
                g.fill(side, y, side + 1, y + 20, 0xCCFFFFFF);
            }
        }
        g.drawString(mc.font, "● REC", 28, 26, 0xFF3030);
        g.drawString(mc.font, "ЛКМ снять   [Я] телефон", 28, height - 56, 0xFFFFFF);
    }

    private static void cinema(GuiGraphics g, Minecraft mc, int width, int height) {
        int t = ClientEvents.time, type = ClientEvents.type;
        g.fill(0, 0, width, height / 9, 0xFF000000);
        g.fill(0, height - height / 9, width, height, 0xFF000000);
        String caption = "";
        if (type == 2) {
            if (t > 50) caption = "Пробел: ЗАКРИЧАТЬ";
        } else if (type == 3) {
            if (t > 42 && t < 58) g.fill(0, 0, width, height, 0xFF000000); // моргнули
            if (t < 42) caption = "— ПОМОГИТЕ! ОН ЗДЕСЬ!";
            else if (t > 60) caption = "Его уже нет... Кто-то бежит из ближнего дома.";
        } else if (type == 4) {
            g.fill(0, 0, width, height, Math.min(255, t * 8) << 24);
            caption = t < 60 ? "Вы долго ворочаетесь. Сон не идёт..." : "...и всё-таки засыпаете.";
        } else if (type == 5) {
            // веки: темно, щёлка, снова темно и только потом он
            float open = t < 14 ? 0 : t < 22 ? (t - 14) / 16F : t < 30 ? (30 - t) / 16F
                    : t < 36 ? 0 : Math.min(1, (t - 36) / 18F);
            int lid = (int) ((height / 2 + 1) * (1 - open));
            g.fill(0, 0, width, lid, 0xFF000000);
            g.fill(0, height - lid, width, height, 0xFF000000);
            if (t > 113) g.fill(0, 0, width, height, t < 119 ? 0xFFB00000 : 0xFF000000);
        }
        g.drawCenteredString(mc.font, caption, width / 2, height - height / 18 - 4, 0xFFFFFF);
    }

    /** Снимок раз в секунду в одну картинку: так не лагает и деревья не мерцают. */
    private static void sample(Minecraft mc) {
        sampled = System.currentTimeMillis();
        if (texture == null) {
            texture = new DynamicTexture(CELLS, CELLS, false);
            textureId = mc.getTextureManager().register("tihiy_map", texture);
        }
        NativeImage image = texture.getPixels();
        originX = (Math.floorDiv(mc.player.getBlockX(), 2) - CELLS / 2) * 2;
        originZ = (Math.floorDiv(mc.player.getBlockZ(), 2) - CELLS / 2) * 2;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < CELLS; i++) {
            for (int j = 0; j < CELLS; j++) {
                int x = originX + i * 2, z = originZ + j * 2;
                pos.set(x, mc.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
                var state = mc.level.getBlockState(pos);
                int color = state.getMapColor(mc.level, pos).col;
                if (state.is(BlockTags.LEAVES)) color = 0x17401F;
                else if (state.is(Blocks.DIRT_PATH) || state.is(Blocks.COARSE_DIRT)) color = 0xD2B070;
                // картинка хранит цвет как ABGR
                image.setPixelRGBA(i, j, 0xFF000000 | (color & 0xFF) << 16 | (color & 0xFF00) | (color >> 16 & 0xFF));
            }
        }
        texture.upload();
    }

    private static int px(int left, double x) {
        return left + (int) (x - originX);
    }

    private static int pz(int top, double z) {
        return top + (int) (z - originZ);
    }

    private static void marker(GuiGraphics g, Minecraft mc, int left, int top, BlockPos at, int color, int r) {
        int x = clamp(px(left, at.getX()), left + r, left + SIZE - r);
        int z = clamp(pz(top, at.getZ()), top + r, top + SIZE - r);
        g.fill(x - r, z - r, x + r, z + r, color);
    }

    private static void tag(GuiGraphics g, Minecraft mc, int left, int top, BlockPos at, String name) {
        int half = mc.font.width(name) / 2 + 1;
        int x = clamp(px(left, at.getX()), left + half, left + SIZE - half);
        int z = clamp(pz(top, at.getZ()) - 12, top + 1, top + SIZE - 10);
        g.drawCenteredString(mc.font, name, x, z, 0xFFFFFF);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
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
}
