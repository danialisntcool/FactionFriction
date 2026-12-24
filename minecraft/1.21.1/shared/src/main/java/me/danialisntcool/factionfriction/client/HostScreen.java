package me.danialisntcool.factionfriction.client;

import me.danialisntcool.factionfriction.core.ui.View;

public final class HostScreen extends FactionScreen {
    public HostScreen(View view) {
        super(view);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sideways, double amount) {
        ui.scroll(amount);
        return true;
    }
}
