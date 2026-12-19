package com.aeroporto.client;

import com.aeroporto.Aeroporto;
import com.aeroporto.aircraft.AircraftEntity;
import com.aeroporto.aircraft.DroneEntity;
import com.aeroporto.aircraft.HelicopterEntity;
import com.aeroporto.aircraft.PlaneEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

/**
 * Sons do motor/rotor, seguindo a aeronave. Volume e tom acompanham a rotação (helicóptero/drone) ou a
 * potência (avião). A queda com a distância é feita aqui (alcance de {@link #range} blocos), porque no Minecraft um
 * volume acima de 1 só aumenta o alcance e não deixa o som mais alto.
 *
 * <p>Helicóptero: partida (parado) → rotor em loop → ao desligar, o som de desligamento entra por cima do loop
 * (que some em ~1 s) e acompanha as pás perdendo giro até parar.
 */
public class AircraftSound extends AbstractTickableSoundInstance {
    protected final AircraftEntity aircraft;
    private final Kind kind;
    protected final float range;
    /** Só no loop do helicóptero: 1 = motor ligado, cai para 0 em ~1 s ao desligar. */
    private float run;
    private boolean wasRunning;

    enum Kind { PLANE, HELICOPTER, DRONE, HELICOPTER_START, HELICOPTER_STOP }

    protected AircraftSound(AircraftEntity aircraft, SoundEvent event, Kind kind, float range) {
        super(event, SoundSource.NEUTRAL, RandomSource.create());
        this.aircraft = aircraft;
        this.kind = kind;
        this.range = range;
        this.looping = kind != Kind.HELICOPTER_START && kind != Kind.HELICOPTER_STOP;
        this.delay = 0;
        this.volume = 0.001F;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.wasRunning = aircraft.isEngineRunning();
        this.run = wasRunning ? 1F : 0F;
        follow();
    }

    /** Liga o som certo para a aeronave (e, no helicóptero parado, a partida antes do rotor). */
    public static void start(AircraftEntity aircraft) {
        var sounds = Minecraft.getInstance().getSoundManager();
        if (aircraft instanceof PlaneEntity) {
            sounds.play(new AircraftSound(aircraft, Aeroporto.PLANE_ENGINE_SOUND.get(), Kind.PLANE, 72F));
        } else if (aircraft instanceof HelicopterEntity) {
            if (aircraft.getThrottle() < 0.15F && aircraft.isEngineRunning()) {
                sounds.play(new AircraftSound(aircraft, Aeroporto.HELICOPTER_START_SOUND.get(), Kind.HELICOPTER_START, 64F));
            }
            sounds.play(new AircraftSound(aircraft, Aeroporto.HELICOPTER_ROTOR_SOUND.get(), Kind.HELICOPTER, 80F));
        } else if (aircraft instanceof DroneEntity) {
            sounds.play(new AircraftSound(aircraft, Aeroporto.DRONE_ROTOR_SOUND.get(), Kind.DRONE, 36F));
        }
    }

    private void follow() {
        x = aircraft.getX();
        y = aircraft.getY() + 1;
        z = aircraft.getZ();
    }

    @Override
    public void tick() {
        float power = aircraft.getThrottle();
        boolean running = aircraft.isEngineRunning();
        if (aircraft.isRemoved() || shouldStop(power, running)) {
            if (looping) aircraft.engineSoundStopped();
            stop();
            return;
        }
        follow();
        // Subindo o tom aumenta um pouco, descendo diminui (sensação de esforço do rotor).
        float climb = (float) Mth.clamp((aircraft.getY() - aircraft.yo) * 0.12, -0.04, 0.05);
        float gain;
        switch (kind) {
            case PLANE -> {           // marcha lenta audível; ronca mais alto e mais agudo com a potência
                gain = 0.45F + 0.55F * power;
                pitch = 0.78F + 0.42F * power;
            }
            case HELICOPTER -> {
                run += ((running ? 1F : 0F) - run) * 0.08F;
                if (wasRunning && !running && power > 0.3F) {
                    // Não dá para tocar som novo aqui dentro: o Minecraft está percorrendo a lista de sons que tocam
                    // (era o crash ao sair do helicóptero). tell() deixa para logo depois, no começo do próximo tick.
                    Minecraft mc = Minecraft.getInstance();
                    mc.tell(() -> {
                        if (!aircraft.isRemoved()) mc.getSoundManager().play(
                                new AircraftSound(aircraft, Aeroporto.HELICOPTER_STOP_SOUND.get(), Kind.HELICOPTER_STOP, 72F));
                    });
                }
                wasRunning = running;
                gain = smooth(power, 0.72F, 0.95F) * run;
                pitch = 0.86F + 0.18F * Mth.clamp(power, 0F, 1F) + climb;
            }
            case HELICOPTER_START -> {
                gain = 1F;
                pitch = 1F;
            }
            case HELICOPTER_STOP -> {  // a gravação já vai morrendo; a rotação baixando termina de apagar
                gain = Mth.clamp(power * 1.5F, 0F, 1F);
                pitch = 0.9F + 0.1F * Mth.clamp(power, 0F, 1F);
            }
            default -> {              // drone
                gain = Mth.clamp(power * 1.3F, 0F, 1F);
                pitch = 0.82F + 0.38F * Mth.clamp(power, 0F, 1F) + climb;
            }
        }
        volume = Mth.clamp(gain * falloff(), 0F, 1F);
    }

    private boolean shouldStop(float power, boolean running) {
        return switch (kind) {
            case HELICOPTER_START -> !running;                      // desligou no meio da partida
            case HELICOPTER_STOP -> running || power < 0.01F;       // religou, ou as pás pararam
            default -> !running && power < 0.01F;
        };
    }

    /** 1 colado na aeronave (ou pilotando), caindo até 0 no alcance. */
    private float falloff() {
        Entity listener = Minecraft.getInstance().getCameraEntity();
        if (listener == null) return 0F;
        if (listener.getVehicle() == aircraft) return 1F;
        double d = Math.sqrt(listener.distanceToSqr(x, y, z));
        float t = (float) Mth.clamp(1 - d / range, 0, 1);
        return t * t;
    }

    private static float smooth(float v, float from, float to) {
        float t = Mth.clamp((v - from) / (to - from), 0F, 1F);
        return t * t * (3 - 2 * t);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
