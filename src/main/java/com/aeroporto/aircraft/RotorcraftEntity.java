package com.aeroporto.aircraft;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Base de helicóptero e drone (controles do helicóptero do GTA V): W/S sobem/descem, A/D giram no eixo,
 * Numpad 8/5 inclinam para frente/trás (anda/freia), Numpad 4/6 inclinam para os lados. Sem W/S ele fica pairando;
 * soltando as inclinações ele volta a nivelar.
 */
public abstract class RotorcraftEntity extends AircraftEntity {
    /** Potência do rotor (0–1), sobe aos poucos ao ligar. */
    protected float power;

    protected RotorcraftEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    protected abstract float maxTilt();

    protected abstract double tiltAccel();

    protected abstract double climbAccel();

    protected abstract double maxClimb();

    protected abstract double drag();

    protected abstract float yawRate();

    protected abstract float spinUp();

    /** Quanto da rotação o rotor perde por tick com o motor desligado. */
    protected abstract float spinDown();

    @Override
    protected void followRemoteState(Vec3 observedVelocity) {
        power = throttle;
    }

    @Override
    protected void flightTick(AircraftInput in, boolean engine) {
        boolean ground = onGround();
        // Liga subindo a rotação aos poucos; desligado, o rotor perde giro devagar (como num helicóptero de verdade).
        power += ((engine ? 1F : 0F) - power) * (engine ? spinUp() : spinDown());
        if (power < 0.001F) power = 0;
        boolean flying = power > 0.85F;

        float tilt = maxTilt();
        float pitchTarget = ground ? 0 : in.pitch() * tilt * (in.pitch() < 0 ? 0.8F : 1F);
        float rollTarget = ground ? 0 : in.roll() * tilt * 0.8F;
        setXRot(getXRot() + (pitchTarget - getXRot()) * 0.12F);
        roll += (rollTarget - roll) * 0.12F;
        setYRot(getYRot() + in.yaw() * yawRate() * power);

        Vec3 v = getDeltaMovement();
        double vy = v.y;
        if (flying) {
            if (in.forward()) vy += climbAccel();
            else if (in.back()) vy -= climbAccel();
            else vy *= 0.82;                                           // paira
            vy = Mth.clamp(vy, -maxClimb() * 1.2, maxClimb());
        } else {
            vy -= 0.05 * (1 - power);                                  // sem rotor, cai
            vy = Math.max(vy, -1.5);
        }

        Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
        Vec3 right = fwd.yRot(-Mth.HALF_PI);
        double accel = tiltAccel() * power;
        double hx = v.x, hz = v.z;
        if (!ground) {
            Vec3 push = fwd.scale(Mth.sin(getXRot() * Mth.DEG_TO_RAD) * accel)
                    .add(right.scale(Mth.sin(roll * Mth.DEG_TO_RAD) * accel));
            hx += push.x;
            hz += push.z;
            hx *= drag();
            hz *= drag();
        } else {
            hx *= 0.6;
            hz *= 0.6;
            if (vy < 0) vy = 0;
        }
        setDeltaMovement(hx, vy, hz);

        // Nos helicópteros "throttle" é a rotação do rotor: é ela que gira as pás e comanda o som
        // (antes caía para 70% ao descer com S e o som sumia no pouso).
        throttle = power < 0.01F ? 0F : power;
    }

    @Override
    protected void afterMove(Vec3 attempted) {
        if (verticalCollision && attempted.y < 0) setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
    }

    @Override
    protected float fuelUse() {
        return Math.max(0.35F, super.fuelUse());
    }
}
