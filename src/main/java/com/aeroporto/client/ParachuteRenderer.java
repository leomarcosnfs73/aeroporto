package com.aeroporto.client;

import com.aeroporto.Aeroporto;
import com.aeroporto.aircraft.ParachuteEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.model.data.ModelData;

/** Velame sobre o jogador, com as linhas até os ombros; balança de leve com o vento. */
public class ParachuteRenderer extends EntityRenderer<ParachuteEntity> {
    @SuppressWarnings("removal")
    public static final ResourceLocation MODEL = new ResourceLocation(Aeroporto.MODID, "aircraft/parachute");
    static final float SCALE = 1.6F;

    public ParachuteRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.6F;
    }

    @Override
    public void render(ParachuteEntity p, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = p.tickCount + partialTick;
        pose.pushPose();
        pose.translate(0, 0.35, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-entityYaw));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.07F) * 3F));          // balanço
        pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.05F + 1F) * 2F));
        pose.scale(SCALE, SCALE, SCALE);
        pose.translate(-0.5, 0, -0.5);
        Minecraft mc = Minecraft.getInstance();
        // Tipo de bloco (sem a luz direcional de entidade, que deixa o lado de baixo quase preto). O velame é visto de baixo.
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), null,
                mc.getModelManager().getModel(MODEL), 1F, 1F, 1F, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
        super.render(p, entityYaw, partialTick, pose, buffers, light);
    }

    @SuppressWarnings("deprecation")
    @Override
    public ResourceLocation getTextureLocation(ParachuteEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
