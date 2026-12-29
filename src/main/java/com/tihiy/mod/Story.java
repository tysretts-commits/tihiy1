package com.tihiy.mod;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.core.Rotations;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.BedBlock;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.joml.Vector3f;
import net.minecraft.world.entity.Pose;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.GameRules;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class Story {
    public static final int HOUSE = 0, CHASE = 1, STALK = 2, TRAPPED = 3,
            AFTER_TRAP = 4, VISIT = 5, TOGETHER = 6, MEET = 7, THREAT = 8, WAKE = 9, HOME = 10, DREAM = 11, FRIEND = 12, RETURN = 13;
    private static final int SAFE_RADIUS = 32;

    public static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag kept = root.getCompound(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, kept);
        CompoundTag d = kept.getCompound("tihiy_story");
        kept.put("tihiy_story", d);
        return d;
    }

    public static Component text(String s) {
        return Component.literal(s);
    }

    private static String g(ServerPlayer p, String female, String male) {
        return data(p).getString("gender").equals("male") ? male : female;
    }

    public static boolean inVillage(ServerPlayer p, CompoundTag d) {
        if (!d.contains("village") || p.level().dimension() != Level.OVERWORLD) return false;
        BlockPos v = BlockPos.of(d.getLong("village"));
        double dx = p.getX() - v.getX(), dz = p.getZ() - v.getZ();
        return dx * dx + dz * dz < SAFE_RADIUS * SAFE_RADIUS;
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !data(p).contains("gender")) {
            Net.openGender(p);
        }
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("tihiy");
        LiteralArgumentBuilder<CommandSourceStack> gender = Commands.literal("gender");
        for (String value : new String[]{"female", "male"}) {
            gender.then(Commands.literal(value).executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                data(p).putString("gender", value);
                if (!data(p).contains("origin")) start(p);
                return 1;
            }));
        }
        root.then(gender);
        LiteralArgumentBuilder<CommandSourceStack> talk = Commands.literal("talk");
        for (String result : new String[]{"matvey", "go", "stay"}) {
            talk.then(Commands.literal(result).executes(c -> {
                talked(c.getSource().getPlayerOrException(), result);
                return 1;
            }));
        }
        root.then(talk);
        root.then(Commands.literal("scream").executes(c -> {
            scream(c.getSource().getPlayerOrException());
            return 1;
        }));
        root.then(Commands.literal("start").executes(c -> {
            start(c.getSource().getPlayerOrException());
            return 1;
        }));
        root.then(Commands.literal("trap").requires(s -> s.hasPermission(2)).executes(c -> {
            trap(c.getSource().getPlayerOrException());
            return 1;
        }));
        root.then(Commands.literal("night").requires(s -> s.hasPermission(2)).executes(c -> {
            visit(c.getSource().getPlayerOrException());
            return 1;
        }));
        LiteralArgumentBuilder<CommandSourceStack> answer = Commands.literal("answer");
        for (int i = 1; i <= 3; i++) {
            int choice = i;
            answer.then(Commands.literal(String.valueOf(i)).executes(c -> {
                answer(c.getSource().getPlayerOrException(), choice);
                return 1;
            }));
        }
        root.then(answer);
        event.getDispatcher().register(root);
    }

    private static TihiyEntity find(ServerPlayer p) {
        CompoundTag d = data(p);
        if (!d.hasUUID("tihiy")) return null;
        Entity e = p.serverLevel().getEntity(d.getUUID("tihiy"));
        return e instanceof TihiyEntity t && t.isAlive() ? t : null;
    }

    private static TihiyEntity place(ServerPlayer p, BlockPos pos) {
        TihiyEntity t = find(p);
        if (t == null) {
            t = TihiyMod.TIHIY.get().create(p.serverLevel());
            t.setOwner(p.getUUID());
            t.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
            p.serverLevel().addFreshEntity(t);
            data(p).putUUID("tihiy", t.getUUID());
        } else {
            t.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        }
        t.setNoAi(false);
        return t;
    }

    private static BlockPos near(ServerPlayer p, int distance) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        int x = (int) Math.floor(p.getX() - look.x * distance);
        int z = (int) Math.floor(p.getZ() - look.z * distance);
        return new BlockPos(x, Prologue.ground(p.serverLevel(), x, z), z);
    }

    private static void start(ServerPlayer p) {
        if (p.level().dimension() != Level.OVERWORLD) return;
        ServerLevel level = p.serverLevel();
        CompoundTag d = data(p);
        TihiyEntity old = find(p);
        if (old != null) old.discard();
        d.remove("tihiy");
        boolean first = !d.contains("origin");
        if (first) d.putLong("origin", Prologue.choose(level, p.blockPosition()).asLong());
        Prologue.ORIGIN = BlockPos.of(d.getLong("origin"));
        BlockPos village = first ? Prologue.villageCenter(level) : BlockPos.of(d.getLong("village"));
        d.putLong("village", village.asLong());
        d.putBoolean("prologue", true);
        d.putBoolean("inside", false);
        d.putInt("stage", HOUSE);
        d.putInt("love", 0);
        d.putBoolean("hate", false);
        d.putBoolean("asked", false);

        Prologue.build(level, village, first);
        level.setDayTime(13200);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());

        BlockPos o = Prologue.ORIGIN;
        int y = Prologue.ground(level, o.getX(), o.getZ());
        p.setForcedPose(null);
        p.teleportTo(level, o.getX() + 0.5, y, o.getZ() + 0.5, -90, 0);
        p.setGameMode(GameType.ADVENTURE);
        if (!p.getInventory().contains(new ItemStack(TihiyMod.PHONE.get()))) {
            p.getInventory().add(new ItemStack(TihiyMod.PHONE.get()));
        }
        Net.intro(p, d.getString("gender").equals("male"), false);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && data(p).getBoolean("prologue")) start(p);
    }

    private static void flashlight(ServerPlayer p) {
        CompoundTag d = data(p);
        ServerLevel level = p.serverLevel();
        BlockPos target = null;
        if (p.getMainHandItem().is(TihiyMod.PHONE.get()) || p.getOffhandItem().is(TihiyMod.PHONE.get())) {
            HitResult hit = p.pick(8, 1, false);
            BlockPos pos = hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK
                    ? b.getBlockPos().relative(b.getDirection())
                    : BlockPos.containing(hit.getLocation());
            var state = level.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.LIGHT)) target = pos;
        }
        if (d.contains("light")) {
            BlockPos last = BlockPos.of(d.getLong("light"));
            // мелкие сдвиги не пересчитываем: это и давало лаги
            if (target != null && last.distSqr(target) <= 2) return;
            if (level.getBlockState(last).is(Blocks.LIGHT)) level.setBlock(last, Blocks.AIR.defaultBlockState(), 3);
            d.remove("light");
        }
        if (target != null) {
            level.setBlock(target, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 14), 3);
            d.putLong("light", target.asLong());
        }
    }

    private static void hud(ServerPlayer p, CompoundTag d) {
        BlockPos o = Prologue.ORIGIN;
        long village = d.getLong("village");
        long house = o.offset(95, 0, -5).asLong();
        int stage = d.getInt("stage");
        boolean prologue = d.getBoolean("prologue");
        String goal;
        long target = village;
        boolean gloom = prologue;
        if (stage == HOME) {
            goal = "Идти домой и лечь в кровать";
            BlockPos door = Prologue.homeDoor(BlockPos.of(village));
            target = door.asLong();
            beam(p, door.getX() + 0.5, door.getY() + 1, door.getZ() + 1.5);
        } else if (stage == FRIEND) {
            goal = "Найти Лёву";
            Villager lev = person(p, 0);
            if (lev != null) {
                target = lev.blockPosition().asLong();
                beam(p, lev.getX(), lev.getY() + 2.6, lev.getZ());
            }
        } else if (stage == RETURN) {
            goal = "Забрать телефон из заброшки";
            target = house;
        } else if (!prologue) {
            goal = "Жить дальше. Не ходить в лес одному";
        } else if (stage == CHASE) {
            goal = "Бежать в деревню!";
        } else {
            if (p.getX() > o.getX() + 82.5) d.putBoolean("inside", true);
            goal = d.getBoolean("inside") ? "Исследовать заброшку" : "Дойти до заброшки";
            target = house;
        }
        Net.hud(p, goal, target, house, village, Prologue.homeDoor(BlockPos.of(village)).asLong(), gloom);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        CompoundTag d = data(p);
        if (!d.contains("origin") || p.level().dimension() != Level.OVERWORLD || !p.isAlive()) return;
        Prologue.ORIGIN = BlockPos.of(d.getLong("origin"));
        if (p.tickCount % 4 == 0) flashlight(p);
        if (p.tickCount % 20 == 0) hud(p, d);
        // в ваш дом никто не заходит
        if (p.tickCount % 20 == 5) {
            for (Villager v : p.serverLevel().getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(40))) {
                if (!Prologue.insideHome(v.blockPosition())) continue;
                BlockPos out = Prologue.homeDoor(BlockPos.of(d.getLong("village")));
                v.teleportTo(out.getX() + 0.5, out.getY(), out.getZ() - 2.5);
            }
        }
        boolean prologue = d.getBoolean("prologue");
        if (p.tickCount % 240 == 0 && prologue) {
            p.playNotifySound(SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 0.8F, 0.8F);
        }
        int stage = d.getInt("stage");
        TihiyEntity t = find(p);
        BlockPos o = Prologue.ORIGIN;

        if (stage == HOUSE && prologue) {
            if (Prologue.doorOpen(p.serverLevel())) {
                meetStart(p, d);
            } else if (p.getX() < o.getX() + 78 && Math.abs(p.getZ() - o.getZ()) > 14 && p.tickCount % 20 == 0) {
                p.teleportTo(p.getX(), Prologue.ground(p.serverLevel(), p.getBlockX(), o.getZ()), o.getZ() + 0.5);
                p.displayClientMessage(text("Лучше не сходить с тропы."), true);
            }
        } else if (stage == MEET) {
            meet(p, d, t);
        } else if (stage == CHASE) {
            chase(p, d, t);
        } else if (stage == THREAT) {
            int n = d.getInt("scene") + 1;
            d.putInt("scene", n);
            if (n >= 220) scream(p);
        } else if (stage == WAKE) {
            wake(p, d, t);
        } else if (stage == DREAM) {
            dream(p, d, t);
        } else if (stage == RETURN) {
            returning(p, d);
        } else if (stage == STALK && p.tickCount % 600 == 0 && !inVillage(p, d)) {
            if (p.level().getGameTime() - d.getLong("since") > 24000) {
                trap(p);
            } else if (t == null || p.distanceToSqr(t) > 40 * 40) {
                place(p, near(p, 24));
                p.sendSystemMessage(text("Где-то позади хрустнула ветка."));
            }
        }

        if (p.isSleeping() && p.getSleepTimer() > 60
                && (stage == AFTER_TRAP && (d.getInt("love") > 0 || d.getBoolean("hate")))) {
            p.stopSleepInBed(true, true);
            visit(p);
        }
    }

    private static void next(CompoundTag d, int stage) {
        d.putInt("stage", stage);
        d.putInt("scene", 0);
    }

    private static void face(Entity t, double x, double z) {
        float yaw = (float) Math.toDegrees(Math.atan2(z - t.getZ(), x - t.getX())) - 90;
        t.setYRot(yaw);
        t.setYBodyRot(yaw);
        t.setYHeadRot(yaw);
    }

    /** Ставит игрока в дверях так, чтобы всю комнату было видно. */
    private static void meetStart(ServerPlayer p, CompoundTag d) {
        BlockPos o = Prologue.ORIGIN;
        p.teleportTo(p.serverLevel(), o.getX() + 88.5, o.getY() + 5, o.getZ() + 0.6, 180, 20);
        TihiyEntity t = place(p, o.offset(88, 5, -5));
        t.setNoAi(true);
        t.setAnim(1);
        face(t, t.getX(), t.getZ() - 3);
        next(d, MEET);
        Net.scene(p, 1);
    }

    private static void meet(ServerPlayer p, CompoundTag d, TihiyEntity t) {
        if (t == null) {
            next(d, HOUSE);
            return;
        }
        int n = d.getInt("scene") + 1;
        d.putInt("scene", n);
        ServerLevel level = p.serverLevel();
        BlockPos o = Prologue.ORIGIN;
        double dx = t.getX() - p.getX(), dz = t.getZ() - p.getZ();
        double len = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
        dx /= len;
        dz /= len;
        if (n < 60 && n % 24 == 18) { // удар ножом
            level.sendParticles(new DustParticleOptions(new Vector3f(0.45F, 0, 0), 1.4F),
                    o.getX() + 88.5, o.getY() + 5.4, o.getZ() - 5.5, 25, 0.3, 0.25, 0.3, 0);
            level.playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1, 0.6F);
        } else if (n == 60) {
            t.setAnim(2);
            face(t, t.getX(), t.getZ() - 3);
        } else if (n > 60 && n <= 90) { // поворачивается только голова
            float to = (float) Math.toDegrees(Math.atan2(p.getZ() - t.getZ(), p.getX() - t.getX())) - 90;
            t.setYHeadRot(t.getYHeadRot() + Mth.wrapDegrees(to - t.getYHeadRot()) * 0.12F);
        } else if (n == 100) { // встаёт лицом к вам
            t.setAnim(0);
            face(t, p.getX(), p.getZ());
        } else if (n == 112) {
            t.setAnim(4);
        } else if (n == 130) {
            level.setBlock(o.offset(89, 5, -5), Furniture.KNIFE.get().defaultBlockState(), 2);
            level.playSound(null, t.blockPosition(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.HOSTILE, 1.5F, 0.8F);
        } else if (n == 140) {
            t.setAnim(5);
            dropPhone(p, d);
        } else if (n >= 160) {
            next(d, CHASE);
        }
        if (n > 140) flyPhone(p, d, (n - 140) / 20F);
    }

    /** Телефон выскальзывает из руки, крутится и падает на пол. */
    private static void dropPhone(ServerPlayer p, CompoundTag d) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).is(TihiyMod.PHONE.get())) p.getInventory().setItem(i, ItemStack.EMPTY);
        }
        ArmorStand stand = EntityType.ARMOR_STAND.create(p.serverLevel());
        stand.moveTo(p.getX(), p.getY(), p.getZ() - 0.8, 0, 0);
        stand.setInvisible(true);
        stand.setNoGravity(true);
        stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(TihiyMod.PHONE.get()));
        p.serverLevel().addFreshEntity(stand);
        d.putUUID("phone", stand.getUUID());
        p.playNotifySound(SoundEvents.ITEM_FRAME_BREAK, SoundSource.PLAYERS, 1, 0.7F);
    }

    private static void flyPhone(ServerPlayer p, CompoundTag d, float k) {
        if (!d.hasUUID("phone") || !(p.serverLevel().getEntity(d.getUUID("phone")) instanceof ArmorStand stand)) return;
        BlockPos o = Prologue.ORIGIN;
        double y = o.getY() + 5 + 0.3 + 1.4 * k - 2.4 * k * k;
        stand.teleportTo(p.getX() + 0.9 * k, Math.max(o.getY() + 3.9, y), p.getZ() - 0.8 - k);
        stand.setRightArmPose(new Rotations(k * 720, k * 300, 0));
    }

    private static void chase(ServerPlayer p, CompoundTag d, TihiyEntity t) {
        BlockPos o = Prologue.ORIGIN;
        BlockPos village = BlockPos.of(d.getLong("village"));
        int n = d.getInt("scene") + 1;
        d.putInt("scene", n);
        if (n == 40 && t != null) t.setNoAi(false);
        BlockPos porch = Prologue.matveyDoor(village);
        double vx = p.getX() - porch.getX(), vz = p.getZ() - porch.getZ();
        if (vx * vx + vz * vz < 14 * 14) {
            threat(p, d);
            return;
        }
        if (p.tickCount % 10 == 0) guide(p, waypoint(p, village));
        boolean outside = p.getX() < o.getX() + 78;
        if (outside && n > 40 && p.tickCount % 40 == 0 && (t == null || p.distanceToSqr(t) > 24 * 24)) {
            Vec3 back = new Vec3(p.getX() - village.getX(), 0, p.getZ() - village.getZ()).normalize().scale(16);
            int x = (int) Math.floor(p.getX() + back.x), z = (int) Math.floor(p.getZ() + back.z);
            TihiyEntity k = place(p, new BlockPos(x, Prologue.ground(p.serverLevel(), x, z), z));
            k.setAnim(5);
        }
    }

    private static BlockPos waypoint(ServerPlayer p, BlockPos village) {
        BlockPos o = Prologue.ORIGIN;
        double x = p.getX() - o.getX(), z = p.getZ() - o.getZ();
        if (x > 2) return o;
        if (x > -36 && z > -30) return o.offset(-40, 0, 0);
        if (z > -52) return o.offset(-40, 0, -60);
        if (x > -68) return o.offset(-70, 0, -60);
        return Prologue.matveyDoor(village);
    }

    /** Утро. Он стоит у края деревни и проводит топором по горлу. */
    private static void threat(ServerPlayer p, CompoundTag d) {
        ServerLevel level = p.serverLevel();
        BlockPos village = BlockPos.of(d.getLong("village"));
        Vec3 out = new Vec3(p.getX() - village.getX(), 0, p.getZ() - village.getZ()).normalize().scale(10);
        int x = (int) Math.floor(p.getX() + out.x), z = (int) Math.floor(p.getZ() + out.z);
        TihiyEntity t = place(p, new BlockPos(x, Prologue.ground(level, x, z), z));
        t.setNoAi(true);
        t.setAnim(3);
        face(t, p.getX(), p.getZ());
        next(d, THREAT);
        Net.scene(p, 2);
    }

    private static void scream(ServerPlayer p) {
        CompoundTag d = data(p);
        if (d.getInt("stage") != THREAT || d.getInt("scene") < 50) return;
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.GHAST_SCREAM, SoundSource.PLAYERS, 1.5F, 1.5F);
        next(d, WAKE);
        Net.scene(p, 3);
    }

    private static Villager person(ServerPlayer p, int number) {
        for (Villager v : p.serverLevel().getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(70))) {
            if (v.getTags().contains("tihiy_" + number)) return v;
        }
        return null;
    }

    private static void beam(ServerPlayer p, double x, double y, double z) {
        for (int i = 0; i < 12; i++) {
            p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true, x, y + i * 0.8, z, 2, 0.05, 0.2, 0.05, 0);
        }
    }

    /** Он исчезает; через несколько секунд из ближайшего дома выходят Матвей и Анна. */
    private static void wake(ServerPlayer p, CompoundTag d, TihiyEntity t) {
        int n = d.getInt("scene") + 1;
        d.putInt("scene", n);
        Villager husband = person(p, 1);
        Villager wife = person(p, 2);
        if (n == 50 && t != null) {
            t.discard();
            d.remove("tihiy");
        }
        BlockPos porch = Prologue.matveyDoor(BlockPos.of(d.getLong("village")));
        if (n == 100) {
            int shift = 0;
            for (Villager v : new Villager[]{husband, wife}) {
                if (v == null) continue;
                v.stopSleeping();
                v.teleportTo(porch.getX() + 0.5 + shift, porch.getY(), porch.getZ() - 0.5);
                v.setNoAi(false);
                shift++;
            }
            p.serverLevel().playSound(null, porch, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 2, 0.8F);
            p.displayClientMessage(text("В ближнем доме открылась дверь..."), true);
        }
        if (n > 100 && n % 10 == 0) {
            for (Villager v : new Villager[]{husband, wife}) {
                if (v == null) continue;
                if (v.distanceToSqr(p) > 9) v.getNavigation().moveTo(p, 0.6);
                else {
                    v.getNavigation().stop();
                    face(v, p.getX(), p.getZ());
                }
            }
        }
        if (n > 120 && !d.getBoolean("asked")
                && (n >= 300 || (husband != null && husband.distanceToSqr(p) < 12))) {
            d.putBoolean("asked", true);
            Net.dialog(p, 1, d.getString("gender").equals("male"));
        }
    }

    private static void talked(ServerPlayer p, String result) {
        CompoundTag d = data(p);
        int stage = d.getInt("stage");
        if (result.equals("matvey") && stage == WAKE) {
            Villager v = person(p, 1);
            if (v != null) v.setUnhappyCounter(60);
            Prologue.sleep(p.serverLevel(), BlockPos.of(d.getLong("village")));
            p.sendSystemMessage(text("Матвей: Шум поднимать не будем. Иди домой и поспи."));
            next(d, HOME);
        } else if (stage == FRIEND && result.equals("go")) {
            p.sendSystemMessage(text("Лёва: Пойдём. Я с тобой, держись рядом."));
            next(d, RETURN);
            BlockPos o = Prologue.ORIGIN;
            ItemEntity phone = new ItemEntity(p.serverLevel(), o.getX() + 88.5, o.getY() + 5.2, o.getZ() + 0.5,
                    new ItemStack(TihiyMod.PHONE.get()), 0, 0, 0);
            phone.setUnlimitedLifetime();
            p.serverLevel().addFreshEntity(phone);
        } else if (stage == FRIEND && result.equals("stay")) {
            p.sendSystemMessage(text("Лёва: Ладно. Но ночью запрись."));
            p.sendSystemMessage(text("Вечером у вашей двери кто-то оставил ваш телефон."));
            p.getInventory().add(new ItemStack(TihiyMod.PHONE.get()));
            p.serverLevel().setDayTime(13500);
            next(d, STALK);
            d.putLong("since", p.level().getGameTime());
        }
    }

    private static void returning(ServerPlayer p, CompoundTag d) {
        Villager lev = person(p, 0);
        if (lev != null && p.tickCount % 20 == 0) {
            if (lev.distanceToSqr(p) > 400) lev.teleportTo(p.getX() + 1, p.getY(), p.getZ() + 1);
            else if (lev.distanceToSqr(p) > 9) lev.getNavigation().moveTo(p, 0.8);
        }
        if (p.getInventory().contains(new ItemStack(TihiyMod.PHONE.get()))) {
            p.sendSystemMessage(text("Телефон у вас. На экране новый снимок: вы, спящие в своей кровати."));
            next(d, STALK);
            d.putLong("since", p.level().getGameTime());
        }
    }

    @SubscribeEvent
    public static void useBed(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || data(p).getInt("stage") != HOME) return;
        if (!(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof BedBlock)) return;
        event.setCanceled(true);
        BlockPos mine = Prologue.homeBed(BlockPos.of(data(p).getLong("village")));
        if (!event.getPos().closerThan(mine, 3)) {
            p.displayClientMessage(text("Это не ваша кровать."), true);
            return;
        }
        next(data(p), DREAM);
        Net.scene(p, 4);
    }

    @SubscribeEvent
    public static void talk(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getTarget() instanceof Villager v)) return;
        if (!v.getTags().contains("tihiy_0")) return;
        if (event.getEntity() instanceof ServerPlayer p && data(p).getInt("stage") == FRIEND) {
            event.setCanceled(true);
            face(v, p.getX(), p.getZ());
            Net.dialog(p, 0, data(p).getString("gender").equals("male"));
        }
    }

    /** Не спится, потом сон: он стоит над вами с топором. */
    private static void dream(ServerPlayer p, CompoundTag d, TihiyEntity t) {
        int n = d.getInt("scene") + 1;
        d.putInt("scene", n);
        ServerLevel level = p.serverLevel();
        if (n == 120) {
            BlockPos room = Prologue.dreamRoom(level);
            p.teleportTo(level, room.getX() + 0.5, room.getY(), room.getZ() + 0.5, 180, -40);
            p.setForcedPose(Pose.SWIMMING);
            TihiyEntity k = place(p, room.north(2));
            k.setNoAi(true);
            k.setAnim(0);
            k.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            face(k, p.getX(), p.getZ());
            Net.scene(p, 5);
        } else if (n == 155) {
            if (t != null) t.setAnim(6);
        } else if (n == 232) {
            level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 2, 0.5F);
        } else if (n == 250) {
            if (t != null) t.discard();
            d.remove("tihiy");
            p.setForcedPose(null);
            BlockPos bed = Prologue.homeBed(BlockPos.of(d.getLong("village")));
            p.teleportTo(level, bed.getX() + 1.5, bed.getY(), bed.getZ() + 0.5, 90, 10);
            level.setDayTime(1000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true, level.getServer());
            p.setGameMode(GameType.SURVIVAL);
            d.putBoolean("prologue", false);
            next(d, FRIEND);
            Prologue.wakeUp(level, BlockPos.of(d.getLong("village")));
            p.sendSystemMessage(text("Это был сон. Просто сон..."));
        }
    }

    private static void guide(ServerPlayer p, BlockPos point) {
        Vec3 dir = new Vec3(point.getX() - p.getX(), 0, point.getZ() - p.getZ()).normalize();
        for (int i = 3; i <= 7; i += 2) {
            p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true,
                    p.getX() + dir.x * i, p.getY() + 1, p.getZ() + dir.z * i, 1, 0, 0, 0, 0);
        }
    }

    private static void trap(ServerPlayer p) {
        BlockPos pos = near(p, -10);
        TihiyEntity t = place(p, pos);
        t.setNoAi(true);
        t.setTarget(null);
        data(p).putInt("stage", TRAPPED);
        p.sendSystemMessage(text("Впереди лязгнул капкан. Тихий не может выбраться. "
                + "ПКМ: спасти. Ударить: отомстить."));
    }

    public static void rescue(ServerPlayer p, TihiyEntity t) {
        CompoundTag d = data(p);
        d.putInt("stage", AFTER_TRAP);
        d.putInt("love", 1);
        t.setNoAi(false);
        t.hearts();
        t.teleportTo(t.getX() + 20, Prologue.ground(p.serverLevel(), (int) t.getX() + 20, (int) t.getZ()), t.getZ());
        p.sendSystemMessage(text("Он долго смотрит на вас и уходит."));
    }

    public static void onHit(ServerPlayer p, TihiyEntity t) {
        CompoundTag d = data(p);
        if (d.getInt("stage") == TRAPPED) {
            d.putBoolean("hate", true);
            d.putInt("love", 0);
            d.putInt("stage", AFTER_TRAP);
            t.setNoAi(false);
            p.sendSystemMessage(text("Он вырывается. Теперь деревня вас не спасёт."));
        } else if (d.getInt("love") > 0) {
            d.putInt("love", Math.max(0, d.getInt("love") - 2));
        }
    }

    private static MutableComponent option(int n, String label) {
        return Component.literal("[" + label + "]").withStyle(s -> s.withClickEvent(
                new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/tihiy answer " + n)));
    }

    private static void visit(ServerPlayer p) {
        CompoundTag d = data(p);
        place(p, p.blockPosition().east(2)).setNoAi(true);
        d.putInt("stage", VISIT);
        p.sendSystemMessage(text("Вы просыпаетесь. У кровати стоит Тихий с ножом. Откройте чат (T):"));
        p.sendSystemMessage(option(1, "Закричать"));
        p.sendSystemMessage(option(2, "З-зачем ты пришёл?.."));
        p.sendSystemMessage(option(3, "Пошёл вон отсюда!"));
    }

    private static void answer(ServerPlayer p, int choice) {
        CompoundTag d = data(p);
        if (d.getInt("stage") != VISIT) return;
        TihiyEntity t = find(p);
        if (t != null) t.setNoAi(false);
        if (choice == 2 && !d.getBoolean("hate")) {
            d.putInt("stage", TOGETHER);
            d.putInt("love", d.getInt("love") + 3);
            if (t != null) t.hearts();
            p.sendSystemMessage(text("Он опускает нож."));
        } else if (d.getBoolean("hate")) {
            d.putInt("stage", AFTER_TRAP);
            p.sendSystemMessage(text("Он не слушает."));
        } else {
            d.putInt("stage", STALK);
            d.putLong("since", p.level().getGameTime());
            if (t != null) t.teleportTo(t.getX() + 30, t.getY() + 1, t.getZ());
            p.sendSystemMessage(text("Он исчезает в темноте, затаив обиду."));
        }
    }
}
