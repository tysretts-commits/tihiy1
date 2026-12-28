package com.tihiy.mod;

import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public class TihiyEntity extends Monster {
    /** 0 обычный, 1 режет, 2 оборачивается, 3 угрожает. */
    private static final EntityDataAccessor<Integer> ANIM =
            SynchedEntityData.defineId(TihiyEntity.class, EntityDataSerializers.INT);
    private UUID owner;

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ANIM, 0);
    }

    public int getAnim() {
        return entityData.get(ANIM);
    }

    public void setAnim(int anim) {
        entityData.set(ANIM, anim);
        if (anim == 1 || anim == 2 || anim == 4) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        if (anim == 3 || anim == 5 || anim == 6) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
    }

    /** Тик, с которого идёт анимация (на клиенте). */
    public int animStart;

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ANIM.equals(key)) animStart = tickCount;
    }

    public TihiyEntity(EntityType<? extends TihiyEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 100)
                .add(Attributes.MOVEMENT_SPEED, 0.29)
                .add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.FOLLOW_RANGE, 48);
    }

    public void setOwner(UUID id) {
        owner = id;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (owner == null || tickCount % 10 != 0) return;
        ServerPlayer p = (ServerPlayer) level().getPlayerByUUID(owner);
        if (p == null) return;
        CompoundTag d = Story.data(p);
        if (d.hasUUID("tihiy") && !d.getUUID("tihiy").equals(getUUID())) {
            discard(); // лишняя копия
            return;
        }
        int stage = d.getInt("stage");
        boolean hate = d.getBoolean("hate");
        boolean safe = Story.inVillage(p, d);

        if (stage == Story.TOGETHER && !hate) {
            Monster enemy = level().getNearestEntity(
                    level().getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(8),
                            m -> m != this),
                    net.minecraft.world.entity.ai.targeting.TargetingConditions.forCombat(),
                    this, getX(), getY(), getZ());
            setTarget(enemy);
            if (enemy == null && distanceToSqr(p) > 16) getNavigation().moveTo(p, 1.0);
            return;
        }

        boolean attacks = !p.isCreative() && !p.isSpectator()
                && (hate || (!safe && (stage == Story.CHASE || stage == Story.STALK
                || (stage == Story.AFTER_TRAP && d.getInt("love") == 0))));
        setTarget(attacks ? p : null);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source, amount);
        if (!level().isClientSide && source.getEntity() instanceof ServerPlayer p
                && p.getUUID().equals(owner)) {
            Story.onHit(p, this);
        }
        return false; // Тихого нельзя убить
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.getUUID().equals(owner)) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        CompoundTag d = Story.data(p);
        ItemStack item = p.getItemInHand(hand);

        if (d.getInt("stage") == Story.TRAPPED) {
            Story.rescue(p, this);
        } else if (item.is(Items.BREAD) || item.is(Items.POPPY) || item.is(Items.DANDELION)) {
            if (d.getInt("love") == 0) {
                p.sendSystemMessage(Story.text("Тихий выбивает подарок из ваших рук."));
                spawnAtLocation(item.split(1));
            } else {
                item.shrink(1);
                d.putInt("love", d.getInt("love") + 1);
                hearts();
            }
        } else if (item.isEmpty() && p.isShiftKeyDown() && d.getInt("stage") == Story.TOGETHER) {
            p.heal(6);
            hearts();
            p.sendSystemMessage(Story.text("Вы обнимаете Тихого."));
        }
        return InteractionResult.SUCCESS;
    }

    public void hearts() {
        ((ServerLevel) level()).sendParticles(ParticleTypes.HEART,
                getX(), getY() + 2.1, getZ(), 6, 0.35, 0.2, 0.35, 0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("Owner", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
    }
}
