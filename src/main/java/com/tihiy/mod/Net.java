package com.tihiy.mod;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class Net {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(TihiyMod.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    public static class OpenGender {}

    public static void register() {
        CHANNEL.registerMessage(0, OpenGender.class,
                (msg, buf) -> {},
                buf -> new OpenGender(),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GenderScreen.open()));
                    ctx.get().setPacketHandled(true);
                });
    }

    public static void openGender(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenGender());
    }
}
