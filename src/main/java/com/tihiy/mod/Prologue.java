package com.tihiy.mod;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.RegistryObject;

/** Тропа, дом и деревня прямо в обычном мире. */
public class Prologue {
    /** Начало тропы; высота равна полу дома. */
    public static BlockPos ORIGIN = BlockPos.ZERO;
    private static ServerLevel level;

    private static void set(int x, int y, int z, BlockState state) {
        level.setBlock(ORIGIN.offset(x, y, z), state, 2);
    }

    private static void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    /** Высота земли (без деревьев и травы) в мировых координатах. */
    public static int ground(ServerLevel world, int x, int z) {
        world.getChunk(x >> 4, z >> 4);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x,
                world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        while (pos.getY() > world.getMinBuildHeight() + 5) {
            BlockState below = world.getBlockState(pos.below());
            if (!below.isAir() && !below.is(BlockTags.LOGS) && !below.is(BlockTags.LEAVES)
                    && !below.canBeReplaced()) break;
            if (!below.getFluidState().isEmpty()) break;
            pos.move(Direction.DOWN);
        }
        return pos.getY();
    }

    /** Ищет рядом место поровнее и без воды. */
    public static BlockPos choose(ServerLevel world, BlockPos from) {
        int[][] shifts = {{0, 0}, {320, 0}, {0, 320}, {-320, 0}, {0, -320}};
        int[][] probes = {{0, 0}, {40, 0}, {95, -5}, {-40, 0}, {-40, -60}, {-90, -60}, {-110, -75}, {-70, -45}};
        BlockPos best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int[] s : shifts) {
            int min = 999, max = -999, water = 0;
            for (int[] p : probes) {
                int x = from.getX() + s[0] + p[0], z = from.getZ() + s[1] + p[1];
                int y = ground(world, x, z);
                if (!world.getBlockState(new BlockPos(x, y - 1, z)).getFluidState().isEmpty()) water++;
                min = Math.min(min, y);
                max = Math.max(max, y);
            }
            int score = max - min + water * 12;
            if (score < bestScore) {
                bestScore = score;
                int x = from.getX() + s[0], z = from.getZ() + s[1];
                best = new BlockPos(x, Math.max(64, ground(world, x + 95, z - 5)), z);
            }
            if (bestScore < 7) break;
        }
        return best;
    }

    public static BlockPos villageCenter(ServerLevel world) {
        int x = ORIGIN.getX() - 90, z = ORIGIN.getZ() - 60;
        return new BlockPos(x, Math.max(64, ground(world, x, z)), z);
    }

    public static boolean doorOpen(ServerLevel world) {
        BlockState state = world.getBlockState(ORIGIN.offset(88, 5, 2));
        return state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN);
    }

    public static void build(ServerLevel target, BlockPos village, boolean first) {
        level = target;
        Random rnd = new Random(7);
        if (first) {
            pad(78, 112, -21, 11, 0, 16);
            int vy = village.getY() - ORIGIN.getY();
            meadow(vy, rnd);
            int start = ground(level, ORIGIN.getX(), ORIGIN.getZ()) - ORIGIN.getY();
            int turn = ground(level, ORIGIN.getX() - 40, ORIGIN.getZ()) - ORIGIN.getY();
            path(0, 0, start, 81, 0, 0, rnd);
            path(-40, 0, turn, 0, 0, start, rnd);
            path(-40, -60, vy, -40, 0, turn, rnd);
            path(-59, -60, vy, -40, -60, vy, rnd);
            forest(rnd);
        }
        village(village.getY() - ORIGIN.getY());
        house(rnd);
        decorate();
    }

    /** Ровная площадка с травой. */
    private static void pad(int x1, int x2, int z1, int z2, int y, int height) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                for (int h = 0; h <= height; h++) set(x, y + h, z, Blocks.AIR);
                set(x, y - 1, z, Blocks.GRASS_BLOCK);
                for (int h = 2; h <= 6; h++) set(x, y - h, z, Blocks.DIRT);
            }
        }
    }

    private static void path(int x1, int z1, int y1, int x2, int z2, int y2, Random rnd) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1));
        for (int i = 0; i <= steps; i++) {
            int x = x1 + (x2 - x1) * i / steps, z = z1 + (z2 - z1) * i / steps;
            int y = Math.round(y1 + (y2 - y1) * (i / (float) steps));
            for (int a = -1; a <= 1; a++) {
                int px = x + (z1 == z2 ? 0 : a), pz = z + (z1 == z2 ? a : 0);
                for (int h = 0; h <= 5; h++) set(px, y + h, pz, Blocks.AIR);
                set(px, y - 1, pz, rnd.nextInt(3) == 0 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH);
                for (int h = 2; h <= 4; h++) set(px, y - h, pz, Blocks.DIRT);
            }
        }
    }

    /** Дополнительные деревья вдоль тропы к дому. */
    private static void forest(Random rnd) {
        for (int i = 0; i < 260; i++) {
            int x = -10 + rnd.nextInt(130);
            int z = (5 + rnd.nextInt(24)) * (rnd.nextBoolean() ? 1 : -1);
            if (x >= 76 && x <= 115 && z >= -24 && z <= 14) continue;
            if (x > -46 && x < -34) continue;
            int y = ground(level, ORIGIN.getX() + x, ORIGIN.getZ() + z) - ORIGIN.getY();
            if (!level.getBlockState(ORIGIN.offset(x, y - 1, z)).is(BlockTags.DIRT)) continue;
            tree(x, y, z, 5 + rnd.nextInt(5));
        }
    }

    private static void tree(int x, int base, int z, int h) {
        for (int y = 0; y < h; y++) set(x, base + y, z, Blocks.SPRUCE_LOG);
        BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int y = h - 3; y <= h; y++) {
            int r = y >= h - 1 ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= r && (dx != 0 || dz != 0 || y == h)) {
                        set(x + dx, base + y, z + dz, leaves);
                    }
                }
            }
        }
    }

    public static final String[] NAMES = {"Лёва", "Матвей", "Анна", "Борис", "Вера", "Глеб", "Дарья", "Егор",
            "Жанна", "Захар", "Инна", "Кирилл", "Лида", "Миша", "Нина", "Олег", "Поля", "Роман", "Соня", "Тимур"};

    /** Дома: x, z, ширина, глубина, высота стен, стиль. Дверь смотрит на площадь. */
    private static final int[][] HOUSES = {{-116, -82, 7, 7, 4, 0}, {-101, -86, 9, 7, 4, 1}, {-83, -83, 7, 6, 3, 2},
            {-71, -74, 7, 8, 4, 3}, {-118, -52, 8, 7, 4, 2}, {-101, -45, 7, 7, 3, 3},
            {-85, -48, 9, 8, 4, 0}, {-119, -67, 6, 7, 3, 1}};

    /** Где стоит кровать героя (дом номер 1). */
    public static BlockPos homeBed(BlockPos village) {
        int[] h = HOUSES[0];
        return new BlockPos(ORIGIN.getX() + h[0] + 1, village.getY(), ORIGIN.getZ() + h[1] + 2);
    }

    private static void village(int vy) {
        Block[][] style = {{Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS},
                {Blocks.COBBLESTONE, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_STAIRS, Blocks.OAK_PLANKS},
                {Blocks.WHITE_TERRACOTTA, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS},
                {Blocks.BIRCH_PLANKS, Blocks.SPRUCE_LOG, Blocks.BRICK_STAIRS, Blocks.BRICKS}};
        for (int[] h : HOUSES) {
            int x0 = h[0], z0 = h[1], w = h[2] - 1, d = h[3] - 1, top = h[4];
            Block[] m = style[h[5]];
            for (int dx = 0; dx <= w; dx++) {
                for (int dz = 0; dz <= d; dz++) {
                    boolean wall = dx == 0 || dx == w || dz == 0 || dz == d;
                    boolean corner = (dx == 0 || dx == w) && (dz == 0 || dz == d);
                    set(x0 + dx, vy - 1, z0 + dz, Blocks.OAK_PLANKS);
                    for (int y = 0; y < top + 5; y++) set(x0 + dx, vy + y, z0 + dz, Blocks.AIR);
                    for (int y = 0; y < top; y++) {
                        boolean window = y == 1 && !corner && (dx % 3 == 2 || dz % 3 == 2);
                        if (wall) set(x0 + dx, vy + y, z0 + dz, corner ? m[1] : window ? Blocks.GLASS : m[0]);
                    }
                    set(x0 + dx, vy + top, z0 + dz, m[3]);
                }
            }
            // двускатная крыша из ступенек со свесами
            for (int k = 0; k <= (w + 2) / 2; k++) {
                for (int dz = -1; dz <= d + 1; dz++) {
                    int left = x0 - 1 + k, right = x0 + w + 1 - k;
                    if (left > right) continue;
                    if (left == right) {
                        set(left, vy + top + k, z0 + dz, m[3]);
                        continue;
                    }
                    set(left, vy + top + k, z0 + dz,
                            m[2].defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
                    set(right, vy + top + k, z0 + dz,
                            m[2].defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
                    if (dz == 0 || dz == d) {
                        for (int x = left + 1; x < right; x++) set(x, vy + top + k, z0 + dz, m[0]);
                    }
                }
            }
            bed(x0 + 1, vy, z0 + 1, Blocks.RED_BED);
            set(x0 + w - 1, vy, z0 + 1, Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, Direction.SOUTH));
            set(x0 + w - 1, vy, z0 + d - 1, Blocks.CRAFTING_TABLE);
            set(x0 + 1, vy, z0 + d - 1, Blocks.BARREL);
            set(x0 + w / 2, vy + top - 1, z0 + d / 2,
                    Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            boolean north = z0 < -64;
            door(x0 + w / 2, vy, north ? z0 + d : z0, north ? Direction.SOUTH : Direction.NORTH);
            set(x0 + w / 2 - 1, vy, north ? z0 + d + 1 : z0 - 1, Blocks.POTTED_POPPY);
        }
        // колодец
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean middle = dx == 0 && dz == 0;
                set(-95 + dx, vy - 1, -64 + dz, middle ? Blocks.WATER : Blocks.COBBLESTONE);
                if (!middle) set(-95 + dx, vy, -64 + dz, Blocks.COBBLESTONE_WALL);
                set(-95 + dx, vy + 3, -64 + dz, Blocks.SPRUCE_SLAB);
                if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
                    set(-95 + dx, vy + 1, -64 + dz, Blocks.OAK_FENCE);
                    set(-95 + dx, vy + 2, -64 + dz, Blocks.OAK_FENCE);
                }
            }
        }
        // грядки, сено, фонари
        for (int x = -81; x <= -73; x++) {
            for (int z = -63; z <= -57; z++) {
                if (z == -60) {
                    set(x, vy - 1, z, Blocks.WATER);
                } else {
                    set(x, vy - 1, z, Blocks.FARMLAND);
                    set(x, vy, z, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
                }
            }
        }
        set(-108, vy, -62, Blocks.HAY_BLOCK);
        set(-107, vy, -62, Blocks.HAY_BLOCK);
        set(-108, vy + 1, -62, Blocks.HAY_BLOCK);
        int[][] lamps = {{-107, -71}, {-91, -72}, {-83, -66}, {-105, -55}, {-90, -54}, {-70, -62}};
        for (int[] l : lamps) {
            set(l[0], vy, l[1], Blocks.OAK_FENCE);
            set(l[0], vy + 1, l[1], Blocks.OAK_FENCE);
            set(l[0], vy + 2, l[1], Blocks.LANTERN);
        }
        people(vy);
    }

    private static void people(int vy) {
        AABB area = new AABB(ORIGIN.offset(-92, vy, -64)).inflate(60);
        level.getEntitiesOfClass(Villager.class, area).forEach(Villager::discard);
        level.getEntitiesOfClass(IronGolem.class, area).forEach(IronGolem::discard);
        VillagerType[] types = {VillagerType.PLAINS, VillagerType.TAIGA, VillagerType.SNOW, VillagerType.SAVANNA,
                VillagerType.DESERT, VillagerType.JUNGLE, VillagerType.SWAMP};
        VillagerProfession[] jobs = {VillagerProfession.FARMER, VillagerProfession.LIBRARIAN,
                VillagerProfession.CLERIC, VillagerProfession.ARMORER, VillagerProfession.BUTCHER,
                VillagerProfession.CARTOGRAPHER, VillagerProfession.FISHERMAN, VillagerProfession.FLETCHER,
                VillagerProfession.LEATHERWORKER, VillagerProfession.SHEPHERD};
        for (int i = 0; i < NAMES.length; i++) {
            Villager v = EntityType.VILLAGER.create(level);
            v.setVillagerData(v.getVillagerData().setType(types[(i * 3) % types.length])
                    .setProfession(jobs[i % jobs.length]).setLevel(1 + i % 5));
            v.setVillagerXp(1); // чтобы профессия не сбрасывалась
            v.setCustomName(Component.literal(i == 0 ? "★ Лёва" : NAMES[i]));
            v.setCustomNameVisible(true);
            v.addTag("tihiy_" + i);
            v.setPersistenceRequired();
            int x = -110 + (i % 7) * 6, z = -72 + (i / 7) * 7;
            v.moveTo(ORIGIN.getX() + x + 0.5, ORIGIN.getY() + vy, ORIGIN.getZ() + z + 0.5, 0, 0);
            level.addFreshEntity(v);
        }
        IronGolem golem = EntityType.IRON_GOLEM.create(level);
        golem.moveTo(ORIGIN.getX() - 92.5, ORIGIN.getY() + vy, ORIGIN.getZ() - 58.5, 0, 0);
        level.addFreshEntity(golem);
    }

    /** Ровный луг с плавными краями и лесом вокруг. */
    private static void meadow(int vy, Random rnd) {
        int cx = -95, cz = -64;
        for (int x = cx - 56; x <= cx + 56; x++) {
            for (int z = cz - 56; z <= cz + 56; z++) {
                double r = Math.hypot(x - cx, z - cz);
                if (r > 54 || (x > -46 && Math.abs(z + 60) <= 2)) continue;
                int natural = ground(level, ORIGIN.getX() + x, ORIGIN.getZ() + z) - ORIGIN.getY();
                double k = r <= 36 ? 0 : (r - 36) / 18;
                int y = (int) Math.round(vy + (natural - vy) * k);
                for (int h = y; h <= Math.max(natural, y) + 14; h++) set(x, h, z, Blocks.AIR);
                set(x, y - 1, z, Blocks.GRASS_BLOCK);
                for (int h = 2; h <= 7; h++) set(x, y - h, z, Blocks.DIRT);
                if (r < 36 && rnd.nextInt(9) == 0) {
                    set(x, y, z, rnd.nextInt(4) == 0 ? Blocks.DANDELION : Blocks.GRASS);
                }
            }
        }
        for (int i = 0; i < 260; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, r = 39 + rnd.nextDouble() * 17;
            int x = cx + (int) (Math.cos(a) * r), z = cz + (int) (Math.sin(a) * r);
            if (x > -60 && Math.abs(z + 60) <= 6) continue; // проход с тропы
            int y = ground(level, ORIGIN.getX() + x, ORIGIN.getZ() + z) - ORIGIN.getY();
            if (!level.getBlockState(ORIGIN.offset(x, y - 1, z)).is(BlockTags.DIRT)) continue;
            tree(x, y, z, 5 + rnd.nextInt(5));
        }
    }

    /** Комната из сна: ваш дом, но всё в крови. */
    public static BlockPos dreamRoom(ServerLevel world) {
        level = world;
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int y = -1; y <= 4; y++) {
                    boolean wall = Math.abs(x) == 4 || Math.abs(z) == 4;
                    set(x, 90 + y, z - 140, y == -1 ? Blocks.SPRUCE_PLANKS : y == 4 ? Blocks.DARK_OAK_PLANKS
                            : wall ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.AIR);
                }
                if (Math.abs(x) < 4 && Math.abs(z) < 4 && (x * 7 + z * 3) % 3 == 0) {
                    deco(x, 90, z - 140, Furniture.BLOOD, Direction.NORTH);
                }
            }
        }
        bed(-3, 90, -143, Blocks.RED_BED);
        set(3, 90, -143, Blocks.CHEST);
        set(3, 90, -137, Blocks.CRAFTING_TABLE);
        set(-3, 92, -137, Blocks.SOUL_LANTERN);
        set(3, 92, -143, Blocks.SOUL_LANTERN);
        return ORIGIN.offset(0, 90, -140);
    }

    /** Уют заброшенного дома: балки, ковры, камин, свечи. */
    private static void decorate() {
        for (int y : new int[]{3, 8}) {
            for (int x = 85; x <= 106; x += 7) {
                for (int z = -16; z <= 1; z++) {
                    if (level.getBlockState(ORIGIN.offset(x, y, z)).isAir() && z != -5) {
                        set(x, y, z, Blocks.DARK_OAK_SLAB.defaultBlockState()
                                .setValue(SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
                    }
                }
            }
        }
        for (int x = 86; x <= 92; x++) {
            for (int z = -13; z <= -10; z++) {
                if (level.getBlockState(ORIGIN.offset(x, 0, z)).isAir()) set(x, 0, z, Blocks.RED_CARPET);
            }
        }
        // камин
        for (int dx = 0; dx <= 2; dx++) {
            set(84 + dx, 0, -16, Blocks.BRICKS);
            set(84 + dx, 2, -16, Blocks.BRICK_SLAB);
        }
        set(85, 0, -16, Blocks.SOUL_CAMPFIRE);
        set(84, 1, -16, Blocks.BRICKS);
        set(86, 1, -16, Blocks.BRICKS);
        int[][] candles = {{83, 0, -7}, {94, 0, 6}, {96, 0, -16}, {107, 0, 2}, {83, 5, 0}, {107, 5, 0}};
        for (int[] c : candles) {
            set(c[0], c[1], c[2], Blocks.DARK_OAK_FENCE);
            set(c[0], c[1] + 1, c[2], Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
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

        // его комната
        room(4, 83, 5, -16, new String[]{"Дневник, стр. 2", "Пропали ножи."});
        room(5, 96, 5, -16, new String[]{"Детский рисунок", "Дядя в белой маске живёт наверху."});
        room(6, 96, 5, -8, new String[]{"Дневник, стр. 3", "Он не говорит. Он только смотрит."});
        deco(87, 5, -6, Furniture.HEAD, Direction.NORTH);
        deco(88, 5, -6, Furniture.BODY, Direction.NORTH);
        deco(89, 5, -6, Furniture.LEGS, Direction.NORTH);
        for (int i = 86; i <= 90; i++) deco(i, 5, -7 + i % 3, Furniture.BLOOD, Direction.EAST);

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
            boolean nearDoor = (y == 5 && x >= 84 && x <= 93 && z >= -9) || Math.abs(x - 88) <= 2 || Math.abs(x - 102) <= 1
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
