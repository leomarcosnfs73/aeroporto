package com.aeroporto.blueprint;

import com.aeroporto.Aeroporto;
import com.aeroporto.block.HangarDoorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Construções padrão montadas pelas plantas. Coordenadas locais: x para a direita de quem coloca (centrado no bloco
 * clicado), z para a frente (0 = entrada, virada para o jogador), y = 0 é a camada do chão clicado, que vira o piso.
 */
public enum Blueprint {
    /** Hangar do avião: 13 × 12, vão livre de 11 blocos, portão de 9 × 5. */
    HANGAR(6, 12, 6, 4, 5),
    /** Hangar pequeno (helicóptero, drone): 9 × 9, vão de 7, portão de 7 × 4. */
    SMALL_HANGAR(4, 9, 5, 3, 4),
    /** Heliponto 9 × 9 com o H no centro. */
    HELIPAD(4, 9, 3, 0, 0);

    /** Meia largura (x vai de -half a +half), fundo, altura das paredes, meia largura e altura do portão. */
    final int half, depth, wall, doorHalf, doorHeight;
    /** Quantos blocos de fundação ele põe embaixo do piso, no máximo, onde o chão é mais baixo. */
    static final int FOUNDATION = 8;

    Blueprint(int half, int depth, int wall, int doorHalf, int doorHeight) {
        this.half = half;
        this.depth = depth;
        this.wall = wall;
        this.doorHalf = doorHalf;
        this.doorHeight = doorHeight;
    }

    public String id() {
        return name().toLowerCase();
    }

    public int width() {
        return half * 2 + 1;
    }

    public int depth() {
        return depth;
    }

    /** Altura total acima do chão (até a cumeeira). */
    public int height() {
        return this == HELIPAD ? 1 : wall + 1 + half / 2;
    }

    /** O chão onde a construção assenta: o bloco clicado, ou o de baixo se ele for grama alta, flor etc. */
    public static BlockPos groundAt(BlockGetter level, BlockPos clicked) {
        return level.getBlockState(clicked).canBeReplaced() ? clicked.below() : clicked;
    }

    /** Planta montada para uma posição e direção: posição no mundo → bloco (ar = abrir espaço). */
    public static final class Plan {
        final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        final List<BlockPos> ground = new ArrayList<>();
        final BlockPos origin;
        /** Para frente (para onde o jogador olha) e para a direita dele. */
        final Direction forward, right;

        Plan(BlockPos origin, Direction forward) {
            this.origin = origin;
            this.forward = forward;
            this.right = forward.getClockWise();
        }

        public BlockPos at(int x, int y, int z) {
            return origin.offset(right.getStepX() * x + forward.getStepX() * z, y,
                    right.getStepZ() * x + forward.getStepZ() * z);
        }

        void put(int x, int y, int z, BlockState state) {
            BlockPos pos = at(x, y, z);
            if (blocks.put(pos, state) == null && y == 0) ground.add(pos);
        }

        /** Marcação virada para uma direção local: F, B (trás), R ou L. */
        BlockState facing(Block block, char local) {
            Direction d = switch (local) {
                case 'F' -> forward;
                case 'B' -> forward.getOpposite();
                case 'R' -> right;
                default -> right.getOpposite();
            };
            return block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d);
        }

