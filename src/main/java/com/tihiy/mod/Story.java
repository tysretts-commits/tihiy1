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
            AFTER_TRAP = 4, VISIT = 5, TOGETHER = 6, MEET = 7, THREAT = 8;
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
                if (!data(p).contains("village")) start(p);
                return 1;
            }));
        }
        root.then(gender);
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

    private static BlockPos ground(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    private static BlockPos near(ServerPlayer p, int distance) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        return ground(p.serverLevel(),
                (int) Math.floor(p.getX() - look.x * distance),
                (int) Math.floor(p.getZ() - look.z * distance));
    }

    private static void start(ServerPlayer p) {
        if (p.level().dimension() != Level.OVERWORLD) return;
        CompoundTag d = data(p);
        TihiyEntity old = find(p);
        if (old != null) old.discard();
        d.remove("tihiy");
        if (!d.getBoolean("prologue")) d.putLong("village", p.blockPosition().asLong());
        d.putBoolean("prologue", true);
        d.putBoolean("inside", false);
        d.putInt("stage", HOUSE);
        d.putInt("love", 0);
        d.putBoolean("hate", false);

        ServerLevel level = p.serverLevel();
        Prologue.build(level);
        level.setDayTime(13200);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());

        BlockPos o = Prologue.ORIGIN;
        p.teleportTo(level, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, -90, 0);
        p.setGameMode(GameType.ADVENTURE);
        if (!p.getInventory().contains(new ItemStack(TihiyMod.PHONE.get()))) {
            p.getInventory().add(new ItemStack(TihiyMod.PHONE.get()));
        }
        p.setForcedPose(null);
        Prologue.gate(level, true);
        Net.intro(p, d.getString("gender").equals("male"), false);
    }

    private static void finishPrologue(ServerPlayer p) {
        CompoundTag d = data(p);
        ServerLevel level = p.serverLevel();
        TihiyEntity t = find(p);
        if (t != null) t.discard();
        d.remove("tihiy");
        d.putBoolean("prologue", false);
        d.putInt("stage", STALK);
        d.putLong("since", level.getGameTime());
        level.setDayTime(1000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true, level.getServer());
        BlockPos v = BlockPos.of(d.getLong("village"));
        p.teleportTo(level, v.getX() + 0.5, v.getY(), v.getZ() + 0.5, 0, 0);
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().add(new ItemStack(Items.TORCH, 16));
        p.getInventory().add(new ItemStack(Items.BREAD, 8));
        Net.intro(p, d.getString("gender").equals("male"), true);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && data(p).getBoolean("prologue")) start(p);
    }

    private static void face(TihiyEntity t, double x, double z) {
        float yaw = (float) Math.toDegrees(Math.atan2(z - t.getZ(), x - t.getX())) - 90;
        t.setYRot(yaw);
        t.setYBodyRot(yaw);
        t.setYHeadRot(yaw);
    }

    private static void lookAt(ServerPlayer p, double x, double y, double z) {
        double dx = x - p.getX(), dy = y - p.getEyeY(), dz = z - p.getZ();
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), yaw, pitch);
    }

    /** Режет, оборачивается, бросается в лицо, вы падаете. */
    private static void meet(ServerPlayer p, CompoundTag d, TihiyEntity t) {
        if (t == null) {
            d.putInt("stage", HOUSE);
            return;
        }
        int n = d.getInt("scene") + 1;
        d.putInt("scene", n);
        double dx = t.getX() - p.getX(), dz = t.getZ() - p.getZ();
        double len = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
        dx /= len;
        dz /= len;
        if (n >= 40 && n < 65) {
            t.setAnim(2);
            face(t, p.getX(), p.getZ());
        } else if (n == 65) {
            t.setAnim(0);
        } else if (n > 70 && n <= 82) {
            double step = Math.max(0.9, len - (len - 0.9) / (83 - n));
            t.teleportTo(p.getX() + dx * step, p.getY(), p.getZ() + dz * step);
            face(t, p.getX(), p.getZ());
        } else if (n == 98) {
            p.setForcedPose(Pose.SWIMMING);
            t.teleportTo(p.getX() + dx * 2.2, p.getY(), p.getZ() + dz * 2.2);
            t.setAnim(3);
            face(t, p.getX(), p.getZ());
        } else if (n >= 165) {
            p.setForcedPose(null);
            t.setAnim(0);
            t.teleportTo(p.getX() + dx * 7, p.getY(), p.getZ() + dz * 7);
            d.putInt("stage", CHASE);
            d.putInt("scene", 0);
            Prologue.gate(p.serverLevel(), false);
        }
    }

    private static void threat(ServerPlayer p, CompoundTag d) {
        TihiyEntity t = place(p, Prologue.VILLAGE.offset(18, 0, 0));
        t.setNoAi(true);
        t.setAnim(3);
        face(t, p.getX(), p.getZ());
        d.putInt("stage", THREAT);
        d.putInt("scene", 0);
        Net.scene(p, 2);
    }

    /** Куда бежать дальше: по тропе через поворот на луг. */
    private static BlockPos waypoint(ServerPlayer p) {
        BlockPos o = Prologue.ORIGIN;
        double x = p.getX() - o.getX(), z = p.getZ() - o.getZ();
        if (x > 2) return o;
        if (x > -36 && z > -30) return o.offset(-40, 0, 0);
        if (z > -52) return o.offset(-40, 0, -60);
        return Prologue.VILLAGE;
    }

    private static void flashlight(ServerPlayer p) {
        CompoundTag d = data(p);
        ServerLevel level = p.serverLevel();
        BlockPos target = null;
        if (p.getMainHandItem().is(TihiyMod.PHONE.get()) || p.getOffhandItem().is(TihiyMod.PHONE.get())) {
            HitResult hit = p.pick(9, 1, false);
            BlockPos pos = hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK
                    ? b.getBlockPos().relative(b.getDirection())
                    : BlockPos.containing(hit.getLocation());
            var state = level.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.LIGHT)) target = pos;
        }
        if (d.contains("light")) {
            BlockPos last = BlockPos.of(d.getLong("light"));
            if (!last.equals(target) && level.getBlockState(last).is(Blocks.LIGHT)) {
                level.setBlock(last, Blocks.AIR.defaultBlockState(), 3);
            }
            d.remove("light");
        }
        if (target != null) {
            level.setBlock(target, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 14), 3);
            d.putLong("light", target.asLong());
        }
    }

    private static void hud(ServerPlayer p, CompoundTag d) {
        BlockPos o = Prologue.ORIGIN;
        if (!d.getBoolean("prologue")) {
            BlockPos v = BlockPos.of(d.getLong("village"));
            Net.hud(p, "Выжить и не уходить далеко в лес", v.getX(), v.getZ());
        } else if (d.getInt("stage") == CHASE) {
            Net.hud(p, "Бежать в деревню!", Prologue.VILLAGE.getX(), Prologue.VILLAGE.getZ());
        } else {
            if (p.getX() > o.getX() + 82.5) d.putBoolean("inside", true);
            Net.hud(p, d.getBoolean("inside") ? "Исследовать заброшку" : "Дойти до заброшки",
                    o.getX() + (d.getBoolean("inside") ? 95 : 82), o.getZ());
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        CompoundTag d = data(p);
        if (!d.contains("village") || p.level().dimension() != Level.OVERWORLD || !p.isAlive()) return;
        if (p.tickCount % 2 == 0) flashlight(p);
        if (p.tickCount % 240 == 0 && d.getBoolean("prologue")) {
            p.playNotifySound(SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 0.8F, 0.8F);
        }
        if (p.tickCount % 10 == 0) hud(p, d);
        int stage = d.getInt("stage");
        TihiyEntity t = find(p);

        if (stage == HOUSE && d.getBoolean("prologue") && Prologue.doorOpen(p.serverLevel())) {
            TihiyEntity k = place(p, Prologue.ORIGIN.offset(88, 5, -4));
            k.setNoAi(true);
            k.setAnim(1);
            face(k, k.getX(), k.getZ() - 3);
            d.putInt("stage", MEET);
            d.putInt("scene", 0);
            Net.scene(p, 1);
        } else if (stage == MEET) {
            meet(p, d, t);
        } else if (stage == THREAT) {
            int n = d.getInt("scene") + 1;
            d.putInt("scene", n);
            if (n >= 150) finishPrologue(p);
        } else if (stage == CHASE) {
            BlockPos o = Prologue.ORIGIN;
            int n = d.getInt("scene") + 1;
            d.putInt("scene", n);
            if (n == 30 && t != null) t.setNoAi(false); // фора
            if (p.blockPosition().closerThan(Prologue.VILLAGE, 12)) {
                threat(p, d);
            } else if (p.tickCount % 10 == 0) {
                guide(p, waypoint(p));
            }
            // вне дома он не отстаёт
            if (t != null && n > 30 && p.tickCount % 40 == 0 && p.getX() < o.getX() + 75
                    && p.distanceToSqr(t) > 24 * 24) {
                Vec3 back = t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(18);
                t.teleportTo(p.getX() + back.x, o.getY(), p.getZ() + back.z);
            }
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

    private static void guide(ServerPlayer p, BlockPos village) {
        Vec3 to = new Vec3(village.getX() - p.getX(), 0, village.getZ() - p.getZ());
        Vec3 dir = to.normalize();
        for (int i = 2; i <= 8; i += 2) {
            p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true,
                    p.getX() + dir.x * i, p.getY() + 1, p.getZ() + dir.z * i, 2, 0, 0, 0, 0);
        }
        p.displayClientMessage(text("До деревни: " + (int) to.length() + " бл."), true);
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
        t.teleportTo(t.getX() + 20, ground(p.serverLevel(), (int) t.getX() + 20, (int) t.getZ()).getY(), t.getZ());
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
