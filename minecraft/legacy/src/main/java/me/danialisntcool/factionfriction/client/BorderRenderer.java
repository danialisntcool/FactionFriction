package me.danialisntcool.factionfriction.client;

import com.mojang.blaze3d.vertex.PoseStack;
import me.danialisntcool.factionfriction.mc.Quads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

public final class BorderRenderer {
    public static void draw(PoseStack poses, Vec3 camera) {
        var minecraft = Minecraft.getInstance();
        if (!Borders.drawing() || minecraft.options.hideGui) {
            return;
        }
        var buffers = minecraft.renderBuffers().bufferSource();
        var out = buffers.getBuffer(RenderType.lightning());
        var pose = poses.last();
        Borders.draw(camera.x, camera.y, camera.z, (x, y, z, argb) -> Quads.glow(out, pose, x, y, z, argb));
        buffers.endBatch(RenderType.lightning());
    }

    private BorderRenderer() {}
}