        public Map<BlockPos, BlockState> blocks() {
            return blocks;
        }
    }

    public Plan plan(BlockPos origin, Direction forward) {
        Plan p = new Plan(origin, forward);
        if (this == HELIPAD) helipad(p);
        else hangar(p, block(this == HANGAR ? "corrugated_metal_gray" : "corrugated_metal_white"));
        return p;
    }

    /** Blocos do mod registrados em laço (chapas, luzes de borda). */
    static Block block(String path) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation(Aeroporto.MODID, path));
    }

    private void hangar(Plan p, Block wallBlock) {
        BlockState wallState = wallBlock.defaultBlockState();
        BlockState beam = Aeroporto.STEEL_BEAM.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState slab = Aeroporto.HANGAR_ROOF_SLAB.get().defaultBlockState();
        BlockState door = Aeroporto.HANGAR_DOOR.get().defaultBlockState().setValue(HangarDoorBlock.AXIS, p.right.getAxis());
        int back = depth - 1;
        for (int x = -half; x <= half; x++) {
            int ax = Math.abs(x);
            for (int z = 0; z < depth; z++) {
                boolean side = ax == half, front = z == 0, rear = z == back, wallCell = side || front || rear;
                // Piso: faixa zebrada na soleira do portão, faixa amarela no meio.
                BlockState floor;
                if (front && ax <= doorHalf) floor = Aeroporto.HAZARD_STRIPES.get().defaultBlockState();
                else if (!wallCell && x == 0) floor = p.facing(Aeroporto.HANGAR_FLOOR_LINE.get(), 'F');
                else floor = Aeroporto.HANGAR_FLOOR.get().defaultBlockState();
                p.put(x, 0, z, floor);
                boolean beamCol = (side && (z % 4 == 0 || rear)) || (rear && x % 4 == 0) || (front && ax == doorHalf + 1);
                for (int y = 1; y <= wall; y++) {
                    BlockState s;
                    if (!wallCell) s = air;
                    else if (front && ax <= doorHalf && y <= doorHeight)
                        s = door.setValue(HangarDoorBlock.TOP, y == doorHeight).setValue(HangarDoorBlock.BOTTOM, y == 1);
                    else if (beamCol) s = beam;
                    else s = wallState;
                    p.put(x, y, z, s);
                }
                // Telhado em duas águas, subindo meio bloco por coluna até a cumeeira.
                int k = half - ax;
                int roofY = wall + 1 + k / 2;
                boolean topHalf = k % 2 == 1;
                for (int y = wall + 1; y < roofY; y++) p.put(x, y, z, front || rear ? wallState : air);
                BlockState roof = topHalf
                        ? (front || rear ? Aeroporto.HANGAR_ROOF.get().defaultBlockState() : slab.setValue(SlabBlock.TYPE, SlabType.TOP))
                        : slab.setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                p.put(x, roofY, z, roof);
            }
        }
        // Luminárias penduradas na laje do telhado (coluna k = 2, onde a laje é de baixo).
        for (int sx : new int[]{-(half - 2), half - 2}) {
            for (int z : new int[]{depth / 3, back - depth / 3}) p.put(sx, wall + 1, z, Aeroporto.HANGAR_LAMP.get().defaultBlockState());
        }
    }

    private void helipad(Plan p) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState pad = Aeroporto.HELIPAD_CONCRETE.get().defaultBlockState();
        int back = depth - 1, mid = depth / 2;
        for (int x = -half; x <= half; x++) {
            for (int z = 0; z < depth; z++) {
                int dz = z - mid;
                boolean l = x == -half, r = x == half, f = z == 0, b = z == back;
                BlockState s;
                // Borda branca: a faixa fica no lado de cima da textura (para onde o bloco aponta); no canto,
                // também no lado esquerdo (anti-horário de quem aponta).
                if (l && f) s = p.facing(Aeroporto.HELIPAD_CORNER.get(), 'L');
                else if (r && f) s = p.facing(Aeroporto.HELIPAD_CORNER.get(), 'B');
                else if (r && b) s = p.facing(Aeroporto.HELIPAD_CORNER.get(), 'R');
                else if (l && b) s = p.facing(Aeroporto.HELIPAD_CORNER.get(), 'F');
                else if (f) s = p.facing(Aeroporto.HELIPAD_EDGE.get(), 'B');
                else if (b) s = p.facing(Aeroporto.HELIPAD_EDGE.get(), 'F');
                else if (l) s = p.facing(Aeroporto.HELIPAD_EDGE.get(), 'L');
                else if (r) s = p.facing(Aeroporto.HELIPAD_EDGE.get(), 'R');
                // "H": hastes ao longo de z (a faixa fica do lado direito da textura, então aponta para dentro).
                else if (x == -1 && Math.abs(dz) <= 1) s = p.facing(Aeroporto.HELIPAD_H_SIDE.get(), 'F');
                else if (x == 1 && Math.abs(dz) <= 1) s = p.facing(Aeroporto.HELIPAD_H_SIDE.get(), 'B');
                else if (x == 0 && dz == 0) s = p.facing(Aeroporto.HELIPAD_H_CENTER.get(), 'F');
                else s = pad;
                p.put(x, 0, z, s);
                for (int y = 1; y <= wall; y++) p.put(x, y, z, air);
            }
        }
        BlockState green = block("edge_light_green").defaultBlockState();
        int[][] lights = {{-half, 0}, {half, 0}, {-half, back}, {-half, mid}, {half, mid}, {0, 0}, {0, back}};
        for (int[] at : lights) p.put(at[0], 1, at[1], green);
        p.put(half, 1, back, Aeroporto.HELIPORT_BEACON.get().defaultBlockState());
    }

    /** O que já está no lugar deixa montar ali? */
    static boolean clear(Level level, BlockPos pos, BlockState existing, boolean ground, @Nullable Player player) {
        if (level.isOutsideBuildHeight(pos)) return false;
        if (player != null && !level.mayInteract(player, pos)) return false;
        if (ground) return !existing.hasBlockEntity() && existing.getDestroySpeed(level, pos) >= 0;
        return existing.isAir() || existing.canBeReplaced() || existing.is(BlockTags.LEAVES);
    }

    /** Monta. Se algo estiver no caminho, não mexe em nada e devolve onde está o problema. */
    public List<BlockPos> build(ServerLevel level, BlockPos origin, Direction forward, @Nullable Player player) {
        Plan p = plan(origin, forward);
        List<BlockPos> blocked = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> e : p.blocks.entrySet()) {
            BlockPos pos = e.getKey();
            BlockState existing = level.getBlockState(pos);
            if (existing == e.getValue()) continue;
            if (!clear(level, pos, existing, pos.getY() == origin.getY(), player)) blocked.add(pos);
        }
        if (!blocked.isEmpty()) return blocked;
        // Fundação onde o terreno é mais baixo que o piso.
        BlockState base = Blocks.GRAY_CONCRETE.defaultBlockState();
        for (BlockPos g : p.ground) {
            BlockPos below = g.below();
            for (int i = 0; i < FOUNDATION && !level.isOutsideBuildHeight(below); i++, below = below.below()) {
                BlockState s = level.getBlockState(below);
                if (!(s.isAir() || s.canBeReplaced() || s.is(BlockTags.LEAVES)) || s.hasBlockEntity()) break;
                level.setBlock(below, base, Block.UPDATE_CLIENTS);
            }
        }
        for (Map.Entry<BlockPos, BlockState> e : p.blocks.entrySet()) {
            if (level.getBlockState(e.getKey()) != e.getValue()) level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS);
        }
        return blocked;
    }
}
