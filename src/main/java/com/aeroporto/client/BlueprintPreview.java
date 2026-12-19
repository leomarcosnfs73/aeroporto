package com.aeroporto.client;

import com.aeroporto.blueprint.Blueprint;
import com.aeroporto.blueprint.BlueprintItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;

/** Com uma planta na mão, desenha o contorno da construção no chão mirado (amarelo = lado da entrada). */
final class BlueprintPreview {
    private static final DustParticleOptions EDGE = new DustParticleOptions(new Vector3f(0.35F, 0.65F, 1F), 1F);
    private static final DustParticleOptions ENTRANCE = new DustParticleOptions(new Vector3f(1F, 0.85F, 0.2F), 1F);

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.isPaused() || mc.player.tickCount % 4 != 0) return;
        Blueprint bp = held(mc.player.getItemInHand(InteractionHand.MAIN_HAND));
        if (bp == null) bp = held(mc.player.getItemInHand(InteractionHand.OFF_HAND));
        if (bp == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos origin = Blueprint.groundAt(mc.level, hit.getBlockPos());
        Blueprint.Plan plan = bp.plan(origin, mc.player.getDirection());
        int half = bp.width() / 2, back = bp.depth() - 1;
        for (int x = -half; x <= half; x++) {
            for (int z = 0; z <= back; z++) {
                if (Math.abs(x) != half && z != 0 && z != back) continue;
                BlockPos p = plan.at(x, 1, z);
                mc.level.addParticle(z == 0 ? ENTRANCE : EDGE, p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5, 0, 0, 0);
            }
        }
    }

    private static Blueprint held(ItemStack stack) {
        return stack.getItem() instanceof BlueprintItem bi ? bi.blueprint() : null;
    }
}
