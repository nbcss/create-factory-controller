package io.github.nbcss.createfactorycontroller.content.gui.widget;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.AddressEditBox;
import com.simibubi.create.content.trains.station.NoShadowFontWrapper;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.nbcss.createfactorycontroller.mixin.AddressEditBoxAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.stream.Stream;

@OnlyIn(Dist.CLIENT)
public class ControllerAddressEditBox extends AddressEditBox {

    public static final int MAX_LENGTH = 100;

    public ControllerAddressEditBox(Screen screen, int x, int y, int width, int height) {
        super(screen, new NoShadowFontWrapper(Minecraft.getInstance().font), x, y, width, height, false);
        setMaxLength(MAX_LENGTH);
        setBordered(false);
        setTextColor(0x555555);
    }

    @Override
    public void renderWidget(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        boolean noSuggestions = ((AddressEditBoxAccessor) this).cfc$getDestinationSuggestions().isEmpty();
        super.renderWidget(gfx, noSuggestions ? Integer.MIN_VALUE : mouseX, noSuggestions ? Integer.MIN_VALUE : mouseY,
                partialTick);
        int itemX = getX() + width + 4, itemY = getY() - 4;
        if (!noSuggestions) gfx.renderItem(AllBlocks.CLIPBOARD.asStack(), itemX, itemY);
        if (mouseX < itemX || mouseX >= itemX + 16 || mouseY < itemY || mouseY >= itemY + 16) return;
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null) return;
        screen.setTooltipForNextRenderPass(Stream.of(
                CreateLang.translate("gui.address_box.clipboard_tip").color(ScrollInput.HEADER_RGB).component(),
                CreateLang.translate("gui.address_box.clipboard_tip_1").style(ChatFormatting.GRAY).component(),
                CreateLang.translate("gui.address_box.clipboard_tip_2").style(ChatFormatting.GRAY).component(),
                CreateLang.translate("gui.address_box.clipboard_tip_3").style(ChatFormatting.GRAY).component(),
                CreateLang.translate("gui.address_box.clipboard_tip_4").style(ChatFormatting.DARK_GRAY).component())
                .map(Component::getVisualOrderText).toList());
    }
}
