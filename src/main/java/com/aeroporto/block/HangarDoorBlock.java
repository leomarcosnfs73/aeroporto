package com.aeroporto.block;

import com.aeroporto.door.HangarDoorScheduler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Painel do portão de hangar. Vários painéis no mesmo plano formam um portão. Ao abrir, as fileiras recolhem de
 * baixo para cima e a fileira do topo vira o "rolo"; ao fechar, descem de volta. Abre com clique ou redstone.
 */
public class HangarDoorBlock extends Block {
    /** Eixo horizontal ao longo do qual o portão se estende. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** Sem painel acima: vira o rolo quando aberto. */
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    /** Sem painel abaixo: mostra a faixa de segurança. */
    public static final BooleanProperty BOTTOM = BooleanProperty.create("bottom");

    private static final VoxelShape PANEL_X = Block.box(0, 0, 6, 16, 16, 10);
    private static final VoxelShape PANEL_Z = Block.box(6, 0, 0, 10, 16, 16);
    private static final VoxelShape ROLL_X = Block.box(0, 6, 3, 16, 16, 13);
    private static final VoxelShape ROLL_Z = Block.box(3, 6, 0, 13, 16, 16);

    public HangarDoorBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(OPEN, false)
                .setValue(POWERED, false).setValue(TOP, true).setValue(BOTTOM, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, OPEN, POWERED, TOP, BOTTOM);
    }

    public static boolean sameDoor(BlockState a, Direction.Axis axis) {
        return a.getBlock() instanceof HangarDoorBlock && a.getValue(AXIS) == axis;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Direction.Axis axis = ctx.getHorizontalDirection().getClockWise().getAxis();
        // Colocando ao lado de outro painel, segue o plano dele.
        BlockState clicked = level.getBlockState(pos.relative(ctx.getClickedFace().getOpposite()));
        Direction.Axis face = ctx.getClickedFace().getAxis();
        if (clicked.getBlock() instanceof HangarDoorBlock && (face == Direction.Axis.Y || face == clicked.getValue(AXIS))) {
            axis = clicked.getValue(AXIS);
        }
        return defaultBlockState().setValue(AXIS, axis)
                .setValue(POWERED, level.hasNeighborSignal(pos))
                .setValue(TOP, !sameDoor(level.getBlockState(pos.above()), axis))
                .setValue(BOTTOM, !sameDoor(level.getBlockState(pos.below()), axis));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.UP) return state.setValue(TOP, !sameDoor(neighbor, state.getValue(AXIS)));
        if (dir == Direction.DOWN) return state.setValue(BOTTOM, !sameDoor(neighbor, state.getValue(AXIS)));
        return state;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof BlockItem bi && bi.getBlock() instanceof HangarDoorBlock) return InteractionResult.PASS;
        if (!level.isClientSide) HangarDoorScheduler.start((ServerLevel) level, pos, !state.getValue(OPEN));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean moving) {
        if (level.isClientSide) return;
        boolean powered = level.hasNeighborSignal(pos);
        if (powered == state.getValue(POWERED)) return;
        level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        HangarDoorScheduler.onPowerChanged((ServerLevel) level, pos);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        boolean x = state.getValue(AXIS) == Direction.Axis.X;
        if (state.getValue(OPEN)) {
            if (!state.getValue(TOP)) return Shapes.empty();
            return x ? ROLL_X : ROLL_Z;
        }
        return x ? PANEL_X : PANEL_Z;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return state.getValue(OPEN) && !state.getValue(TOP);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("aeroporto.hangar_door.tip1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("aeroporto.hangar_door.tip2").withStyle(ChatFormatting.GRAY));
    }
}
