package com.aeroporto.client;

import com.aeroporto.Aeroporto;
import com.aeroporto.aircraft.PlaneEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Alarmes da cabine (em loop): só quem está dentro do avião ouve, sem posição no mundo. Cada um toca enquanto a
 * condição dura e para meio segundo depois que ela some.
 * <ul>
 *   <li>Estol: som de Airbus.</li>
 *   <li>Overspeed (acima da VNE): o "clacker" do 737.</li>
 * </ul>
 */
final class CockpitAlarmSound extends AbstractTickableSoundInstance {
    private enum Alarm {
        STALL(Aeroporto.STALL_WARNING_SOUND::get, PlaneEntity::isStalling, 0.75F),
        OVERSPEED(Aeroporto.OVERSPEED_WARNING_SOUND::get, PlaneEntity::isOverspeed, 0.7F);

        final Supplier<SoundEvent> sound;
        final Predicate<PlaneEntity> active;
        final float volume;
        CockpitAlarmSound current;

        Alarm(Supplier<SoundEvent> sound, Predicate<PlaneEntity> active, float volume) {
            this.sound = sound;
            this.active = active;
            this.volume = volume;
        }
    }

    private final Alarm alarm;
    private final PlaneEntity plane;
    private int clearTicks;

    private CockpitAlarmSound(Alarm alarm, PlaneEntity plane) {
        super(alarm.sound.get(), SoundSource.NEUTRAL, RandomSource.create());
        this.alarm = alarm;
        this.plane = plane;
        this.looping = true;
        this.delay = 0;
        this.volume = alarm.volume;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.x = this.y = this.z = 0;
    }

    /** Chamado a cada tick do cliente. */
    static void tick(Minecraft mc) {
        if (mc.player == null || !(mc.player.getVehicle() instanceof PlaneEntity plane)) return;
        for (Alarm alarm : Alarm.values()) {
            CockpitAlarmSound cur = alarm.current;
            if (alarm.active.test(plane) && (cur == null || cur.isStopped() || cur.plane != plane)) {
                alarm.current = new CockpitAlarmSound(alarm, plane);
                mc.getSoundManager().play(alarm.current);
            }
        }
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        boolean aboard = mc.player != null && mc.player.getVehicle() == plane && !plane.isRemoved();
        clearTicks = alarm.active.test(plane) ? 0 : clearTicks + 1;
        if (!aboard || clearTicks > 10) stop();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
