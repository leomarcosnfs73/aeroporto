package com.aeroporto.aircraft;

import com.aeroporto.Aeroporto;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Drone de carga: plataforma de 4 rotores; o jogador vai sentado no banquinho do deck. Mais lento, mais estável e econômico. */
public class DroneEntity extends RotorcraftEntity {
    public static final AircraftSpec SPEC = new AircraftSpec(30F, 20000, 0.6F, 2.0F, 4F,
            List.of(new Vec3(8, 6.75, 7.25)), true);

    public DroneEntity(EntityType<? extends DroneEntity> type, Level level) {
        super(type, level);
    }

    /** Pinturas (nomes em aeroporto.palette.drone.N). */
    public static final int PALETTES = 6;

    @Override public int paletteCount() { return PALETTES; }
    @Override public String paletteGroup() { return "drone"; }

    @Override public AircraftSpec spec() { return SPEC; }
    @Override public Item item() { return Aeroporto.DRONE_ITEM.get(); }
    @Override public float spinSpeed() { return 70F; }
    @Override protected float maxTilt() { return 16F; }
    @Override protected double tiltAccel() { return 0.1; }
    @Override protected double climbAccel() { return 0.025; }
    @Override protected double maxClimb() { return 0.32; }
    @Override protected double drag() { return 0.95; }
    @Override protected float yawRate() { return 3.8F; }
    @Override protected float spinDown() { return 0.03F; }
    @Override protected float spinUp() { return 0.04F; }
}
