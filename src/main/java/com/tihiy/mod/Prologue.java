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

    public static final BlockPos VILLAGE = ORIGIN.offset(-90, 0, -60);
    private static final int[][] PATH = {{-90, -60}, {-40, -60}, {-40, 0}, {81, 0}};

    public static boolean doorOpen(ServerLevel world) {
        BlockState state = world.getBlockState(ORIGIN.offset(88, 5, 2));
        return state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN);
    }

    /** Не даёт уйти с начала тропы назад, пока не началась погоня. */
    public static void gate(ServerLevel world, boolean closed) {
        for (int y = 0; y <= 4; y++) {
            for (int z = -1; z <= 1; z++) {
                world.setBlock(ORIGIN.offset(-2, y, z),
                        (closed ? Blocks.BARRIER : Blocks.AIR).defaultBlockState(), 2);
            }
        }
    }

    public static void build(ServerLevel target) {
        level = target;
        Random rnd = new Random(7);
        if (!level.getBlockState(ORIGIN.offset(-130, -2, -105)).is(Blocks.BEDROCK)) {
            terrain(rnd);
        }
        village();
        house(rnd);
    }

    private static double toPath(int x, int z) {
        double best = 999;
        for (int i = 0; i + 1 < PATH.length; i++) {
            double cx = Math.max(Math.min(PATH[i][0], PATH[i + 1][0]), Math.min(x, Math.max(PATH[i][0], PATH[i + 1][0])));
            double cz = Math.max(Math.min(PATH[i][1], PATH[i + 1][1]), Math.min(z, Math.max(PATH[i][1], PATH[i + 1][1])));
            best = Math.min(best, Math.hypot(x - cx, z - cz));
        }
        return best;
    }

    private static boolean meadow(int x, int z) {
        return x < -46 && z < -22;
    }

    private static void terrain(Random rnd) {
        Block[] flowers = {Blocks.GRASS, Blocks.GRASS, Blocks.GRASS, Blocks.FERN, Blocks.POPPY, Blocks.DANDELION,
                Blocks.OXEYE_DAISY, Blocks.CORNFLOWER};
        for (int x = -130; x <= 150; x++) {
            for (int z = -105; z <= 55; z++) {
                boolean path = toPath(x, z) <= 1.5;
                set(x, -2, z, Blocks.DIRT);
                set(x, -1, z, path ? (rnd.nextInt(3) == 0 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH)
                        : (!meadow(x, z) && rnd.nextInt(5) == 0 ? Blocks.PODZOL : Blocks.GRASS_BLOCK));
                if (!path && rnd.nextInt(meadow(x, z) ? 5 : 11) == 0) {
                    set(x, 0, z, meadow(x, z) ? flowers[rnd.nextInt(flowers.length)]
                            : (rnd.nextBoolean() ? Blocks.FERN : Blocks.GRASS));
                }
                if (x == -130 || x == 150 || z == -105 || z == 55) {
                    for (int y = 0; y <= 4; y++) set(x, y, z, Blocks.BARRIER);
                }
            }
        }
        for (int i = 0; i < 2400; i++) {
            int x = -127 + rnd.nextInt(274), z = -102 + rnd.nextInt(154);
            if (meadow(x, z) || toPath(x, z) <= 4.5) continue;
            if (x >= 79 && x <= 112 && z >= -20 && z <= 10) continue;
            tree(x, z, 5 + rnd.nextInt(5), rnd.nextInt(4) == 0);
        }
        for (int y = 0; y <= 4; y++) {
            for (int x = 0; x <= 81; x++) {
                set(x, y, -2, Blocks.BARRIER);
                set(x, y, 2, Blocks.BARRIER);
            }
        }
        for (int x = -80; x <= 70; x += 25) {
            int z = x < -40 ? -58 : 2;
            if (x >= 0) continue;
            set(x, 0, z, Blocks.OAK_FENCE);
            set(x, 1, z, Blocks.LANTERN);
        }
        set(-130, -2, -105, Blocks.BEDROCK);
    }

    private static void tree(int x, int z, int h, boolean oak) {
        for (int y = 0; y < h; y++) set(x, y, z, oak ? Blocks.DARK_OAK_LOG : Blocks.SPRUCE_LOG);
        BlockState leaves = (oak ? Blocks.DARK_OAK_LEAVES : Blocks.SPRUCE_LEAVES)
                .defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int y = h - 3; y <= h; y++) {
            int r = y >= h - 1 ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= r + (oak ? 1 : 0) && (dx != 0 || dz != 0 || y == h)) {
                        set(x + dx, y, z + dz, leaves);
                    }
                }
            }
        }
    }

    private static void village() {
        int[][] houses = {{-112, -76}, {-100, -78}, {-86, -77}, {-74, -74},
                {-112, -52}, {-99, -49}, {-85, -50}, {-112, -64}};
        for (int[] h : houses) {
            for (int dx = 0; dx <= 6; dx++) {
                for (int dz = 0; dz <= 5; dz++) {
                    boolean wall = dx == 0 || dx == 6 || dz == 0 || dz == 5;
                    boolean corner = (dx == 0 || dx == 6) && (dz == 0 || dz == 5);
                    for (int y = 0; y <= 3; y++) {
                        boolean window = y == 1 && (dx == 1 || dx == 5) && (dz == 0 || dz == 5);
                        set(h[0] + dx, y, h[1] + dz, !wall ? Blocks.AIR : corner ? Blocks.OAK_LOG
                                : window ? Blocks.GLOWSTONE : Blocks.OAK_PLANKS);
                    }
                    set(h[0] + dx, 4, h[1] + dz, Blocks.DARK_OAK_PLANKS);
                    if (dx > 0 && dx < 6 && dz > 0 && dz < 5) set(h[0] + dx, 5, h[1] + dz, Blocks.DARK_OAK_SLAB);
                }
            }
            boolean north = h[1] < -60;
            door(h[0] + 3, 0, north ? h[1] + 5 : h[1], north ? Direction.SOUTH : Direction.NORTH);
        }
        // колодец и фонари на площади
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(-95 + dx, 0, -64 + dz, dx == 0 && dz == 0 ? Blocks.WATER : Blocks.COBBLESTONE);
            }
        }
        for (int x = -106; x <= -76; x += 10) {
            set(x, 0, -66, Blocks.OAK_FENCE);
            set(x, 1, -66, Blocks.OAK_FENCE);
            set(x, 2, -66, Blocks.LANTERN);
        }
        level.getEntitiesOfClass(Villager.class, new AABB(VILLAGE).inflate(50)).forEach(Villager::discard);
        for (int x : new int[]{-104, -97, -88, -81}) {
            Villager v = EntityType.VILLAGER.create(level);
            v.moveTo(ORIGIN.getX() + x, ORIGIN.getY(), ORIGIN.getZ() - 69.5, 0, 0);
            level.addFreshEntity(v);
        }
    }

    private static void house(Random rnd) {
        for (int x = 82; x <= 108; x++) {
            for (int z = -17; z <= 7; z++) {
                for (int y = -1; y <= 10; y++) {
                    boolean outer = x == 82 || x == 108 || z == -17 || z == 7;
                    // внизу четыре комнаты, наверху одна большая и коридор
                    boolean inner = y < 4 ? (x == 95 || z == -5) : z == 2;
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
                    } else set(x, y, z, inner ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.AIR);
                }
            }
        }

        door(82, 0, 0, Direction.EAST);
        door(95, 0, 1, Direction.EAST);
        door(95, 0, -11, Direction.EAST);
        door(88, 0, -5, Direction.NORTH);
        door(102, 0, -5, Direction.NORTH);
        door(88, 5, 2, Direction.NORTH); // единственная дверь на втором этаже

        // тёплые фонари у входа
        for (int z : new int[]{-3, 3}) {
            set(81, 0, z, Blocks.SPRUCE_FENCE);
            set(81, 1, z, Blocks.SPRUCE_FENCE);
            set(81, 2, z, Blocks.LANTERN);
        }

        for (int i = 0; i < 5; i++) {
            for (int z = 5; z <= 6; z++) {
                set(98 + i, i, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
                for (int y = i + 1; y <= 4; y++) set(98 + i, y, z, Blocks.AIR);
            }
        }

        room(0, 84, 0, -15, new String[]{"Записка у входа", "Не поднимайтесь наверх после заката."});
        room(1, 84, 0, -3, new String[]{"Список на кухне", "Свечи. Замок на дверь. Ещё один замок."});
        room(2, 97, 0, -15, new String[]{"Дневник, стр. 1", "По ночам в лесу кто-то стоит."});
        room(3, 97, 0, -3, new String[]{"Письмо", "Приезжай за нами. Телефон не ловит."});
        clutter(rnd, 83, 94, 0, -16, -6);
        clutter(rnd, 83, 94, 0, -4, 6);
        clutter(rnd, 96, 107, 0, -16, -6);
        clutter(rnd, 96, 107, 0, -4, 3);

        // его комната
        room(4, 83, 5, -16, new String[]{"Дневник, стр. 2", "Пропали ножи."});
        room(5, 96, 5, -16, new String[]{"Детский рисунок", "Дядя в белой маске живёт наверху."});
        room(6, 96, 5, -8, new String[]{"Дневник, стр. 3", "Он не говорит. Он только смотрит."});
        clutter(rnd, 83, 107, 5, -16, 1);
        clutter(rnd, 83, 107, 5, -16, 1);
        deco(89, 5, -4, Furniture.BODY, Direction.EAST);
        for (int i = 86; i <= 92; i++) deco(i, 5, -3 - i % 2, Furniture.BLOOD, Direction.EAST);

        for (int i = 6; i < 81; i += 3) deco(i, 0, i % 2 == 0 ? 0 : 1, Furniture.FOOTPRINTS, Direction.EAST);
        for (int i = 84; i < 97; i += 2) deco(i, 0, i % 4 == 0 ? 1 : 2, Furniture.FOOTPRINTS, Direction.EAST);
        for (int i = 3; i >= -2; i -= 2) deco(88, 5, i, Furniture.FOOTPRINTS, Direction.NORTH);
        deco(97, 0, 3, Furniture.BLOOD, Direction.WEST);
    }

    private static void deco(int x, int y, int z, RegistryObject<Block> block, Direction facing) {
        set(x, y, z, block.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing));
    }

    /** Мелкие вещи вдоль стен, не загораживая двери. */
    private static void clutter(Random rnd, int x1, int x2, int y, int z1, int z2) {
        BlockState[] things = {Blocks.COBWEB.defaultBlockState(), Blocks.CANDLE.defaultBlockState(),
                Blocks.FLOWER_POT.defaultBlockState(), Blocks.POTTED_DEAD_BUSH.defaultBlockState(),
                Blocks.BARREL.defaultBlockState(), Blocks.BOOKSHELF.defaultBlockState(),
                Blocks.COMPOSTER.defaultBlockState(), Blocks.BROWN_CARPET.defaultBlockState(),
                Blocks.CAULDRON.defaultBlockState(), Blocks.LOOM.defaultBlockState(),
                Furniture.CHAIR.get().defaultBlockState(), Furniture.TABLE.get().defaultBlockState()};
        for (int i = 0; i < 18; i++) {
            int x = x1 + rnd.nextInt(x2 - x1 + 1), z = z1 + rnd.nextInt(z2 - z1 + 1);
            if (rnd.nextBoolean()) x = rnd.nextBoolean() ? x1 : x2;
            else z = rnd.nextBoolean() ? z1 : z2;
            boolean nearDoor = Math.abs(x - 88) <= 2 || Math.abs(x - 102) <= 1
                    || Math.abs(z) <= 2 || Math.abs(z + 11) <= 1 || (z >= 3 && x >= 96);
            if (nearDoor || !level.getBlockState(ORIGIN.offset(x, y, z)).isAir()) continue;
            set(x, y, z, things[rnd.nextInt(things.length)]);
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
