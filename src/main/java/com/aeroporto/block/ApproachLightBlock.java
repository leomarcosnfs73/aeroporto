package com.aeroporto.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Luz de aproximação sequencial ("coelho"): cada fase usa uma textura animada com o flash num momento diferente,
 * e como todas as texturas animadas andam juntas, uma fila de luzes com fases 0,1,2... pisca em sequência.
 * Não "tica" nem muda a iluminação do mundo: custo zero no servidor.
 */
public class ApproachLightBlock extends HorizontalDirectionalBlock {
    public static final int PHASES = 8;
    public static final IntegerProperty PHASE = IntegerProperty.create("phase", 0, PHASES - 1);
    private static final int SEARCH = 6;
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 11, 11);

    public ApproachLightBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PHASE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PHASE);
    }

    /** A sequência corre para onde o jogador olha; a fase continua a da luz anterior da fila (até 6 blocos atrás). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction dir = ctx.getHorizontalDirection();
        int phase = 0;
        for (int i = 1; i <= SEARCH; i++) {
            BlockState behind = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(dir.getOpposite(), i));
            if (behind.is(this) && behind.getValue(FACING) == dir) {
                phase = (behind.getValue(PHASE) + 1) % PHASES;
                break;
            }
        }
        return defaultBlockState().setValue(FACING, dir).setValue(PHASE, phase);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        int step = player.isShiftKeyDown() ? PHASES - 1 : 1;
        int phase = (state.getValue(PHASE) + step) % PHASES;
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(PHASE, phase), Block.UPDATE_CLIENTS);
            player.displayClientMessage(Component.translatable("aeroporto.approach_light.phase", phase + 1, PHASES), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("aeroporto.approach_light.tip1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("aeroporto.approach_light.tip2").withStyle(ChatFormatting.GRAY));
    }
}
