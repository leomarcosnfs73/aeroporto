package com.aeroporto.client;

import com.aeroporto.Aeroporto;
import com.aeroporto.aircraft.PlaneEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * Alarme de estol da cabine (som de Airbus, em loop): só quem está dentro do avião ouve, sem posição no mundo.
 * Toca enquanto o avião estiver em estol e para meio segundo depois que ele sai.
 */
final class StallWarningSound extends AbstractTickableSoundInstance {
    private static StallWarningSound current;
    private final PlaneEntity plane;
    private int clearTicks;

    private StallWarningSound(PlaneEntity plane) {
        super(Aeroporto.STALL_WARNING_SOUND.get(), SoundSource.NEUTRAL, RandomSource.create());
        this.plane = plane;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.75F;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.x = this.y = this.z = 0;
    }

    /** Chamado a cada tick do cliente. */
    static void tick(Minecraft mc) {
        if (mc.player == null || !(mc.player.getVehicle() instanceof PlaneEntity plane)) return;
        if (plane.isStalling() && (current == null || current.isStopped() || current.plane != plane)) {
            current = new StallWarningSound(plane);
            mc.getSoundManager().play(current);
        }
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        boolean aboard = mc.player != null && mc.player.getVehicle() == plane && !plane.isRemoved();
        clearTicks = plane.isStalling() ? 0 : clearTicks + 1;
        if (!aboard || clearTicks > 10) stop();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
