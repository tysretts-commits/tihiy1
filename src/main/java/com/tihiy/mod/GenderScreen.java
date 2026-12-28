package com.tihiy.mod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class GenderScreen extends Screen {
    private boolean waiting;

    private GenderScreen() {
        super(Component.literal("Выберите пол персонажа"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new GenderScreen());
    }

    @Override
    protected void init() {
        addChoice("Девушка", "female", width / 2 - 110);
        addChoice("Парень", "male", width / 2 + 10);
    }

    private void addChoice(String label, String value, int x) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> {
            minecraft.player.connection.sendCommand("tihiy gender " + value);
            waiting = true;
            clearWidgets();
        }).bounds(x, height / 2, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xFF000000);
        g.drawCenteredString(font, waiting ? Component.literal("Ночь опускается...") : title,
                width / 2, height / 2 - 30, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
