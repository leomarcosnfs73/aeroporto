package com.aeroporto.aircraft;

import com.aeroporto.Aeroporto;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Avião monomotor. Física de arcade: W/S mexem na potência; a sustentação cresce com a velocidade
 * (abaixo de STALL ele cai); Numpad 5/8 levantam/abaixam o nariz; Numpad 4/6 inclinam e a inclinação faz a curva;
 * A/D são o leme (no chão, viram a roda do nariz). Sem comando, as asas voltam a nivelar sozinhas.
 */
public class PlaneEntity extends AircraftEntity {
    public static final AircraftSpec SPEC = new AircraftSpec(60F, 36000, 1.0F, 2.5F, 8F,
            List.of(new Vec3(8, 3.5, 15.5), new Vec3(8, 3.5, 11)), true);

    static final double MAX_SPEED = 1.7;    // blocos/tick com potência máxima (~122 km/h)
    static final double TAKEOFF = 0.85;     // sustentação total
    static final double STALL = 0.5;        // abaixo disso não sustenta

    private double speed;
    private double fallSpeed;

    public PlaneEntity(EntityType<? extends PlaneEntity> type, Level level) {
        super(type, level);
    }

    /** Pinturas (nomes em aeroporto.palette.plane.N). */
    public static final int PALETTES = 8;

    @Override public int paletteCount() { return PALETTES; }
    @Override public String paletteGroup() { return "plane"; }

    @Override
    public AircraftSpec spec() {
        return SPEC;
    }

    @Override
    public Item item() {
        return Aeroporto.PLANE_ITEM.get();
    }

    @Override
    public float spinSpeed() {
        return 75F;
    }

    public double lift() {
        return Mth.clamp((speed - STALL) / (TAKEOFF - STALL), 0, 1);
    }

    /**
     * Perto de perder sustentação: liga o aviso ESTOL do painel e o alarme. Usa a velocidade real (vale para o piloto
     * e para o passageiro, cujo jogo não simula o avião).
     * <ul>
     *   <li>Em voo: abaixo de ~47 km/h, um pouco antes do nariz começar a cair (~48 km/h).</li>
     *   <li>Pousando (trem baixado, até 4 blocos do chão): só abaixo de ~40 km/h, caindo de verdade. A aproximação
     *       normal (~50–65 km/h) e o arredondamento não disparam.</li>
     * </ul>
     */
    public boolean isStalling() {
        if (speedKmh() <= 5) return false;
        // onGround() pisca ao taxiar (a física zera a vertical no chão); por isso olha se há chão logo abaixo.
        if (onGround() || nearGround(0.4)) return false;
        double sustain = (speedKmh() / 72.0 - STALL) / (TAKEOFF - STALL);   // km/h -> blocos/tick -> 0..1
        boolean landing = isGearDown() && nearGround(4.0);
        return sustain < (landing ? 0.15 : 0.45);
    }

    @Override
    protected void flightTick(AircraftInput in, boolean engine) {
        boolean ground = onGround();
        float lift = (float) lift();

        // Potência
        if (engine) {
            if (in.forward()) throttle = Math.min(1F, throttle + 0.015F);
            if (in.back()) throttle = Math.max(0F, throttle - 0.02F);
        } else {
            throttle = Math.max(0F, throttle - 0.01F);
        }
        double max = MAX_SPEED * (gearDown ? 1.0 : 1.15);
        double target = throttle * max;
        speed += (target - speed) * (speed < target ? 0.02 : 0.006);
        speed += Math.sin(getXRot() * Mth.DEG_TO_RAD) * 0.012;     // mergulho acelera, subida freia
        if (ground) {
            speed *= 0.994;
            if (in.back() && throttle <= 0.01F) speed *= 0.92;     // freio
            if (!engine) speed *= 0.85;                            // sem piloto: freio de estacionamento
        }
        speed = Mth.clamp(speed, 0, max * 1.4);

        // Rolagem (Numpad 4/6) com nivelamento automático
        float rollIn = ground ? 0 : in.roll();
        if (rollIn != 0) roll = Mth.clamp(roll + rollIn * 3F, -65F, 65F);
        else roll *= 0.9F;

        // Arfagem (Numpad 5 sobe o nariz, 8 abaixa)
        float pitch = getXRot();
        float pitchIn = in.pitch();
        if (ground) {
            if (pitchIn < 0 && lift > 0.6F) pitch = Math.max(pitch - 1.2F, -15F);
            else pitch += -pitch * 0.2F;
            pitch = Math.min(pitch, 0F);
        } else {
            pitch += pitchIn * 1.6F * (0.4F + 0.6F * lift);
            if (lift < 0.5F) pitch += (0.5F - lift) * 1.6F * (float) Math.min(1.0, speed / 0.3); // estol: o nariz cai
            pitch = Mth.clamp(pitch, -35F, 40F);
        }
        setXRot(pitch);

        // Guinada (A/D) + curva pela inclinação
        float yaw = getYRot();
        if (ground) yaw += in.yaw() * (float) Math.min(3.0, speed * 4.0);
        else yaw += in.yaw() * 1.0F * lift + Mth.sin(roll * Mth.DEG_TO_RAD) * 2.4F * lift;
        setYRot(yaw);

        // Velocidade
        if (ground) fallSpeed = 0;
        else {
            fallSpeed += 0.05 * (1 - lift);
            fallSpeed *= lift >= 1 ? 0.8 : 0.97;
        }
        Vec3 v = Vec3.directionFromRotation(pitch, yaw).scale(speed).add(0, -fallSpeed, 0);
        if (ground && v.y < 0) v = new Vec3(v.x, -0.04, v.z);
        setDeltaMovement(v);
    }

    @Override
    protected void followRemoteState(Vec3 observedVelocity) {
        speed = observedVelocity.length();
        fallSpeed = 0;
    }

    @Override
    protected void afterMove(Vec3 attempted) {
        if (verticalCollision && attempted.y < 0) fallSpeed = 0;
        if (horizontalCollision) speed *= 0.3;
    }

    @Override
    protected void extraCrashChecks(Vec3 lastVel) {
        // Pousar de barriga (trem recolhido) arrasta e danifica.
        if (!isGearDown() && onGround() && lastVel.horizontalDistance() > 0.25) crash(4F);
    }
}
