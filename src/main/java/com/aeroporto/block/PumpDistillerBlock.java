package com.aeroporto.block;

import com.aeroporto.Aeroporto;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Destilador Acoplado: o mesmo destilador, duas vezes mais rápido, que manda o AVGAS direto para a Bomba de
 * Combustível encostada nele (qualquer lado). Ao colocar ao lado de uma bomba, o cano de trás vira para ela.
 */
public class PumpDistillerBlock extends DistillerBlock {
    public PumpDistillerBlock(Properties props) {
        super(props);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(d)).is(Aeroporto.FUEL_PUMP.get())) {
                return defaultBlockState().setValue(FACING, d.getOpposite());       // cano (atrás) na bomba
            }
        }
        return super.getStateForPlacement(ctx);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        for (int i = 1; i <= 2; i++) tooltip.add(Component.translatable("aeroporto.pump_distiller.tip" + i).withStyle(ChatFormatting.GRAY));
    }
}
