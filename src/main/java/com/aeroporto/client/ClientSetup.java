package com.aeroporto.client;

import com.aeroporto.Aeroporto;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Aeroporto.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Aeroporto.RADAR_BE.get(), RadarRenderer::new);
        event.registerEntityRenderer(Aeroporto.PLANE.get(), AircraftRenderer::new);
        event.registerEntityRenderer(Aeroporto.HELICOPTER.get(), AircraftRenderer::new);
        event.registerEntityRenderer(Aeroporto.DRONE.get(), AircraftRenderer::new);
        event.registerEntityRenderer(Aeroporto.PARACHUTE.get(), ParachuteRenderer::new);
    }

    /** O ícone do item mostra a pintura guardada nele (sem pintura = original). */
    @SubscribeEvent
    public static void clientSetup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            @SuppressWarnings("removal")
            net.minecraft.resources.ResourceLocation id = new net.minecraft.resources.ResourceLocation(Aeroporto.MODID, "palette");
            for (var item : java.util.List.of(Aeroporto.PLANE_ITEM.get(), Aeroporto.HELICOPTER_ITEM.get(), Aeroporto.DRONE_ITEM.get())) {
                net.minecraft.client.renderer.item.ItemProperties.register(item, id, (stack, level, entity, seed) ->
                        stack.getTag() != null && stack.getTag().contains("Palette") ? stack.getTag().getInt("Palette") : 0F);
            }
        });
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(RadarRenderer.ANTENNA);
        AircraftRenderer.MODELS.forEach(event::register);
        event.register(ParachuteRenderer.MODEL);
    }
}
