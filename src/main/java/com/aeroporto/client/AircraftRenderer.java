package com.aeroporto.client;

import com.aeroporto.Aeroporto;
import com.aeroporto.aircraft.AircraftEntity;
import com.aeroporto.aircraft.AircraftSpec;
import com.aeroporto.aircraft.DroneEntity;
import com.aeroporto.aircraft.HelicopterEntity;
import com.aeroporto.aircraft.PlaneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.model.data.ModelData;

import java.util.List;

/**
 * Desenha as aeronaves com modelos JSON (models/aircraft/*.json, carregados como modelos adicionais).
 * O corpo gira com a aeronave (guinada, arfagem e rolagem em torno do pivô); hélices e rotores giram por cima.
 */
public class AircraftRenderer<T extends AircraftEntity> extends EntityRenderer<T> {
    public static final ResourceLocation PLANE_BODY = rl("plane_body");
    public static final ResourceLocation PLANE_GEAR = rl("plane_gear");
    public static final ResourceLocation PLANE_PROPELLER = rl("plane_propeller");
    public static final ResourceLocation HELI_BODY = rl("helicopter_body");
    public static final ResourceLocation HELI_ROTOR = rl("helicopter_rotor");
    public static final ResourceLocation HELI_TAIL_ROTOR = rl("helicopter_tail_rotor");
    public static final ResourceLocation DRONE_BODY = rl("drone_body");
    public static final ResourceLocation DRONE_ROTOR = rl("drone_rotor");
    // Luzes: navegação (fixas), anticolisão (pisca) e strobe (flash duplo, só avião)
    public static final ResourceLocation PLANE_NAV = rl("plane_nav");
    public static final ResourceLocation PLANE_BEACON = rl("plane_beacon");
    public static final ResourceLocation PLANE_STROBE = rl("plane_strobe");
    public static final ResourceLocation HELI_NAV = rl("helicopter_nav");
    public static final ResourceLocation HELI_BEACON = rl("helicopter_beacon");
    public static final ResourceLocation DRONE_NAV = rl("drone_nav");
    public static final ResourceLocation DRONE_BEACON = rl("drone_beacon");
    public static final List<ResourceLocation> MODELS = buildModelList();

    /** Corpos pintados: p0 é o modelo original; p1.. trocam só as texturas de pintura. */
    private static final java.util.Map<String, ResourceLocation[]> BODIES = new java.util.HashMap<>();

    private static ResourceLocation[] bodies(String group, ResourceLocation original, int count) {
        return BODIES.computeIfAbsent(group, g -> {
            ResourceLocation[] out = new ResourceLocation[count];
            out[0] = original;
            for (int i = 1; i < count; i++) out[i] = rl(g + "_body_p" + i);
            return out;
        });
    }

    private static List<ResourceLocation> buildModelList() {
        java.util.List<ResourceLocation> all = new java.util.ArrayList<>(List.of(PLANE_BODY, PLANE_GEAR, PLANE_PROPELLER,
                HELI_BODY, HELI_ROTOR, HELI_TAIL_ROTOR, DRONE_BODY, DRONE_ROTOR,
                PLANE_NAV, PLANE_BEACON, PLANE_STROBE, HELI_NAV, HELI_BEACON, DRONE_NAV, DRONE_BEACON));
        for (int i = 1; i < PlaneEntity.PALETTES; i++) all.add(rl("plane_body_p" + i));
        for (int i = 1; i < HelicopterEntity.PALETTES; i++) all.add(rl("helicopter_body_p" + i));
        for (int i = 1; i < DroneEntity.PALETTES; i++) all.add(rl("drone_body_p" + i));
        return List.copyOf(all);
    }

    private static ResourceLocation body(AircraftEntity aircraft, ResourceLocation original) {
        ResourceLocation[] list = bodies(aircraft.paletteGroup(), original, aircraft.paletteCount());
        return list[Math.min(aircraft.getPalette(), list.length - 1)];
    }
    /** Centros dos 4 motores do drone (px do modelo), na mesma ordem do gerador de recursos. */
    private static final float[][] DRONE_MOTORS = {{-0.5F, -0.5F}, {-0.5F, 16.5F}, {16.5F, -0.5F}, {16.5F, 16.5F}};

    @SuppressWarnings("removal")
    private static ResourceLocation rl(String name) {
        return new ResourceLocation(Aeroporto.MODID, "aircraft/" + name);
    }

