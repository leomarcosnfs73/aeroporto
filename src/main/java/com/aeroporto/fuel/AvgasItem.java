package com.aeroporto.fuel;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Galão de AVGAS: abastece as aeronaves (e devolve o galão vazio). Também queima em fornalha e no Immersive Aircraft. */
public class AvgasItem extends Item {
    public AvgasItem(Properties props) {
        super(props);
    }

    @Override
    public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> type) {
        return Avgas.BURN_TIME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("aeroporto.avgas.tip1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("aeroporto.avgas.tip2").withStyle(ChatFormatting.GRAY));
    }
}
