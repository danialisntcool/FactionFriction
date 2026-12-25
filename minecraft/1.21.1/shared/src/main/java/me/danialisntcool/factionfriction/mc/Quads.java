package me.danialisntcool.factionfriction.mc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

public final class Quads {
    public static void text(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v, int argb, int light) {
        out.addVertex(pose, x, y, 0).setColor(argb).setUv(u, v).setLight(light);
    }

    public static void entity(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light, int overlay,
                              float nx, float ny, float nz) {
        out.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    public static void glow(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, int argb) {
        out.addVertex(pose, x, y, z).setColor(argb);
    }

    private Quads() {}
}
