package me.danialisntcool.factionfriction.client;

import com.mojang.blaze3d.vertex.PoseStack;
import me.danialisntcool.factionfriction.mc.McClient;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

public final class BorderRenderer {
    public static void submit(SubmitNodeCollector nodes, PoseStack poses, Vec3 camera) {
        if (Borders.drawing() && !McClient.hudHidden()) {
            nodes.submitCustomGeometry(poses, RenderTypes.lightning(), (pose, out) ->
                Borders.draw(camera.x, camera.y, camera.z, (x, y, z, argb) -> out.addVertex(pose, x, y, z).setColor(argb)));
        }
    }

    private BorderRenderer() {}
}
