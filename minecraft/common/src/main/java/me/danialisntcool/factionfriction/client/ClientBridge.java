package me.danialisntcool.factionfriction.client;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.core.client.ClientPort;
import me.danialisntcool.factionfriction.core.client.Eye;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.Tint;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.ui.View;
import me.danialisntcool.factionfriction.mc.Mc;
import me.danialisntcool.factionfriction.mc.McClient;
import me.danialisntcool.factionfriction.server.NameTags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

final class ClientBridge implements ClientPort {
    private final Minecraft minecraft = Minecraft.getInstance();
    private final TerrainSampler sampler = new TerrainSampler();

    @Override
    public void send(byte[] payload) {
        if (minecraft.getConnection() != null) {
            FactionClient.send(payload);
        }
    }

    @Override
    public String translate(String key, Object... args) {
        return I18n.get("factionfriction." + key, args);
    }

    @Override
    public String language() {
        return minecraft.getLanguageManager().getSelected();
    }

    @Override
    public boolean hasText(String key) {
        return Language.getInstance().has("factionfriction." + key);
    }

    @Override
    public void texture(String key, int width, int height, int[] argb) {
        Textures.upload(key, width, height, argb);
        if (key.startsWith("flag/")) {
            FlagFonts.replace(key.substring(5), argb);
        }
    }

    @Override
    public void texturePart(String key, int x, int y, int width, int height, int[] argb) {
        Textures.uploadPart(key, x, y, width, height, argb);
    }

    @Override
    public void dropTexture(String key) {
        Textures.drop(key);
        if (key.startsWith("flag/")) {
            FlagFonts.drop(key.substring(5));
        }
    }

    @Override
    public String clipboard() {
        return minecraft.keyboardHandler.getClipboard();
    }

    @Override
    public void clipboard(String text) {
        minecraft.keyboardHandler.setClipboard(text);
    }

    @Override
    public void pickImage(Consumer<Path> chosen) {
        String title = translate("flag.upload");
        Runnable dialog = () -> {
            String file;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                var filters = stack.mallocPointer(5);
                for (String pattern : List.of("*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp")) {
                    filters.put(stack.UTF8(pattern));
                }
                filters.flip();
                file = TinyFileDialogs.tinyfd_openFileDialog(title, "", filters, "PNG, JPG, GIF, BMP", false);
            }
            if (file != null) {
                minecraft.execute(() -> chosen.accept(Path.of(file)));
            }
        };
        if (System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("mac")) {
            dialog.run();
        } else {
            var worker = new Thread(dialog, "Faction Friction file dialog");
            worker.setDaemon(true);
            worker.start();
        }
    }

    @Override
    public void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    @Override
    public void savePrefs() {
        FactionClient.savePrefs();
    }

    @Override
    public void show(View view) {
        McClient.show(view);
    }

    @Override
    public void close() {
        McClient.closeScreen();
    }

    @Override
    public UUID account() {
        return minecraft.player == null ? new UUID(0, 0) : minecraft.player.getUUID();
    }

    @Override
    public String world() {
        return minecraft.level == null ? "" : Mc.dimension(minecraft.level);
    }

    @Override
    public double playerX() {
        return minecraft.player == null ? 0 : minecraft.player.getX();
    }

    @Override
    public double playerZ() {
        return minecraft.player == null ? 0 : minecraft.player.getZ();
    }

    @Override
    public Eye eye() {
        return McClient.eye();
    }

    @Override
    public boolean sample(int chunkX, int chunkZ, int[] argb) {
        if (minecraft.level == null || minecraft.player == null) {
            return false;
        }
        try {
            return sampler.sample(minecraft.level, minecraft.player.getBlockY(), chunkX, chunkZ, argb);
        } catch (RuntimeException broken) {
            FactionMod.LOGGER.debug("Could not read terrain colors of chunk {} {}", chunkX, chunkZ, broken);
            return false;
        }
    }

    @Override
    public List<String> onlineNames() {
        return McClient.onlineNames();
    }

    @Override
    public void chime(ToClient.Tone tone) {
        switch (tone) {
            case INFO -> play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f);
            case GOOD -> play(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.3f);
            case WAR -> play(SoundEvents.BELL_BLOCK, 0.8f);
            case BAD -> {
            }
        }
    }

    private void play(SoundEvent sound, float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 0.35f));
    }

    @Override
    public void talk(FactionCard faction, String name, String text) {
        if (minecraft.player != null) {
            McClient.chat(NameTags.faction(faction.id().toString(), faction.tag(), faction.color())
                .append(Component.literal(" " + name + ": ").withStyle(style -> style.withColor(Tint.legible(faction.color()))))
                .append(Component.literal(text).withStyle(style -> style.withColor(0xE8DFC8))));
        }
    }

    @Override
    public void announce(String text, int color) {
        if (minecraft.player != null) {
            McClient.chat(Component.literal(text).withStyle(style -> style.withColor(color)));
        }
    }
}
