package com.aeroporto.blueprint;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Planta: clicando no chão, monta a construção padrão à frente do jogador (e é gasta, fora do criativo). */
public class BlueprintItem extends Item {
    private final Blueprint blueprint;

    public BlueprintItem(Blueprint blueprint, Properties props) {
        super(props);
        this.blueprint = blueprint;
    }

    public Blueprint blueprint() {
        return blueprint;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        Player player = ctx.getPlayer();
        BlockPos origin = Blueprint.groundAt(level, ctx.getClickedPos());
        List<BlockPos> blocked = blueprint.build((ServerLevel) level, origin, ctx.getHorizontalDirection(), player);
        if (!blocked.isEmpty()) {
            ServerLevel server = (ServerLevel) level;
            for (BlockPos b : blocked.subList(0, Math.min(60, blocked.size()))) {
                server.sendParticles(ParticleTypes.ANGRY_VILLAGER, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 1, 0, 0, 0, 0);
            }
            BlockPos first = blocked.get(0);
            if (player != null) player.displayClientMessage(Component.translatable("aeroporto.blueprint.blocked",
                    blocked.size(), first.getX(), first.getY(), first.getZ()).withStyle(ChatFormatting.RED), false);
            return InteractionResult.FAIL;
        }
        level.playSound(null, origin, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8F, 1.2F);
        if (player != null) {
            player.displayClientMessage(Component.translatable("aeroporto.blueprint.built").withStyle(ChatFormatting.GREEN), true);
            if (!player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("aeroporto.blueprint." + blueprint.id() + ".fits").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("aeroporto.blueprint.size", blueprint.width(), blueprint.depth(),
                blueprint.height()).withStyle(ChatFormatting.GRAY));
        for (int i = 1; i <= 3; i++) tooltip.add(Component.translatable("aeroporto.blueprint.tip" + i).withStyle(ChatFormatting.GRAY));
    }
}
