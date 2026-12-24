package me.danialisntcool.factionfriction.client;

import com.mojang.blaze3d.platform.InputConstants;
import me.danialisntcool.factionfriction.core.ui.MainView;
import me.danialisntcool.factionfriction.core.ui.Ui;
import me.danialisntcool.factionfriction.core.ui.View;
import me.danialisntcool.factionfriction.mc.McClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

public abstract class FactionScreen extends Screen {
    private static final int ESCAPE = 256;

    protected final Ui ui = new Ui(FactionClient.state());
    private View view;

    protected FactionScreen(View view) {
        super(Component.translatable("factionfriction." + view.title()));
        this.view = view;
    }

    public void show(View next) {
        if (next != view) {
            view.closed();
            view = next;
            ui.dismiss();
        }
    }

    public View view() {
        return view;
    }

    public Ui ui() {
        return ui;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        ui.modifiers = McClient.modifiers();
        graphics.drawManaged(() -> ui.frame(new GuiCanvas(graphics), view, width, height, mouseX, mouseY));
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        ui.press(button);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        ui.release(button);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == ESCAPE) {
            if (!ui.escape() && !view.escape(ui)) {
                onClose();
            }
            return true;
        }
        if (view instanceof MainView && !ui.typing() && !ui.hasOverlay() && FactionClient.menuKey(InputConstants.getKey(key, scan))) {
            onClose();
            return true;
        }
        ui.key(key, modifiers);
        return true;
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        ui.type(character);
        return true;
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        view.dropped(files);
    }

    @Override
    public void removed() {
        view.closed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
