package com.aeroporto.compat;

import com.mojang.logging.LogUtils;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeHooks;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Ponte com o Immersive Aircraft feita por reflexão (o mod não é dependência de compilação).
 * Aeronaves com motor ({@code EngineVehicle}) são {@link Container}s do vanilla; os slots de combustível são os
 * do tipo "boiler" na descrição de inventário. O que conta como combustível é decidido pelo próprio
 * Immersive Aircraft ({@code Utils.getFuelTime}, que segue o fuelList e o acceptVanillaFuel do config dele).
 * Se o mod não estiver instalado ou mudar a API, a bomba simplesmente não encontra aeronaves.
 */
public final class ImmersiveAircraftCompat {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String BOILER = "boiler";

    private static boolean initialized;
    private static Class<?> engineVehicle;
    private static Method getFuelTime, getInventoryDescription, getSlots, slotIndex;

    private ImmersiveAircraftCompat() {}

    private static synchronized void init() {
        if (initialized) return;
        initialized = true;
        try {
            engineVehicle = Class.forName("immersive_aircraft.entity.EngineVehicle");
            getFuelTime = Class.forName("immersive_aircraft.util.Utils").getMethod("getFuelTime", ItemStack.class);
            getInventoryDescription = Class.forName("immersive_aircraft.entity.InventoryVehicleEntity").getMethod("getInventoryDescription");
            getSlots = Class.forName("immersive_aircraft.entity.inventory.VehicleInventoryDescription").getMethod("getSlots", String.class);
            slotIndex = Class.forName("immersive_aircraft.entity.inventory.slots.SlotDescription").getMethod("index");
            LOG.info("[Aeroporto] Immersive Aircraft encontrado: bomba de combustível ativa.");
        } catch (ClassNotFoundException e) {
            engineVehicle = null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            engineVehicle = null;
            LOG.warn("[Aeroporto] Immersive Aircraft com API diferente, bomba desativada: {}", e.toString());
        }
    }

    public static boolean available() {
        init();
        return engineVehicle != null;
    }

    public static boolean isEngineVehicle(Entity e) {
        return available() && engineVehicle.isInstance(e) && e instanceof Container && e.isAlive();
    }

    /** Tempo de queima segundo o Immersive Aircraft; sem ele, o tempo de fornalha do vanilla/Forge. */
    public static int fuelTime(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (available()) {
            try {
                return (int) getFuelTime.invoke(null, stack);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // cai no vanilla
            }
        }
        return ForgeHooks.getBurnTime(stack, null);
    }

    private static List<Integer> boilerSlots(Entity vehicle) {
        List<Integer> out = new ArrayList<>();
        try {
            Object desc = getInventoryDescription.invoke(vehicle);
            for (Object slot : (List<?>) getSlots.invoke(desc, BOILER)) out.add((Integer) slotIndex.invoke(slot));
        } catch (ReflectiveOperationException | RuntimeException e) {
            out.clear();
        }
        return out;
    }

    /** Quantos galões de AVGAS (até {@code max}) cabem agora nos slots de combustível da aeronave; põe e devolve o número. */
    public static int refuelWithAvgas(Entity vehicle, int max) {
        if (max <= 0 || fuelTime(new ItemStack(com.aeroporto.Aeroporto.AVGAS.get())) <= 0) return 0;
        net.minecraft.world.SimpleContainer cans = new net.minecraft.world.SimpleContainer(new ItemStack(com.aeroporto.Aeroporto.AVGAS.get(), max));
        return refuel(vehicle, cans, max);
    }

    /** Passa até {@code max} itens de combustível da bomba para os slots de combustível da aeronave. */
    public static int refuel(Entity vehicle, Container pump, int max) {
        if (!isEngineVehicle(vehicle)) return 0;
        Container tank = (Container) vehicle;
        int moved = 0;
        for (int idx : boilerSlots(vehicle)) {
            if (idx < 0 || idx >= tank.getContainerSize()) continue;
            for (int i = 0; i < pump.getContainerSize() && moved < max; i++) {
                ItemStack fuel = pump.getItem(i);
                if (fuel.isEmpty() || fuelTime(fuel) <= 0) continue;
                ItemStack current = tank.getItem(idx);
                if (!current.isEmpty() && !ItemStack.isSameItemSameTags(current, fuel)) continue;
                int limit = Math.min(fuel.getMaxStackSize(), tank.getMaxStackSize());
                int space = limit - current.getCount();
                int n = Math.min(Math.min(space, fuel.getCount()), max - moved);
                if (n <= 0) continue;
                if (current.isEmpty()) tank.setItem(idx, fuel.copyWithCount(n));
                else {
                    current.grow(n);
                    tank.setItem(idx, current);
                }
                fuel.shrink(n);
                moved += n;
            }
        }
        if (moved > 0) {
            tank.setChanged();
            pump.setChanged();
        }
        return moved;
    }
}
