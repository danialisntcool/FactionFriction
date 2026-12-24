package me.danialisntcool.factionfriction.core.flag;

import me.danialisntcool.factionfriction.core.model.FlagArt;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class PictureImport {
    public enum Fit { COVER, CONTAIN, STRETCH }

    public static final int FULL_COLOR = 33;
    private static final int SIDE_LIMIT = 8192;
    private static final long PIXEL_LIMIT = 40_000_000L;
    private static final long FILE_LIMIT = 32L << 20;
    private static final int WORKING = 512;
    private static final int[][] BAYER = {{0, 8, 2, 10}, {12, 4, 14, 6}, {3, 11, 1, 9}, {15, 7, 13, 5}};

    private final int width;
    private final int height;
    private final int[] pixels;

    public Fit fit = Fit.COVER;
    public boolean smooth = true;
    public boolean dither;
    public int colors = FULL_COLOR;
    public double zoom = 1;
    public double panX;
    public double panY;

    private PictureImport(int width, int height, int[] pixels) {
        this.width = width;
        this.height = height;
        this.pixels = pixels;
    }

    public static PictureImport read(Path file) throws IOException {
        if (Files.size(file) > FILE_LIMIT) {
            throw new IOException("Picture file is too large");
        }
        try (var input = ImageIO.createImageInputStream(Files.newInputStream(file))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("Unsupported picture format");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > SIDE_LIMIT || height > SIDE_LIMIT || (long) width * height > PIXEL_LIMIT) {
                    throw new IOException("Picture dimensions are too large");
                }
                var settings = reader.getDefaultReadParam();
                int step = Math.max(1, Math.min(width, height) / WORKING);
                settings.setSourceSubsampling(step, step, 0, 0);
                return of(reader.read(0, settings));
            } catch (RuntimeException damaged) {
                throw new IOException("Picture cannot be read", damaged);
            } finally {
                reader.dispose();
            }
        }
    }

    public static PictureImport of(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        return new PictureImport(width, height, image.getRGB(0, 0, width, height, null, 0, width));
    }

    public int[] render() {
        int size = FlagArt.SIZE;
        double scaleX = (double) width / size;
        double scaleY = (double) height / size;
        if (fit != Fit.STRETCH) {
            double scale = fit == Fit.COVER ? Math.min(scaleX, scaleY) : Math.max(scaleX, scaleY);
            scaleX = scale;
            scaleY = scale;
        }
        scaleX /= zoom;
        scaleY /= zoom;
        double left = width / 2.0 - scaleX * size / 2 - panX * scaleX;
        double top = height / 2.0 - scaleY * size / 2 - panY * scaleY;
        int[] art = new int[FlagArt.PIXELS];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                art[y * size + x] = smooth
                    ? average(left + x * scaleX, top + y * scaleY, left + (x + 1) * scaleX, top + (y + 1) * scaleY)
                    : nearest(left + (x + 0.5) * scaleX, top + (y + 0.5) * scaleY);
            }
        }
        return FlagArt.sanitize(colors >= FULL_COLOR ? art : reduce(art), 0);
    }

    private int nearest(double x, double y) {
        int px = (int) Math.floor(x);
        int py = (int) Math.floor(y);
        return px < 0 || py < 0 || px >= width || py >= height ? 0 : pixels[py * width + px];
    }

    private int average(double x0, double y0, double x1, double y1) {
        double alpha = 0;
        double red = 0;
        double green = 0;
        double blue = 0;
        double area = (x1 - x0) * (y1 - y0);
        int endX = Math.min(width - 1, (int) Math.ceil(x1) - 1);
        int endY = Math.min(height - 1, (int) Math.ceil(y1) - 1);
        for (int y = Math.max(0, (int) Math.floor(y0)); y <= endY; y++) {
            double high = Math.min(y1, y + 1) - Math.max(y0, y);
            for (int x = Math.max(0, (int) Math.floor(x0)); x <= endX; x++) {
                int pixel = pixels[y * width + x];
                double weight = high * (Math.min(x1, x + 1) - Math.max(x0, x)) * (pixel >>> 24) / 255.0;
                alpha += weight;
                red += (pixel >> 16 & 255) * weight;
                green += (pixel >> 8 & 255) * weight;
                blue += (pixel & 255) * weight;
            }
        }
        if (alpha <= 0) {
            return 0;
        }
        return (int) Math.round(255 * Math.min(1, alpha / area)) << 24 | (int) Math.round(red / alpha) << 16
            | (int) Math.round(green / alpha) << 8 | (int) Math.round(blue / alpha);
    }

    private int[] reduce(int[] art) {
        var opaque = new ArrayList<Integer>();
        for (int pixel : art) {
            if (pixel >>> 24 >= 128) {
                opaque.add(pixel & 0xFFFFFF);
            }
        }
        if (opaque.isEmpty()) {
            return art;
        }
        int[] palette = palette(opaque);
        int[] reduced = new int[art.length];
        for (int i = 0; i < art.length; i++) {
            int pixel = art[i];
            if (pixel >>> 24 < 128) {
                continue;
            }
            if (dither) {
                int spread = (BAYER[i / FlagArt.SIZE & 3][i & 3] - 8) * Math.max(2, 48 / colors);
                pixel = shift(pixel, spread);
            }
            reduced[i] = 0xFF000000 | closest(palette, pixel);
        }
        return reduced;
    }

    private static int shift(int pixel, int amount) {
        int r = Math.max(0, Math.min(255, (pixel >> 16 & 255) + amount));
        int g = Math.max(0, Math.min(255, (pixel >> 8 & 255) + amount));
        int b = Math.max(0, Math.min(255, (pixel & 255) + amount));
        return r << 16 | g << 8 | b;
    }

    private static int closest(int[] palette, int pixel) {
        int best = palette[0];
        long distance = Long.MAX_VALUE;
        for (int color : palette) {
            int r = (color >> 16 & 255) - (pixel >> 16 & 255);
            int g = (color >> 8 & 255) - (pixel >> 8 & 255);
            int b = (color & 255) - (pixel & 255);
            long next = 3L * r * r + 6L * g * g + b * (long) b;
            if (next < distance) {
                distance = next;
                best = color;
            }
        }
        return best;
    }

    private int[] palette(List<Integer> source) {
        var boxes = new ArrayList<List<Integer>>();
        boxes.add(source);
        while (boxes.size() < colors) {
            List<Integer> widest = null;
            int channel = 0;
            int range = 0;
            for (List<Integer> box : boxes) {
                for (int shift = 0; shift <= 16; shift += 8) {
                    int bits = shift;
                    var bounds = box.stream().mapToInt(color -> color >> bits & 255).summaryStatistics();
                    if (bounds.getMax() - bounds.getMin() > range) {
                        range = bounds.getMax() - bounds.getMin();
                        widest = box;
                        channel = shift;
                    }
                }
            }
            if (widest == null) {
                break;
            }
            int bits = channel;
            var sorted = new ArrayList<>(widest);
            sorted.sort(Comparator.comparingInt(color -> color >> bits & 255));
            int middle = sorted.size() / 2;
            int pivot = sorted.get(middle) >> bits & 255;
            while (middle > 0 && (sorted.get(middle - 1) >> bits & 255) == pivot) {
                middle--;
            }
            if (middle == 0) {
                while (middle < sorted.size() && (sorted.get(middle) >> bits & 255) == pivot) {
                    middle++;
                }
            }
            boxes.remove(widest);
            boxes.add(new ArrayList<>(sorted.subList(0, middle)));
            boxes.add(new ArrayList<>(sorted.subList(middle, sorted.size())));
        }
        return boxes.stream().mapToInt(PictureImport::mean).toArray();
    }

    private static int mean(List<Integer> box) {
        long r = 0;
        long g = 0;
        long b = 0;
        for (int color : box) {
            r += color >> 16 & 255;
            g += color >> 8 & 255;
            b += color & 255;
        }
        int count = box.size();
        return (int) (r / count) << 16 | (int) (g / count) << 8 | (int) (b / count);
    }
}
