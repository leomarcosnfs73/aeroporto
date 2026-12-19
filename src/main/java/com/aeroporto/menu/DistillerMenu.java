package com.aeroporto.menu;

import com.aeroporto.Aeroporto;
import com.aeroporto.block.entity.DistillerBlockEntity;
import com.aeroporto.fuel.Avgas;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Tela do destilador: matéria-prima, galão vazio, galão cheio + inventário do jogador. */
public class DistillerMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;

    /** Lado do cliente. */
    public DistillerMenu(int id, Inventory inv) {
        this(id, inv, new SimpleContainer(DistillerBlockEntity.SIZE), new SimpleContainerData(4));
    }

    public DistillerMenu(int id, Inventory inv, Container container, ContainerData data) {
        super(Aeroporto.DISTILLER_MENU.get(), id);
        checkContainerSize(container, DistillerBlockEntity.SIZE);
        this.container = container;
        this.data = data;
        addSlot(new Filtered(container, DistillerBlockEntity.INPUT, 44, 35));
        addSlot(new Filtered(container, DistillerBlockEntity.EMPTY, 125, 17));
        addSlot(new Filtered(container, DistillerBlockEntity.OUTPUT, 125, 53));
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 8 + col * 18, 142));
        addDataSlots(data);
    }

    private static final class Filtered extends Slot {
        Filtered(Container c, int index, int x, int y) {
            super(c, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return container.canPlaceItem(getContainerSlot(), stack);
        }
    }

    /** 0..1 */
    public float progress() {
        int total = data.get(1);
        return total <= 0 ? 0 : data.get(0) / (float) total;
    }

    public boolean working() {
        return data.get(1) > 0;
    }

    public int tankMl() {
        return data.get(2) * 10;
    }

    public int capacityMl() {
        return data.get(3) * 10;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), copy = stack.copy();
        int machine = DistillerBlockEntity.SIZE, end = slots.size();
        if (index < machine) {
            if (!moveItemStackTo(stack, machine, end, true)) return ItemStack.EMPTY;
        } else if (stack.is(Aeroporto.JERRYCAN.get())) {
            if (!moveItemStackTo(stack, DistillerBlockEntity.EMPTY, DistillerBlockEntity.EMPTY + 1, false)) return ItemStack.EMPTY;
        } else if (Avgas.feedstock(stack) > 0) {
            if (!moveItemStackTo(stack, DistillerBlockEntity.INPUT, DistillerBlockEntity.INPUT + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }
}
