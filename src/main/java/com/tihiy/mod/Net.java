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
        CHANNEL.registerMessage(1, Hud.class,
                (msg, buf) -> { buf.writeUtf(msg.goal()); buf.writeInt(msg.x()); buf.writeInt(msg.z()); },
                buf -> new Hud(buf.readUtf(), buf.readInt(), buf.readInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientHud.update(msg.goal(), msg.x(), msg.z())));
                    ctx.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(2, Intro.class,
                (msg, buf) -> { buf.writeBoolean(msg.male()); buf.writeBoolean(msg.morning()); },
                buf -> new Intro(buf.readBoolean(), buf.readBoolean()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> IntroScreen.open(msg.male(), msg.morning())));
                    ctx.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(3, Scene.class,
                (msg, buf) -> buf.writeInt(msg.ticks()),
                buf -> new Scene(buf.readInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientEvents.startScene(msg.ticks())));
                    ctx.get().setPacketHandled(true);
                });
    }

    public record Hud(String goal, int x, int z) {}

    public record Intro(boolean male, boolean morning) {}

    public record Scene(int ticks) {}

    public static void scene(ServerPlayer player, int ticks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Scene(ticks));
    }

    public static void hud(ServerPlayer player, String goal, int x, int z) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Hud(goal, x, z));
    }

    public static void intro(ServerPlayer player, boolean male, boolean morning) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Intro(male, morning));
    }

    public static void openGender(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenGender());
    }
}
