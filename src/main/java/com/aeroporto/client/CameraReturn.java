package com.aeroporto.client;

import com.aeroporto.aircraft.AircraftEntity;
import com.aeroporto.aircraft.PlaneEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * Se o jogador girar a câmera e parar de mexer o mouse, depois de {@link #DELAY} segundos ela volta sozinha,
 * suavemente, para trás da aeronave (olhando para onde o nariz aponta). Mexer o mouse cancela na hora.
 * Roda a cada quadro (não a cada tick) para o movimento ficar liso.
 */
final class CameraReturn {
    static final float DELAY = 2.5F;     // segundos parado antes de voltar
    static final float SPEED = 1.8F;     // quanto maior, mais rápido volta

    private static long lastNanos;
    private static float idle;
    private static boolean tracking;
    private static float expectRel, expectPitch;
    private static int vehicleId = -1;

    private CameraReturn() {}

    static void frame() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0F : Math.min((now - lastNanos) / 1e9F, 0.1F);
        lastNanos = now;
        if (p == null || !(p.getVehicle() instanceof AircraftEntity aircraft) || mc.isPaused()) {
            tracking = false;
            return;
        }
        float rel = Mth.wrapDegrees(p.getYRot() - aircraft.getYRot());
        float pitch = p.getXRot();
        if (!tracking || vehicleId != aircraft.getId()
                || Math.abs(Mth.wrapDegrees(rel - expectRel)) > 0.05F || Math.abs(pitch - expectPitch) > 0.05F) {
            idle = 0;                       // jogador mexeu o mouse (ou acabou de embarcar)
            tracking = true;
            vehicleId = aircraft.getId();
        } else {
            idle += dt;
        }
        if (idle >= DELAY && mc.screen == null) {
            float k = 1F - (float) Math.exp(-dt * SPEED);
            float targetPitch = mc.options.getCameraType().isFirstPerson()
                    ? aircraft.getXRot() * 0.8F
                    : 10F + aircraft.getXRot() * (aircraft instanceof PlaneEntity ? 0.6F : 0.3F);
            float dYaw = -rel * k;
            float dPitch = (Mth.clamp(targetPitch, -60F, 60F) - pitch) * k;
            // Igual ao giro do mouse: mexe no valor atual e no anterior, para não tremer na interpolação.
            p.setYRot(p.getYRot() + dYaw);
            p.yRotO += dYaw;
            p.setYHeadRot(p.getYHeadRot() + dYaw);
            p.yHeadRotO += dYaw;
            p.setXRot(pitch + dPitch);
            p.xRotO += dPitch;
            rel += dYaw;
            pitch += dPitch;
        }
        expectRel = rel;
        expectPitch = pitch;
    }
}
