package me.danialisntcool.factionfriction.compat;

import com.mamiyaotaru.voxelmap.overlay.OverlayManager;
import io.netty.buffer.Unpooled;
import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.core.claim.Outlines;
import me.danialisntcool.factionfriction.core.claim.Rectangles;
import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

final class VoxelMapLink implements ClientCompat.MapLink {
    private static final String CATEGORY = "factionfriction";
    private static final int PROTOCOL = 1;
    private static final int ADD_CATEGORY = 1;
    private static final int REMOVE_CATEGORY = 2;
    private static final int ADD_REGION = 3;
    private static final int REMOVE_REGION = 4;
    private static final int RECTANGLE = 0;
    private static final int POLYGON = 1;
    private static final int POLYGON_LIMIT = 4096;
    private static final int LAYER_ORDER = 100;

    private final Set<String> shown = new HashSet<>();
    private String shownWorld = "";
    private float shownOpacity;
    private boolean stale = true;

    @Override
    public void changed(String world, Set<Long> regions) {
        stale = true;
    }

    @Override
    public void tick() {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        ClientState state = FactionClient.state();
        String world = Mc.dimension(level);
        float opacity = state.prefs.voxelMap.get() ? state.prefs.claimOpacity.get() / 100f : 0;
        boolean cleared = !shown.isEmpty() && OverlayManager.category(CATEGORY) == null;
        if (!stale && !cleared && world.equals(shownWorld) && opacity == shownOpacity) {
            return;
        }
        stale = false;
        shownWorld = world;
        shownOpacity = opacity;
        publish(state, world, opacity);
    }

    private void publish(ClientState state, String world, float opacity) {
        var orders = new ArrayList<Consumer<FriendlyByteBuf>>();
        for (String id : shown) {
            orders.add(out -> out.writeVarInt(REMOVE_REGION).writeUtf(id));
        }
        shown.clear();
        if (opacity == 0) {
            orders.add(out -> out.writeVarInt(REMOVE_CATEGORY).writeUtf(CATEGORY));
        } else {
            String title = Component.translatable("factionfriction.menu.claims").getString();
            orders.add(out -> {
                out.writeVarInt(ADD_CATEGORY).writeUtf(CATEGORY).writeUtf(title).writeInt(-1).writeBoolean(true);
                out.writeVarInt(LAYER_ORDER);
            });
            int fill = Math.round(opacity * 255) << 24;
            for (FactionCard card : state.cards()) {
                var land = state.land.land(world, card.id());
                String label = card.name() + " [" + card.tag() + "]";
                for (Rectangles.Rect rect : Rectangles.merge(land, world)) {
                    orders.add(region(card, "", fill | card.color(), 0, RECTANGLE, out -> {
                        for (int edge : new int[] {rect.minX(), rect.minZ(), rect.endX(), rect.endZ()}) {
                            out.writeInt(edge * WebMaps.CHUNK);
                        }
                    }));
                }
                for (Outlines.Plot plot : Outlines.trace(land, world)) {
                    outline(orders, card, label, plot.edge());
                    plot.holes().forEach(hole -> outline(orders, card, "", hole));
                }
            }
        }
        var out = new FriendlyByteBuf(Unpooled.buffer());
        try {
            out.writeByte(PROTOCOL);
            out.writeVarInt(orders.size());
            orders.forEach(order -> order.accept(out));
            var payload = new byte[out.readableBytes()];
            out.readBytes(payload);
            OverlayManager.receive(payload);
        } finally {
            out.release();
        }
    }

    private void outline(List<Consumer<FriendlyByteBuf>> orders, FactionCard card, String label, List<Outlines.Corner> corners) {
        if (corners.size() > POLYGON_LIMIT) {
            return;
        }
        orders.add(region(card, label, 0, 0xFF000000 | card.color(), POLYGON, out -> {
            out.writeVarInt(corners.size());
            for (Outlines.Corner corner : corners) {
                out.writeInt(corner.x() * WebMaps.CHUNK);
                out.writeInt(corner.z() * WebMaps.CHUNK);
            }
        }));
    }

    private Consumer<FriendlyByteBuf> region(FactionCard card, String label, int fill, int stroke, int shape, Consumer<FriendlyByteBuf> body) {
        String id = CATEGORY + ":" + card.id() + "_" + shown.size();
        shown.add(id);
        return out -> {
            out.writeVarInt(ADD_REGION).writeUtf(id).writeUtf(CATEGORY).writeUtf(label).writeUtf("");
            out.writeInt(fill);
            out.writeInt(stroke);
            out.writeByte(shape);
            body.accept(out);
            out.writeBoolean(false);
        };
    }
}
