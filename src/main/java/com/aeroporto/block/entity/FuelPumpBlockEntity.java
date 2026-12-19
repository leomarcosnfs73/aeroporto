package com.aeroporto.block.entity;

import com.aeroporto.Aeroporto;
import com.aeroporto.aircraft.AircraftEntity;
import com.aeroporto.block.FuelPumpBlock;
import com.aeroporto.compat.ImmersiveAircraftCompat;
import com.aeroporto.fuel.Avgas;
import com.aeroporto.menu.FuelPumpMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.wrapper.SidedInvWrapper;
import org.joml.Vector3f;

import javax.annotation.Nullable;

/**
 * Bomba de combustível = reservatório de AVGAS ({@link #CAPACITY_ML}). Enche pelo Destilador Acoplado encostado
 * nela ou despejando galões. A cada meio segundo abastece as aeronaves num raio de {@link #RANGE} blocos (as do mod
 * direto do tanque; as do Immersive Aircraft recebem galões de AVGAS nos slots de combustível). Na tela, galões
 * vazios no slot de entrada saem cheios (e galões cheios são despejados no tanque).
 */
public class FuelPumpBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int IN = 0, OUT = 1, SIZE = 2;
    /** 1000 L = 50 galões (umas 8 h de avião em potência máxima). */
    public static final int CAPACITY_ML = 1_000_000;
    public static final double RANGE = 6.0;
    private static final int INTERVAL = 10;
    /** Vazão para cada aeronave do mod: 3 L a cada meio segundo (tanque do avião cheio em ~10 s). */
    private static final int ML_PER_CYCLE = 3_000;
    private static final int CANS_PER_CYCLE = 4;
    private static final DustParticleOptions FUEL = new DustParticleOptions(new Vector3f(0.30F, 0.55F, 1.0F), 0.9F);
    private static final int[] IN_SLOTS = {IN}, OUT_SLOTS = {OUT};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    /** Itens da bomba antiga (9 slots), devolvidos no primeiro tick depois de carregar um mundo antigo. */
    private NonNullList<ItemStack> legacy;
    private int tankMl, cooldown, canCooldown;
    private boolean pumping;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> tankMl / 100;                 // décimos de litro (cabe em short)
                case 1 -> CAPACITY_ML / 100;
                default -> pumping ? 1 : 0;
            };
        }

        @Override
        public void set(int i, int value) {
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    public FuelPumpBlockEntity(BlockPos pos, BlockState state) {
        super(Aeroporto.FUEL_PUMP_BE.get(), pos, state);
    }

    public int tankMl() {
        return tankMl;
    }

    public int spaceMl() {
        return CAPACITY_ML - tankMl;
    }

    /** Põe AVGAS no tanque; devolve quanto coube. */
    public int fill(int ml) {
        int n = Math.max(0, Math.min(ml, spaceMl()));
        if (n > 0) {
            tankMl += n;
            setChanged();
        }
        return n;
    }

    public int comparatorLevel() {
        return tankMl == 0 ? 0 : 1 + (int) ((long) tankMl * 14 / CAPACITY_ML);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FuelPumpBlockEntity pump) {
        if (pump.legacy != null) pump.returnLegacyItems(level, pos);
        if (--pump.canCooldown <= 0) {
            pump.canCooldown = 5;
            pump.handleCans(level, pos);
        }
        if (--pump.cooldown > 0) return;
        pump.cooldown = INTERVAL;
        boolean pumped = false;
        AABB area = new AABB(pos).inflate(RANGE);
        if (pump.tankMl > 0) {
            for (AircraftEntity aircraft : level.getEntitiesOfClass(AircraftEntity.class, area)) {
                int room = aircraft.spec().maxFuel() - aircraft.getFuel();
                int units = Math.min(room, Avgas.unitsFromMl(Math.min(pump.tankMl, ML_PER_CYCLE)));
                if (units <= 0) continue;
                aircraft.setFuel(aircraft.getFuel() + units);
                pump.tankMl = Math.max(0, pump.tankMl - Avgas.mlFromUnits(units));
                pumped = true;
                hoseParticles((ServerLevel) level, pos, aircraft);
            }
        }
        if (pump.tankMl >= Avgas.GALLON_ML && ImmersiveAircraftCompat.available()) {
            for (Entity vehicle : level.getEntities((Entity) null, area, ImmersiveAircraftCompat::isEngineVehicle)) {
                int cans = ImmersiveAircraftCompat.refuelWithAvgas(vehicle, Math.min(CANS_PER_CYCLE, pump.tankMl / Avgas.GALLON_ML));
                if (cans > 0) {
                    pump.tankMl -= cans * Avgas.GALLON_ML;
                    pumped = true;
                    hoseParticles((ServerLevel) level, pos, vehicle);
                }
            }
        }
        if (pumped) {
            level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.4F, 0.7F);
            pump.setChanged();
        }
        pump.pumping = pumped;
        BlockState now = level.getBlockState(pos);
        if (now.getBlock() instanceof FuelPumpBlock && now.getValue(FuelPumpBlock.ACTIVE) != pumped) {
            level.setBlock(pos, now.setValue(FuelPumpBlock.ACTIVE, pumped), Block.UPDATE_CLIENTS);
        }
    }

    /** Galão vazio na entrada sai cheio; galão cheio na entrada é despejado no tanque. */
    private void handleCans(Level level, BlockPos pos) {
        ItemStack in = items.get(IN), out = items.get(OUT);
        if (in.is(Aeroporto.JERRYCAN.get()) && tankMl >= Avgas.GALLON_ML && fits(out, Aeroporto.AVGAS.get().getDefaultInstance())) {
            in.shrink(1);
            put(Aeroporto.AVGAS.get().getDefaultInstance());
            tankMl -= Avgas.GALLON_ML;
            level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.5F, 1.0F);
            setChanged();
        } else if (in.is(Aeroporto.AVGAS.get()) && spaceMl() >= Avgas.GALLON_ML && fits(out, Aeroporto.JERRYCAN.get().getDefaultInstance())) {
            in.shrink(1);
            put(Aeroporto.JERRYCAN.get().getDefaultInstance());
            tankMl += Avgas.GALLON_ML;
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.5F, 1.0F);
            setChanged();
        }
    }

    private static boolean fits(ItemStack out, ItemStack add) {
        return out.isEmpty() || (ItemStack.isSameItemSameTags(out, add) && out.getCount() < out.getMaxStackSize());
    }

    private void put(ItemStack add) {
        ItemStack out = items.get(OUT);
        if (out.isEmpty()) items.set(OUT, add);
        else out.grow(1);
    }

    /** Mundo antigo: galões de AVGAS que estavam na bomba viram combustível; o resto cai no chão. */
    private void returnLegacyItems(Level level, BlockPos pos) {
        for (ItemStack s : legacy) {
            if (s.isEmpty()) continue;
            if (s.is(Aeroporto.AVGAS.get())) {
                int n = Math.min(s.getCount(), spaceMl() / Avgas.GALLON_ML);
                tankMl += n * Avgas.GALLON_ML;
                if (n > 0) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5,
                        new ItemStack(Aeroporto.JERRYCAN.get(), n));
                s.shrink(n);
            }
            if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, s);
        }
        legacy = null;
        setChanged();
    }

    private static void hoseParticles(ServerLevel level, BlockPos pos, Entity vehicle) {
        Vec3 from = Vec3.atCenterOf(pos).add(0, 0.2, 0);
        Vec3 to = vehicle.getBoundingBox().getCenter();
        int steps = Math.max(4, (int) (from.distanceTo(to) * 2));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.lerp(to, i / (double) steps);
            level.sendParticles(FUEL, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    /** 0 = vazia; 1..4 = quarto do tanque ocupado (arredondado para cima). */
    private int fillLevel() {
        if (tankMl == 0) return 0;
        return Math.min(4, 1 + (int) ((long) tankMl * 4 / (CAPACITY_ML + 1)));
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            int fill = fillLevel();
            if (state.hasProperty(FuelPumpBlock.FILL) && state.getValue(FuelPumpBlock.FILL) != fill) {
                level.setBlock(worldPosition, state.setValue(FuelPumpBlock.FILL, fill), Block.UPDATE_CLIENTS);
            }
        }
    }

    // ---------------------------------------------------------------- Container
    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.aeroporto.fuel_pump");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new FuelPumpMenu(id, inventory, this, data);
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : items) if (!s.isEmpty()) return false;
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack out = ContainerHelper.removeItem(items, slot, amount);
        if (!out.isEmpty()) setChanged();
        return out;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) stack.setCount(getMaxStackSize());
        setChanged();
    }

    /** Entrada: galões vazios (para encher) ou cheios (para despejar). */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == IN && (stack.is(Aeroporto.JERRYCAN.get()) || stack.is(Aeroporto.AVGAS.get()));
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? OUT_SLOTS : IN_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUT && side == Direction.DOWN;
    }

    private LazyOptional<? extends IItemHandlerModifiable>[] handlers =
            SidedInvWrapper.create(this, Direction.UP, Direction.DOWN, Direction.NORTH);

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER && side != null && !remove) {
            return handlers[side == Direction.UP ? 0 : side == Direction.DOWN ? 1 : 2].cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        for (LazyOptional<?> h : handlers) h.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        handlers = SidedInvWrapper.create(this, Direction.UP, Direction.DOWN, Direction.NORTH);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items.clear();
        if (!tag.contains("TankMl") && tag.contains("Items")) {
            legacy = NonNullList.withSize(9, ItemStack.EMPTY);      // bomba de antes do reservatório
            ContainerHelper.loadAllItems(tag, legacy);
        } else {
            ContainerHelper.loadAllItems(tag, items);
        }
        tankMl = Math.min(CAPACITY_ML, tag.getInt("TankMl"));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.putInt("TankMl", tankMl);
    }
}
