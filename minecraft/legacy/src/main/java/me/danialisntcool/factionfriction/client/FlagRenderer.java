package me.danialisntcool.factionfriction.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import me.danialisntcool.factionfriction.block.FlagBlock;
import me.danialisntcool.factionfriction.block.FlagBlockEntity;
import me.danialisntcool.factionfriction.block.ModBlock;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.mc.Quads;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

public class FlagRenderer implements BlockEntityRenderer<FlagBlockEntity> {
    public FlagRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(FlagBlockEntity cloth, float partial, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        FactionCard card = FactionClient.state().card(cloth.faction());
        if (card == null || cloth.getLevel() == null) {
            return;
        }
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(Textures.id(card.texture())));
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(-cloth.getBlockState().getValue(ModBlock.FACING).toYRot()));
        float time = (cloth.getLevel().getGameTime() % 24000 + partial) / 20f;
        ClothShape.wave(time, cloth.getBlockPos().hashCode(), (x, y, z, u, v, nx, ny, nz) ->
            Quads.entity(out, poses.last(), x, y, z, u, v, light, overlay, nx, ny, nz));
        poses.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(FlagBlockEntity cloth) {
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
