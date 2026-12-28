package com.tihiy.mod;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public class PhoneScreen extends Screen {
    private static SoundInstance music;
    private int app;    // 0 меню, 1 музыка, 2 галерея
    private int photo;

    public PhoneScreen() {
        super(Component.literal("Телефон"));
    }

    @Override
    protected void init() {
        clearWidgets();
        int x = width / 2 - 55, y = height / 2 - 55;
        if (app == 0) {
            add(x, y, "Камера", () -> {
                ClientEvents.camera = !ClientEvents.camera;
                if (minecraft.player.getInventory().selected >= 0) selectPhone();
                onClose();
            });
            add(x, y + 26, "Музыка", () -> open(1));
            add(x, y + 52, "Галерея", () -> open(2));
        } else if (app == 1) {
            add(x, y, "Трек 1", () -> play(SoundEvents.MUSIC_DISC_CAT));
            add(x, y + 26, "Трек 2", () -> play(SoundEvents.MUSIC_DISC_MELLOHI));
            add(x, y + 52, "Трек 3", () -> play(SoundEvents.MUSIC_DISC_STAL));
            add(x, y + 78, "Выключить", this::stop);
            add(x, y + 104, "Назад", () -> open(0));
        } else {
            add(x, y + 78, "Дальше", () -> photo = (photo + 1) % (3 + ClientEvents.shots.size()));
            add(x, y + 104, "Назад", () -> open(0));
        }
    }

    /** Берём телефон в руку. */
    private void selectPhone() {
        for (int i = 0; i < 9; i++) {
            if (minecraft.player.getInventory().getItem(i).is(TihiyMod.PHONE.get())) {
                minecraft.player.getInventory().selected = i;
            }
        }
    }

    private void add(int x, int y, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, 110, 20).build());
    }

    private void open(int next) {
        app = next;
        init();
    }

    private void play(SoundEvent sound) {
        stop();
        music = SimpleSoundInstance.forMusic(sound);
        minecraft.getSoundManager().play(music);
    }

    private void stop() {
        if (music != null) minecraft.getSoundManager().stop(music);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int left = width / 2 - 68, top = height / 2 - 88;
        g.fill(left - 4, top - 4, left + 140, top + 180, 0xFF0A0A0C);
        g.fill(left, top, left + 136, top + 176, 0xFF1D2733);
        g.drawCenteredString(font, app == 1 ? "Музыка" : app == 2 ? "Галерея" : "23:58",
                width / 2, top + 10, 0xFFFFFF);
        if (app == 0) {
            g.blit(new ResourceLocation(TihiyMod.ID, "textures/gui/wallpaper.png"),
                    left, top, 136, 176, 0, 0, 68, 88, 68, 88);
            g.drawCenteredString(font, "23:58", width / 2, top + 10, 0xFFFFFF);
        }
        if (app == 2) {
            ResourceLocation picture = photo < 3
                    ? new ResourceLocation(TihiyMod.ID, "textures/gui/photo" + photo + ".png")
                    : ClientEvents.shots.get(photo - 3);
            g.blit(picture,
                    width / 2 - 56, height / 2 - 55, 112, 74, 0, 0, 96, 64, 96, 64);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
