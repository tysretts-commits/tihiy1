package com.tihiy.mod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TihiyMod.ID, value = Dist.CLIENT)
public class ClientEvents {
    /** E по двери, шкафу, сундуку или записке открывает их вместо инвентаря. */
    @SubscribeEvent
    public static void useWithE(ScreenEvent.Opening event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(event.getNewScreen() instanceof InventoryScreen) || mc.screen != null) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        Block block = mc.level.getBlockState(hit.getBlockPos()).getBlock();
        if (block instanceof DoorBlock || block instanceof ChestBlock
                || block instanceof BarrelBlock || block instanceof LecternBlock
                || block instanceof Furniture.Piece) {
            event.setCanceled(true);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
    }

    private static boolean gloomy() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && Math.abs(mc.player.getX() - Prologue.ORIGIN.getX()) < 300
                && Math.abs(mc.player.getZ() - Prologue.ORIGIN.getZ()) < 300;
    }

    /** Серые сумерки и туман. */
    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (!gloomy()) return;
        event.setRed(0.20F);
        event.setGreen(0.22F);
        event.setBlue(0.23F);
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        if (!gloomy()) return;
        event.setNearPlaneDistance(6);
        event.setFarPlaneDistance(75);
        event.setCanceled(true);
    }

    static int scene;   // осталось тиков
    static int type;    // 1 встреча, 2 угроза у деревни
    static int time;    // прошло тиков

    public static void startScene(int newType) {
        type = newType;
        time = 0;
        scene = newType == 1 ? 165 : 150;
    }

    @SubscribeEvent
    public static void sceneTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || scene <= 0 || mc.isPaused() || mc.player == null) return;
        scene--;
        time++;
        if (type == 1) {
            if (time == 98) mc.player.setForcedPose(Pose.SWIMMING);
            if (scene == 0) mc.player.setForcedPose(null);
        }
        // камера всё время на нём
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof TihiyEntity)) continue;
            double dx = e.getX() - mc.player.getX(), dz = e.getZ() - mc.player.getZ();
            double dy = e.getY() + 1.55 - mc.player.getEyeY();
            float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
            float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
            mc.player.setYRot(mc.player.getYRot() + Mth.wrapDegrees(yaw - mc.player.getYRot()) * 0.4F);
            mc.player.setXRot(mc.player.getXRot() + (pitch - mc.player.getXRot()) * 0.4F);
        }
    }

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles event) {
        if (scene <= 0 || type != 1 || time < 70 || time > 105) return;
        event.setRoll(event.getRoll() + (float) Math.sin((time + event.getPartialTick()) * 2.4) * 6);
    }

    @SubscribeEvent
    public static void zoom(ViewportEvent.ComputeFov event) {
        if (scene <= 0 || type != 2) return;
        double k = Math.min(1, (time + event.getPartialTick()) / 50.0);
        event.setFOV(event.getFOV() * (1 - 0.7 * k));
    }

    @SubscribeEvent
    public static void freeze(MovementInputUpdateEvent event) {
        if (scene <= 0) return;
        event.getInput().forwardImpulse = 0;
        event.getInput().leftImpulse = 0;
        event.getInput().jumping = false;
    }

    @SubscribeEvent
    public static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientHud.clear();
        scene = 0;
        if (event.getPlayer() != null) event.getPlayer().setForcedPose(null);
    }
}
