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

    static int scene;

    public static void startScene(int ticks) {
        scene = ticks;
    }

    @SubscribeEvent
    public static void sceneTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && scene > 0 && !Minecraft.getInstance().isPaused()) scene--;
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
    }
}
