package com.aeroporto.block.entity;

import com.aeroporto.Aeroporto;
import com.aeroporto.block.FuelPumpBlock;
import com.aeroporto.aircraft.AircraftEntity;
import com.aeroporto.compat.ImmersiveAircraftCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Bomba de combustível: 9 slots (aceita funil/tubos pelo Forge). A cada meio segundo procura aeronaves do
 * Immersive Aircraft num raio de {@link #RANGE} blocos e passa combustível para os slots de combustível delas.
 */
public class FuelPumpBlockEntity extends BaseContainerBlockEntity {
    public static final int SIZE = 9;
    public static final double RANGE = 6.0;
    private static final int INTERVAL = 10;
    private static final int ITEMS_PER_CYCLE = 4;
    private static final DustParticleOptions FUEL = new DustParticleOptions(new Vector3f(1.0F, 0.62F, 0.12F), 0.9F);

    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private int cooldown;

    public FuelPumpBlockEntity(BlockPos pos, BlockState state) {
        super(Aeroporto.FUEL_PUMP_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FuelPumpBlockEntity pump) {
        if (--pump.cooldown > 0) return;
        pump.cooldown = INTERVAL;
        boolean pumped = false;
        AABB area = new AABB(pos).inflate(RANGE);
        if (!pump.isEmpty()) {
            for (AircraftEntity aircraft : level.getEntitiesOfClass(AircraftEntity.class, area)) {
                int moved = 0;
                for (int slot = 0; slot < pump.getContainerSize() && moved < ITEMS_PER_CYCLE; slot++) {
                    while (moved < ITEMS_PER_CYCLE && !pump.getItem(slot).isEmpty() && aircraft.acceptFuelItem(pump, slot)) moved++;
                }
                if (moved > 0) {
                    pumped = true;
                    hoseParticles((ServerLevel) level, pos, aircraft);
                }
            }
        }
        if (!pump.isEmpty() && ImmersiveAircraftCompat.available()) {
            for (Entity vehicle : level.getEntities((Entity) null, area, ImmersiveAircraftCompat::isEngineVehicle)) {
                if (ImmersiveAircraftCompat.refuel(vehicle, pump, ITEMS_PER_CYCLE) > 0) {
                    pumped = true;
                    hoseParticles((ServerLevel) level, pos, vehicle);
                }
            }
        }
        if (pumped) level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.4F, 0.7F);
        BlockState now = level.getBlockState(pos); // setChanged pode ter mudado o FILL durante o abastecimento
        if (now.getBlock() instanceof FuelPumpBlock && now.getValue(FuelPumpBlock.ACTIVE) != pumped) {
            level.setBlock(pos, now.setValue(FuelPumpBlock.ACTIVE, pumped), Block.UPDATE_CLIENTS);
        }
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

    /** 0 = vazia; 1..4 = quarto de capacidade ocupado (arredondado para cima). */
    private int fillLevel() {
        int total = 0;
        for (ItemStack s : items) total += s.isEmpty() ? 0 : s.getCount() * 64 / s.getMaxStackSize();
        if (total == 0) return 0;
        return Math.min(4, 1 + total * 4 / (SIZE * 64 + 1));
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
        return new ChestMenu(MenuType.GENERIC_9x1, id, inventory, this, 1);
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

    /** Funis e tubos só colocam combustível aceito pelas aeronaves. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return ImmersiveAircraftCompat.fuelTime(stack) > 0;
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
    public void load(CompoundTag tag) {
        super.load(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
    }
}
