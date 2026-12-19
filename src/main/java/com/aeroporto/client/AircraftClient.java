package com.aeroporto.client;

import com.aeroporto.Aeroporto;
import com.aeroporto.aircraft.AircraftEntity;
import com.aeroporto.aircraft.AircraftInput;
import com.aeroporto.aircraft.PlaneEntity;
import com.aeroporto.aircraft.RotorcraftEntity;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Lado do cliente das aeronaves: teclas (padrão do GTA V para PC), leitura dos comandos, painel de instrumentos,
 * câmera (terceira pessoa ao embarcar, inclinação lateral em primeira pessoa) e som do motor.
 */
public final class AircraftClient {
    public static final String CATEGORY = "key.categories.aeroporto";
    public static final KeyMapping PITCH_UP = key("pitch_up", GLFW.GLFW_KEY_KP_5);
    public static final KeyMapping PITCH_DOWN = key("pitch_down", GLFW.GLFW_KEY_KP_8);
    public static final KeyMapping ROLL_LEFT = key("roll_left", GLFW.GLFW_KEY_KP_4);
    public static final KeyMapping ROLL_RIGHT = key("roll_right", GLFW.GLFW_KEY_KP_6);
    public static final KeyMapping GEAR = key("gear", GLFW.GLFW_KEY_G);

    private static CameraType cameraBeforeBoarding;
    private static int hintTicks;

