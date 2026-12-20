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
    /** Ângulo de ataque em que a asa perde sustentação (estol) e em que o aviso começa a soar. */
    /** Ré no chão (S com potência zero, depois de parar): no máximo ~7 km/h. */
    static final double REVERSE_MAX = 0.1;
    static final float CRITICAL_AOA = 18F;
    static final float WARNING_AOA = 10F;   // ~1 s antes do estol numa subida forçada
    /** Perto do chão com o trem baixado (aproximação/arredondamento): só estola se ficar devagar demais. */
    static final double LANDING_HEIGHT = 10.0;

    private double speed;
    private double fallSpeed;
    /** Asa em estol (física local de quem pilota). Sai baixando o nariz e ganhando velocidade. */
    private boolean stalled;
    /** Ticks depois de sair do estol em que só a velocidade (não o ângulo) faz estolar de novo. */
    private int stallGrace;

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
     * Aviso de estol (ESTOL no painel + alarme). Como num avião de verdade, olha o ângulo de ataque: nariz alto demais
     * para a trajetória (subida íngreme perdendo velocidade, puxar o nariz devagar demais) acende o aviso antes da asa
     * estolar. Também acende se a velocidade ficar baixa demais. Usa a velocidade real (vale para o piloto e para o
     * passageiro, cujo jogo não simula o avião).
     * <p>Pousando (trem baixado, perto do chão) só acende se ficar devagar demais (~40 km/h): a aproximação e o
     * arredondamento normais não disparam.
     */
    public boolean isStalling() {
        if (speedKmh() <= 5) return false;
        // onGround() pisca ao taxiar (a física zera a vertical no chão); por isso olha se há chão logo abaixo.
        if (onGround() || nearGround(0.4)) return false;
        double sustain = (speedKmh() / 72.0 - STALL) / (TAKEOFF - STALL);   // km/h -> blocos/tick -> 0..1
        if (isLandingConfig()) return sustain < 0.15;
        return stalled || angleOfAttack() > WARNING_AOA || sustain < 0.85;   // 0,85 = ~57 km/h
    }

    private boolean isLandingConfig() {
        return isGearDown() && nearGround(LANDING_HEIGHT);
    }

    /** Asa em estol agora (só faz sentido para quem simula o voo). */
    /**
     * Velocímetro com faixas como num Cessna 172: verde até 150 km/h, amarelo (cautela) até a VNE de 180 km/h e
     * vermelho acima ("never exceed"). Em voo reto o avião chega a ~141 km/h; passar disso só mergulhando.
     */
    public static final double CAUTION_KMH = 150, VNE_KMH = 180, VNE_CLEAR_KMH = 175;
    private boolean overspeedLatch;

    /** 0 = normal, 1 = faixa amarela, 2 = acima da VNE. */
    public static int speedBand(double kmh) {
        return kmh > VNE_KMH ? 2 : kmh > CAUTION_KMH ? 1 : 0;
    }

    /** Acima da VNE: liga em 180 km/h e só desliga abaixo de 175 (sem o alarme ficar piscando no limite). */
    public boolean isOverspeed() {
        double kmh = speedKmh();
        overspeedLatch = overspeedLatch ? kmh > VNE_CLEAR_KMH : kmh > VNE_KMH;
        return overspeedLatch;
    }

    public boolean isWingStalled() {
        return stalled;
    }

    @Override
    protected void flightTick(AircraftInput in, boolean engine) {
        boolean ground = onGround();
        float lift = (float) lift();

        // Estol: ângulo de ataque além do crítico (ou devagar demais) e a asa deixa de sustentar.
        // Saída: nariz abaixo do horizonte e velocidade de volta, ou seja, baixar o nariz e dar potência.
        float aoa = angleOfAttack();
        if (stallGrace > 0) stallGrace--;
        if (ground) {
            stalled = false;
        } else if (!stalled) {
            boolean landing = isLandingConfig();
            boolean tooSlow = lift < (landing ? 0.15F : 0.4F);
            boolean tooSteep = !landing && stallGrace == 0 && aoa > CRITICAL_AOA;
            stalled = tooSlow || tooSteep;
        } else if (getXRot() > 5F && lift > 0.7F) {
            stalled = false;
            stallGrace = 40;
        }
        float wing = stalled ? lift * 0.35F : lift;   // sustentação que a asa entrega agora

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
        // Mergulho acelera; subida freia bem mais: subir íngreme (ou com pouca potência) vai gastando a velocidade
        // até estolar. Com potência máxima o avião sustenta uns 22° de subida.
        speed += Math.sin(getXRot() * Mth.DEG_TO_RAD) * (getXRot() < 0 ? 0.04 : 0.012);
        if (ground) {
            speed *= 0.994;
            boolean holdBack = in.back() && throttle <= 0.01F;
            if (holdBack && speed > 0.02) speed *= 0.92;                       // freio
            else if (holdBack && engine && gearDown) {
                speed = Math.max(-REVERSE_MAX, Math.min(speed, 0) - 0.004);    // parado: S engata a ré
            } else if (speed < 0) {
                speed *= 0.85;                                                 // soltou o S: para a ré
                if (speed > -0.005) speed = 0;
            }
            if (!engine) speed *= 0.85;                                        // sem piloto: freio de estacionamento
        }
        // onGround() pisca ao taxiar; "nas rodas" olha o chão logo abaixo para a ré não zerar a cada tick.
        boolean onWheels = ground || nearGround(0.4);
        if (!ground && onWheels && speed < 0) speed = Math.max(speed, -REVERSE_MAX);
        speed = Mth.clamp(speed, onWheels ? -REVERSE_MAX : 0, max * 1.4);

        // Rolagem (Numpad 4/6) com nivelamento automático
        float rollIn = ground ? 0 : in.roll();
        if (rollIn != 0) roll = Mth.clamp(roll + rollIn * 3F * (stalled ? 0.4F : 1F), -65F, 65F);
        else if (stalled && Math.abs(roll) > 2F) roll = Mth.clamp(roll + Math.signum(roll) * 0.6F, -65F, 65F); // asa cai
        else roll *= 0.9F;

        // Arfagem (Numpad 5 sobe o nariz, 8 abaixa)
        float pitch = getXRot();
        float pitchIn = in.pitch();
        if (ground) {
            if (pitchIn < 0 && lift > 0.6F) pitch = Math.max(pitch - 1.2F, -15F);
            else pitch += -pitch * 0.2F;
            pitch = Math.min(pitch, 0F);
        } else {
            if (stalled && pitchIn < 0) pitchIn = 0;                    // em estol o profundor não levanta o nariz
            pitch += pitchIn * 1.6F * (0.4F + 0.6F * wing);
            if (stalled) pitch += 2.2F * (float) Math.min(1.0, speed / 0.3);                 // estol: o nariz cai
            pitch = Mth.clamp(pitch, -35F, 40F);
        }
        setXRot(pitch);

        // Guinada (A/D) + curva pela inclinação
        float yaw = getYRot();
        if (ground) yaw += in.yaw() * (float) Math.min(3.0, speed * 4.0);
        else yaw += in.yaw() * 1.0F * wing + Mth.sin(roll * Mth.DEG_TO_RAD) * 2.4F * wing;
        setYRot(yaw);

        // Velocidade
        if (ground) fallSpeed = 0;
        else {
            fallSpeed += 0.05 * (1 - wing);
            fallSpeed *= wing >= 1 ? 0.8 : 0.97;
        }
        Vec3 v = Vec3.directionFromRotation(pitch, yaw).scale(speed).add(0, -fallSpeed, 0);
        if (ground && v.y < 0) v = new Vec3(v.x, -0.04, v.z);
        setDeltaMovement(v);
    }

    @Override
    protected void followRemoteState(Vec3 observedVelocity) {
        speed = observedVelocity.length();
        // Andando de ré no chão: a velocidade aponta para trás do nariz.
        Vec3 nose = Vec3.directionFromRotation(0, getYRot());
        if (observedVelocity.x * nose.x + observedVelocity.z * nose.z < 0) speed = -Math.min(speed, REVERSE_MAX);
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

    // ---------------------------------------------------------------- paraquedas e avião abandonado (estilo GTA)
    /** Altura mínima do chão para o paraquedas abrir ao pular. */
    public static final double EJECT_HEIGHT = 5.0;
    /** Largado no ar sem ninguém: explode ao bater em qualquer coisa. */
    private boolean abandoned;
    /** Segundos de "carência" depois do salto: antes disso o avião não explode (estava explodindo junto com o pulo). */
    public static final int EXPLODE_DELAY_TICKS = 60;
    private int abandonedTicks;

    public boolean isAbandoned() {
        return abandoned;
    }

    @Override
    protected void removePassenger(net.minecraft.world.entity.Entity passenger) {
        Vec3 vel = level().isClientSide ? getDeltaMovement() : position().subtract(xo, yo, zo);
        super.removePassenger(passenger);
        if (level().isClientSide || isRemoved() || !(passenger instanceof net.minecraft.world.entity.player.Player player)) return;
        if (!player.isAlive() || player.isRemoved() || player.isSpectator()) return;      // morreu ou saiu do jogo
        if (onGround() || blocksBelow(EJECT_HEIGHT)) return;                              // perto do chão: só desce
        ParachuteEntity.deploy(player, vel);
        if (getPassengers().stream().noneMatch(e -> e instanceof net.minecraft.world.entity.player.Player)) {
            abandoned = true;
            abandonedTicks = 0;
        }
    }

    /** Há bloco até {@code distance} abaixo? (Só blocos: o jogador que acabou de sair não conta como chão.) */
    private boolean blocksBelow(double distance) {
        for (net.minecraft.world.phys.shapes.VoxelShape s : level().getBlockCollisions(this, getBoundingBox().expandTowards(0, -distance, 0))) {
            if (!s.isEmpty()) return true;
        }
        return false;
    }

    @Override
    protected void addPassenger(net.minecraft.world.entity.Entity passenger) {
        super.addPassenger(passenger);
        if (passenger instanceof net.minecraft.world.entity.player.Player) abandoned = false;   // alguém assumiu
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !abandoned || isRemoved()) return;
        if (++abandonedTicks < EXPLODE_DELAY_TICKS) return;                              // 3 s depois do pulo
        // Depois disso explode ao bater; se já bateu (parado no chão ou na água), explode na hora.
        if (onGround() || horizontalCollision || verticalCollision || isInWater() || isInLava()) {
            lastDamage = "abandonada no ar, explodiu ao bater";
            double x = getX(), y = getY() + 1, z = getZ();
            destroy(false);
            // Explosão de verdade (fere quem estiver perto), mas sem quebrar blocos: não destrói a base.
            level().explode(null, x, y, z, 3.0F, true, net.minecraft.world.level.Level.ExplosionInteraction.NONE);
        }
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        abandoned = tag.getBoolean("Abandoned");
        abandonedTicks = tag.getInt("AbandonedTicks");
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Abandoned", abandoned);
        tag.putInt("AbandonedTicks", abandonedTicks);
    }
}
