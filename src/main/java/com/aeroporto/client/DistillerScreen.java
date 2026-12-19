package com.aeroporto.client;

import com.aeroporto.Aeroporto;
import com.aeroporto.menu.DistillerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Tela do destilador: seta de progresso, chama acesa e o tanque de AVGAS (passe o mouse para ver os litros). */
public class DistillerScreen extends AbstractContainerScreen<DistillerMenu> {
    @SuppressWarnings("removal")
    private static final ResourceLocation TEXTURE = new ResourceLocation(Aeroporto.MODID, "textures/gui/distiller.png");
    /** Tanque na textura: x, y, largura, altura (por dentro da moldura). */
    private static final int TX = 89, TY = 16, TW = 16, TH = 54;

    public DistillerScreen(DistillerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight);
        if (menu.working()) {
            g.blit(TEXTURE, x + 45, y + 55, 176, 0, 14, 14);                                   // chama
            int w = Math.round(menu.progress() * 22);
            g.blit(TEXTURE, x + 63, y + 35, 176, 14, w, 16);                                   // seta
        }
        int cap = Math.max(1, menu.capacityMl());
        int h = Math.round(menu.tankMl() / (float) cap * TH);
        if (h > 0) g.blit(TEXTURE, x + TX, y + TY + TH - h, 200, TH - h, TW, h);              // AVGAS
        g.blit(TEXTURE, x + TX, y + TY, 216, 0, TW, TH);                                       // marcas do tanque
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
