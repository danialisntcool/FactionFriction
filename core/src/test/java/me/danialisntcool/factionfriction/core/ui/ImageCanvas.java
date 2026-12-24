package me.danialisntcool.factionfriction.core.ui;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipFile;

public final class ImageCanvas implements Canvas {
    private static final int[] WIDTHS = new int[256];
    private static final BufferedImage FONT = loadFont();

    public final BufferedImage image;
    private final Graphics2D g;
    private final Map<String, BufferedImage> textures;
    private final Deque<java.awt.Shape> clips = new ArrayDeque<>();

    public ImageCanvas(int width, int height, int scale, Map<String, BufferedImage> textures) {
        this.image = new BufferedImage(width * scale, height * scale, BufferedImage.TYPE_INT_ARGB);
        this.textures = textures;
        this.g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.scale(scale, scale);
        g.setPaint(new GradientPaint(0, 0, new Color(0x7FA7D8), 0, height, new Color(0x5F7F46)));
        g.fillRect(0, 0, width, height);
    }

    private static BufferedImage loadFont() {
        Path cache = Path.of(System.getProperty("user.home"), ".gradle", "caches", "fabric-loom");
        try (var files = Files.find(cache, 3, (path, info) -> path.getFileName().toString().equals("minecraft-client.jar"))) {
            Path jar = files.findFirst().orElse(null);
            if (jar == null) {
                return null;
            }
            try (var zip = new ZipFile(jar.toFile())) {
                BufferedImage font = ImageIO.read(zip.getInputStream(zip.getEntry("assets/minecraft/textures/font/ascii.png")));
                for (int c = 0; c < 256; c++) {
                    for (int x = 7; x >= 0 && WIDTHS[c] == 0; x--) {
                        for (int y = 0; y < 8; y++) {
                            if (font.getRGB(c % 16 * 8 + x, c / 16 * 8 + y) >>> 24 != 0) {
                                WIDTHS[c] = x + 2;
                                break;
                            }
                        }
                    }
                }
                WIDTHS[' '] = 4;
                return font;
            }
        } catch (IOException missing) {
            return null;
        }
    }

    public static boolean hasFont() {
        return FONT != null;
    }

    private static int width(char c) {
        return FONT == null ? 6 : c < 256 && WIDTHS[c] > 0 ? WIDTHS[c] : 6;
    }

    @Override
    public void fill(int x, int y, int width, int height, int argb) {
        if (width > 0 && height > 0) {
            g.setPaint(new Color(argb, true));
            g.fillRect(x, y, width, height);
        }
    }

    @Override
    public void gradient(int x, int y, int width, int height, int top, int bottom) {
        if (width > 0 && height > 0) {
            g.setPaint(new GradientPaint(0, y, new Color(top, true), 0, y + height, new Color(bottom, true)));
            g.fillRect(x, y, width, height);
        }
    }

    @Override
    public void text(String text, int x, int y, int argb, boolean shadow) {
        scaledText(text, x, y, 1, argb, shadow);
    }

    @Override
    public void scaledText(String text, float x, float y, float size, int argb, boolean shadow) {
        if (shadow) {
            print(text, x + size, y + size, size, argb & 0xFF000000 | (argb & 0xFCFCFC) >> 2);
        }
        print(text, x, y, size, argb);
    }

    private void print(String text, float x, float y, float size, int argb) {
        g.setPaint(new Color(argb, true));
        for (char c : text.toCharArray()) {
            for (int py = 0; py < 8 && c != ' '; py++) {
                for (int px = 0; px < 8; px++) {
                    boolean ink = FONT == null ? (px < 5 && py < 7) && (px == 0 || py == 0 || px == 4 || py == 6)
                        : (FONT.getRGB((c & 255) % 16 * 8 + px, (c & 255) / 16 * 8 + py) >>> 24) != 0;
                    if (ink) {
                        g.fill(new java.awt.geom.Rectangle2D.Float(x + px * size, y + py * size, size, size));
                    }
                }
            }
            x += width(c) * size;
        }
    }

    @Override
    public int textWidth(String text) {
        return text.chars().map(c -> width((char) c)).sum();
    }

    @Override
    public void image(String texture, int x, int y, int width, int height, float u0, float v0, float u1, float v1, int tint) {
        BufferedImage source = textures.get(texture);
        if (source == null) {
            throw new IllegalStateException("Texture " + texture + " was not uploaded");
        }
        if (width <= 0 || height <= 0) {
            return;
        }
        int sx0 = Math.round(u0 * source.getWidth());
        int sy0 = Math.round(v0 * source.getHeight());
        int sx1 = Math.max(sx0 + 1, Math.round(u1 * source.getWidth()));
        int sy1 = Math.max(sy0 + 1, Math.round(v1 * source.getHeight()));
        BufferedImage shown = source;
        if (tint != -1) {
            shown = new BufferedImage(sx1 - sx0, sy1 - sy0, BufferedImage.TYPE_INT_ARGB);
            for (int py = 0; py < shown.getHeight(); py++) {
                for (int px = 0; px < shown.getWidth(); px++) {
                    int pixel = source.getRGB(Math.min(source.getWidth() - 1, sx0 + px), Math.min(source.getHeight() - 1, sy0 + py));
                    int mixed = 0;
                    for (int shift = 0; shift <= 24; shift += 8) {
                        mixed |= (pixel >>> shift & 255) * (tint >>> shift & 255) / 255 << shift;
                    }
                    shown.setRGB(px, py, mixed);
                }
            }
            sx1 -= sx0;
            sy1 -= sy0;
            sx0 = 0;
            sy0 = 0;
        }
        g.setComposite(AlphaComposite.SrcOver);
        g.drawImage(shown, x, y, x + width, y + height, sx0, sy0, sx1, sy1, null);
    }

    @Override
    public void head(UUID account, int x, int y, int size) {
        int skin = 0xFF000000 | account.hashCode() & 0x3F3F3F | 0x806040;
        fill(x, y, size, size, skin);
        fill(x, y, size, size / 3, 0xFF3A2A1C);
        fill(x + size / 5, y + size / 2, size / 5, 1, 0xFF202040);
        fill(x + size * 3 / 5, y + size / 2, size / 5, 1, 0xFF202040);
    }

    @Override
    public void clip(int x, int y, int width, int height) {
        clips.push(g.getClip() == null ? new Rectangle(0, 0, image.getWidth(), image.getHeight()) : g.getClip());
        g.setClip(x, y, width, height);
    }

    @Override
    public void unclip() {
        g.setClip(clips.pop());
    }

    @Override
    public void raise() {}

    public boolean balanced() {
        return clips.isEmpty();
    }
}
