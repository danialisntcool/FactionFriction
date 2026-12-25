package me.danialisntcool.factionfriction.mc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

public final class Quads {
    public static void text(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v, int argb, int light) {
        out.vertex(pose.pose(), x, y, 0).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).uv(u, v).uv2(light).endVertex();
    }

    public static void entity(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light, int overlay,
                              float nx, float ny, float nz) {
        out.vertex(pose.pose(), x, y, z).color(255, 255, 255, 255).uv(u, v).overlayCoords(overlay).uv2(light)
            .normal(pose.normal(), nx, ny, nz).endVertex();
    }

    public static void glow(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, int argb) {
        out.vertex(pose.pose(), x, y, z).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).endVertex();
    }

    private Quads() {}
}
