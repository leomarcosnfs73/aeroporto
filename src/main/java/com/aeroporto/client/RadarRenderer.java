package com.aeroporto.client;

import com.aeroporto.Aeroporto;
import com.aeroporto.block.entity.RadarBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.model.data.ModelData;

/** Gira a antena do radar: uma volta a cada {@link #PERIOD} ticks, cada radar com uma defasagem própria. */
public class RadarRenderer implements BlockEntityRenderer<RadarBlockEntity> {
    public static final ResourceLocation ANTENNA = new ResourceLocation(Aeroporto.MODID, "block/radar_antenna");
    private static final float PERIOD = 80F;

    public RadarRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(RadarBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(ANTENNA);
        long phase = be.getBlockPos().asLong() * 31L;
        float angle = (Math.floorMod(level.getGameTime() + phase, (long) PERIOD) + partialTick) / PERIOD * 360F;

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-angle));
        pose.translate(-0.5, 0, -0.5);
        int antennaLight = LevelRenderer.getLightColor(level, be.getBlockPos().above());
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(Sheets.solidBlockSheet()), be.getBlockState(), model, 1F, 1F, 1F,
                antennaLight, overlay, ModelData.EMPTY, RenderType.solid());
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
