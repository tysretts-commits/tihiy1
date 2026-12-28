package com.tihiy.mod;

import java.util.Random;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.RegistryObject;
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
        for (int x = -50; x <= 116; x++) {
            for (int z = -28; z <= 20; z++) {
                for (int y = 0; y <= 14; y++) set(x, y, z, Blocks.AIR);
                set(x, -2, z, Blocks.DIRT);
                boolean path = x >= -45 && x <= 81 && Math.abs(z) <= 1;
                set(x, -1, z, path ? (rnd.nextInt(3) == 0 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH)
                        : (rnd.nextInt(4) == 0 ? Blocks.PODZOL : Blocks.GRASS_BLOCK));
            }
        }

        // лес
        for (int i = 0; i < 620; i++) {
            int x = -48 + rnd.nextInt(162), z = -26 + rnd.nextInt(45);
            if (Math.abs(z) <= 4 && x < 84) continue;
            if (x < -20 && z > -16 && z < 16) continue;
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
            for (int x = -46; x <= 81; x++) {
                set(x, y, -2, Blocks.BARRIER);
                set(x, y, 2, Blocks.BARRIER);
            }
            for (int z = -1; z <= 1; z++) set(-46, y, z, Blocks.BARRIER);
        }

        village();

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
            {"Список на кухне", "Свечи. Замок на дверь. Ещё один замок."},
            {"Дневник, стр. 1", "Мы купили этот дом весной. По ночам в лесу кто-то стоит."},
            {"Письмо", "Приезжай за нами. Телефон не ловит."},
            {"Дневник, стр. 2", "Пропали ножи. Дверь в подвал мы не открывали."},
            {"Детский рисунок", "Подпись: дядя в белой маске живёт наверху."},
            {"Дневник, стр. 3", "Он не говорит. Он только смотрит."}
        };
        // гостиная, кухня, библиотека, кладовая
        room(0, 84, 0, -15, notes[0]);
        room(1, 84, 0, -3, notes[1]);
        room(2, 97, 0, -15, notes[2]);
        room(3, 97, 0, -3, notes[3]);
        // спальня, детская, кабинет, его комната
        room(4, 84, 5, -15, notes[4]);
        room(5, 84, 5, -3, notes[5]);
        room(6, 97, 5, -3, notes[6]);
        deco(100, 5, -11, Furniture.BODY, Direction.EAST);

        // следы и кровь
        for (int i = 6; i < 81; i += 3) deco(i, 0, i % 2 == 0 ? 0 : 1, Furniture.FOOTPRINTS, Direction.EAST);
        for (int i = 84; i < 97; i += 2) deco(i, 0, i % 4 == 0 ? 1 : 2, Furniture.FOOTPRINTS, Direction.EAST);
        for (int i = 93; i < 103; i += 2) deco(i, 5, -11, Furniture.BLOOD, Direction.EAST);
        deco(101, 5, -10, Furniture.BLOOD, Direction.NORTH);
        deco(99, 5, -11, Furniture.BLOOD, Direction.SOUTH);
        deco(97, 0, 4, Furniture.BLOOD, Direction.WEST);
    }

    private static void deco(int x, int y, int z, RegistryObject<Block> block, Direction facing) {
        set(x, y, z, block.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing));
    }

    private static void village() {
        for (int x : new int[]{-44, -36, -28}) {
            for (int side : new int[]{-1, 1}) {
                for (int dx = 0; dx <= 5; dx++) {
                    for (int dz = 0; dz <= 5; dz++) {
                        int z = side * (4 + dz);
                        boolean wall = dx == 0 || dx == 5 || dz == 0 || dz == 5;
                        boolean corner = (dx == 0 || dx == 5) && (dz == 0 || dz == 5);
                        for (int y = 0; y <= 3; y++) {
                            if (!wall) continue;
                            boolean window = dz == 0 && y == 1 && (dx == 1 || dx == 4);
                            set(x + dx, y, z, corner ? Blocks.OAK_LOG : window ? Blocks.GLOWSTONE : Blocks.OAK_PLANKS);
                        }
                        set(x + dx, 4, z, Blocks.DARK_OAK_PLANKS);
                        if (dx > 0 && dx < 5 && dz > 0 && dz < 5) set(x + dx, 5, z, Blocks.DARK_OAK_SLAB);
                    }
                }
                door(x + 3, 0, side * 4, side > 0 ? Direction.SOUTH : Direction.NORTH);
            }
            set(x - 2, 0, -3, Blocks.OAK_FENCE);
            set(x - 2, 1, -3, Blocks.OAK_FENCE);
            set(x - 2, 2, -3, Blocks.LANTERN);
        }
        level.getEntitiesOfClass(Villager.class, new AABB(ORIGIN).inflate(60)).forEach(Villager::discard);
        for (int x : new int[]{-40, -33, -31}) {
            Villager v = EntityType.VILLAGER.create(level);
            v.moveTo(ORIGIN.getX() + x, ORIGIN.getY(), ORIGIN.getZ() + 3.5, 90, 0);
            v.setNoAi(true);
            level.addFreshEntity(v);
        }
    }

    private static void door(int x, int y, int z, Direction facing) {
        BlockState state = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing);
        set(x, y, z, state);
        set(x, y + 1, z, state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** x, z: угол обстановки комнаты 8 на 8. */
    private static void room(int type, int x, int y, int z, String[] note) {
        set(x, y + 3, z, Blocks.COBWEB);
        set(x + 9, y + 3, z + 6, Blocks.COBWEB);
        set(x + 5, y + 3, z + 3, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        switch (type) {
            case 0 -> { // гостиная
                for (int i = 2; i <= 4; i++) deco(x + i, y, z, Furniture.SOFA, Direction.SOUTH);
                deco(x + 3, y, z + 2, Furniture.TABLE, Direction.SOUTH);
                deco(x + 8, y, z, Furniture.CLOCK, Direction.SOUTH);
                for (int i = 2; i <= 4; i++) set(x + i, y, z + 1, Blocks.RED_CARPET);
            }
            case 1 -> { // кухня
                set(x + 2, y, z + 6, Blocks.SMOKER);
                set(x + 3, y, z + 6, Blocks.CAULDRON);
                set(x + 4, y, z + 6, Blocks.CRAFTING_TABLE);
                deco(x + 5, y, z + 3, Furniture.TABLE, Direction.NORTH);
                deco(x + 4, y, z + 3, Furniture.CHAIR, Direction.EAST);
                deco(x + 6, y, z + 3, Furniture.CHAIR, Direction.WEST);
                set(x + 8, y, z + 6, Blocks.BARREL);
                fill(x + 8, y, z + 6, "Ящик с припасами", new ItemStack(Items.ROTTEN_FLESH, 2));
            }
            case 2 -> { // библиотека
                for (int i = 1; i <= 8; i += 3) {
                    for (int k = 0; k < 4; k++) {
                        set(x + i, y, z + k, Blocks.BOOKSHELF);
                        set(x + i, y + 1, z + k, k == 2 ? Blocks.COBWEB : Blocks.BOOKSHELF);
                    }
                }
                deco(x + 5, y, z + 6, Furniture.CHAIR, Direction.NORTH);
            }
            case 3 -> { // кладовая
                for (int i = 1; i <= 7; i += 2) {
                    set(x + i, y, z + 6, Blocks.BARREL);
                    fill(x + i, y, z + 6, "Старая бочка", new ItemStack(Items.STRING, 1 + i));
                }
                set(x + 2, y, z + 1, Blocks.HAY_BLOCK);
                set(x + 3, y, z + 1, Blocks.COBWEB);
            }
            case 4 -> { // спальня
                bed(x + 2, y, z, Blocks.BROWN_BED);
                bed(x + 3, y, z, Blocks.BROWN_BED);
                deco(x + 7, y, z, Furniture.WARDROBE, Direction.SOUTH);
                set(x + 5, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
                fill(x + 5, y, z, "Пыльный сундук", new ItemStack(Items.PAPER, 3));
            }
            case 5 -> { // детская
                bed(x + 1, y, z, Blocks.WHITE_BED);
                for (int i = 3; i <= 6; i++) set(x + i, y, z + 4, i % 2 == 0 ? Blocks.PINK_CARPET : Blocks.LIGHT_BLUE_CARPET);
                set(x + 5, y, z + 2, Blocks.NOTE_BLOCK);
                deco(x + 8, y, z, Furniture.WARDROBE, Direction.SOUTH);
            }
            default -> { // кабинет
                deco(x + 4, y, z + 2, Furniture.TABLE, Direction.SOUTH);
                deco(x + 4, y, z + 3, Furniture.CHAIR, Direction.NORTH);
                deco(x + 8, y, z, Furniture.CLOCK, Direction.SOUTH);
                set(x + 1, y, z, Blocks.BOOKSHELF);
                set(x + 2, y, z, Blocks.BOOKSHELF);
            }
        }
        BlockPos pos = ORIGIN.offset(x + 7, y, z + 5);
        BlockState lectern = Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.WEST);
        level.setBlock(pos, lectern, 2);
        LecternBlock.tryPlaceBook(null, level, pos, lectern, book(note[0], note[1]));
    }

    private static void bed(int x, int y, int z, Block block) {
        BlockState bed = block.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        set(x, y, z + 1, bed);
        set(x, y, z, bed.setValue(BedBlock.PART, BedPart.HEAD));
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
