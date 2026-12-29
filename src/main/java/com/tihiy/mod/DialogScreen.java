package com.tihiy.mod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Разговоры. who: 0 Лёва, 1 Матвей. {ж|м} выбирается по полу героя. */
public class DialogScreen extends Screen {
    private final int who;
    private final boolean male;
    private int step;
    private boolean scared;
    private String line;
    private final List<String> answers = new ArrayList<>();
    private final List<Runnable> actions = new ArrayList<>();

    private DialogScreen(int who, boolean male) {
        super(Component.literal(who == 0 ? "Лёва" : "Матвей"));
        this.who = who;
        this.male = male;
        line = who == 1 ? "Что случилось? Кто кричал? Анна: Господи, на тебе лица нет!" : male ? "Привет. Ты чего такой?" : "Привет. Ты чего такая?";
        build();
    }

    public static void open(int who, boolean male) {
        Minecraft.getInstance().setScreen(new DialogScreen(who, male));
    }

    private String g(String text) {
        return text.replaceAll("\\{([^|}]*)\\|([^}]*)\\}", male ? "$2" : "$1");
    }

    private void option(String answer, String reply, int next) {
        answers.add(g(answer));
        actions.add(() -> {
            line = g(reply);
            step = next;
            build();
            init();
        });
    }

    private void finish(String answer, String result) {
        answers.add(g(answer));
        actions.add(() -> {
            minecraft.player.connection.sendCommand("tihiy talk " + result);
            onClose();
        });
    }

    private void build() {
        answers.clear();
        actions.clear();
        if (who == 1) {
            if (step == 0) {
                option("Там человек в маске! Он гнался за мной!", "Где? Пусто. Может, тень от дерева?", 1);
                option("В заброшке тело. Я всё {видела|видел}.", "Туда сто лет никто не ходит. Показалось со страху.", 1);
                option("Ничего... просто {испугалась|испугался}.", "Бегаешь ночью по лесу, вот и мерещится.", 1);
            } else {
                finish("Я не {выдумала|выдумал}!", "matvey");
                finish("Ладно...", "matvey");
            }
            return;
        }
        if (step == 0) {
            option("Привет.", "Привет! Бледный вид. Не спалось?", 1);
            option("Ой, привет... Я вчера такое {видела|видел}. Ты мне веришь?", "Смотря что. Сядь и расскажи.", 1);
        } else if (step == 1) {
            option("Там был человек в маске.", "Человек? Точно не тень?", 2);
            option("Я {видела|видел} тело.", "Погоди... настоящее тело?", 2);
        } else if (step == 2) {
            option("Он резал кого-то ножом.", "Так. Мне уже не смешно.", 3);
            option("Он вбил нож в пол и взял топор.", "И побежал за тобой?!", 3);
            option("У него горел один глаз.", "Старики такое рассказывали. Я думал, сказки.", 3);
            option("Потом он показал топором по горлу.", "То есть он знает, где ты живёшь.", 3);
        } else if (step == 3) {
            option("Я {оставила|оставил} там телефон.", "С камерой? Значит, там может быть запись.", 4);
            option("Там есть доказательства.", "Без них нам никто не поверит.", 4);
        } else {
            finish("Надо сходить туда.", "go");
            finish("Я туда не пойду.", "stay");
        }
    }

    @Override
    protected void init() {
        clearWidgets();
        int y = height - 30 - answers.size() * 22;
        for (int i = 0; i < answers.size(); i++) {
            Runnable action = actions.get(i);
            addRenderableWidget(Button.builder(Component.literal(answers.get(i)), b -> action.run())
                    .bounds(width / 2 - 150, y + i * 22, 300, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int y = height - 30 - answers.size() * 22 - 44;
        g.fill(width / 2 - 158, y, width / 2 + 158, height - 24, 0xC0000000);
        g.drawString(font, title, width / 2 - 150, y + 6, 0xFFD060);
        g.drawWordWrap(font, Component.literal(line), width / 2 - 150, y + 19, 300, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
