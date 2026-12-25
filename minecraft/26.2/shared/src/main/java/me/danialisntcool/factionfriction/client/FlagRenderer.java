package me.danialisntcool.factionfriction.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.danialisntcool.factionfriction.block.FlagBlock;
import me.danialisntcool.factionfriction.block.FlagBlockEntity;
import me.danialisntcool.factionfriction.block.ModBlock;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class FlagRenderer implements BlockEntityRenderer<FlagBlockEntity, FlagRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        private String texture;
        private float angle;
        private float seconds;
        private int seed;
    }

    public FlagRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FlagBlockEntity cloth, State state, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(cloth, state, partial, camera, breaking);
        FactionCard card = FactionClient.state() == null ? null : FactionClient.state().card(cloth.faction());
        state.texture = card == null ? null : card.texture();
        if (card == null || cloth.getLevel() == null) {
            return;
        }
        state.angle = -cloth.getBlockState().getValue(ModBlock.FACING).toYRot();
        state.seconds = (cloth.getLevel().getGameTime() % 24000 + partial) / 20f;
        state.seed = cloth.getBlockPos().hashCode();
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector nodes, CameraRenderState camera) {
        if (state.texture == null) {
            return;
        }
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(state.angle));
        int light = state.lightCoords;
        float seconds = state.seconds;
        int seed = state.seed;
        nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(Textures.id(state.texture)), (pose, out) -> {
            ClothShape.Vertex vertex = (x, y, z, u, v, nx, ny, nz) -> out.addVertex(pose, x, y, z).setColor(-1).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
            ClothShape.wave(seconds, seed, vertex);
        });
        poses.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    public AABB getRenderBoundingBox(FlagBlockEntity cloth) {
        return new AABB(cloth.getBlockPos()).inflate(3, 0, 3).expandTowards(0, FlagBlock.HEIGHT, 0);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
