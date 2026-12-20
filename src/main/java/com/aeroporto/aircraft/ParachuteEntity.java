package com.aeroporto.aircraft;

import com.aeroporto.Aeroporto;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/**
 * Paraquedas (estilo GTA): abre quando o jogador pula do monomotor no ar. Desce devagar, W plana mais rápido para
 * frente, S freia (desce mais devagar), A/D deslizam para os lados; a direção é a da câmera. Ao tocar o chão ou a
 * água fecha e o jogador desce sem dano. Não dá para soltar no ar. Quem simula é o jogo do jogador (como as aeronaves).
 */
public class ParachuteEntity extends Entity {
    static final double FALL = -0.11, FALL_BRAKE = -0.065;
    static final double GLIDE = 0.12, GLIDE_FAST = 0.30, GLIDE_BRAKE = 0.03, STRAFE = 0.08;

    /** Jogador que acabou de pular: monta no primeiro tick (montar dentro do desmonte do avião dá conflito). */
    @Nullable
    private Player pendingRider;
    private boolean landing;
    private int idle;
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;
    private float lerpYRot;

    public ParachuteEntity(EntityType<? extends ParachuteEntity> type, Level level) {
        super(type, level);
        // A descida é calculada aqui (glide). Sem isso o servidor acha que o jogador está "voando de trapaça" com um
        // veículo flutuando e o expulsa ("kicked for floating a vehicle too long").
        setNoGravity(true);
    }

    @Override
    public boolean isNoGravity() {
        return true;                                                            // como as aeronaves (ver AircraftEntity)
    }

    /** Abre o paraquedas para o jogador que pulou, herdando parte da velocidade da aeronave. */
    public static ParachuteEntity deploy(Player player, Vec3 velocity) {
        ParachuteEntity p = new ParachuteEntity(Aeroporto.PARACHUTE.get(), player.level());
        p.moveTo(player.getX(), player.getY() - 1.0, player.getZ(), player.getYRot(), 0);
        p.setDeltaMovement(velocity.x * 0.6, Math.min(velocity.y, 0) * 0.5, velocity.z * 0.6);
        p.pendingRider = player;
        player.level().addFreshEntity(p);
        player.resetFallDistance();
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_ELYTRA,
                SoundSource.PLAYERS, 1.0F, 0.8F);
        player.displayClientMessage(Component.translatable("aeroporto.parachute.open"), true);
        return p;
    }

    public boolean isLanding() {
        return landing;
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && pendingRider != null) {
            if (pendingRider.isAlive() && !pendingRider.isPassenger()) pendingRider.startRiding(this, true);
            pendingRider = null;
        }
        if (!isVehicle()) {
            if (!level().isClientSide && ++idle > 40) discard();             // sobrou vazio (jogador saiu do jogo...)
        } else idle = 0;

        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
            glide();
        } else if (lerpSteps > 0) {
            setPos(getX() + (lerpX - getX()) / lerpSteps, getY() + (lerpY - getY()) / lerpSteps, getZ() + (lerpZ - getZ()) / lerpSteps);
            setYRot(getYRot() + Mth.wrapDegrees(lerpYRot - getYRot()) / lerpSteps);
            lerpSteps--;
        }
        if (!level().isClientSide && isVehicle() && tickCount > 2 && (isInWater() || isInLava() || groundBelow())) {
            land();
        }
        if (!level().isClientSide && tickCount > 20 * 60 * 5) land();         // segurança: nada fica pendurado para sempre
    }

    /** Bloco logo abaixo dos pés (só blocos: o avião ou outra entidade ao lado não contam como chão). */
    private boolean groundBelow() {
        for (net.minecraft.world.phys.shapes.VoxelShape s : level().getBlockCollisions(this, getBoundingBox().move(0, -0.15, 0))) {
            if (!s.isEmpty()) return true;
        }
        return false;
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return false;                                                           // não pousa em cima do avião nem de mobs
    }

    private void glide() {
        Player rider = getFirstPassenger() instanceof Player p ? p : null;
        float forward = rider != null ? rider.zza : 0, side = rider != null ? rider.xxa : 0;
        if (rider != null) setYRot(rider.getYRot());
        double target = forward > 0 ? GLIDE_FAST : forward < 0 ? GLIDE_BRAKE : GLIDE;
        double fall = forward < 0 ? FALL_BRAKE : FALL;
        Vec3 look = Vec3.directionFromRotation(0, getYRot());
        Vec3 right = new Vec3(-look.z, 0, look.x);
        Vec3 want = look.scale(target).add(right.scale(-side * STRAFE));
        Vec3 v = getDeltaMovement();
        double vy = v.y + (fall - v.y) * 0.15;                                 // freia a queda aos poucos ao abrir
        setDeltaMovement(v.x + (want.x - v.x) * 0.08, vy, v.z + (want.z - v.z) * 0.08);
        move(MoverType.SELF, getDeltaMovement());
    }

    /** Tocou o chão: fecha o paraquedas e solta o jogador sem dano de queda. */
    private void land() {
        landing = true;
        for (Entity e : getPassengers()) e.resetFallDistance();
        ejectPassengers();
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1.0F, 0.7F);
        discard();
    }

    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0;                                                               // pés do jogador nos pés do paraquedas
    }

    @Override
    public boolean shouldRiderSit() {
        return false;                                                           // pendurado em pé, não sentado
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYRot = yRot;
        lerpSteps = 5;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    /** Não dá para soltar o paraquedas no ar (só ao pousar, morrer ou sair do jogo). */
    @Mod.EventBusSubscriber(modid = Aeroporto.MODID)
    public static final class Events {
        @SubscribeEvent
        public static void dismount(EntityMountEvent event) {
            if (event.isDismounting() && event.getEntityBeingMounted() instanceof ParachuteEntity p && !p.isLanding()
                    && !p.isRemoved() && event.getEntityMounting().isAlive() && !event.getEntityMounting().isRemoved()) {
                event.setCanceled(true);
            }
        }
    }
}
