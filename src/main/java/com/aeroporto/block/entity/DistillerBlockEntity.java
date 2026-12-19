package com.aeroporto.block.entity;

import com.aeroporto.Aeroporto;
import com.aeroporto.block.DistillerBlock;
import com.aeroporto.fuel.Avgas;
import com.aeroporto.menu.DistillerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.wrapper.SidedInvWrapper;

import javax.annotation.Nullable;

/**
 * Destilador: destila um item de cada vez (slot {@link #INPUT}) para o tanque interno e, quando há 20 L e um galão
 * vazio ({@link #EMPTY}), enche o galão ({@link #OUTPUT}). Funis: por cima entra a matéria-prima, pelos lados os
 * galões vazios (e matéria-prima), por baixo saem os galões cheios (e baldes vazios da lava).
 */
public class DistillerBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int INPUT = 0, EMPTY = 1, OUTPUT = 2, SIZE = 3;
    /** Tanque interno: 3 galões. */
    public static final int CAPACITY_ML = 3 * Avgas.GALLON_ML;
    private static final int[] TOP = {INPUT}, SIDES = {INPUT, EMPTY}, BOTTOM = {OUTPUT, INPUT};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private int tankMl, progress, total;

    /** Sincronizado com a tela. Os valores viajam como short, por isso o tanque vai em unidades de 10 mL. */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> progress;
                case 1 -> total;
                case 2 -> tankMl / 10;
                default -> CAPACITY_ML / 10;
            };
        }

        @Override
        public void set(int i, int value) {
            switch (i) {
                case 0 -> progress = value;
                case 1 -> total = value;
                case 2 -> tankMl = value * 10;
                default -> { }
            }
        }

        @Override
        public int getCount() {
            return 4;
        }
    };

    public DistillerBlockEntity(BlockPos pos, BlockState state) {
        super(Aeroporto.DISTILLER_BE.get(), pos, state);
    }

    public int tankMl() {
        return tankMl;
    }

    public int comparatorLevel() {
        return tankMl == 0 ? 0 : 1 + tankMl * 14 / CAPACITY_ML;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DistillerBlockEntity d) {
        boolean coupled = state.is(Aeroporto.PUMP_DISTILLER.get());
        boolean changed = d.fillGallon(level, pos);
        if (coupled && d.tankMl > 0) changed |= d.pushToPump(level, pos);
        boolean working = false;
        ItemStack input = d.items.get(INPUT);
        int burn = Avgas.feedstock(input);
        if (burn > 0 && d.tankMl + Avgas.yieldMl(burn) <= CAPACITY_ML) {
            working = true;
            if (d.total == 0) d.total = Avgas.distillTicks(burn);
            d.progress += coupled ? 2 : 1;                     // o acoplado destila no dobro da velocidade
            if (d.progress >= d.total) {
                d.tankMl += Avgas.yieldMl(burn);
                ItemStack remainder = input.getCraftingRemainingItem();
                input.shrink(1);
                if (input.isEmpty() && !remainder.isEmpty()) d.items.set(INPUT, remainder);   // balde de lava: fica o balde
                d.progress = 0;
                d.total = 0;
                changed = true;
                changed |= d.fillGallon(level, pos);
            }
        } else if (d.progress != 0 || d.total != 0) {
            d.progress = 0;
            d.total = 0;
            changed = true;
        }
        if (state.getValue(DistillerBlock.LIT) != working) {
            level.setBlock(pos, state.setValue(DistillerBlock.LIT, working), Block.UPDATE_ALL);
        }
        if (changed) d.setChanged();
    }

    /** Destilador Acoplado: despeja o tanque na bomba encostada. */
    private boolean pushToPump(Level level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            if (level.getBlockEntity(pos.relative(dir)) instanceof FuelPumpBlockEntity pump) {
                int moved = pump.fill(tankMl);
                if (moved > 0) {
                    tankMl -= moved;
                    return true;
                }
            }
        }
        return false;
    }

    /** Passa 20 L do tanque para um galão vazio, se houver. */
    private boolean fillGallon(Level level, BlockPos pos) {
        ItemStack empty = items.get(EMPTY), out = items.get(OUTPUT);
        if (tankMl < Avgas.GALLON_ML || !empty.is(Aeroporto.JERRYCAN.get())) return false;
        if (!out.isEmpty() && (!out.is(Aeroporto.AVGAS.get()) || out.getCount() >= out.getMaxStackSize())) return false;
        empty.shrink(1);
        if (out.isEmpty()) items.set(OUTPUT, new ItemStack(Aeroporto.AVGAS.get()));
        else out.grow(1);
        tankMl -= Avgas.GALLON_ML;
        level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.6F, 0.9F);
        return true;
    }

    // ---------------------------------------------------------------- Container
    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.aeroporto.distiller");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new DistillerMenu(id, inventory, this, data);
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

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> Avgas.feedstock(stack) > 0;
            case EMPTY -> stack.is(Aeroporto.JERRYCAN.get());
            default -> false;
        };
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
        return side == Direction.UP ? TOP : side == Direction.DOWN ? BOTTOM : SIDES;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    /** Por baixo: galões cheios e o que sobrou na entrada que não destila (balde vazio). */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && (slot == OUTPUT || (slot == INPUT && Avgas.feedstock(stack) == 0));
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
        ContainerHelper.loadAllItems(tag, items);
        tankMl = tag.getInt("TankMl");
        progress = tag.getInt("Progress");
        total = tag.getInt("Total");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.putInt("TankMl", tankMl);
        tag.putInt("Progress", progress);
        tag.putInt("Total", total);
    }
}
