package com.aeroporto.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Luz que acende e apaga com a mão vazia (sai acesa). Apagada não ilumina, a lente fica escura e os shaders e o
 * Distant Horizons deixam de tratá-la como fonte de luz (os dois olham o nível de luz do estado).
 */
public class LightBlock extends LampBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Para onde a luz aponta: o lado do bloco em que foi colocada (UP = no chão, DOWN = no teto, lados = parede). */
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING = BlockStateProperties.FACING;

    private final java.util.EnumMap<net.minecraft.core.Direction, VoxelShape> shapes = new java.util.EnumMap<>(net.minecraft.core.Direction.class);

    public LightBlock(Properties props, VoxelShape shape) {
        this(props, shape, net.minecraft.core.Direction.UP);
    }

    /**
     * @param shape   formato na posição natural do modelo
     * @param natural UP para luz de chão; DOWN para luminária de teto
     */
    public LightBlock(Properties props, VoxelShape shape, net.minecraft.core.Direction natural) {
        super(props, shape);
        VoxelShape up = natural == net.minecraft.core.Direction.UP ? shape : rotate(shape, net.minecraft.core.Direction.DOWN);
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) shapes.put(d, rotate(up, d));
        registerDefaultState(stateDefinition.any().setValue(LIT, true).setValue(FACING, natural));
    }

    /** Gira um formato "de chão" para apontar para {@code to} (a base fica no lado oposto). */
    static VoxelShape rotate(VoxelShape shape, net.minecraft.core.Direction to) {
        VoxelShape out = net.minecraft.world.phys.shapes.Shapes.empty();
        for (net.minecraft.world.phys.AABB b : shape.toAabbs()) {
            double[][] p = {{b.minX, b.minY, b.minZ}, {b.maxX, b.maxY, b.maxZ}};
            double[] lo = {1, 1, 1}, hi = {0, 0, 0};
            for (double[] q : p) {
                double x = q[0], y = q[1], z = q[2];
                double[] r = switch (to) {
                    case UP -> new double[]{x, y, z};
                    case DOWN -> new double[]{x, 1 - y, 1 - z};
                    case NORTH -> new double[]{x, z, 1 - y};
                    case SOUTH -> new double[]{x, 1 - z, y};
                    case EAST -> new double[]{y, 1 - x, z};
                    case WEST -> new double[]{1 - y, x, z};
                };
                for (int i = 0; i < 3; i++) {
                    lo[i] = Math.min(lo[i], r[i]);
                    hi[i] = Math.max(hi[i], r[i]);
                }
            }
            out = net.minecraft.world.phys.shapes.Shapes.or(out, net.minecraft.world.phys.shapes.Shapes.box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]));
        }
        return out.optimize();
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getClickedFace());
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext ctx) {
        return shapes.get(state.getValue(FACING));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** Nível de luz só quando acesa. */
    public static int emission(BlockState state, int level) {
        return !state.hasProperty(LIT) || state.getValue(LIT) ? level : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, FACING);
    }

    public static void toggle(Level level, BlockPos pos, BlockState state) {
        boolean lit = !state.getValue(LIT);
        level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4F, lit ? 0.7F : 0.55F);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide) toggle(level, pos, state);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("aeroporto.light.tip").withStyle(ChatFormatting.GRAY));
    }
}
