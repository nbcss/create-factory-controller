package io.github.nbcss.createfactorycontroller.content.gui.widget;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.AddressEditBox;
import com.simibubi.create.content.trains.station.NoShadowFontWrapper;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.component.connection.TextConnection;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;
import io.github.nbcss.createfactorycontroller.mixin.AddressEditBoxAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;
import java.util.stream.Stream;

@OnlyIn(Dist.CLIENT)
public class ControllerAddressEditBox extends AddressEditBox {

    public ControllerAddressEditBox(Screen screen, int x, int y, int width, int height) {
        super(screen, new NoShadowFontWrapper(Minecraft.getInstance().font), x, y, width, height, false);
        setMaxLength(FactoryControllerBlockEntity.MAX_ADDRESS_LENGTH);
        setBordered(false);
        setTextColor(0x555555);
        setTextColorUneditable(TextConnection.COLOR);
    }

    /** While TEXT inputs own the address, locks the box and follows {@code address}. */
    public void updateManaged(boolean managed, String address) {
        active = !managed;
        setEditable(!managed);
        if (!managed) return;
        if (isFocused()) setFocused(false);
        if (!getValue().equals(address)) setValue(address);
    }

    public boolean isManaged() { return !active; }

    public List<FormattedCharSequence> managedTooltip(Component title) {
        return TooltipBuilder.of(Minecraft.getInstance().font)
                .line(title)
                .line(Component.literal("'" + getValue() + "'").withStyle(ChatFormatting.GRAY))
                .line(Component.translatable("createfactorycontroller.gui.auto_managed", TextConnection.TYPE.displayName().getString())
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC))
                .build();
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
