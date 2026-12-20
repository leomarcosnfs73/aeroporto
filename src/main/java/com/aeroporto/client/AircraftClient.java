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
    public static final KeyMapping HELP = key("help", GLFW.GLFW_KEY_H);
    public static final KeyMapping LOOK_BACK = key("look_back", GLFW.GLFW_KEY_C);

    private static CameraType cameraBeforeBoarding;
    /** Por quanto tempo o painel de controles aparece ao embarcar (5 s). */
    static final int HELP_TICKS = 100;
    /** H fixa o painel na tela (até apertar H de novo). */
    private static boolean helpPinned;
    /** Ticks que faltam para o painel sumir sozinho. */
    private static int helpTicks;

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
            event.register(HELP);
            event.register(LOOK_BACK);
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
            while (HELP.consumeClick()) {
                if (mc.player != null && mc.player.getVehicle() instanceof AircraftEntity) {
                    boolean visible = helpPinned || helpTicks > 0;
                    helpPinned = !visible;
                    helpTicks = 0;
                }
            }
            if (helpTicks > 0 && !mc.isPaused()) helpTicks--;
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
                helpTicks = HELP_TICKS;                                              // mostra as teclas por 5 s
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
            boolean back = LOOK_BACK.isDown() && mc.screen == null;                // C: olhar para trás
            if (mc.options.getCameraType().isFirstPerson()) {
                float roll = aircraft.getRoll((float) event.getPartialTick());
                event.setRoll(event.getRoll() + (back ? -roll : roll));
                if (back) event.setYaw(event.getYaw() + 180F);
            } else if (event.getCamera().getEntity() == mc.player) {
                double distance = aircraft instanceof PlaneEntity ? 9 : aircraft instanceof RotorcraftEntity r && !(r instanceof com.aeroporto.aircraft.DroneEntity) ? 8 : 5.5;
                // Olhando para trás, a câmera vai para a frente da aeronave, virada para trás (como no GTA).
                if (back) event.setYaw(event.getYaw() + 180F);
                CameraZoom.apply(event.getCamera(), mc.player, (float) event.getPartialTick(), distance,
                        back ? event.getYaw() : Float.NaN, event.getPitch());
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
        if (helpPinned || helpTicks > 0) drawControls(g, font, mc, width, height, plane);
        else {
            Component tip = Component.translatable("aeroporto.help.show", keyLabel(HELP));
            g.drawString(font, tip, width - font.width(tip) - 6, height - 14, 0xAAFFFFFF);
        }
    }

    // ---------------------------------------------------------------- ajuda de controles (canto inferior direito)
    /** Uma linha do painel: teclas desenhadas + texto simples. */
    private record HelpRow(KeyMapping[] keys, String text) {
        static HelpRow of(String text, KeyMapping... keys) {
            return new HelpRow(keys, text);
        }
    }

    private static void drawControls(GuiGraphics g, Font font, Minecraft mc, int width, int height, boolean plane) {
        var o = mc.options;
        java.util.List<HelpRow> rows = plane
                ? java.util.List.of(
                        HelpRow.of("aeroporto.help.plane.faster", o.keyUp),
                        HelpRow.of("aeroporto.help.plane.slower", o.keyDown),
                        HelpRow.of("aeroporto.help.plane.turn", o.keyLeft, o.keyRight),
                        HelpRow.of("aeroporto.help.plane.up", PITCH_UP),
                        HelpRow.of("aeroporto.help.plane.down", PITCH_DOWN),
                        HelpRow.of("aeroporto.help.plane.roll", ROLL_LEFT, ROLL_RIGHT),
                        HelpRow.of("aeroporto.help.plane.gear", GEAR),
                        HelpRow.of("aeroporto.help.look_back", LOOK_BACK),
                        HelpRow.of("aeroporto.help.plane.exit", o.keyShift))
                : java.util.List.of(
                        HelpRow.of("aeroporto.help.rotor.up", o.keyUp),
                        HelpRow.of("aeroporto.help.rotor.down", o.keyDown),
                        HelpRow.of("aeroporto.help.rotor.turn", o.keyLeft, o.keyRight),
                        HelpRow.of("aeroporto.help.rotor.forward", PITCH_DOWN),
                        HelpRow.of("aeroporto.help.rotor.back", PITCH_UP),
                        HelpRow.of("aeroporto.help.rotor.sideways", ROLL_LEFT, ROLL_RIGHT),
                        HelpRow.of("aeroporto.help.look_back", LOOK_BACK),
                        HelpRow.of("aeroporto.help.exit", o.keyShift));
        boolean keypad = false;
        int keysW = 0, textW = 0;
        for (HelpRow r : rows) {
            int w = 0;
            for (KeyMapping k : r.keys()) {
                w += capWidth(font, keyLabel(k)) + 2;
                keypad |= isKeypad(k);
            }
            keysW = Math.max(keysW, w);
            textW = Math.max(textW, font.width(Component.translatable(r.text())));
        }
        Component title = Component.translatable("aeroporto.help.title");
        java.util.List<Component> notes = new java.util.ArrayList<>();
        if (keypad) notes.add(Component.translatable("aeroporto.help.keypad"));
        notes.add(Component.translatable(helpPinned ? "aeroporto.help.hide" : "aeroporto.help.pin", keyLabel(HELP)));
        int innerW = Math.max(keysW + 4 + textW, font.width(title));
        for (Component n : notes) innerW = Math.max(innerW, font.width(n));
        int rowH = 14;
        int panelW = innerW + 10, panelH = 14 + rows.size() * rowH + notes.size() * 10 + 6;
        // Cabe à direita da barra de itens (182 px no centro) sem cobrir nada: encolhe se a tela for pequena.
        float avail = (width - 182) / 2F - 10;
        float scale = Mth.clamp(Math.min(avail / panelW, height * 0.62F / panelH), 0.5F, 1F);
        g.pose().pushPose();
        g.pose().translate(width - 6, height - 4, 0);
        g.pose().scale(scale, scale, 1);
        int x = -panelW, y = -panelH;
        g.fill(x, y, x + panelW, y + panelH, 0x90000000);
        g.drawString(font, title, x + 5, y + 4, 0xFFD54F);
        int ry = y + 16;
        for (HelpRow r : rows) {
            int kx = x + 5;
            for (KeyMapping k : r.keys()) kx += drawCap(g, font, kx, ry, keyLabel(k), k.isDown(), isKeypad(k)) + 2;
            g.drawString(font, Component.translatable(r.text()), x + 5 + keysW + 4, ry + 2, 0xFFFFFF);
            ry += rowH;
        }
        for (Component n : notes) {
            g.drawString(font, n, x + 5, ry + 1, 0x9E9E9E);
            ry += 10;
        }
        g.pose().popPose();
    }

    private static boolean isKeypad(KeyMapping k) {
        return k.getKey().getName().startsWith("key.keyboard.keypad.");
    }

    /** Nome curto da tecla: "Numérico 5" vira "5"; nomes longos são encurtados. */
    private static String keyLabel(KeyMapping k) {
        String s = k.getTranslatedKeyMessage().getString();
        if (isKeypad(k) && s.contains(" ")) s = s.substring(s.lastIndexOf(' ') + 1);
        return s.length() > 7 ? s.substring(0, 6) + "." : s;
    }

    private static int capWidth(Font font, String label) {
        return Math.max(12, font.width(label) + 6);
    }

    /** Teclinha desenhada; acende em amarelo enquanto está apertada. Teclado numérico em azul. */
    private static int drawCap(GuiGraphics g, Font font, int x, int y, String label, boolean down, boolean keypad) {
        int w = capWidth(font, label), h = 12;
        int face = down ? 0xFFFFD54F : keypad ? 0xFF5C7FA8 : 0xFF6B6B6B;
        int light = down ? 0xFFFFF59D : keypad ? 0xFF8FB0D6 : 0xFFA0A0A0;
        int dark = down ? 0xFFC79A00 : keypad ? 0xFF33506F : 0xFF3A3A3A;
        int oy = down ? 1 : 0;                                       // apertada "afunda" um pixel
        g.fill(x, y + oy, x + w, y + h, dark);
        g.fill(x, y + oy, x + w - 1, y + h - 2 + oy - (down ? 1 : 0), light);
        g.fill(x + 1, y + 1 + oy, x + w - 1, y + h - 2, face);
        g.drawCenteredString(font, label, x + w / 2, y + 2 + oy, down ? 0x202020 : 0xFFFFFF);
        return w;
    }

    private static void bar(GuiGraphics g, Font font, int x, int y, Component label, float value, int color) {
        g.drawString(font, label, x, y, 0xDDDDDD);
        int bx = x + 62, w = 60;
        g.fill(bx, y + 1, bx + w, y + 8, 0xFF303030);
        g.fill(bx, y + 1, bx + (int) (w * Mth.clamp(value, 0, 1)), y + 8, color);
    }
}
