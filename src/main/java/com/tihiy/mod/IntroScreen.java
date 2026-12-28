package com.tihiy.mod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class IntroScreen extends Screen {
    private final String[] lines;
    private int ticks;

    private IntroScreen(boolean male, boolean morning) {
        super(Component.literal("Предыстория"));
        lines = morning ? new String[]{
            "Утро.",
            "Ты дома. Дверь заперта.",
            "Но это лицо не выходит из головы."
        } : new String[]{
            "Деревня Сосновка. Почти полночь.",
            "В лесу стоит дом, о котором здесь не говорят.",
            "Друзья сказали, что ты не решишься туда пойти.",
            male ? "Ты поспорил, что принесёшь видео изнутри." : "Ты поспорила, что принесёшь видео изнутри.",
            "Последний автобус уехал. Перед тобой тропа.",
            "В руке только телефон."
        };
    }

    public static void open(boolean male, boolean morning) {
        Minecraft.getInstance().setScreen(new IntroScreen(male, morning));
    }

    @Override
    public void tick() {
        ticks++;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xFF000000);
        for (int i = 0; i < lines.length; i++) {
            int age = ticks - i * 40;
            if (age <= 0) break;
            int alpha = Math.max(8, Math.min(255, age * 8));
            g.drawCenteredString(font, lines[i], width / 2, height / 2 - 60 + i * 18, alpha << 24 | 0xDDDDDD);
        }
        if (ticks > lines.length * 40) {
            g.drawCenteredString(font, "Нажмите, чтобы начать", width / 2, height - 30, 0x888888);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (ticks > lines.length * 40) onClose();
        else ticks = lines.length * 40 + 1;
        return true;
    }
}