    public AircraftRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 1.2F;
    }

    @Override
    public void render(T aircraft, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        AircraftSpec spec = aircraft.spec();
        float pitch = Mth.lerp(partialTick, aircraft.xRotO, aircraft.getXRot());
        float roll = aircraft.getRoll(partialTick);
        float spin = Mth.lerp(partialTick, aircraft.rotorAngleO, aircraft.rotorAngle);
        float tint = aircraft.getHurtTicks() > 0 ? 0.55F : 1F;
        VertexConsumer vc = buffers.getBuffer(Sheets.cutoutBlockSheet());
        Drawer d = new Drawer(pose, vc, light, tint);

        pose.pushPose();
        pose.translate(0, spec.pivotY(), 0);
        pose.mulPose(Axis.YP.rotationDegrees(-entityYaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.scale(spec.scale(), spec.scale(), spec.scale());
        pose.translate(-0.5, -spec.pivotModelY() / 16F, -0.5);

        // Luzes ligadas enquanto o motor tem força (com o piloto, ou rotor ainda girando depois de desligar).
        boolean powered = aircraft.isEngineRunning() || aircraft.getThrottle() > 0.05F;
        float t = aircraft.level().getGameTime() + partialTick + (aircraft.getId() % 17) * 3.1F;  // cada uma no seu ritmo
        boolean beacon = powered && (t % 24F) < 3F;                                   // ~50 piscadas por minuto
        float st = t % 30F;
        boolean strobe = powered && !aircraft.onGround() && (st < 1.5F || (st >= 4F && st < 5.5F));

        if (aircraft instanceof PlaneEntity) {
            d.draw(body(aircraft, PLANE_BODY));
            d.lamp(PLANE_NAV, powered);
            d.lamp(PLANE_BEACON, beacon);
            d.lamp(PLANE_STROBE, strobe);
            if (aircraft.isGearDown()) d.draw(PLANE_GEAR);
            d.spin(PLANE_PROPELLER, 8, 6, 0, Axis.ZP, spin);
        } else if (aircraft instanceof HelicopterEntity) {
            d.draw(body(aircraft, HELI_BODY));
            d.lamp(HELI_NAV, powered);
            d.lamp(HELI_BEACON, beacon);
            d.spin(HELI_ROTOR, 8, 0, 8, Axis.YP, spin);
            d.spin(HELI_TAIL_ROTOR, 0, 12, -13, Axis.XP, spin * 2.5F);
        } else if (aircraft instanceof DroneEntity) {
            d.draw(body(aircraft, DRONE_BODY));
            d.lamp(DRONE_NAV, powered);
            d.lamp(DRONE_BEACON, beacon);
            for (int i = 0; i < DRONE_MOTORS.length; i++) {
                float mx = DRONE_MOTORS[i][0], mz = DRONE_MOTORS[i][1];
                pose.pushPose();
                pose.translate((mx - 8) / 16F, 0, (mz - 8) / 16F);
                // Motores em diagonal giram em sentidos opostos, como num quadricóptero de verdade.
                d.spin(DRONE_ROTOR, 8, 0, 8, Axis.YP, (i == 0 || i == 3 ? spin : -spin) + i * 30);
                pose.popPose();
            }
        }
        pose.popPose();
        super.render(aircraft, entityYaw, partialTick, pose, buffers, light);
    }

    @SuppressWarnings("deprecation")
    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    private record Drawer(PoseStack pose, VertexConsumer vc, int light, float tint) {
        void draw(ResourceLocation id) {
            draw(id, 1F, tint, tint, light);
        }

        /** Luz: acesa = cor cheia em brilho máximo (aparece no escuro); apagada = lente escura com a luz do lugar. */
        void lamp(ResourceLocation id, boolean on) {
            if (on) draw(id, 1F, 1F, 1F, LightTexture.FULL_BRIGHT);
            else draw(id, 0.3F, 0.3F, 0.3F, light);
        }

        private void draw(ResourceLocation id, float r, float g, float b, int packedLight) {
            Minecraft mc = Minecraft.getInstance();
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), vc, null,
                    mc.getModelManager().getModel(id), r, g, b, packedLight, OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY, RenderType.cutout());
        }

        /** Desenha a peça girada em torno do ponto (px, py, pz) do modelo. */
        void spin(ResourceLocation id, float px, float py, float pz, Axis axis, float degrees) {
            pose.pushPose();
            pose.translate(px / 16F, py / 16F, pz / 16F);
            pose.mulPose(axis.rotationDegrees(degrees));
            pose.translate(-px / 16F, -py / 16F, -pz / 16F);
            draw(id);
            pose.popPose();
        }
    }
}
