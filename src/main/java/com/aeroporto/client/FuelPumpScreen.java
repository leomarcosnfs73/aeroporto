package com.aeroporto.client;

import com.aeroporto.Aeroporto;
import com.aeroporto.menu.FuelPumpMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Tela da bomba: reservatório grande de AVGAS com os litros escritos, e os slots de galões. */
public class FuelPumpScreen extends AbstractContainerScreen<FuelPumpMenu> {
    @SuppressWarnings("removal")
    private static final ResourceLocation TEXTURE = new ResourceLocation(Aeroporto.MODID, "textures/gui/fuel_pump.png");
    /** Reservatório na textura (por dentro da moldura). */
    static final int TX = 26, TY = 16, TW = 80, TH = 54;

    public FuelPumpScreen(FuelPumpMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight);
        int cap = Math.max(1, menu.capacityMl());
        int h = (int) Math.ceil(menu.tankMl() / (double) cap * TH);
        if (h > 0) g.blit(TEXTURE, x + TX, y + TY + TH - h, 0, 166 + TH - h, TW, h);        // AVGAS
        g.blit(TEXTURE, x + TX, y + TY, 80, 166, TW, TH);                                   // marcas
        if (menu.pumping()) g.blit(TEXTURE, x + 112, y + 36, 176, 0, 14, 14);                 // bombeando
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        Component liters = Component.translatable("aeroporto.fuel_pump.liters",
                String.format("%.0f", menu.tankMl() / 1000F), menu.capacityMl() / 1000);
        g.drawString(font, liters, TX + (TW - font.width(liters)) / 2, TY + TH / 2 - 4, 0xFFFFFF, true);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        if (mx >= TX && mx < TX + TW && my >= TY && my < TY + TH) {
            g.renderTooltip(font, Component.translatable("aeroporto.distiller.tank",
                    String.format("%.1f", menu.tankMl() / 1000F), menu.capacityMl() / 1000), mouseX, mouseY);
        }
    }
}
