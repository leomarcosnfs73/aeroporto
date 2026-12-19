package com.aeroporto.aircraft;

import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Dados fixos de um tipo de aeronave.
 *
 * @param scale       escala do modelo (1 px do modelo = scale/16 bloco)
 * @param pivotModelY altura, em px do modelo, do ponto em torno do qual a aeronave gira
 * @param seats       assentos em px do modelo (x e z centrados em 8, nariz para +z); o primeiro é o piloto
 * @param ridersSit   false = passageiros em pé (nenhuma aeronave usa hoje)
 */
public record AircraftSpec(float maxHealth, int maxFuel, float fuelPerTick, float scale, float pivotModelY,
                           List<Vec3> seats, boolean ridersSit) {
    public float pivotY() {
        return pivotModelY * scale / 16F;
    }
}
