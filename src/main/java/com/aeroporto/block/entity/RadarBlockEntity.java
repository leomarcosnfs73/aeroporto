package com.aeroporto.block.entity;

import com.aeroporto.Aeroporto;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Só existe para o renderizador da antena; não guarda dados e não "tica". */
public class RadarBlockEntity extends BlockEntity {
    public RadarBlockEntity(BlockPos pos, BlockState state) {
        super(Aeroporto.RADAR_BE.get(), pos, state);
    }

    /** A antena passa do bloco (1,5 bloco para cada lado e 1 para cima). */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1.5, 0, 1.5).expandTowards(0, 1, 0);
    }
}
