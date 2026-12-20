package com.aeroporto.aircraft;

import com.aeroporto.fuel.Avgas;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import com.aeroporto.compat.ImmersiveAircraftCompat;
import com.aeroporto.network.AeroNetwork;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

/**
 * Base das aeronaves do mod. A física roda onde a aeronave é "controlada localmente": no cliente do piloto
 * (como os barcos do vanilla; o servidor recebe a posição pelo pacote padrão de veículo) ou no servidor quando
 * não há piloto. Inclinação lateral (roll), potência e trem de pouso vão do piloto ao servidor por
 * {@link AeroNetwork.Control} e dele para os outros jogadores pelos dados sincronizados.
 */
public abstract class AircraftEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_HEALTH = SynchedEntityData.defineId(AircraftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_FUEL = SynchedEntityData.defineId(AircraftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ROLL = SynchedEntityData.defineId(AircraftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_THROTTLE = SynchedEntityData.defineId(AircraftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_GEAR = SynchedEntityData.defineId(AircraftEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_PALETTE = SynchedEntityData.defineId(AircraftEntity.class, EntityDataSerializers.INT);
    /** Velocidade (blocos/tick) vista pelo servidor: deixa o jogo do piloto retomar o voo se a aeronave sumir e voltar. */
    private static final EntityDataAccessor<Float> DATA_SPEED = SynchedEntityData.defineId(AircraftEntity.class, EntityDataSerializers.FLOAT);
    /** Acima disso num único tick não é voo, é o servidor recuperando atraso (ou teleporte). */
    private static final double MAX_STEP = 3.5;
    private static final EntityDataAccessor<Integer> DATA_HURT = SynchedEntityData.defineId(AircraftEntity.class, EntityDataSerializers.INT);

    // Estado de voo (autoridade de quem controla a aeronave)
    protected float roll, rollO;
    protected float throttle;
    protected boolean gearDown = true;

    // Visual (cliente)
    public float rotorAngle, rotorAngleO;
    private boolean engineSoundStarted;

    // Interpolação para quem só observa (igual ao barco do vanilla)
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYRot, lerpXRot;

    // Servidor: detecção de batidas e consumo
    private Vec3 lastServerPos;
    private Vec3 lastServerVel = Vec3.ZERO;
    private int crashCooldown;
    /** No tick anterior este jogo simulava a aeronave? (para retomar o estado quando passa a simular) */
    private boolean wasLocal;
    /** Golpes de desmontagem acumulados; zera se o jogador parar de bater por 3 s. */
    private static final int DISMANTLE_RESET = 60;
    private float dismantle;
    private int lastDismantleTick = -1000;
    /** Esperando o terreno à frente carregar, e a velocidade que tinha quando parou. */
    private boolean waitingTerrain;
    private Vec3 heldVelocity = Vec3.ZERO;
    private float fuelDebt;

    protected AircraftEntity(EntityType<?> type, Level level) {
        super(type, level);
        // Gravidade feita pela própria física; também evita o "kick por veículo flutuando" do servidor.
        setNoGravity(true);
        setMaxUpStep(1.0F); // sobe meio-fio, laje e bloco ao taxiar sem contar como batida
        blocksBuilding = true;
    }

    /**
     * Sempre "sem gravidade" para o vanilla: a gravidade é feita pela própria física. Em servidor com
     * allow-flight=false, veículo com gravidade parado no ar por 4 s expulsa o piloto ("Flying is not enabled").
     * O flag salvo (NoGravity) pode ser sobrescrito por /summon com NBT, /data ou outros mods, então não dá para
     * confiar só no setNoGravity do construtor.
     */
    @Override
    public boolean isNoGravity() {
        return true;
    }

    public abstract AircraftSpec spec();

    public abstract Item item();

    /** Quantas pinturas este tipo tem (precisa bater com o gerador de recursos). */
    public abstract int paletteCount();

    /** "plane", "helicopter" ou "drone": prefixo dos modelos e dos nomes das pinturas. */
    public abstract String paletteGroup();

    public int getPalette() {
        return Math.max(0, entityData.get(DATA_PALETTE));
    }

    public void setPalette(int palette) {
        entityData.set(DATA_PALETTE, Mth.clamp(palette, 0, paletteCount() - 1));
    }

    public String paletteKey() {
        return "aeroporto.palette." + paletteGroup() + "." + getPalette();
    }

    /** O item desta aeronave, guardando a pintura (ao desmontar ela volta igual). */
    /** Item da aeronave: guarda pintura, estrutura e combustível (recolher e colocar de novo não conserta nada). */
    public ItemStack toItem() {
        ItemStack stack = new ItemStack(item());
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt("Palette", getPalette());
        tag.putFloat("Health", getHealth());
        tag.putInt("Fuel", getFuel());
        return stack;
    }

    /** Aeronave colocada a partir de um item que já foi aeronave: volta no mesmo estado. */
    public void loadFromItem(@Nullable CompoundTag tag) {
        if (tag == null) return;
        if (tag.contains("Health")) setHealth(Math.max(1F, tag.getFloat("Health")));
        if (tag.contains("Fuel")) setFuel(tag.getInt("Fuel"));
    }

    /** Física de um tick: ajusta rotação, roll, throttle e setDeltaMovement. engine = há piloto e combustível. */
    protected abstract void flightTick(AircraftInput in, boolean engine);

    /** Velocidade de giro de hélices/rotores (graus por tick com potência máxima). */
    public abstract float spinSpeed();

    // ---------------------------------------------------------------- dados
    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_HEALTH, spec().maxHealth()); // spec() devolve constante estática
        entityData.define(DATA_FUEL, 0);
        entityData.define(DATA_ROLL, 0F);
        entityData.define(DATA_THROTTLE, 0F);
        entityData.define(DATA_GEAR, true);
        entityData.define(DATA_HURT, 0);
        entityData.define(DATA_SPEED, 0F);
        entityData.define(DATA_PALETTE, -1); // -1 = ainda não sorteada
    }

    public float getHealth() {
        return entityData.get(DATA_HEALTH);
    }

    public void setHealth(float health) {
        entityData.set(DATA_HEALTH, Mth.clamp(health, 0, spec().maxHealth()));
    }

    public int getFuel() {
        return entityData.get(DATA_FUEL);
    }

    public void setFuel(int fuel) {
        entityData.set(DATA_FUEL, Mth.clamp(fuel, 0, spec().maxFuel()));
    }

    public float getThrottle() {
        return isLocalPilotView() ? throttle : entityData.get(DATA_THROTTLE);
    }

    public boolean isGearDown() {
        return isLocalPilotView() ? gearDown : entityData.get(DATA_GEAR);
    }

    public float getRoll(float partialTick) {
        return Mth.lerp(partialTick, rollO, roll);
    }

    public int getHurtTicks() {
        return entityData.get(DATA_HURT);
    }

    private boolean isLocalPilotView() {
        return level().isClientSide && isControlledByLocalInstance();
    }

    /** Recebido do cliente do piloto. */
    public void applyControl(float roll, float throttle, boolean gear) {
        entityData.set(DATA_ROLL, Mth.clamp(roll, -90, 90));
        entityData.set(DATA_THROTTLE, Mth.clamp(throttle, 0, 1));
        entityData.set(DATA_GEAR, gear);
    }

    public void toggleGear() {
        gearDown = !gearDown;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setHealth(tag.contains("Health") ? tag.getFloat("Health") : spec().maxHealth());
        setFuel(tag.getInt("Fuel"));
        gearDown = !tag.contains("Gear") || tag.getBoolean("Gear");
        if (tag.contains("Palette")) setPalette(tag.getInt("Palette"));
        entityData.set(DATA_GEAR, gearDown);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Health", getHealth());
        tag.putInt("Fuel", getFuel());
        tag.putBoolean("Gear", isGearDown());
        tag.putInt("Palette", getPalette());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    // ---------------------------------------------------------------- tick
    @Override
    public void tick() {
        super.tick();
        rollO = roll;
        rotorAngleO = rotorAngle;
        int hurt = getHurtTicks();
        if (hurt > 0 && !level().isClientSide) entityData.set(DATA_HURT, hurt - 1);
        // Toda aeronave nova (item, /summon, ovo...) ganha uma pintura sorteada, como no GTA.
        if (!level().isClientSide && entityData.get(DATA_PALETTE) < 0) setPalette(random.nextInt(paletteCount()));
        tickLerp();

        boolean local = isControlledByLocalInstance();
        if (local && !wasLocal && level().isClientSide) resumeFromSynced();
        wasLocal = local;

        if (local) {
            LivingEntity pilot = getControllingPassenger();
            AircraftInput in = AircraftInput.NONE;
            if (level().isClientSide && pilot instanceof Player p && p.isLocalPlayer()) {
                AircraftInput read = DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> com.aeroporto.client.AircraftClient::readInput);
                if (read != null) in = read;
            }
            boolean creative = pilot instanceof Player p && p.getAbilities().instabuild;
            boolean engine = pilot != null && (getFuel() > 0 || creative);
            // Terreno à frente ainda não chegou (servidor atrasado gerando o mundo): a aeronave espera parada no ar em
            // vez de voar para o vazio. Entrar num chunk que o servidor não terminou faz ela sumir e o piloto desmontar.
            Vec3 intended = waitingTerrain ? heldVelocity : getDeltaMovement();
            if (!terrainReady(intended)) {
                if (!waitingTerrain) heldVelocity = getDeltaMovement();
                waitingTerrain = true;
                setDeltaMovement(Vec3.ZERO);
            } else {
                if (waitingTerrain) setDeltaMovement(heldVelocity);   // retoma com a mesma velocidade
                waitingTerrain = false;
                flightTick(in, engine);
                Vec3 before = getDeltaMovement();
                move(MoverType.SELF, before);
                afterMove(before);
            }
            if (level().isClientSide) {
                AeroNetwork.CHANNEL.sendToServer(new AeroNetwork.Control(getId(), roll, throttle, gearDown));
            } else {
                applyControl(roll, throttle, gearDown);
            }
        } else {
            // Quem não simula (servidor com piloto, ou outro jogador) segue o estado sincronizado e mantém a física
            // própria em dia: quando o piloto sai, a simulação continua dali (rotor girando, avião embalado),
            // em vez de recomeçar do zero.
            roll = entityData.get(DATA_ROLL);
            throttle = entityData.get(DATA_THROTTLE);
            gearDown = entityData.get(DATA_GEAR);
            Vec3 observed = level().isClientSide ? new Vec3(getX() - xo, getY() - yo, getZ() - zo) : lastServerVel;
            followRemoteState(observed);
        }

        if (level().isClientSide) {
            float power = getThrottle();
            rotorAngle += power * spinSpeed();
            if (!engineSoundStarted && (power > 0.02F || isEngineRunning())) {
                engineSoundStarted = true;
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.aeroporto.client.AircraftClient.startEngineSound(this));
            }
        } else {
            serverChecks();
        }
        checkInsideBlocks();
    }

    /**
     * O jogo do piloto passou a simular esta aeronave (embarcou, ou ela sumiu e voltou porque o servidor atrasou):
     * começa do estado que o servidor conhece, não do zero. Antes, ela voltava parada, sem potência e com o trem baixado.
     */
    private void resumeFromSynced() {
        roll = entityData.get(DATA_ROLL);
        throttle = entityData.get(DATA_THROTTLE);
        gearDown = entityData.get(DATA_GEAR);
        Vec3 vel = Vec3.directionFromRotation(getXRot(), getYRot()).scale(entityData.get(DATA_SPEED));
        setDeltaMovement(vel);
        followRemoteState(vel);
    }

    /** Os chunks onde a aeronave está e por onde passa no próximo ~1 s já estão carregados neste lado? */
    private boolean terrainReady(Vec3 vel) {
        for (int t : new int[]{0, 8, 20}) {
            if (!level().hasChunkAt(BlockPos.containing(getX() + vel.x * t, getY(), getZ() + vel.z * t))) return false;
        }
        return true;
    }

    /** Parada no ar esperando o terreno à frente carregar (o painel avisa o piloto). */
    public boolean isWaitingForTerrain() {
        return waitingTerrain;
    }

    /** Há bloco sólido até {@code distance} blocos abaixo da aeronave? */
    public boolean nearGround(double distance) {
        return !level().noCollision(this, getBoundingBox().expandTowards(0, -distance, 0)); // estica até o chão
    }

    /** Copia para a física local o que veio de quem está simulando (ver tick). */
    protected void followRemoteState(Vec3 observedVelocity) {}

    /** Depois de mover (quem controla): trata colisões que param a aeronave. */
    protected void afterMove(Vec3 attempted) {}

    /** Um tick de física com comandos dados (como se houvesse piloto). Usado pelos testes automáticos. */
    public void simulateTick(AircraftInput in, boolean engine) {
        flightTick(in, engine);
        Vec3 before = getDeltaMovement();
        move(MoverType.SELF, before);
        afterMove(before);
    }

    /** Motor ligado: há piloto e combustível (ou piloto no criativo). Vale no cliente também, para o som. */
    public boolean isEngineRunning() {
        return getControllingPassenger() instanceof Player p && (getFuel() > 0 || p.isCreative());
    }

    public void engineSoundStopped() {
        engineSoundStarted = false;
    }

    private void serverChecks() {
        Vec3 pos = position();
        Vec3 vel = lastServerPos == null ? Vec3.ZERO : pos.subtract(lastServerPos);
        lastServerPos = pos;
        // Servidor atrasado ("Can't keep up!") processa de uma vez todos os movimentos que o piloto mandou: a aeronave
        // "pula" dezenas de blocos num tick. Isso não é batida (antes virava dano enorme e destruía a aeronave).
        boolean jumped = vel.lengthSqr() > MAX_STEP * MAX_STEP;
        if (jumped) {
            vel = Vec3.ZERO;
            crashCooldown = Math.max(crashCooldown, 20);
        } else {
            entityData.set(DATA_SPEED, (float) vel.length());
        }
        if (crashCooldown > 0) crashCooldown--;
        else {
            double horizontal = lastServerVel.horizontalDistance();
            if (horizontalCollision && horizontal > 0.55) {
                crash((float) (horizontal * 28));
            } else if (verticalCollision && onGround() && lastServerVel.y < -0.55) {
                crash((float) (-lastServerVel.y * 30));
            } else {
                extraCrashChecks(lastServerVel);
            }
        }
        lastServerVel = vel;

        // Consumo de combustível (servidor manda no tanque).
        LivingEntity pilot = getControllingPassenger();
        if (pilot != null && !(pilot instanceof Player p && p.getAbilities().instabuild) && getFuel() > 0) {
            fuelDebt += fuelUse() * spec().fuelPerTick();
            if (fuelDebt >= 1) {
                int whole = (int) fuelDebt;
                fuelDebt -= whole;
                setFuel(getFuel() - whole);
            }
        }
    }

    /** Quanto do consumo máximo está sendo usado agora (0–1). */
    protected float fuelUse() {
        return entityData.get(DATA_THROTTLE);
    }

    protected void extraCrashChecks(Vec3 lastVel) {}

    public void crash(float damage) {
        crashCooldown = 20;
        lastDamage = "batida";
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.8F, 0.6F);
        damageAircraft(damage);
    }

    // ---------------------------------------------------------------- interpolação (observadores)
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYRot = yRot;
        lerpXRot = xRot;
        lerpSteps = 6;
    }

    private void tickLerp() {
        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
        }
        if (lerpSteps > 0) {
            double x = getX() + (lerpX - getX()) / lerpSteps;
            double y = getY() + (lerpY - getY()) / lerpSteps;
            double z = getZ() + (lerpZ - getZ()) / lerpSteps;
            setYRot(getYRot() + (float) Mth.wrapDegrees(lerpYRot - getYRot()) / lerpSteps);
            setXRot(getXRot() + (float) (lerpXRot - getXRot()) / lerpSteps);
            lerpSteps--;
            setPos(x, y, z);
            setRot(getYRot(), getXRot());
        }
    }

    // ---------------------------------------------------------------- passageiros
    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < spec().seats().size();
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        if (!hasPassenger(passenger)) return;
        int index = getPassengers().indexOf(passenger);
        Vec3 seat = spec().seats().get(Math.min(index, spec().seats().size() - 1));
        Vec3 offset = seatOffset(seat);
        // Assento sentado = altura do quadril (fica ~0,75 bloco acima dos pés do jogador); em pé = altura dos pés.
        double y = getY() + offset.y - (spec().ridersSit() ? 0.75 : 0);
        move.accept(passenger, getX() + offset.x, y, getZ() + offset.z);
        // O olhar do passageiro acompanha as curvas da aeronave.
        float delta = Mth.wrapDegrees(getYRot() - yRotO);
        passenger.setYRot(passenger.getYRot() + delta);
        passenger.setYHeadRot(passenger.getYHeadRot() + delta);
        // O corpo fica de frente com a aeronave (não gira com o andar/olhar do jogador, como fazia quando o drone levava o jogador em pé);
        // só acompanha a cabeça quando ela vira mais de 60° para o lado, como uma pessoa faria.
        if (passenger instanceof LivingEntity living) {
            float look = Mth.wrapDegrees(living.getYHeadRot() - getYRot());
            float body = getYRot() + look - Mth.clamp(look, -60F, 60F);
            living.setYBodyRot(body);
            living.yBodyRotO = body - Mth.wrapDegrees(getYRot() - yRotO);
        }
    }

    /** Converte um assento (px do modelo) para deslocamento no mundo, girando com o nariz (pitch e yaw). */
    public Vec3 seatOffset(Vec3 seat) {
        float s = spec().scale() / 16F;
        Vec3 local = new Vec3((seat.x - 8) * s, seat.y * s - spec().pivotY(), (seat.z - 8) * s);
        Vec3 rotated = local.xRot(-getXRot() * Mth.DEG_TO_RAD).yRot(-getYRot() * Mth.DEG_TO_RAD);
        return rotated.add(0, spec().pivotY(), 0);
    }

    /** Asas e rotores passam da caixa de colisão: não sumir da tela antes da hora. */
    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4.5, 1.5, 4.5);
    }

    @Override
    public boolean shouldRiderSit() {
        return spec().ridersSit();
    }

    @Override
    public double getPassengersRidingOffset() {
        return spec().pivotY();
    }

    // ---------------------------------------------------------------- interação e dano
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.IRON_INGOT) && getHealth() < spec().maxHealth()) {
            if (!level().isClientSide) {
                setHealth(getHealth() + spec().maxHealth() / 4F);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.6F, 1.4F);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        int fuel = Avgas.aircraftFuel(stack);
        if (fuel == 0 && ImmersiveAircraftCompat.fuelTime(stack) > 0) {
            // Carvão, lava etc. não servem: só AVGAS (feito no Destilador).
            if (level().isClientSide) player.displayClientMessage(Component.translatable("aeroporto.aircraft.needs_avgas"), true);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (fuel > 0 && getFuel() + fuel <= spec().maxFuel()) {
            if (!level().isClientSide) {
                int count = player.isSecondaryUseActive() ? stack.getCount() : 1;
                int added = 0;
                while (added < count && getFuel() + fuel <= spec().maxFuel()) {
                    setFuel(getFuel() + fuel);
                    added++;
                }
                if (!player.getAbilities().instabuild) {
                    ItemStack remainder = stack.getCraftingRemainingItem();
                    stack.shrink(added);
                    if (!remainder.isEmpty()) {
                        if (stack.isEmpty()) player.setItemInHand(hand, remainder);
                        else if (!player.getInventory().add(remainder)) player.drop(remainder, false);
                    }
                }
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 0.6F, 0.8F);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!level().isClientSide) return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
        return InteractionResult.SUCCESS;
    }

    /** Bomba de combustível: aceita um item se couber no tanque. */
    public boolean acceptFuelItem(Container pump, int slot) {
        ItemStack stack = pump.getItem(slot);
        int fuel = Avgas.aircraftFuel(stack);
        if (fuel <= 0 || getFuel() + fuel > spec().maxFuel()) return false;
        ItemStack remainder = stack.getCraftingRemainingItem();
        // O galão vazio volta para a bomba: no próprio slot (se era o último) ou em outro com espaço.
        int dest = -1;
        if (!remainder.isEmpty() && stack.getCount() > 1) {
            for (int i = 0; i < pump.getContainerSize() && dest < 0; i++) {
                ItemStack other = pump.getItem(i);
                if (i != slot && (other.isEmpty() || (ItemStack.isSameItemSameTags(other, remainder)
                        && other.getCount() < other.getMaxStackSize()))) dest = i;
            }
            if (dest < 0) return false;
        }
        setFuel(getFuel() + fuel);
        stack.shrink(1);
        if (!remainder.isEmpty()) {
            if (dest < 0) pump.setItem(slot, remainder);
            else if (pump.getItem(dest).isEmpty()) pump.setItem(dest, remainder);
            else pump.getItem(dest).grow(1);
        }
        pump.setChanged();
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        if (level().isClientSide || isRemoved()) return true;
        Entity attacker = source.getEntity();
        if (attacker != null && hasPassenger(attacker)) return false;
        if (attacker instanceof Player p && p.getAbilities().instabuild) {
            logRemoval("removida no criativo por " + p.getName().getString());
            ejectPassengers();
            discard();
            return true;
        }
        // Golpe corpo a corpo de jogador desmonta (como barco/carrinho) sem gastar a estrutura: o item sai com o
        // dano e o combustível que ela tinha. Tiros, explosões e mobs causam dano de verdade.
        if (attacker instanceof Player && source.getDirectEntity() == attacker) {
            if (tickCount - lastDismantleTick > DISMANTLE_RESET) dismantle = 0;
            lastDismantleTick = tickCount;
            dismantle += Math.max(amount, 1F) * 3F + 5F;
            entityData.set(DATA_HURT, 10);
            if (dismantle >= spec().maxHealth()) destroy(true);
            return true;
        }
        // Estacionada (ninguém dentro): só jogador causa dano. Zumbis, hordas, mobs, fogo, lava e explosões que não
        // vieram de um jogador não destroem mais as aeronaves deixadas na base.
        if (getPassengers().isEmpty() && !(attacker instanceof Player)) return false;
        lastDamage = source.getMsgId() + (attacker != null ? " de " + attacker.getName().getString() : "");
        damageAircraft(amount);
        return true;
    }

    /** Última causa de dano, para o log se ela for destruída. */
    protected String lastDamage = "batida";

    protected void damageAircraft(float amount) {
        // Sem ninguém dentro ela pode ficar avariada, mas nunca é destruída (estrutura para em 1; dá para consertar).
        if (getPassengers().isEmpty()) amount = Math.min(amount, getHealth() - 1);
        if (amount <= 0) return;
        entityData.set(DATA_HURT, 10);
        setHealth(getHealth() - amount);
        if (getHealth() <= 0) destroy(false);
    }

    /** Toda aeronave que sai do mundo fica registrada no log do jogo: onde, qual e por quê. */
    private void logRemoval(String why) {
        com.aeroporto.Aeroporto.LOG.info("[Aeroporto] {} {} em {} {} {} ({}): {}", getType().getDescriptionId(), getUUID(),
                (int) getX(), (int) getY(), (int) getZ(), level().dimension().location(), why);
    }

    /** Desmontada por um jogador: vira item. Destruída numa batida: explode em sucata. */
    protected void destroy(boolean byPlayer) {
        if (!(level() instanceof ServerLevel server)) return;
        logRemoval(byPlayer ? "desmontada por jogador (virou item)" : "destruída (" + lastDamage + ")");
        ejectPassengers();
        if (byPlayer) {
            spawnAtLocation(toItem());
        } else {
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 30, 1, 0.6, 1, 0.05);
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 1.5F, 0.9F);
            spawnAtLocation(new ItemStack(Items.IRON_INGOT, 4 + random.nextInt(4)));
        }
        discard();
    }

    @Override
    public ItemStack getPickResult() {
        return toItem();
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return (other.canBeCollidedWith() || other.isPushable()) && !isPassengerOfSameVehicle(other);
    }

    /** Velocidade em km/h (1 bloco = 1 m, 20 ticks por segundo). */
    public double speedKmh() {
        return observedVelocity().length() * 20 * 3.6;
    }

    /** Velocidade real (blocos/tick): a simulada para quem pilota, a observada pela posição para os demais. */
    public Vec3 observedVelocity() {
        return isControlledByLocalInstance() ? getDeltaMovement() : new Vec3(getX() - xo, getY() - yo, getZ() - zo);
    }

    /** Ângulo de ataque aproximado (graus): quanto o nariz aponta acima da trajetória real. */
    public float angleOfAttack() {
        Vec3 v = observedVelocity();
        if (v.lengthSqr() < 1.0E-4) return 0F;
        float path = (float) (Mth.atan2(v.y, v.horizontalDistance()) * Mth.RAD_TO_DEG);   // + = subindo
        return -getXRot() - path;                                                         // xRot < 0 = nariz para cima
    }
}
