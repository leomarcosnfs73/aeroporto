package com.aeroporto.door;

import com.aeroporto.Aeroporto;
import com.aeroporto.block.HangarDoorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

/**
 * Anima o portão de hangar trocando uma fileira de painéis a cada {@link #ROW_DELAY} ticks.
 * O estado (aberto/fechado) fica salvo nos próprios blocos; só a animação em andamento vive na memória.
 */
@Mod.EventBusSubscriber(modid = Aeroporto.MODID)
public final class HangarDoorScheduler {
    public static final int ROW_DELAY = 4;
    public static final int MAX_PANELS = 2048;

    private record Job(ServerLevel level, Set<BlockPos> all, List<List<BlockPos>> steps, boolean open, int[] state) {}

    private static final List<Job> JOBS = new ArrayList<>();

    private HangarDoorScheduler() {}

    /** Painéis conectados no mesmo plano (cima, baixo e para os lados ao longo do eixo do portão). */
    public static Set<BlockPos> collect(ServerLevel level, BlockPos origin) {
        BlockState start = level.getBlockState(origin);
        if (!(start.getBlock() instanceof HangarDoorBlock)) return Collections.emptySet();
        Direction.Axis axis = start.getValue(HangarDoorBlock.AXIS);
        Direction[] dirs = axis == Direction.Axis.X
                ? new Direction[]{Direction.UP, Direction.DOWN, Direction.EAST, Direction.WEST}
                : new Direction[]{Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH};
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(origin.immutable());
        queue.add(origin.immutable());
        while (!queue.isEmpty() && seen.size() < MAX_PANELS) {
            BlockPos p = queue.poll();
            for (Direction d : dirs) {
                BlockPos n = p.relative(d);
                if (!seen.contains(n) && HangarDoorBlock.sameDoor(level.getBlockState(n), axis)) {
                    seen.add(n);
                    queue.add(n);
                }
            }
        }
        return seen;
    }

    public static void onPowerChanged(ServerLevel level, BlockPos pos) {
        Set<BlockPos> door = collect(level, pos);
        boolean anyPowered = door.stream().anyMatch(p -> level.getBlockState(p).getValue(HangarDoorBlock.POWERED));
        boolean open = level.getBlockState(pos).getValue(HangarDoorBlock.OPEN);
        if (anyPowered != open) start(level, door, anyPowered);
    }

    public static void start(ServerLevel level, BlockPos origin, boolean open) {
        start(level, collect(level, origin), open);
    }

    private static void start(ServerLevel level, Set<BlockPos> door, boolean open) {
        if (door.isEmpty()) return;
        JOBS.removeIf(j -> j.level == level && !Collections.disjoint(j.all, door));

        List<BlockPos> tops = new ArrayList<>();
        TreeMap<Integer, List<BlockPos>> rows = new TreeMap<>();
        for (BlockPos p : door) {
            if (level.getBlockState(p).getValue(HangarDoorBlock.TOP)) tops.add(p);
            else rows.computeIfAbsent(p.getY(), y -> new ArrayList<>()).add(p);
        }
        List<List<BlockPos>> steps = new ArrayList<>();
        if (open) {
            steps.add(tops);                       // o topo vira rolo primeiro
            steps.addAll(rows.values());           // depois recolhe de baixo para cima
        } else {
            List<List<BlockPos>> down = new ArrayList<>(rows.values());
            Collections.reverse(down);             // desce de cima para baixo
            steps.addAll(down);
            steps.add(tops);                       // e por último o rolo volta a ser painel
        }
        Job job = new Job(level, door, steps, open, new int[]{0, 0});
        JOBS.add(job);
        step(job);
    }

    /** Aplica o próximo passo; retorna true quando terminou. */
    private static boolean step(Job job) {
        int index = job.state[0];
        if (index >= job.steps.size()) return true;
        List<BlockPos> row = job.steps.get(index);
        BlockPos sound = null;
        for (BlockPos p : row) {
            BlockState s = job.level.getBlockState(p);
            if (s.getBlock() instanceof HangarDoorBlock && s.getValue(HangarDoorBlock.OPEN) != job.open) {
                job.level.setBlock(p, s.setValue(HangarDoorBlock.OPEN, job.open), Block.UPDATE_CLIENTS);
                if (sound == null) sound = middle(row);
            }
        }
        if (sound != null) {
            job.level.playSound(null, sound, job.open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
                    SoundSource.BLOCKS, 0.7F, 0.55F + job.level.random.nextFloat() * 0.1F);
        }
        job.state[0] = index + 1;
        job.state[1] = ROW_DELAY;
        return job.state[0] >= job.steps.size();
    }

    private static BlockPos middle(List<BlockPos> row) {
        long x = 0, y = 0, z = 0;
        for (BlockPos p : row) { x += p.getX(); y += p.getY(); z += p.getZ(); }
        int n = row.size();
        return new BlockPos((int) (x / n), (int) (y / n), (int) (z / n));
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.level.isClientSide || JOBS.isEmpty()) return;
        Iterator<Job> it = JOBS.iterator();
        while (it.hasNext()) {
            Job job = it.next();
            if (job.level != event.level) continue;
            if (--job.state[1] > 0) continue;
            if (step(job)) it.remove();
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        JOBS.removeIf(j -> j.level == event.getLevel());
    }
}
