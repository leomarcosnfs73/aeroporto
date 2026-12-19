package com.aeroporto.fuel;

import com.aeroporto.Aeroporto;
import com.aeroporto.compat.ImmersiveAircraftCompat;
import net.minecraft.world.item.ItemStack;

/**
 * AVGAS (gasolina de aviação). As aeronaves do mod só voam com ela; sai do Destilador, a partir dos mesmos itens que
 * alimentam os aviões do Immersive Aircraft (carvão, lava, blaze, madeira...).
 * <ul>
 *   <li>Galão: 20 L. Rende {@link #AIRCRAFT_FUEL} de combustível na aeronave (avião em potência máxima: 10 min).</li>
 *   <li>Destilação: cada item vira {@code tempo de queima × 2,5} mL (carvão = 4 L, ou seja, 5 carvões por galão).</li>
 * </ul>
 */
public final class Avgas {
    /** Um galão, em mL. */
    public static final int GALLON_ML = 20_000;
    /** Combustível que um galão põe no tanque das aeronaves (um tick de potência máxima no avião gasta 1). */
    public static final int AIRCRAFT_FUEL = 12_000;
    /** Tempo de queima do galão para fornalhas e para o Immersive Aircraft (via Forge). */
    public static final int BURN_TIME = 12_000;

    private Avgas() {}

    /** Combustível de aeronave que cabe em tantos mL (20 L = 12 000). */
    public static int unitsFromMl(int ml) {
        return (int) ((long) ml * AIRCRAFT_FUEL / GALLON_ML);
    }

    /** mL necessários para tanto combustível de aeronave (arredonda para cima). */
    public static int mlFromUnits(int units) {
        return (int) (((long) units * GALLON_ML + AIRCRAFT_FUEL - 1) / AIRCRAFT_FUEL);
    }

    /** Combustível que este item põe numa aeronave do mod (0 = não serve). */
    public static int aircraftFuel(ItemStack stack) {
        return stack.is(Aeroporto.AVGAS.get()) ? AIRCRAFT_FUEL : 0;
    }

    /** Tempo de queima do item como matéria-prima do destilador (0 = não destila). O AVGAS e o galão não entram. */
    public static int feedstock(ItemStack stack) {
        if (stack.isEmpty() || stack.is(Aeroporto.AVGAS.get()) || stack.is(Aeroporto.JERRYCAN.get())) return 0;
        return ImmersiveAircraftCompat.fuelTime(stack);
    }

    /** AVGAS que um item rende, em mL. */
    public static int yieldMl(int burnTime) {
        return burnTime * 5 / 2;
    }

    /** Ticks para destilar um item: proporcional ao rendimento, entre 2 e 20 segundos. */
    public static int distillTicks(int burnTime) {
        return Math.max(40, Math.min(400, burnTime / 8));
    }
}
