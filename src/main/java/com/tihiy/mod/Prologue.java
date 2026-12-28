package com.tihiy.mod;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Отдельная локация в небе: остановка, тропа в лесу и двухэтажный дом. */
public class Prologue {
    public static final BlockPos ORIGIN = new BlockPos(20000, 150, 0);
    private static ServerLevel level;

    private static void set(int x, int y, int z, BlockState state) {
        level.setBlock(ORIGIN.offset(x, y, z), state, 2);
    }

    private static void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    public static void build(ServerLevel target) {
        level = target;
        Random rnd = new Random(7);

        // земля и пустое пространство над ней
        for (int x = -8; x <= 116; x++) {
            for (int z = -28; z <= 20; z++) {
                for (int y = 0; y <= 14; y++) set(x, y, z, Blocks.AIR);
                set(x, -2, z, Blocks.DIRT);
                boolean path = x >= -3 && x <= 81 && Math.abs(z) <= 1;
                set(x, -1, z, path ? (rnd.nextInt(3) == 0 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH)
                        : (rnd.nextInt(4) == 0 ? Blocks.PODZOL : Blocks.GRASS_BLOCK));
            }
        }

        // лес
        for (int i = 0; i < 420; i++) {
            int x = -6 + rnd.nextInt(120), z = -26 + rnd.nextInt(45);
            if (Math.abs(z) <= 4 && x < 84) continue;
            if (x >= 79 && x <= 110 && z >= -19 && z <= 9) continue;
            int h = 5 + rnd.nextInt(5);
            for (int y = 0; y < h; y++) set(x, y, z, Blocks.SPRUCE_LOG);
            BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            for (int y = h - 3; y <= h; y++) {
                int r = y >= h - 1 ? 1 : 2;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) <= r && (dx != 0 || dz != 0 || y == h)) {
                            set(x + dx, y, z + dz, leaves);
                        }
                    }
                }
            }
        }

        // невидимые стены вдоль тропы
        for (int y = 0; y <= 5; y++) {
            for (int x = -4; x <= 81; x++) {
                set(x, y, -2, Blocks.BARRIER);
                set(x, y, 2, Blocks.BARRIER);
            }
            for (int z = -1; z <= 1; z++) set(-4, y, z, Blocks.BARRIER);
        }

        // остановка
        for (int y = 0; y <= 2; y++) set(-3, y, -1, Blocks.OAK_FENCE);
        set(-3, 3, -1, Blocks.LANTERN);

        house(rnd);
    }

    private static void house(Random rnd) {
        // стены, полы и потолок
        for (int x = 82; x <= 108; x++) {
            for (int z = -17; z <= 7; z++) {
                for (int y = -1; y <= 10; y++) {
                    boolean outer = x == 82 || x == 108 || z == -17 || z == 7;
                    boolean inner = x == 95 || z == -5;
                    if (y == -1 || y == 4) set(x, y, z, rnd.nextInt(6) == 0 ? Blocks.OAK_PLANKS : Blocks.SPRUCE_PLANKS);
                    else if (y == 9) set(x, y, z, Blocks.DARK_OAK_PLANKS);
                    else if (y == 10) set(x, y, z, outer ? Blocks.DARK_OAK_SLAB : Blocks.AIR);
                    else if (outer) {
                        boolean corner = (x == 82 || x == 108) && (z == -17 || z == 7);
                        boolean window = !corner && (y == 1 || y == 2 || y == 6 || y == 7)
                                && (x % 5 == 0 || Math.floorMod(z, 6) == 3) && Math.abs(z) > 1;
                        int r = rnd.nextInt(5);
                        set(x, y, z, corner ? Blocks.DARK_OAK_LOG : window ? Blocks.IRON_BARS
                                : r == 0 ? Blocks.MOSSY_COBBLESTONE : r == 1 ? Blocks.CRACKED_STONE_BRICKS
                                : Blocks.STONE_BRICKS);
                    } else if (inner) set(x, y, z, Blocks.STRIPPED_DARK_OAK_LOG);
                }
            }
        }

        // двери
        door(82, 0, 0, Direction.EAST);
        for (int floor : new int[]{0, 5}) {
            door(95, floor, 1, Direction.EAST);
            door(95, floor, -11, Direction.EAST);
            door(88, floor, -5, Direction.NORTH);
            door(102, floor, -5, Direction.NORTH);
        }

        // лестница на второй этаж
        for (int i = 0; i < 5; i++) {
            for (int z = 5; z <= 6; z++) {
                set(98 + i, i, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
                for (int y = i + 1; y <= 4; y++) set(98 + i, y, z, Blocks.AIR);
            }
        }

        String[][] notes = {
            {"Записка у входа", "Не поднимайтесь наверх после заката."},
            {"Дневник, стр. 1", "Мы купили этот дом весной. По ночам в лесу кто-то стоит."},
            {"Дневник, стр. 2", "Пропали ножи. Дверь в подвал мы не открывали."},
            {"Список", "Свечи. Замок на дверь. Ещё один замок."},
            {"Письмо", "Приезжай за нами. Телефон не ловит."},
            {"Дневник, стр. 3", "Он не говорит. Он только смотрит."},
            {"Детский рисунок", "Подпись: дядя в белой маске живёт наверху."},
            {"Последняя запись", "Если вы это читаете, уходите сейчас."}
        };
        int n = 0;
        for (int floor : new int[]{0, 5}) {
            for (int x : new int[]{84, 97}) {
                for (int z : new int[]{-16, -4}) {
                    room(x, floor, z, notes[n][0], notes[n][1], rnd);
                    n++;
                }
            }
        }
    }

    private static void door(int x, int y, int z, Direction facing) {
        BlockState state = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing);
        set(x, y, z, state);
        set(x, y + 1, z, state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** x, z: северо-западный угол обстановки комнаты. */
    private static void room(int x, int y, int z, String title, String text, Random rnd) {
        // кровать
        BlockState bed = Blocks.BROWN_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        set(x, y, z + 1, bed);
        set(x, y, z, bed.setValue(BedBlock.PART, BedPart.HEAD));

        // высокий шкаф и сундук
        BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.SOUTH);
        set(x + 3, y, z, barrel);
        set(x + 3, y + 1, z, barrel);
        fill(x + 3, y, z, "Старый шкаф", new ItemStack(Items.PAPER, 2));
        set(x + 5, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        fill(x + 5, y, z, "Пыльный сундук", new ItemStack(Items.BREAD, 1));

        // книжные полки, стол, стул
        for (int i = 7; i <= 9; i++) {
            set(x + i, y, z, Blocks.BOOKSHELF);
            set(x + i, y + 1, z, Blocks.BOOKSHELF);
        }
        set(x + 5, y, z + 5, Blocks.DARK_OAK_FENCE);
        set(x + 5, y + 1, z + 5, Blocks.DARK_OAK_PRESSURE_PLATE);
        set(x + 4, y, z + 5, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));

        // записка на пюпитре
        BlockPos pos = ORIGIN.offset(x + 8, y, z + 5);
        BlockState lectern = Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.WEST);
        level.setBlock(pos, lectern, 2);
        LecternBlock.tryPlaceBook(null, level, pos, lectern, book(title, text));

        // паутина и свеча
        set(x, y + 3, z, Blocks.COBWEB);
        set(x + 9, y + 3, z + rnd.nextInt(3), Blocks.COBWEB);
        set(x + 5, y + 3, z + 5, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private static void fill(int x, int y, int z, String name, ItemStack stack) {
        if (level.getBlockEntity(ORIGIN.offset(x, y, z)) instanceof BaseContainerBlockEntity box) {
            box.setCustomName(Component.literal(name));
            box.clearContent();
            box.setItem(13, stack);
        }
    }

    private static ItemStack book(String title, String text) {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString("title", title);
        tag.putString("author", "неизвестно");
        ListTag pages = new ListTag();
        pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(title + "\n\n" + text))));
        tag.put("pages", pages);
        return stack;
    }
}
