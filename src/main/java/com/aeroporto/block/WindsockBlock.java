package com.aeroporto.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Biruta. FACING = para onde o vento sopra (para onde a biruta aponta); STRENGTH 0 calmo (caída), 1 moderado, 2 forte (esticada).
 * O vento é o mesmo para todas as birutas do mundo: muda a cada 5 minutos de jogo e fica mais forte com chuva e tempestade.
 */
public class WindsockBlock extends HorizontalDirectionalBlock {
    public static final IntegerProperty STRENGTH = IntegerProperty.create("strength", 0, 2);
    private static final long PERIOD = 6000L;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(6, 0, 6, 10, 1, 10), Block.box(7, 1, 7, 9, 16, 9));

    public WindsockBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STRENGTH, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STRENGTH);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return withWind(defaultBlockState(), ctx.getLevel());
    }

    @Override
    @SuppressWarnings("deprecation")
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState updated = withWind(state, level);
        if (updated != state) level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
    }

    public static BlockState withWind(BlockState state, Level level) {
        long h = mix(level.getGameTime() / PERIOD);
        Direction dir = Direction.from2DDataValue((int) (h & 3));
        int strength = (int) ((h >>> 8) % 3);
        if (level.isThundering()) strength = 2;
        else if (level.isRaining()) strength = Math.max(strength, 1);
        return state.setValue(FACING, dir).setValue(STRENGTH, strength);
    }

    private static long mix(long x) {
        x = (x + 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
        x = (x ^ (x >>> 27)) * 0x94D049BB133111EBL;
        return (x ^ (x >>> 31)) & Long.MAX_VALUE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("aeroporto.windsock.tip").withStyle(ChatFormatting.GRAY));
    }
}
