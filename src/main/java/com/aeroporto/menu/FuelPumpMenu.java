package com.aeroporto.menu;

import com.aeroporto.Aeroporto;
import com.aeroporto.block.entity.FuelPumpBlockEntity;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Tela da bomba: o reservatório e os slots de galões (entrada em cima, saída embaixo). */
public class FuelPumpMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;

    public FuelPumpMenu(int id, Inventory inv) {
        this(id, inv, new SimpleContainer(FuelPumpBlockEntity.SIZE), new SimpleContainerData(3));
    }

    public FuelPumpMenu(int id, Inventory inv, Container container, ContainerData data) {
        super(Aeroporto.FUEL_PUMP_MENU.get(), id);
        checkContainerSize(container, FuelPumpBlockEntity.SIZE);
        this.container = container;
        this.data = data;
        addSlot(new Slot(container, FuelPumpBlockEntity.IN, 134, 17) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return container.canPlaceItem(FuelPumpBlockEntity.IN, stack);
            }
        });
        addSlot(new Slot(container, FuelPumpBlockEntity.OUT, 134, 53) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 8 + col * 18, 142));
        addDataSlots(data);
    }

    public int tankMl() {
        return data.get(0) * 100;
    }

    public int capacityMl() {
        return data.get(1) * 100;
    }

    public boolean pumping() {
        return data.get(2) != 0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), copy = stack.copy();
        int machine = FuelPumpBlockEntity.SIZE, end = slots.size();
        if (index < machine) {
            if (!moveItemStackTo(stack, machine, end, true)) return ItemStack.EMPTY;
        } else if (container.canPlaceItem(FuelPumpBlockEntity.IN, stack)) {
            if (!moveItemStackTo(stack, FuelPumpBlockEntity.IN, FuelPumpBlockEntity.IN + 1, false)) return ItemStack.EMPTY;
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