    private AircraftClient() {}

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.aeroporto." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    /** Chamado pela entidade no cliente do piloto, uma vez por tick. */
    public static AircraftInput readInput() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || Minecraft.getInstance().screen != null) return AircraftInput.NONE;
        Input in = player.input;
        return new AircraftInput(in.up, in.down, in.left, in.right,
                PITCH_UP.isDown(), PITCH_DOWN.isDown(), ROLL_LEFT.isDown(), ROLL_RIGHT.isDown());
    }

    public static void startEngineSound(AircraftEntity aircraft) {
        AircraftSound.start(aircraft);
    }

    // ---------------------------------------------------------------- registro (barramento do mod)
    @Mod.EventBusSubscriber(modid = Aeroporto.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(PITCH_UP);
            event.register(PITCH_DOWN);
            event.register(ROLL_LEFT);
            event.register(ROLL_RIGHT);
            event.register(GEAR);
        }

        @SubscribeEvent
        public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                net.minecraft.client.gui.screens.MenuScreens.register(Aeroporto.DISTILLER_MENU.get(), DistillerScreen::new);
                net.minecraft.client.gui.screens.MenuScreens.register(Aeroporto.FUEL_PUMP_MENU.get(), FuelPumpScreen::new);
            });
        }

        @SubscribeEvent
        public static void overlays(RegisterGuiOverlaysEvent event) {
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "aircraft_hud", (gui, graphics, partialTick, width, height) -> drawHud(graphics, width, height));
        }
    }

    // ---------------------------------------------------------------- eventos do jogo
    @Mod.EventBusSubscriber(modid = Aeroporto.MODID, value = Dist.CLIENT)
    public static final class GameEvents {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (hintTicks > 0) hintTicks--;
            CockpitAlarmSound.tick(mc);
            BlueprintPreview.tick(mc);
            while (GEAR.consumeClick()) {
                if (mc.player != null && mc.player.getVehicle() instanceof PlaneEntity plane && plane.getControllingPassenger() == mc.player) {
                    plane.toggleGear();
                    mc.player.playSound(SoundEvents.PISTON_EXTEND, 0.5F, plane.isGearDown() ? 0.8F : 0.6F);
                    mc.player.displayClientMessage(Component.translatable(plane.isGearDown()
                            ? "aeroporto.hud.gear_down" : "aeroporto.hud.gear_up"), true);
                }
            }
        }

        @SubscribeEvent
        public static void mount(EntityMountEvent event) {
            if (!event.getLevel().isClientSide) return;
            Minecraft mc = Minecraft.getInstance();
            if (event.getEntityMounting() != mc.player || !(event.getEntityBeingMounted() instanceof AircraftEntity)) return;
            if (event.isMounting()) {
                cameraBeforeBoarding = mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                hintTicks = 200;
            } else if (cameraBeforeBoarding != null) {
                mc.options.setCameraType(cameraBeforeBoarding);
                cameraBeforeBoarding = null;
            }
        }

        /**
         * Passageiro de aeronave não "anda": sem balanço de pernas e sem a capa voando com a velocidade da aeronave
         * (o vanilla calcula as duas coisas pelo deslocamento, que aqui é o da aeronave).
         */
        @SubscribeEvent
        public static void riderPose(TickEvent.PlayerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || !event.player.level().isClientSide) return;
            if (!(event.player.getVehicle() instanceof AircraftEntity)) return;
            var p = event.player;
            p.walkAnimation.setSpeed(0F);
            p.xCloakO = p.xCloak = p.getX();
            p.yCloakO = p.yCloak = p.getY();
            p.zCloakO = p.zCloak = p.getZ();
        }

        @SubscribeEvent
        public static void cameraReturn(TickEvent.RenderTickEvent event) {
            if (event.phase == TickEvent.Phase.START) CameraReturn.frame();
        }

        /** Em primeira pessoa, a câmera inclina junto com a aeronave. */
        @SubscribeEvent
        public static void camera(ViewportEvent.ComputeCameraAngles event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || !(mc.player.getVehicle() instanceof AircraftEntity aircraft)) return;
            if (mc.options.getCameraType().isFirstPerson()) {
                event.setRoll(event.getRoll() + aircraft.getRoll((float) event.getPartialTick()));
            } else if (event.getCamera().getEntity() == mc.player) {
                double distance = aircraft instanceof PlaneEntity ? 9 : aircraft instanceof RotorcraftEntity r && !(r instanceof com.aeroporto.aircraft.DroneEntity) ? 8 : 5.5;
                CameraZoom.apply(event.getCamera(), mc.player, (float) event.getPartialTick(), distance);
            }
        }
    }

    // ---------------------------------------------------------------- painel
    private static void drawHud(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !(mc.player.getVehicle() instanceof AircraftEntity aircraft)) return;
        Font font = mc.font;
        boolean plane = aircraft instanceof PlaneEntity;
        int x = 6, y = height - 78;
        g.fill(x - 3, y - 3, x + 128, y + 58, 0x90000000);

        int speed = (int) Math.round(aircraft.speedKmh());
        int altitude = (int) Math.floor(aircraft.getY());
        float throttle = aircraft.getThrottle();
        float fuel = aircraft.getFuel() / (float) aircraft.spec().maxFuel();
        float health = aircraft.getHealth() / aircraft.spec().maxHealth();

        int band = plane ? PlaneEntity.speedBand(aircraft.speedKmh()) : 0;
        g.drawString(font, Component.translatable("aeroporto.hud.speed", speed), x, y,
                band == 2 ? 0xFF5252 : band == 1 ? 0xFFD54F : 0xFFFFFF);
        g.drawString(font, Component.translatable("aeroporto.hud.altitude", altitude), x + 66, y, 0xFFFFFF);
        bar(g, font, x, y + 12, Component.translatable(plane ? "aeroporto.hud.throttle" : "aeroporto.hud.rotor"), throttle, 0xFF4FC3F7);
        bar(g, font, x, y + 24, Component.translatable("aeroporto.hud.fuel"), fuel, fuel < 0.15F ? 0xFFFF5252 : 0xFFFFB300);
        bar(g, font, x, y + 36, Component.translatable("aeroporto.hud.health"), health, health < 0.3F ? 0xFFFF5252 : 0xFF66BB6A);
        if (plane) {
            boolean gear = aircraft.isGearDown();
            g.drawString(font, Component.translatable(gear ? "aeroporto.hud.gear_down" : "aeroporto.hud.gear_up"),
                    x, y + 48, gear ? 0xA5D6A7 : 0xFFCC80);
            PlaneEntity p = (PlaneEntity) aircraft;
            if (p.isStalling()) {
                g.drawString(font, Component.translatable("aeroporto.hud.stall"), x + 70, y + 48, 0xFF5252);
            } else if (p.isOverspeed() && (mc.level.getGameTime() / 5) % 2 == 0) {     // pisca
                g.drawString(font, Component.translatable("aeroporto.hud.overspeed"), x + 70, y + 48, 0xFF5252);
            }
        } else if (aircraft instanceof RotorcraftEntity) {
            double vy = aircraft.getDeltaMovement().y * 20;
            g.drawString(font, Component.translatable("aeroporto.hud.vertical", String.format("%+.1f", vy)), x, y + 48, 0xB3E5FC);
        }
        if (aircraft.isWaitingForTerrain()) {
            g.drawCenteredString(font, Component.translatable("aeroporto.hud.waiting_terrain"), width / 2, height / 2 + 32, 0xFFD54F);
        }
        if (aircraft.getFuel() <= 0 && !mc.player.getAbilities().instabuild) {
            g.drawCenteredString(font, Component.translatable("aeroporto.hud.no_fuel"), width / 2, height / 2 + 20, 0xFF5252);
        }
        if (hintTicks > 0) {
            String key = plane ? "aeroporto.hud.hint_plane" : "aeroporto.hud.hint_rotor";
            int alpha = Mth.clamp(hintTicks * 8, 0, 255) << 24;
            g.drawCenteredString(font, Component.translatable(key,
                    PITCH_UP.getTranslatedKeyMessage(), PITCH_DOWN.getTranslatedKeyMessage(),
                    ROLL_LEFT.getTranslatedKeyMessage(), ROLL_RIGHT.getTranslatedKeyMessage(),
                    GEAR.getTranslatedKeyMessage(), mc.options.keyShift.getTranslatedKeyMessage()), width / 2, 12, 0xFFFFFF | alpha);
        }
    }

    private static void bar(GuiGraphics g, Font font, int x, int y, Component label, float value, int color) {
        g.drawString(font, label, x, y, 0xDDDDDD);
        int bx = x + 62, w = 60;
        g.fill(bx, y + 1, bx + w, y + 8, 0xFF303030);
        g.fill(bx, y + 1, bx + (int) (w * Mth.clamp(value, 0, 1)), y + 8, color);
    }
}
