package me.danialisntcool.factionfriction.core.ui;

import java.nio.file.Path;
import java.util.List;

public abstract class View {
    public abstract void draw(Ui ui);

    public String title() {
        return "menu.title";
    }

    public boolean escape(Ui ui) {
        return false;
    }

    public void dropped(List<Path> files) {}

    public void closed() {}

    public boolean fullScreen() {
        return false;
    }
}
