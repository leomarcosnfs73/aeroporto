package com.aeroporto.aircraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/** Item que coloca a aeronave no chão, de frente para onde o jogador olha. */
public class AircraftItem extends Item {
    private final Supplier<? extends EntityType<? extends AircraftEntity>> type;

    private final String paletteGroup;

    public AircraftItem(Supplier<? extends EntityType<? extends AircraftEntity>> type, String paletteGroup, Properties props) {
        super(props);
        this.type = type;
        this.paletteGroup = paletteGroup;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (ctx.getClickedFace() != Direction.UP) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        AircraftEntity aircraft = type.get().create(level);
        if (aircraft == null) return InteractionResult.FAIL;
        Vec3 at = ctx.getClickLocation();
        Player player = ctx.getPlayer();
        aircraft.moveTo(at.x, at.y, at.z, player != null ? player.getYRot() : 0F, 0F);
        if (!level.noCollision(aircraft, aircraft.getBoundingBox())) {
            if (player != null) player.displayClientMessage(Component.translatable("aeroporto.aircraft.no_space"), true);
            return InteractionResult.FAIL;
        }
        // Item que já foi uma aeronave volta com a mesma pintura; item novo sorteia uma.
        CompoundTag tag = ctx.getItemInHand().getTag();
        aircraft.setPalette(tag != null && tag.contains("Palette") ? tag.getInt("Palette")
                : level.random.nextInt(aircraft.paletteCount()));
        aircraft.loadFromItem(tag);
        if (player != null) {
            player.displayClientMessage(Component.translatable("aeroporto.aircraft.palette",
                    Component.translatable(aircraft.paletteKey())), true);
        }
        level.addFreshEntity(aircraft);
        level.gameEvent(player, GameEvent.ENTITY_PLACE, at);
        if (player == null || !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    /** Ficha técnica do tipo (lida uma vez, para mostrar estrutura/combustível em %). */
    @Nullable
    private AircraftSpec spec;

    @Nullable
    private AircraftSpec spec(@Nullable Level level) {
        if (spec == null && level != null) {
            AircraftEntity probe = type.get().create(level);
            if (probe != null) spec = probe.spec();
        }
        return spec;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        tooltip.add(tag != null && tag.contains("Palette")
                ? Component.translatable("aeroporto.aircraft.palette",
                        Component.translatable("aeroporto.palette." + paletteGroup + "." + tag.getInt("Palette"))).withStyle(ChatFormatting.GOLD)
                : Component.translatable("aeroporto.aircraft.palette_random").withStyle(ChatFormatting.GOLD));
        if (tag != null && tag.contains("Health") && spec(level) != null) {
            {
                int health = Math.round(100F * tag.getFloat("Health") / spec.maxHealth());
                int fuel = Math.round(100F * tag.getInt("Fuel") / spec.maxFuel());
                tooltip.add(Component.translatable("aeroporto.aircraft.condition", health, fuel)
                        .withStyle(health < 30 ? ChatFormatting.RED : ChatFormatting.GREEN));
            }
        }
        tooltip.add(Component.translatable("aeroporto.aircraft.tip_place").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("aeroporto.aircraft.tip_fuel").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("aeroporto.aircraft.tip_repair").withStyle(ChatFormatting.GRAY));
    }
}
