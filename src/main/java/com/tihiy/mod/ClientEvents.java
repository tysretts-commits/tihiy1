package com.tihiy.mod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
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

    static boolean camera;
    static boolean shoot;
    static final java.util.List<net.minecraft.resources.ResourceLocation> shots = new java.util.ArrayList<>();

    @SubscribeEvent
    public static void click(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        if (!camera || !event.isAttack() || Minecraft.getInstance().player == null
                || !Minecraft.getInstance().player.getMainHandItem().is(TihiyMod.PHONE.get())) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        shoot = true;
    }

    /** Снимок берётся до того, как поверх нарисуется интерфейс. */
    @SubscribeEvent
    public static void capture(net.minecraftforge.client.event.RenderLevelStageEvent event) {
        if (!shoot || event.getStage() != net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        shoot = false;
        Minecraft mc = Minecraft.getInstance();
        com.mojang.blaze3d.platform.NativeImage image =
                net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget());
        int w = image.getWidth(), h = image.getHeight();
        com.mojang.blaze3d.platform.NativeImage small = new com.mojang.blaze3d.platform.NativeImage(96, 64, false);
        image.resizeSubRectTo(0, 0, w, h, small);
        image.close();
        shots.add(mc.getTextureManager().register("tihiy_shot",
                new net.minecraft.client.renderer.texture.DynamicTexture(small)));
        mc.player.playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1, 2);
    }

    private static boolean gloomy() {
        return ClientHud.gloom();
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
        scene = newType == 1 ? 160 : newType == 2 ? 240 : newType == 3 ? 100 : newType == 4 ? 120 : 130;
    }

    @SubscribeEvent
    public static void sceneTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || scene <= 0 || mc.isPaused() || mc.player == null) return;
        scene--;
        time++;
        if (type == 5) {
            mc.player.setForcedPose(scene == 0 ? null : Pose.SWIMMING);
        }
        if (type == 2 && time > 50 && time % 5 == 0 && mc.options.keyJump.isDown()) {
            mc.player.connection.sendCommand("tihiy scream");
            scene = 0;
        }
        if (type == 4 || (type == 3 && time > 55)) return;
        // телефон падает: камера провожает его взглядом
        if (type == 1 && time > 141) {
            mc.player.setXRot(mc.player.getXRot() + (55 - mc.player.getXRot()) * 0.15F);
            if (time < 155) return;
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
        if (scene <= 0 || type != 5 || time < 112 || time > 128) return;
        event.setRoll(event.getRoll() + (float) Math.sin((time + event.getPartialTick()) * 2.4) * 6);
    }

    @SubscribeEvent
    public static void zoom(ViewportEvent.ComputeFov event) {
        if (scene <= 0 || type != 2) return;
        double k = Math.min(1, (time + event.getPartialTick()) / 60.0);
        event.setFOV(event.getFOV() * (1 - 0.55 * k));
    }

    @SubscribeEvent
    public static void phoneKey(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.player == null) return;
        while (ClientSetup.PHONE_KEY.consumeClick()) {
            if (mc.screen == null && scene <= 0
                    && mc.player.getInventory().contains(new ItemStack(TihiyMod.PHONE.get()))) {
                mc.setScreen(new PhoneScreen());
            }
        }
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
        camera = false;
        scene = 0;
        if (event.getPlayer() != null) event.getPlayer().setForcedPose(null);
    }
}
