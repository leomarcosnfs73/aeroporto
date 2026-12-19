package com.aeroporto.aircraft;

import com.aeroporto.Aeroporto;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Helicóptero leve de 2 lugares (piloto à direita). */
public class HelicopterEntity extends RotorcraftEntity {
    public static final AircraftSpec SPEC = new AircraftSpec(50F, 30000, 1.0F, 2.0F, 7F,
            List.of(new Vec3(5.5, 5, 10), new Vec3(10.5, 5, 10)), true);

    public HelicopterEntity(EntityType<? extends HelicopterEntity> type, Level level) {
        super(type, level);
    }

    /** Pinturas (nomes em aeroporto.palette.helicopter.N). */
    public static final int PALETTES = 8;

    @Override public int paletteCount() { return PALETTES; }
    @Override public String paletteGroup() { return "helicopter"; }

    @Override public AircraftSpec spec() { return SPEC; }
    @Override public Item item() { return Aeroporto.HELICOPTER_ITEM.get(); }
    @Override public float spinSpeed() { return 42F; }
    @Override protected float maxTilt() { return 24F; }
    @Override protected double tiltAccel() { return 0.09; }
    @Override protected double climbAccel() { return 0.03; }
    @Override protected double maxClimb() { return 0.45; }
    @Override protected double drag() { return 0.965; }
    @Override protected float yawRate() { return 3.2F; }
    @Override protected float spinDown() { return 0.007F; } // ~20 s até parar, junto com o som de desligar
    @Override protected float spinUp() { return 0.012F; } // ~8 s até decolar, junto com o som de partida
}
