package io.github.nbcss.createfactorycontroller.content.gui.screen.controller;

import io.github.nbcss.createfactorycontroller.content.gui.screen.ScreenSounds;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBlockItem;
import com.simibubi.create.content.trains.station.NoShadowFontWrapper;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import io.github.nbcss.createfactorycontroller.content.component.gauge.GaugeFilterResolver;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import io.github.nbcss.createfactorycontroller.content.render.BatchedBlitter;
import io.github.nbcss.createfactorycontroller.content.render.ComponentRenderingHelper;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import io.github.nbcss.createfactorycontroller.ClientConfig;
import io.github.nbcss.createfactorycontroller.ClientSettings;
import io.github.nbcss.createfactorycontroller.CreateFactoryControllerClient;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerTerminalMenu;
import io.github.nbcss.createfactorycontroller.content.component.*;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionResolver;
import io.github.nbcss.createfactorycontroller.content.gui.GhostPreview;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ConnectionPathResolver;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ControllerSettingScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.NetworkSettingsScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.PanelSyncListener;
import io.github.nbcss.createfactorycontroller.content.gui.screen.blueprint.BlueprintLibraryScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.blueprint.BlueprintPlaceScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.blueprint.BlueprintSaveScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.states.BatchMoveState;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.states.ConnectionModeState;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.states.DragSelectionState;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.states.SearchState;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.states.TargetAnimationState;
import io.github.nbcss.createfactorycontroller.content.gui.widget.CollapsiblePlayerInventory;
import io.github.nbcss.createfactorycontroller.content.gui.widget.ComponentWidgetRegistry;
import io.github.nbcss.createfactorycontroller.content.gui.widget.ConnectedTargetRole;
import io.github.nbcss.createfactorycontroller.content.gui.widget.ConnectionWidget;
import io.github.nbcss.createfactorycontroller.content.gui.widget.HelpButton;
import io.github.nbcss.createfactorycontroller.content.gui.widget.IndicatorColumnWidget;
import io.github.nbcss.createfactorycontroller.content.gui.widget.NetworkSelectorWidget;
import io.github.nbcss.createfactorycontroller.content.gui.widget.GraphicButton;
import io.github.nbcss.createfactorycontroller.content.gui.widget.VirtualComponentWidget;
import io.github.nbcss.createfactorycontroller.content.helper.Rect2i;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;
import io.github.nbcss.createfactorycontroller.content.packet.CycleArrowModePacket;
import io.github.nbcss.createfactorycontroller.content.packet.CycleConnectionArrowModePacket;
import io.github.nbcss.createfactorycontroller.content.packet.CycleOperationModePacket;
import net.minecraft.core.registries.BuiltInRegistries;
import io.github.nbcss.createfactorycontroller.content.render.TiledSpriteRenderer;
import io.github.nbcss.createfactorycontroller.content.render.CustomComponentTooltip;
import io.github.nbcss.createfactorycontroller.content.render.VirtualConnectionRenderer;
import io.github.nbcss.createfactorycontroller.registry.CFCItems;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.ChatFormatting;
import io.github.nbcss.createfactorycontroller.content.packet.AddConnectionPacket;
import io.github.nbcss.createfactorycontroller.content.packet.AttachComponentPacket;
import io.github.nbcss.createfactorycontroller.content.packet.ComponentPressPacket;
import io.github.nbcss.createfactorycontroller.content.packet.SelectTerminalControllerPacket;
import io.github.nbcss.createfactorycontroller.content.packet.UnlinkTerminalControllerPacket;
import io.github.nbcss.createfactorycontroller.content.packet.GaugeSetItemPacket;
import io.github.nbcss.createfactorycontroller.content.packet.BatchMoveComponentPacket;
import io.github.nbcss.createfactorycontroller.content.packet.MoveComponentPacket;
import io.github.nbcss.createfactorycontroller.content.packet.RemoveConnectionPacket;
import io.github.nbcss.createfactorycontroller.content.packet.RenameControllerPacket;
import io.github.nbcss.createfactorycontroller.content.packet.SetAdjacentContainersPacket;
import io.github.nbcss.createfactorycontroller.content.packet.RetuneCarriedPacket;
import io.github.nbcss.createfactorycontroller.content.packet.RemoveComponentPacket;
import io.github.nbcss.createfactorycontroller.content.packet.ReturnCarriedPacket;
import io.github.nbcss.createfactorycontroller.content.packet.PickComponentPacket;
import io.github.nbcss.createfactorycontroller.content.packet.ComponentSupplyAttachPacket;
import io.github.nbcss.createfactorycontroller.content.supply.PlayerInventorySource;
import io.github.nbcss.createfactorycontroller.content.supply.ComponentSupplyCatalog;
import io.github.nbcss.createfactorycontroller.content.supply.ComponentSupplyEntry;
import io.github.nbcss.createfactorycontroller.content.packet.ReverseConnectionPacket;
import io.github.nbcss.createfactorycontroller.content.blueprint.BlueprintPlacement;
import io.github.nbcss.createfactorycontroller.content.blueprint.BlueprintStorage;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.Util;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.resources.metadata.gui.GuiSpriteScaling;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.RoundingMode;
import org.joml.Vector2d;
import org.joml.Vector2dc;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2i;
import org.lwjgl.glfw.GLFW;

import java.util.*;

@IPNIgnore
public class FactoryControllerScreen extends AbstractSimiContainerScreen<FactoryControllerMenu>
        implements PanelSyncListener {
    // Responsive sizing — all in GUI-scaled pixels.
    private static final int VERTICAL_MARGIN = 10;
    private static final int MIN_IMAGE_W = 215;
    private static final int MIN_IMAGE_H = 200;
    // package visible for other overlays
    static final int CANVAS_SIDE_PADDING = 9;
    static final int CANVAS_TOP_PADDING = 16;
    static final int CANVAS_BOTTOM_PADDING = 9;
    private static final int CANVAS_COMPONENT_SIZE = 16;

    private static final int BOARD_MIN_PX = -FactoryControllerBlockEntity.BOARD_LIMIT * CANVAS_COMPONENT_SIZE;
    private static final int BOARD_MAX_PX = (FactoryControllerBlockEntity.BOARD_LIMIT + 1) * CANVAS_COMPONENT_SIZE;

    // Canvas view state
    private static final int MAX_ZOOM_LEVEL = 10;
    private static final int MIN_ZOOM_LEVEL = -20;
    // On-screen pan speed (px per second) when holding a movement key.
    private static final double KEY_PAN_SPEED = 160.0;
    /** Wall-clock time (ms) of the previous keyboard-pan frame; 0 until the first frame. */
    private long lastPanFrameMs = 0;
    /** Movement (pan) keys whose press actually reached this screen */
    private final java.util.Set<Integer> heldPanKeys = new java.util.HashSet<>();
    private final Viewport.ObservableViewport viewport = new Viewport.ObservableViewport();


    /** Session-only (never serialized) per-controller camera memory: reopening a controller restores its last
     *  pan/zoom. Keyed by dimension + block position (see {@link #viewKey()}); cleared on disconnect / restart. */
    private static final Cache<String, Viewport> VIEW_CACHE = CacheBuilder.newBuilder()
            .maximumSize(64).concurrencyLevel(1).build();

    /** Drops all cached camera views — called on disconnect so a different world/server starts clean. */
    public static void clearViewCache() {
        VIEW_CACHE.invalidateAll();
    }

    /** Session-cache key: dimension id + controller position (e.g. {@code minecraft:overworld@10, 64, -20}). */
    private String viewKey() {
        // A terminal may view a controller in another dimension; prefer the controller's own dimension.
        var controllerDim = menu.activeControllerDimension();
        var level = Minecraft.getInstance().level;
        String dim = controllerDim != null ? controllerDim.location().toString()
                : level != null ? level.dimension().location().toString() : "?";
        return dim + "@" + menu.controllerPos.toShortString();
    }

    @Nullable private CollapsiblePlayerInventory playerInventory = null;
    private final ComponentSupplyCursor componentSupplyCursor = new ComponentSupplyCursor();
    /** Count tint for a held phantom with no stock to place (ChatFormatting.RED). */
    private static final int UNAVAILABLE_COUNT_COLOR = 0xFFFF5555;

    // Settings button (top-right of the board); opens the client-side background-picker overlay.
    private static final int SETTINGS_BTN_W = 23;
    private static final int SETTINGS_BTN_H = 24;
    private static final ResourceLocation SETTINGS_BTN_SPRITE =
            ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/tool_bar/settings");
    private static final ResourceLocation SETTINGS_BTN_HOVER_SPRITE =
            ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/tool_bar/settings_hover");
    private static final ResourceLocation BP_OPEN_BTN_SPRITE =
            ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/tool_bar/bp_open");
    private static final ResourceLocation BP_OPEN_BTN_HOVER_SPRITE =
            ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/tool_bar/bp_open_hover");
    private static final ResourceLocation BP_SAVE_BTN_SPRITE =
            ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/tool_bar/bp_save");
    private static final ResourceLocation BP_SAVE_BTN_HOVER_SPRITE =
            ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/tool_bar/bp_save_hover");
    @Nullable private GraphicButton settingsButton = null;
    @Nullable private GraphicButton blueprintLoadButton = null;
    @Nullable private GraphicButton blueprintSaveButton = null;
    @Nullable private HelpButton helpButton = null;
    /** Left-edge controller tabs; non-null only for a terminal (hidden while it has no links). */
    @Nullable private TerminalTabStrip tabStrip = null;

    // Decorative controller block model in the board's bottom-left corner (purely cosmetic).
    private static final int CONTROLLER_MODEL_SCALE = 4;

    private static final ResourceLocation BACKGROUND_TEXTURE_PATH = ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "textures/gui/controller_background/");
    private static final ResourceLocation FRAME_SPRITE = ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/frame");
    // Reticle drawn over the gauge being acted on (connect/relocate). White 16×16 source, tinted.
    private static final ResourceLocation TARGET_SPRITE = ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/target/regular");
    private static final ResourceLocation TARGET_HALF_1_SPRITE = ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/target/half_1");
    private static final ResourceLocation TARGET_HALF_2_SPRITE = ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/target/half_2");
    // Edit-name cue drawn after the controller name when idle (indicator only). 9×9 sprite.
    private static final ResourceLocation RENAME_BUTTON_SPRITE = ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/rename_button");
    private static final int RENAME_BUTTON_SIZE = 9;
    // Top-left status icons: capacity (count/max) and zoom (xN), drawn right of the network selector.
    private static final ResourceLocation CAPACITY_ICON = ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/capacity_icon");
    private static final int CAPACITY_ICON_SIZE = 8;
    private static final ResourceLocation ZOOM_ICON = ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/zoom_icon");
    private static final int ZOOM_ICON_SIZE = 10;
    // Interaction state
    @Nullable private VirtualComponentPosition hoveredPosition = null;
    @Nullable private ConnectionWidget hoveredConn = null;
    @Nullable private Connection selectedConnection = null;
    // All wires under the cursor this frame (after carried-item / pass-through filters), in stable order.
    private final List<ConnectionWidget> hoverHits = new ArrayList<>();
    /** Wall-clock deadline for the current connection tooltip; max value means no connection is hovered. */
    private long connTooltipShowAtMs = Long.MAX_VALUE;
    private boolean connArrowLocked = false;
    // Last cursor position seen by render()
    private int lastMouseX, lastMouseY;

    private final ComponentRenderingHelper componentRenderingHelper = new ComponentRenderingHelper();
    private final TargetAnimationState targetAnimations = new TargetAnimationState();

    private final Map<VirtualComponentPosition, VirtualComponentWidget> componentWidgets = new LinkedHashMap<>();

    private final ConnectionModeState connectionMode = new ConnectionModeState();
    @Nullable private VirtualComponentPosition pendingRelocateTarget = null;
    @Nullable private BlueprintPlacement pendingPlacement = null;
    /** The component this client is holding down; released on mouse-up, screen close or retarget. */
    @Nullable private VirtualComponentPosition heldPress = null;
    /** Long-lived mode prompt (connect / relocate / placement), one entry per line; empty = none. */
    private List<Component> persistentActionPrompt = List.of();
    /** Most recent transient result/chime. */
    @Nullable private Component temporaryActionPrompt = null;
    /** Wall-clock expiry of {@link #temporaryActionPrompt}; it fades during its final second. */
    private long temporaryActionPromptExpiry = 0;

    //pan dragging state
    private boolean isDragging = false;
    private boolean panMoved = false;
    private boolean clearSelectionOnPanClick = false;
    private double panStartX, panStartY;

    // ── Selection mode (client-only) ─────────────────────────────────────────
    /** Components currently marked "selected" (gold reticle). Client-only; never serialized or synced. */
    private final Set<VirtualComponentPosition> selected = new LinkedHashSet<>();
    // Drag-selection origin is stored in canvas-world coordinates so pan, zoom, or GUI resizing cannot move it.
    @Nullable private DragSelectionState dragSelection = null;
    // Batch relocate drag (normal mode, started by pressing a selected component).
    private final BatchMoveState batchMove = new BatchMoveState();

    // Cached translucent preview of the components a relocate/batch-move would shift (rebuilt when the moving set
    // changes or the board re-syncs); rendered each frame under the current move delta.
    @Nullable private GhostPreview movePreview = null;
    @Nullable private Set<VirtualComponentPosition> movePreviewKey = null;

    // Network selector widget
    private NetworkSelectorWidget networkSelector;
    private IndicatorColumnWidget indicatorColumn;

    @Nullable private Rect2i capacityLabelBounds = null;
    @Nullable private Rect2i zoomLabelBounds = null;
    @Nullable private Rect2i nameAreaBounds = null;

    private static final int NAME_COLOR = 0x582424;
    /** {@link #search}'s box. JEI finds a screen's text fields by reflection over its EditBox fields: without this one it
     *  takes search typing as hotkeys, and when its own search blurs it focuses the first such field, so declared first. */
    @Nullable private EditBox searchBox;
    @Nullable private EditBox nameBox;

    private final SearchState search = new SearchState(componentWidgets::values, componentWidgets::get, this::centreOn, box -> {
        if (nameBox != null && nameBox.isFocused()) commitName();
        setFocused(box);
    }, () -> new Vector2d(viewport.getCenter()).div(CANVAS_COMPONENT_SIZE));

    public FactoryControllerScreen(FactoryControllerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        // Restore this controller's last-session pan/zoom (clampView in init() re-fits it to the window).
        viewport.changedEvent.add(this::onViewportChanged);
        viewport.set(Optional.ofNullable(VIEW_CACHE.getIfPresent(viewKey())).orElseGet(Viewport::new));
        // Play controller UI open SFX when the screen is constructed.
        ScreenSounds.controllerOpen();
    }

    /** No keyboard initial focus: after the last input was a key (e.g. typing in JEI's search, then opening its
     *  config screen), vanilla would Tab-focus the first child on every rebuild, which is the search box. */
    @Override
    protected void setInitialFocus() {}

    @Override
    protected void init() {
        Window window = Minecraft.getInstance().getWindow();
        int scaledW = window.getGuiScaledWidth();
        int scaledH = window.getGuiScaledHeight();

        int imageW = Math.max(MIN_IMAGE_W, scaledW - 2 * ClientConfig.controllerScreenSideMargin());
        int imageH = Math.max(MIN_IMAGE_H, scaledH - 2 * VERTICAL_MARGIN);

        setWindowSize(imageW, imageH);
        setWindowOffset(0, 0);

        super.init();

        clampView();   // window size changed → keep the pan inside the board

        rebuildGaugeWidgets();

        if (playerInventory == null)
            playerInventory = new CollapsiblePlayerInventory(menu, font, playerInventoryTitle, this,
                    ClientSettings.componentSupplyMode());
        playerInventory.layout(leftPos, topPos, imageWidth, scaledH);
        returnRealCarriedInComponentSupply();   // e.g. a stack picked up in a sub-screen that shows the real inventory
        addWidget(playerInventory);

        if (settingsButton != null) removeWidget(settingsButton);
        settingsButton = new GraphicButton(settingsButtonX(), settingsButtonY(), SETTINGS_BTN_W, SETTINGS_BTN_H,
                () -> {
                    clearSelection();   // entering an overlay clears the selection
                    Minecraft.getInstance().setScreen(new ControllerSettingScreen(this));
                    return true;
                })
                .addGraphic(GraphicButton.DISPLAY_NORMAL, SETTINGS_BTN_SPRITE)
                .addGraphic(GraphicButton.DISPLAY_HOVER, SETTINGS_BTN_HOVER_SPRITE)
                .addTooltip(Component.translatable("createfactorycontroller.gui.controller_settings"));
        addWidget(settingsButton);

        if (blueprintLoadButton != null) removeWidget(blueprintLoadButton);
        blueprintLoadButton = new GraphicButton(settingsButtonX(), blueprintButtonY(), SETTINGS_BTN_W, SETTINGS_BTN_H,
                () -> {
                    Minecraft.getInstance().setScreen(new BlueprintLibraryScreen(this));
                    return true;
                })
                .addGraphic(GraphicButton.DISPLAY_NORMAL, BP_OPEN_BTN_SPRITE)
                .addGraphic(GraphicButton.DISPLAY_HOVER, BP_OPEN_BTN_HOVER_SPRITE)
                .addTooltip(Component.translatable("createfactorycontroller.gui.blueprint.load_blueprint"));
        addWidget(blueprintLoadButton);

        if (blueprintSaveButton != null) removeWidget(blueprintSaveButton);
        blueprintSaveButton = new GraphicButton(settingsButtonX(), blueprintButtonY(), SETTINGS_BTN_W, SETTINGS_BTN_H,
                () -> {
                    Minecraft.getInstance().setScreen(new BlueprintSaveScreen(this, new LinkedHashSet<>(selected)));
                    return true;
                })
                .addGraphic(GraphicButton.DISPLAY_NORMAL, BP_SAVE_BTN_SPRITE)
                .addGraphic(GraphicButton.DISPLAY_HOVER, BP_SAVE_BTN_HOVER_SPRITE)
                .addTooltip(Component.translatable("createfactorycontroller.gui.blueprint.save_blueprint"));
        addWidget(blueprintSaveButton);
        updateBlueprintButtonVisibility();

        // Rebuild the rename field at the new layout, preserving any in-progress edit across resize.
        String currentName = nameBox != null ? nameBox.getValue() : menu.controllerName;
        boolean wasFocused = nameBox != null && nameBox.isFocused();
        nameBox = new EditBox(new NoShadowFontWrapper(font),
                leftPos + 10, topPos + 4, imageWidth - 20, 10, Component.empty());
        nameBox.setMaxLength(FactoryControllerBlockEntity.MAX_NAME_LENGTH);
        nameBox.setBordered(false);
        nameBox.setTextColor(NAME_COLOR);
        nameBox.setValue(currentName);
        if (wasFocused) nameBox.setFocused(true);
        addWidget(nameBox);

        // Centred on the settings sprite's body (its bottom 2 rows are drop shadow).
        searchBox = search.layout(font, settingsButtonX() - 2, settingsButtonY());
        addWidget(searchBox);

        if (helpButton != null) removeWidget(helpButton);
        helpButton = new HelpButton(leftPos + imageWidth - HelpButton.WIDTH - 5, topPos + 3,
                "brass", "dashboard.html");
        addWidget(helpButton);

        int selectorX = leftPos + CANVAS_SIDE_PADDING + 6;
        int selectorY = topPos + CANVAS_TOP_PADDING + 6;
        if (networkSelector == null)
            networkSelector = new NetworkSelectorWidget(selectorX, selectorY, menu, this::heldStack,
                    this::componentSupplyTuneOptions, this::retuneCarried, this::onNetworkSelected);
        else
            networkSelector.setPosition(selectorX, selectorY);
        if (indicatorColumn == null)
            indicatorColumn = new IndicatorColumnWidget(selectorX, selectorY, menu);
        else
            indicatorColumn.refresh();
        indicatorColumn.setPosition(
                selectorX,
                selectorY + 28);

        if (menu instanceof FactoryControllerTerminalMenu) {
            if (tabStrip != null)
                removeWidget(tabStrip);
            else
                tabStrip = new TerminalTabStrip(
                        index -> PacketDistributor.sendToServer(new SelectTerminalControllerPacket(index)),
                        index -> PacketDistributor.sendToServer(new UnlinkTerminalControllerPacket(index)),
                        menu::controllerDisplayName);
            tabStrip.anchor(leftPos, topPos);
            refreshTabStrip();
            addWidget(tabStrip);
        }

        lastPanFrameMs = 0;
        heldPanKeys.clear();
        applySignalState();
    }

    /** Syncs the terminal tab strip with the menu's links / selected index. */
    private void refreshTabStrip() {
        if (tabStrip != null && menu instanceof FactoryControllerTerminalMenu term)
            tabStrip.setLinks(term.links, term.activeIndex);
    }

    /**
     * Applies a terminal state push (a tab switch/unlink retarget, or the controller going live / dropping out)
     * to this open screen without reopening the menu, so the cursor keeps its place.
     */
    public void applyTerminalState(Runnable apply, boolean retarget) {
        releaseHeldPress();
        if (retarget) VIEW_CACHE.put(viewKey(), new Viewport(viewport));
        apply.run();

        clearSelection();
        connectionMode.clear();
        pendingRelocateTarget = null;
        abortBlueprintPlacement();
        clearPersistentPrompt();
        hoveredConn = null;
        selectedConnection = null;
        connArrowLocked = false;

        if (retarget) {
            // Each controller keeps its own camera, like reopening it would.
            viewport.set(Optional.ofNullable(VIEW_CACHE.getIfPresent(viewKey())).orElseGet(Viewport::new));
        }
        if (nameBox != null) {
            nameBox.setFocused(false);
            nameBox.setValue(menu.controllerName);
        }
        refreshTabStrip();
        applySignalState();
        onPanelSync();
    }

    /** Shows or hides the live-controller UI (player inventory, rename field) to match the terminal's signal.
     *  Without one, a carried item goes back to the inventory — there is nowhere to put it. */
    private void applySignalState() {
        boolean signal = menu.hasSignal();
        if (playerInventory != null) playerInventory.setHidden(!signal);
        if (nameBox != null) {
            nameBox.visible = nameBox.active = signal;
            if (!signal) nameBox.setFocused(false);
        }
        search.setAvailable(signal);
        if (!signal) {
            heldPanKeys.clear();
            isDragging = false;
            componentSupplyCursor.release();
            if (!menu.getCarried().isEmpty()) PacketDistributor.sendToServer(ReturnCarriedPacket.DROP_OVERFLOW);
        }
    }

    /** Sends the edited controller name to the server (if changed) and leaves edit mode. */
    private void commitName() {
        if (nameBox == null) return;
        nameBox.setFocused(false);
        collapseNameSelection();
        String value = nameBox.getValue().strip();
        if (value.equals(menu.controllerName)) return;
        menu.controllerName = value;
        PacketDistributor.sendToServer(new RenameControllerPacket(menu.controllerPos, value));
    }

    private void collapseNameSelection() {
        if (nameBox == null) return;
        nameBox.setCursorPosition(nameBox.getValue().length());
        nameBox.setHighlightPos(nameBox.getCursorPosition());
    }

    private void onNetworkSelected(@Nullable UUID network) {
        MutableComponent message = network == null
                ? Component.translatable("createfactorycontroller.gui.prompt.no_selected_network")
                : Component.translatable("createfactorycontroller.gui.prompt.selected_network", menu.networkName(network));
        setTimedPrompt(message.withStyle(ChatFormatting.WHITE), 3000);
    }

    private void retuneCarried(boolean clear, @Nullable UUID network) {
        if (componentSupplyCursor.isHolding()) {
            componentSupplyCursor.retune(clear ? null : network);
            return;
        }
        ItemStack carried = menu.getCarried();
        if (!ComponentRegistry.containsNetworkItem(carried)) return;
        RetuneCarriedPacket.apply(carried, clear ? null : network);
        menu.setCarried(carried);
        PacketDistributor.sendToServer(new RetuneCarriedPacket(clear, network));
    }

    @Override
    public void onClose() {
        commitName();   // persist any pending rename before the screen goes away
        ScreenSounds.controllerClose();
        super.onClose();
    }

    private int settingsButtonX() {
        return leftPos + imageWidth - CANVAS_SIDE_PADDING - SETTINGS_BTN_W - 8;
    }

    private int settingsButtonY() {
        return topPos + CANVAS_TOP_PADDING + 8;
    }

    private int blueprintButtonY() {
        return settingsButtonY() + SETTINGS_BTN_H;
    }

    private void updateBlueprintButtonVisibility() {
        if (blueprintLoadButton != null) blueprintLoadButton.visible = selected.isEmpty();
        if (blueprintSaveButton != null) blueprintSaveButton.visible = !selected.isEmpty();
    }

    @Override
    public void removed() {
        releaseHeldPress();
        componentSupplyCursor.release();   // fires on every screen swap, so sub-screens never see a phantom
        super.removed();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (nameBox != null && !nameBox.isFocused())
            collapseNameSelection();
        if (heldPress != null && GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(),
                GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS)
            releaseHeldPress();
        tickComponentWidgets();
        returnRealCarriedInComponentSupply();
    }

    // ── Held press (button components) ───────────────────────────────────────

    @Nullable
    public VirtualComponentPosition heldPress() {
        return heldPress;
    }

    public void beginHeldPress(VirtualComponentPosition pos) {
        releaseHeldPress();
        heldPress = pos;
    }

    private void releaseHeldPress() {
        if (heldPress == null) return;
        VirtualComponentPosition pos = heldPress;
        heldPress = null;
        PacketDistributor.sendToServer(new ComponentPressPacket(menu.controllerPos, pos, false));
        VirtualComponentWidget widget = componentWidgetAt(pos);
        if (widget != null) widget.onReleased(this);
    }

    public void tickComponentWidgets() {
        componentWidgets.values().forEach(VirtualComponentWidget::tick);
    }

    // ── Render ─────────────────────────────────────────────────────────────

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Minecraft.getInstance().getProfiler().push("FactoryControllerScreen");

        tickKeyboardPan();   // pan from held movement keys before the board is drawn this frame
        updateDragSelectionMovement(mouseX, mouseY);
        batchMove.update(cellAt(mouseX, mouseY));   // keep the batch-move ghost tracking the cursor across pans
        // Keep a cycled wire pinned only while the cursor remains where it was when the key was pressed.
        if (connArrowLocked && (mouseX != lastMouseX || mouseY != lastMouseY)) connArrowLocked = false;
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        updateBlueprintButtonVisibility();

        super.render(graphics, mouseX, mouseY, partialTick);
        if (playerInventory != null) playerInventory.renderComponentSupplyItems(graphics, mouseX, mouseY);
        renderComponentSupplyPhantom(graphics, mouseX, mouseY);
        search.renderSuggestions(graphics, font, mouseX, mouseY);

        List<FormattedCharSequence> panelTooltip = playerInventory != null && heldStack().isEmpty()
                ? playerInventory.tooltipAt(mouseX, mouseY) : null;
        VirtualComponentWidget hovered = hoveredConn == null ? componentWidgetAt(hoveredPosition) : null;
        // No hover tooltips while a drag selection or batch relocate is in progress.
        boolean selectionDragging = dragSelection != null || batchMove.isActive();
        if (!connectionMode.isActive() && pendingRelocateTarget == null && pendingPlacement == null
                && !selectionDragging) {
            if (panelTooltip != null)
                graphics.renderTooltip(font, panelTooltip, mouseX, mouseY);
            else if (hoveredConn != null) {
                // Connection hover suppresses component hover; show its tooltip once the hover passes the delay.
                if (Util.getMillis() >= connTooltipShowAtMs)
                    CustomComponentTooltip.render(graphics, font, connectionTooltipLines(), hoveredConn.connection.type.color(),
                            mouseX, mouseY);
            } else if (hovered != null)
                CustomComponentTooltip.renderComponents(graphics, font,
                        hovered.getTooltipComponents(menu, selected.contains(hoveredPosition)),
                        hovered.behaviour().getColor(), mouseX, mouseY);
            else if (search.isOverHelpIcon(mouseX, mouseY))
                graphics.renderComponentTooltip(font, search.helpLines(), mouseX, mouseY);
            else if (menu.hasSignal() && networkSelector.isMouseOver(mouseX, mouseY))
                graphics.renderTooltip(font, networkSelector.getTooltipLines(), mouseX, mouseY);
            else if (menu.hasSignal() && indicatorColumn.isMouseOver(mouseX, mouseY))
                graphics.renderTooltip(font, indicatorColumn.getTooltipLines(mouseX, mouseY), mouseX, mouseY);
            else if (capacityLabelBounds != null
                    && capacityLabelBounds.contains(mouseX, mouseY, Rect2i.Boundary.HALF_OPEN))
                graphics.renderTooltip(font, TooltipBuilder.of(font)
                        .line(Component.translatable("createfactorycontroller.gui.capacity")).build(), mouseX, mouseY);
            else if (zoomLabelBounds != null
                    && zoomLabelBounds.contains(mouseX, mouseY, Rect2i.Boundary.HALF_OPEN))
                graphics.renderTooltip(font, TooltipBuilder.of(font)
                        .line(Component.translatable("createfactorycontroller.gui.zoom")).build(), mouseX, mouseY);
            else if (settingsButton != null && settingsButton.isMouseOver(mouseX, mouseY))
                graphics.renderTooltip(font, settingsButton.getTooltipText(), mouseX, mouseY);
            else if (blueprintLoadButton != null && blueprintLoadButton.isMouseOver(mouseX, mouseY))
                graphics.renderTooltip(font, blueprintLoadButton.getTooltipText(), mouseX, mouseY);
            else if (blueprintSaveButton != null && blueprintSaveButton.isMouseOver(mouseX, mouseY))
                graphics.renderTooltip(font, blueprintSaveButton.getTooltipText(), mouseX, mouseY);
            else if (helpButton != null && helpButton.isMouseOver(mouseX, mouseY))
                graphics.renderTooltip(font, helpButton.getTooltipText(), mouseX, mouseY);
            else if (tabStrip != null && tabStrip.tabAt(mouseX, mouseY) >= 0)
                graphics.renderComponentTooltip(font, tabStrip.tooltipAt(mouseX, mouseY), mouseX, mouseY);
        }

        Minecraft.getInstance().getProfiler().pop();
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        renderBoard(graphics, mouseX, mouseY, partialTick, false);

        RenderSystem.enableBlend();
        GuiGameElement.of(new ItemStack(menu instanceof FactoryControllerTerminalMenu
                        ? CFCItems.FACTORY_CONTROLLER_TERMINAL.get() : CFCItems.FACTORY_CONTROLLER.get()))
                .scale(CONTROLLER_MODEL_SCALE)
                .render(graphics, leftPos - 74, topPos + imageHeight - 80);
        graphics.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);

        // for remote interface gui
        if (tabStrip != null) tabStrip.render(graphics, mouseX, mouseY, partialTick);

        // Inventory panel + its expand button, lifted above canvas gauge icons.
        RenderSystem.disableDepthTest();
        if (playerInventory != null) playerInventory.render(graphics, mouseX, mouseY, partialTick);

        List<Component> persistentLines = persistentPromptLines(mouseX, mouseY);

        Component temporaryPrompt = temporaryActionPrompt;
        int temporaryAlpha = 255;
        if (temporaryPrompt != null) {
            long remaining = temporaryActionPromptExpiry - Util.getMillis();
            if (remaining <= 0) {
                temporaryActionPrompt = null;
                temporaryPrompt = null;
            } else {
                temporaryAlpha = (int) (Mth.clamp(remaining / 1000f, 0f, 1f) * 255f);
            }
        }

        if (!persistentLines.isEmpty() || (temporaryPrompt != null && temporaryAlpha > 4)) {
            int invTop;
            invTop = playerInventory != null ? playerInventory.getY() : height;
            // 8-direction outline (like the gauge count labels) so the prompt reads over any canvas content;
            // each prompt keeps its own colour, with the transient fade folded into its alpha.
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            Matrix4f matrix = graphics.pose().last().pose();
            int baseY = invTop - 14;
            int step = font.lineHeight + 2;
            int lineCount = persistentLines.size();
            for (int i = 0; i < lineCount; i++)
                drawActionPrompt(graphics, matrix, persistentLines.get(i), baseY - (lineCount - 1 - i) * step, 255);
            if (temporaryPrompt != null && temporaryAlpha > 4)
                drawActionPrompt(graphics, matrix, temporaryPrompt, baseY - lineCount * step, temporaryAlpha);
            graphics.flush();
            graphics.pose().popPose();
        }
        RenderSystem.enableDepthTest();
    }

    private void drawActionPrompt(GuiGraphics graphics, Matrix4f matrix, Component prompt, int y, int alpha) {
        int x = leftPos + imageWidth / 2 - font.width(prompt) / 2;
        font.drawInBatch8xOutline(prompt.getVisualOrderText(), x, y,
                (alpha << 24) | 0xFFFFFF, alpha << 24,
                matrix, graphics.bufferSource(), LightTexture.FULL_BRIGHT);
    }

    /**
     * Renders the board: tiled background, gauges, connection arrows, frame and the network selector.
     */
    public void renderBoard(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick, boolean inOverlay) {
        var profiler = Minecraft.getInstance().getProfiler();
        profiler.push("FactoryController_renderBoard");

        Rect2i canvas = canvasArea();
        Vector2i canvasCenter = canvasCenter();

        // Visible canvas-world pixel bounds
        Rect2i visibleArea = Rect2i.fromBounds(
                viewport.screenToCanvas(new Vector2d(canvas.topLeft().sub(canvasCenter)))
                        .get(RoundingMode.FLOOR, new Vector2i()),
                viewport.screenToCanvas(new Vector2d(canvas.bottomRight().sub(canvasCenter)))
                        .get(RoundingMode.CEILING, new Vector2i())
        );

        // No live controller: nothing on the board is hoverable, so no target reticle or carried-item ghost.
        hoveredPosition = menu.hasSignal() && isInCanvasArea(mouseX, mouseY)
                ? at(mouseX, mouseY, canvasCenter.x, canvasCenter.y) : null;

        profiler.push("canvas");

        // Canvas-world → screen pose (translate to centre, scale by zoom, translate by the pan).
        graphics.enableScissor(canvas.minX(), canvas.minY(), canvas.maxX(), canvas.maxY());
        graphics.pose().pushPose();
        graphics.pose().translate(canvasCenter.x, canvasCenter.y, 0);
        graphics.pose().scale((float) viewport.getZoomFactor(), (float) viewport.getZoomFactor(), (float) viewport.getZoomFactor());
        graphics.pose().translate((float) -viewport.getCenter().x(), (float) -viewport.getCenter().y(), 0);

        // Cursor in canvas-world coords (so widgets can hit-test sub-regions).
        Vector2d worldMouse = screenToCanvas(new Vector2d(mouseX, mouseY), new Vector2d(canvasCenter));

        // Background tiles rendering
        int backgroundScale = ClientConfig.upscaleBackgroundTexture() ? 2 : 1;
        int backgroundTileSize = CANVAS_COMPONENT_SIZE * backgroundScale;
        Rect2i bgArea = Rect2i.fromBounds(
                Math.floorDiv(visibleArea.minX(), backgroundTileSize) * backgroundTileSize,
                Math.floorDiv(visibleArea.minY(), backgroundTileSize) * backgroundTileSize,
                Math.floorDiv(visibleArea.maxX(), backgroundTileSize) * backgroundTileSize + backgroundTileSize,
                Math.floorDiv(visibleArea.maxY(), backgroundTileSize) * backgroundTileSize + backgroundTileSize
        );
        graphics.pose().pushPose();
        graphics.pose().scale(backgroundScale, backgroundScale, 1);
        RenderSystem.enableBlend();
        TiledSpriteRenderer.create(BACKGROUND_TEXTURE_PATH.withSuffix(ClientConfig.getControllerBackground() + ".png"), 0, 0,
                        new GuiSpriteScaling.Tile(CANVAS_COMPONENT_SIZE, CANVAS_COMPONENT_SIZE))
                .render(graphics,
                        bgArea.x() / backgroundScale, bgArea.y() / backgroundScale,
                        bgArea.w() / backgroundScale, bgArea.h() / backgroundScale);
        graphics.pose().popPose();

        profiler.push("cull");
        Map<String, List<VirtualComponentWidget>> visibleComponents = getVisibleComponents(visibleArea);
        List<ConnectionWidget> connWidgets = buildConnectionWidgets(visibleArea);
        componentRenderingHelper.setOccupiedCells(occupiedCells());

        profiler.popPush("back");
        // Cull components and connections that fall outside the visible canvas rectangle
        visibleComponents.values().stream().flatMap(List::stream).forEach(component -> {
            component.renderBack(componentRenderingHelper.params(graphics, worldMouse, component.position().equals(hoveredPosition)));
        });
        componentRenderingHelper.flushBuffers(graphics);

        profiler.popPush("connection");
        hoverHits.clear();
        boolean carrying = !heldStack().isEmpty();   // holding an item skips connection hover entirely
        boolean overComponent = componentWidgetAt(hoveredPosition) != null;

        boolean connectionHoverAllowed = !carrying && dragSelection == null && !batchMove.isActive()
                && !connectionMode.isActive() && pendingRelocateTarget == null && pendingPlacement == null
                && selected.isEmpty();
        if (connectionHoverAllowed && isInCanvasArea(mouseX, mouseY)) {
            for (ConnectionWidget w : connWidgets) {
                if (overComponent && !hoveredPosition.equals(w.connection.from)
                                  && !hoveredPosition.equals(w.connection.to)) continue;
                if (w.hitTest(worldMouse.x, worldMouse.y)) hoverHits.add(w);
            }
        }

        if (connectionHoverAllowed) {
            hoveredConn = reconcileConnectionSelection(connWidgets);
        } else {
            clearConnectionHover();
        }
        // Flush the ordinary wires first so the selected wire and its highlight are always composited on top
        for (ConnectionWidget widget : connWidgets)
            if (widget != hoveredConn) widget.render(graphics, menu);
        graphics.flush();
        if (hoveredConn != null) {
            hoveredConn.renderHighlight(graphics);
            hoveredConn.render(graphics, menu);
            graphics.flush();
        }

        profiler.popPush("front");
        visibleComponents.values().stream().flatMap(List::stream).forEach(component -> {
            component.renderFront(componentRenderingHelper.params(graphics, worldMouse, component.position().equals(hoveredPosition)));
        });
        componentRenderingHelper.flushBuffers(graphics);

        Set<VirtualComponentPosition> searchMatches = search.matches();
        if (searchMatches != null)
            search.renderVeil(graphics, visibleArea,
                    visibleComponents.values().stream().flatMap(List::stream).toList(), searchMatches, CANVAS_COMPONENT_SIZE);

        profiler.pop();
        targetAnimations.beginFrame(Util.getMillis());
        renderSelectedNetworkMask(graphics);
        // The blueprint ghost owns the cursor cell while placing; the normal hover reticle would fight it.
        if (hoveredConn != null) renderConnectionTargets(graphics, hoveredConn.connection);
        else if (pendingPlacement == null) renderHoverTarget(graphics);
        renderSelectionTargets(graphics, worldMouse);

        profiler.push("ghost");
        renderPlacementGhost(graphics);
        renderFadingTargets(graphics);
        graphics.flush();

        profiler.popPush("overlay");

        // label to show
        boolean alwaysShowLabel = ClientConfig.alwaysShowLabel();
        Set<VirtualComponentPosition> shouldShowLabel;
        if (hoveredPosition == null) {
            shouldShowLabel = Set.of();
        } else {
            shouldShowLabel = new HashSet<>();
            shouldShowLabel.add(hoveredPosition);
            boolean connectedLabels = !alwaysShowLabel
                    || searchMatches != null && ClientConfig.renderConnectedComponentOutlines();
            if (connectedLabels && hoveredConn == null && pendingPlacement == null
                    && !connectionMode.isActive() && pendingRelocateTarget == null && heldStack().isEmpty()
                    && dragSelection == null && !batchMove.isActive()) {
                VirtualComponentBehaviour hovered = componentAt(hoveredPosition);
                if (hovered != null) {
                    for (Connection connection : hovered.incomingConnections())
                        shouldShowLabel.add(connection.from);
                    for (Connection connection : hovered.outgoingConnections())
                        shouldShowLabel.add(connection.to);
                }
            }
        }
        // While searching, always-on labels are limited to matches; hover labels still show on any component.
        visibleComponents.values().stream().flatMap(List::stream).forEach(component ->
                component.renderOverlay(componentRenderingHelper.params(graphics, worldMouse,
                        shouldShowLabel.contains(component.position()) || alwaysShowLabel
                                && (searchMatches == null || searchMatches.contains(component.position())))));
        componentRenderingHelper.flushBuffers(graphics);

        profiler.pop();
        graphics.pose().popPose();
        graphics.disableScissor();

        profiler.popPush("frame");

        // Reset depth for gauge filter icons
        graphics.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);   // 256 = GL_DEPTH_BUFFER_BIT

        // Draw the drag-selection rectangle above board contents but below the frame and top-level controls.
        if (dragSelection != null && dragSelection.hasMoved()) {
            Vector2d startScreen = canvasToScreen(
                    new Vector2d(dragSelection.startBoardX(), dragSelection.startBoardY()), new Vector2d(canvasCenter));
            int rx0 = (int) Math.min(startScreen.x, mouseX);
            int ry0 = (int) Math.min(startScreen.y, mouseY);
            int rx1 = (int) Math.max(startScreen.x, mouseX);
            int ry1 = (int) Math.max(startScreen.y, mouseY);
            graphics.enableScissor(canvas.minX(), canvas.minY(), canvas.maxX(), canvas.maxY());
            graphics.fill(rx0, ry0, rx1, ry1, 0x3333CC33);          // body
            graphics.fill(rx0, ry0, rx1, ry0 + 1, 0xAA33CC33);      // top border
            graphics.fill(rx0, ry1 - 1, rx1, ry1, 0xAA33CC33);      // bottom
            graphics.fill(rx0, ry0, rx0 + 1, ry1, 0xAA33CC33);      // left
            graphics.fill(rx1 - 1, ry0, rx1, ry1, 0xAA33CC33);      // right
            graphics.disableScissor();
            graphics.flush();
        }

        if (!menu.hasSignal())
            renderNoSignal(graphics, canvas);

        // Frame
        RenderSystem.enableBlend();
        TiledSpriteRenderer.create(FRAME_SPRITE).render(graphics, leftPos, topPos, imageWidth, imageHeight);
        RenderSystem.disableBlend();

        // Title
        if (!menu.hasSignal()) {
            nameAreaBounds = null;
            Component title = Component.translatable("item.createfactorycontroller.controller_remote");
            graphics.drawString(font, title, leftPos + imageWidth / 2 - font.width(title) / 2, topPos + 4,
                    NAME_COLOR, false);
        } else if (nameBox != null) {
            boolean blank = nameBox.getValue().isBlank();
            String shownStr = !nameBox.isFocused() && blank
                    ? menu.controllerDisplayName().getString()
                    : nameBox.getValue();
            int textW = font.width(shownStr);
            int x = leftPos + imageWidth / 2 - (textW + 10) / 2;
            nameBox.setX(x);
            nameBox.setWidth(Math.max(textW + (nameBox.isFocused() ? 6 : 0), 1));
            nameAreaBounds = Rect2i.fromXYWH(x, topPos, textW + 5 + RENAME_BUTTON_SIZE, 14);
            if (!nameBox.isFocused()) nameBox.moveCursorToStart(false);
            nameBox.render(graphics, mouseX, mouseY, partialTick);
            if (!nameBox.isFocused()) {
                if (blank)
                    graphics.drawString(font, menu.controllerDisplayName(), x, nameBox.getY(), NAME_COLOR, false);
                // Edit-name icon after the text — indicator-only cue, vertically centred on the text.
                if (!inOverlay)
                    graphics.blitSprite(RENAME_BUTTON_SPRITE,
                            x + font.width(shownStr) + 5,
                            nameBox.getY() + (font.lineHeight - RENAME_BUTTON_SIZE) / 2 - 1,
                            RENAME_BUTTON_SIZE, RENAME_BUTTON_SIZE);
            }
        }

        if (menu.hasSignal()) renderBoardStatus(graphics, mouseX, mouseY, partialTick);
        else capacityLabelBounds = zoomLabelBounds = null;

        if (settingsButton != null) settingsButton.render(graphics, mouseX, mouseY, partialTick);
        if (blueprintLoadButton != null) blueprintLoadButton.render(graphics, mouseX, mouseY, partialTick);
        if (blueprintSaveButton != null) blueprintSaveButton.render(graphics, mouseX, mouseY, partialTick);
        search.renderBar(graphics, font, mouseX, mouseY, partialTick);

        if (helpButton != null && !inOverlay) helpButton.render(graphics, mouseX, mouseY, partialTick);

        graphics.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);   // 256 = GL_DEPTH_BUFFER_BIT

        profiler.pop();

        if (inOverlay) {
            graphics.fill(canvas.minX(), canvas.minY(), canvas.maxX(), canvas.maxY(), 0xB0101010);
        }

        profiler.pop();
    }

    /** Network selector, indicator column and the capacity / zoom labels (top-left of the board). */
    private void renderBoardStatus(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        networkSelector.render(graphics, mouseX, mouseY, partialTick);
        indicatorColumn.render(graphics, mouseX, mouseY, partialTick);

        int labelX = networkSelector.getX() + networkSelector.getWidth() + 3;
        int row0Y = networkSelector.getY() + 2;
        int row1Y = row0Y + font.lineHeight + 2;

        int count = menu.components.size();
        int max = FactoryControllerBlockEntity.maxComponents();   // server config value (synced to client)
        String capacityStr = count + "/" + max;
        int capacityColor = count >= max ? 0xFFFF5555 : 0xFFE2E2E2;
        int capTextX = labelX + CAPACITY_ICON_SIZE + 3;
        double zoom = viewport.getZoomFactor() / 2.0;
        String zoomStr = String.format(java.util.Locale.ROOT, "%.2f", zoom);
        if (zoomStr.contains(".")) zoomStr = zoomStr.replaceAll("0+$", "").replaceAll("\\.$", "");
        zoomStr = "x" + zoomStr;
        int zoomTextX = labelX + ZOOM_ICON_SIZE + 1;
        if (search.coversLabels(Math.max(capTextX + font.width(capacityStr), zoomTextX + font.width(zoomStr)))) {
            capacityLabelBounds = zoomLabelBounds = null;
            return;
        }
        graphics.blitSprite(CAPACITY_ICON, labelX, row0Y + (font.lineHeight - CAPACITY_ICON_SIZE) / 2,
                CAPACITY_ICON_SIZE, CAPACITY_ICON_SIZE);
        graphics.drawString(font, capacityStr, capTextX, row0Y, capacityColor, true);
        capacityLabelBounds = Rect2i.fromXYWH(labelX, row0Y,
                capTextX + font.width(capacityStr) - labelX, font.lineHeight);

        graphics.blitSprite(ZOOM_ICON, labelX, row1Y + (font.lineHeight - ZOOM_ICON_SIZE) / 2,
                ZOOM_ICON_SIZE, ZOOM_ICON_SIZE);
        graphics.drawString(font, zoomStr, zoomTextX, row1Y, 0xFFE2E2E2, true);
        zoomLabelBounds = Rect2i.fromXYWH(labelX, row1Y,
                zoomTextX + font.width(zoomStr) - labelX, font.lineHeight);
    }

    /** Terminal "no signal" board: a dimmed canvas with two centered lines. */
    private void renderNoSignal(@NotNull GuiGraphics graphics, Rect2i canvas) {
        graphics.fill(canvas.minX(), canvas.minY(), canvas.maxX(), canvas.maxY(), 0x94101010);
        int cx = (canvas.minX() + canvas.maxX()) / 2;
        int cy = (canvas.minY() + canvas.maxY()) / 2;
        boolean hasLinks = menu instanceof FactoryControllerTerminalMenu t && !t.links.isEmpty();
        Component title = Component.translatable("createfactorycontroller.terminal.no_signal")
                .withStyle(ChatFormatting.RED);
        Component sub = Component.translatable(hasLinks
                ? "createfactorycontroller.terminal.no_signal.destroyed"
                : "createfactorycontroller.terminal.no_signal.link_first")
                .withStyle(ChatFormatting.GRAY);
        graphics.drawCenteredString(font, title, cx, cy - font.lineHeight - 1, 0xFFFFFF);
        graphics.drawCenteredString(font, sub, cx, cy + 2, 0xFFFFFF);
        if (hasLinks)
            graphics.drawCenteredString(font, Component.translatable("createfactorycontroller.terminal.no_signal.unlink_hint")
                    .withStyle(ChatFormatting.DARK_GRAY), cx, cy + 2 + font.lineHeight + 3, 0xFFFFFF);
    }

    /**
     * Resolves which wire is hovered this frame from {@link #hoverHits}, keeping {@link #selectedConnection} stable
     */
    @Nullable
    private ConnectionWidget reconcileConnectionSelection(List<ConnectionWidget> connWidgets) {
        if (connArrowLocked && selectedConnection != null) {
            for (ConnectionWidget w : connWidgets)
                if (Connection.sameConnection(w.connection, selectedConnection)) return w;
            connArrowLocked = false;   // the wire is gone (e.g. removed) → drop the lock and fall through
        }
        if (hoverHits.isEmpty()) {
            clearConnectionHover();
            return null;
        }
        ConnectionWidget keep = null;
        for (ConnectionWidget w : hoverHits)
            if (Connection.sameConnection(w.connection, selectedConnection)) { keep = w; break; }
        if (keep == null) keep = hoverHits.getFirst();
        selectedConnection = keep.connection;
        if (connTooltipShowAtMs == Long.MAX_VALUE)
            connTooltipShowAtMs = Util.getMillis() + ClientConfig.connectionTooltipDelay();
        return keep;
    }

    private void clearConnectionHover() {
        hoveredConn = null;
        selectedConnection = null;
        hoverHits.clear();
        connTooltipShowAtMs = Long.MAX_VALUE;
        connArrowLocked = false;
    }

    /** Tooltip lines for the hovered wire — the widget owns the format; we supply the overlap count and selected index. */
    private List<FormattedCharSequence> connectionTooltipLines() {
        int count = hoverHits.size();
        int sel = 0;
        for (int i = 0; i < count; i++)
            if (Connection.sameConnection(hoverHits.get(i).connection, selectedConnection)) { sel = i; break; }
        assert hoveredConn != null;
        return hoveredConn.getTooltip(menu, count, sel, connArrowLocked);
    }

    /** A connection operation is deliberate interaction, so its feedback should not wait on the hover delay. */
    private void revealConnectionTooltip() {
        if (hoveredConn != null) connTooltipShowAtMs = Util.getMillis();
    }

    // Reticle tints.
    private static final int TARGET_WHITE = 0xFFFFFF;
    private static final int TARGET_RED   = 0xFF3333;
    private static final int TARGET_GREEN = 0x33CC33;   // also the selected-component mark
    private static final int TARGET_BLUE  = 0x55AAFF;
    private static final long PREVIEW_FLASH_MS = 900;

    /** Blue reticle over every component on the network currently selected in the network selector. */
    private void renderSelectedNetworkMask(GuiGraphics graphics) {
        UUID selected = networkSelector.getSelectedNetwork();
        if (selected == null) return;
        for (VirtualComponentWidget component : componentWidgets.values())
            if (selected.equals(component.behaviour().networkId()))
                renderTarget(graphics, component.position(), TARGET_BLUE);
    }

    private void renderHoverTarget(GuiGraphics graphics) {
        VirtualComponentPosition source = connectionMode.isActive() ? connectionMode.initiator() : pendingRelocateTarget;
        if (source != null) renderTarget(graphics, source, TARGET_GREEN);

        // Loop connection preview
        if (connectionMode.isInitiatorHovered(hoveredPosition)) {
            ConnectionResolver.Result loop = connectionMode.resolveLoopPreview(menu, hoveredPosition);
            if (loop != null) renderLoopPreview(graphics, source, loop);
            return;
        }
        if (hoveredPosition == null || hoveredPosition.equals(source)) return;
        final VirtualComponentWidget hoveredWidget = componentWidgetAt(hoveredPosition);
        final VirtualComponentBehaviour hovered = hoveredWidget == null ? null : hoveredWidget.behaviour();
        ItemStack carried = heldStack();

        if (connectionMode.isActive()) {
            // Connect mode: hovering another component shows white if it can be wired
            ConnectionResolver.Result result = connectionMode.resolve(menu, hoveredPosition);
            if (result != null) {
                if (result.ok()) {
                    assert result.source() != null;
                    List<org.joml.Vector2i> path = ConnectionPathResolver.resolvePath(
                            result.source(), result.sink(), connectionMode.previewBendMode(), occupiedCells());
                    assert result.type() != null;
                    renderConnectionPreview(graphics, path, result.type());
                }
                renderTarget(graphics, hoveredPosition, result.ok() ? TARGET_WHITE : TARGET_RED);
            }
        } else if (pendingRelocateTarget != null) {
            // Relocate mode: preview the one moving component (and its wires) shifted to the cursor cell.
            boolean valid = hovered == null && !FactoryControllerBlockEntity.isOutBoard(hoveredPosition);
            GhostPreview preview = movePreviewFor(java.util.Set.of(pendingRelocateTarget));
            if (preview != null)
                preview.render(graphics, new VirtualComponentPosition(
                                hoveredPosition.x() - pendingRelocateTarget.x(),
                                hoveredPosition.y() - pendingRelocateTarget.y()),
                        componentRenderingHelper, occupiedCells());
            renderTransientTargetAboveGhost(graphics, hoveredPosition, valid ? TARGET_WHITE : TARGET_RED);
        } else if (ComponentRegistry.containsItem(carried)) {
            // Holding a component
            boolean needsNet = ComponentRegistry.needsNetwork(BuiltInRegistries.ITEM.getKey(carried.getItem()));
            boolean noNetwork = needsNet && networkForAttaching(carried) == null;
            boolean valid = hovered == null && !noNetwork && !FactoryControllerBlockEntity.isOutBoard(hoveredPosition)
                    && (componentSupplyCursor.isHolding() ? componentSupplyHoldUsable() : canTransferItems());
            if (valid) renderGhostAt(graphics, hoveredPosition, carried.getItem());
            renderTransientTargetAboveGhost(graphics, hoveredPosition, valid ? TARGET_WHITE : TARGET_RED);
        } else if (!carried.isEmpty()) {
            // Holding a non-component item
            if (componentAt(hoveredPosition) instanceof VirtualGaugeBehaviour g && g.filter.isEmpty())
                renderTarget(graphics, hoveredPosition, TARGET_WHITE);
            else if (componentAt(hoveredPosition) instanceof VirtualRedstoneLinkBehaviour)
                renderTarget(graphics, hoveredPosition, TARGET_WHITE);
        } else {
            // Empty cursor
            if (hoveredWidget != null) {
                if (dragSelection == null && ClientConfig.renderConnectedComponentOutlines())
                    renderConnectionNeighbours(graphics, hoveredWidget);
                renderTarget(graphics, hoveredPosition, TARGET_WHITE);
            }
        }
        graphics.flush();
    }

    private void renderLoopPreview(GuiGraphics graphics, VirtualComponentPosition cell,
                                   ConnectionResolver.Result result) {
        if (result.ok()) {
            int bend = connectionMode.previewBendMode();
            if (bend < 0) bend = ConnectionPathResolver.autoLoopOrientation(cell, occupiedCells());
            List<org.joml.Vector2i> path = ConnectionPathResolver.buildLoopPath(cell, bend);
            renderConnectionPreview(graphics, path, result.type());
            renderTarget(graphics, cell, TARGET_WHITE);
        } else {
            renderTarget(graphics, cell, TARGET_RED);
        }
        graphics.flush();
    }

    private void renderConnectionPreview(GuiGraphics graphics,
                                         List<org.joml.Vector2i> path,
                                         Connection.Type type) {
        float phase = (Util.getMillis() % PREVIEW_FLASH_MS) / (float) PREVIEW_FLASH_MS;
        float alpha = 0.85f + 0.15f * Mth.cos(phase * Mth.TWO_PI);
        int color = Math.round(alpha * 255) << 24 | (type.color() & 0xFFFFFF);
        VirtualConnectionRenderer.create(path, color, false).drawPath(graphics.bufferSource(), graphics.pose());
    }

    private void renderConnectionNeighbours(GuiGraphics graphics, VirtualComponentWidget hovered) {
        Map<VirtualComponentPosition, List<Connection>> inputs = new LinkedHashMap<>();
        for (Connection conn : hovered.behaviour().incomingConnections())
            inputs.computeIfAbsent(conn.from, ignored -> new ArrayList<>()).add(conn);

        Map<VirtualComponentPosition, List<Connection>> outputs = new LinkedHashMap<>();
        for (Connection conn : hovered.behaviour().outgoingConnections())
            outputs.computeIfAbsent(conn.to, ignored -> new ArrayList<>()).add(conn);

        Set<VirtualComponentPosition> neighbours = new LinkedHashSet<>(inputs.keySet());
        neighbours.addAll(outputs.keySet());
        for (VirtualComponentPosition neighbour : neighbours) {
            List<Connection> inputConnections = inputs.get(neighbour);
            List<Connection> outputConnections = outputs.get(neighbour);
            if (inputConnections != null && outputConnections != null) {
                int inputColor = hovered.connectedTargetColor(
                        ConnectedTargetRole.INPUT, neighbour, inputConnections);
                int outputColor = hovered.connectedTargetColor(
                        ConnectedTargetRole.OUTPUT, neighbour, outputConnections);
                renderSplitTarget(graphics, neighbour, inputColor, outputColor);
            } else if (inputConnections != null) {
                renderTarget(graphics, neighbour, hovered.connectedTargetColor(
                        ConnectedTargetRole.INPUT, neighbour, inputConnections));
            } else if (outputConnections != null) {
                renderTarget(graphics, neighbour, hovered.connectedTargetColor(
                        ConnectedTargetRole.OUTPUT, neighbour, outputConnections));
            }
        }
    }

    private void renderConnectionTargets(GuiGraphics graphics, Connection connection) {
        if (!ClientConfig.renderConnectedComponentOutlines()) return;
        if (connection.isLoop()) {
            renderSplitTarget(graphics, connection.from,
                    ConnectedTargetRole.INPUT.defaultColor(), ConnectedTargetRole.OUTPUT.defaultColor());
            return;
        }
        renderTarget(graphics, connection.from, ConnectedTargetRole.INPUT.defaultColor());
        renderTarget(graphics, connection.to, ConnectedTargetRole.OUTPUT.defaultColor());
    }

    /** Draws a translucent single-component preview from a cursor item — a fresh component, so no configured state
     *  (a placed blueprint or a move uses {@link GhostPreview} instead, which reconstructs configured components). */
    private void renderGhostAt(GuiGraphics graphics, VirtualComponentPosition pos, net.minecraft.world.item.Item item) {
        VirtualComponentBehaviour ghost = ComponentRegistry.createFromItem(null, pos, item, null);
        VirtualComponentWidget widget = ghost == null ? null : ComponentWidgetRegistry.create(ghost);
        if (widget == null) return;
        graphics.flush();
        RenderSystem.enableBlend();
        graphics.setColor(1f, 1f, 1f, 0.5f);
        widget.renderGhost(componentRenderingHelper.params(graphics, new Vector2d(Double.NaN, Double.NaN), false));
        // Batched component blits must draw while the ghost alpha is still active.
        componentRenderingHelper.flushBuffers(graphics);
        graphics.setColor(1f, 1f, 1f, 1f);
    }

    /** The {@link GhostPreview} for a relocate/batch-move of {@code movingCells}, built (and cached) from the live
     *  components. Rebuilt when the moving set changes; invalidated on board re-sync. {@code null} if it can't be
     *  built (no client registries). */
    @Nullable
    private GhostPreview movePreviewFor(Set<VirtualComponentPosition> movingCells) {
        if (movePreview == null || !movingCells.equals(movePreviewKey)) {
            var connection = Minecraft.getInstance().getConnection();
            if (connection == null) return null;
            List<VirtualComponentBehaviour> moving = new ArrayList<>();
            for (VirtualComponentPosition p : movingCells) {
                VirtualComponentBehaviour b = componentAt(p);
                if (b != null) moving.add(b);
            }
            movePreview = GhostPreview.fromSelection(moving, new LinkedHashSet<>(movingCells),
                    connection.registryAccess());
            movePreviewKey = new LinkedHashSet<>(movingCells);
        }
        return movePreview;
    }

    private Map<String, List<VirtualComponentWidget>> getVisibleComponents(Rect2i visibleArea) {
        Map<String, List<VirtualComponentWidget>> visibleComponents = new HashMap<>();

        for (VirtualComponentWidget component : componentWidgets.values()) {
            VirtualComponentPosition cell = component.position();
            if (Rect2i.fromBounds(
                    cell.x() * CANVAS_COMPONENT_SIZE - CANVAS_COMPONENT_SIZE,
                    cell.y() * CANVAS_COMPONENT_SIZE - CANVAS_COMPONENT_SIZE,
                    (cell.x() + 1) * CANVAS_COMPONENT_SIZE + CANVAS_COMPONENT_SIZE,
                    (cell.y() + 1) * CANVAS_COMPONENT_SIZE + CANVAS_COMPONENT_SIZE
            ).intersects(visibleArea, Rect2i.Boundary.EXCLUSIVE)) {
                String type = component.behaviour().typeId();
                List<VirtualComponentWidget> list = visibleComponents.computeIfAbsent(type, k -> new ArrayList<>());
                list.add(component);
            }
        }

        return visibleComponents;
    }

    /** Blits the 16×16 {@code target} sprite tinted {@code rgb}, filling the cell exactly. */
    private void renderTarget(GuiGraphics graphics, VirtualComponentPosition pos, int rgb) {
        targetAnimations.discard(pos, TARGET_HALF_1_SPRITE);
        targetAnimations.discard(pos, TARGET_HALF_2_SPRITE);
        renderTargetSprite(graphics, pos, TARGET_SPRITE, rgb, false);
    }

    private void renderSplitTarget(GuiGraphics graphics, VirtualComponentPosition pos, int inputColor, int outputColor) {
        targetAnimations.discard(pos, TARGET_SPRITE);
        renderTargetSprite(graphics, pos, TARGET_HALF_1_SPRITE, inputColor, false);
        renderTargetSprite(graphics, pos, TARGET_HALF_2_SPRITE, outputColor, false);
    }

    private void renderTargetSprite(GuiGraphics graphics, VirtualComponentPosition pos, ResourceLocation sprite,
                                    int rgb, boolean raised) {
        targetAnimations.track(pos, sprite, rgb, raised);
        drawTargetSprite(graphics, pos, sprite, rgb, raised, 1, 1);
    }

    private void drawTargetSprite(GuiGraphics graphics, VirtualComponentPosition pos, ResourceLocation sprite,
                                  int rgb, boolean raised, float alpha, float scale) {
        int x0 = pos.x() * CANVAS_COMPONENT_SIZE;
        int y0 = pos.y() * CANVAS_COMPONENT_SIZE;
        graphics.pose().pushPose();
        graphics.pose().translate(x0 + CANVAS_COMPONENT_SIZE / 2f, y0 + CANVAS_COMPONENT_SIZE / 2f, raised ? 200 : 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.pose().translate(-x0 - CANVAS_COMPONENT_SIZE / 2f, -y0 - CANVAS_COMPONENT_SIZE / 2f, 0);
        int argb = Math.round(alpha * 255) << 24 | (rgb & 0xFFFFFF);
        BatchedBlitter.forSprite(sprite).setColorARGB(argb)
                .blit(graphics.bufferSource(), graphics.pose(), x0, y0,
                        CANVAS_COMPONENT_SIZE, CANVAS_COMPONENT_SIZE);
        graphics.pose().popPose();
    }

    private void renderFadingTargets(GuiGraphics graphics) {
        for (TargetAnimationState.AnimatedTarget target :
                targetAnimations.fadingTargets(ClientConfig.enableSmoothAnimation()))
            drawTargetSprite(graphics, target.position(), target.sprite(), target.color(), target.raised(),
                    target.alpha(), target.scale());
    }

    private void renderTransientTargetAboveGhost(GuiGraphics graphics, VirtualComponentPosition pos, int rgb) {
        targetAnimations.discard(pos, TARGET_SPRITE);
        targetAnimations.discard(pos, TARGET_HALF_1_SPRITE);
        targetAnimations.discard(pos, TARGET_HALF_2_SPRITE);
        drawTargetSprite(graphics, pos, TARGET_SPRITE, rgb, true, 1, 1);
    }

    // ── Selection mode ───────────────────────────────────────────────────────

    /** Drops all selected components (and any in-progress selection drag). Client-only; called when a controller
     *  overlay opens (per the feature spec) and on a left-click on empty space. */
    public void clearSelection() {
        selected.clear();
        dragSelection = null;
        batchMove.cancel();
    }

    /** The canvas cell a screen position falls into (computes the board centre itself). */
    private VirtualComponentPosition cellAt(double posX, double posY) {
        Vector2i center = canvasCenter();
        return at(posX, posY, center.x, center.y);
    }

    private void beginDragSelection(double mouseX, double mouseY, boolean isPreserved) {
        Vector2d startWorld = screenToCanvas(new Vector2d(mouseX, mouseY), new Vector2d(canvasCenter()));
        dragSelection = new DragSelectionState(startWorld.x, startWorld.y, isPreserved);
    }

    private void updateDragSelectionMovement(double mouseX, double mouseY) {
        if (dragSelection == null) return;
        Vector2d startScreen = canvasToScreen(new Vector2d(dragSelection.startBoardX(), dragSelection.startBoardY()), new Vector2d(canvasCenter()));
        dragSelection.updateMovement(startScreen, mouseX, mouseY);
    }

    /** Green mark on selected components; white/red ghosts during a batch drag; and a live green preview of every
     *  component currently inside the drag-selection rectangle. */
    private void renderSelectionTargets(GuiGraphics graphics, Vector2d currentWorld) {
        if (!(dragSelection != null && dragSelection.hasMoved() && !dragSelection.isPreserved()))
            for (VirtualComponentPosition p : selected)
                if (componentWidgets.containsKey(p)) renderTarget(graphics, p, TARGET_GREEN);
        if (dragSelection != null && dragSelection.hasMoved()) {
            // Live preview: components the drag would select show the mark too.
            for (VirtualComponentPosition p : dragSelection.positionsIn(
                    componentWidgets.keySet(), currentWorld, CANVAS_COMPONENT_SIZE))
                renderTarget(graphics, p, TARGET_GREEN);
        }
        if (batchMove.isActive() && batchMove.hasMoved()) {
            Set<VirtualComponentPosition> movingCells = batchMove.movingSources(selected, componentWidgets.keySet());
            GhostPreview preview = movePreviewFor(movingCells);
            if (preview != null)
                preview.render(graphics, new VirtualComponentPosition(batchMove.dx(), batchMove.dy()),
                        componentRenderingHelper, occupiedCells());
            for (VirtualComponentPosition p : movingCells) {
                VirtualComponentPosition to = batchMove.destinationOf(p);
                boolean valid = batchMove.destinationValid(to, selected, componentWidgets.keySet());
                renderTransientTargetAboveGhost(graphics, to, valid ? TARGET_WHITE : TARGET_RED);
            }
            graphics.flush();
        }
    }

    /** Selection count beats live connection-hover feedback, which beats the stored mode prompt. */
    private List<Component> persistentPromptLines(double mouseX, double mouseY) {
        Component selection = selectionStatusPrompt(mouseX, mouseY);
        if (selection != null) return List.of(selection);
        List<Component> hover = connectionMode.hoverPrompt(menu, hoveredPosition);
        return hover.isEmpty() ? persistentActionPrompt : hover;
    }

    @Nullable
    private Component selectionStatusPrompt(double mouseX, double mouseY) {
        int count = effectiveSelectedCount(mouseX, mouseY);
        return count > 0
            ? Component.translatable("createfactorycontroller.gui.selection.count", count).withStyle(ChatFormatting.GREEN)
            : null;
    }

    private int effectiveSelectedCount(double mouseX, double mouseY) {
        if (dragSelection == null || !dragSelection.hasMoved()) return selected.size();
        return dragSelection.effectiveSelection(
                selected, componentWidgets.keySet(), screenToCanvas(new Vector2d(mouseX, mouseY), new Vector2d(canvasCenter())), CANVAS_COMPONENT_SIZE).size();
    }

    private void toggleOrClearAt(double mx, double my) {
        VirtualComponentPosition cell = cellAt(mx, my);
        if (componentWidgets.containsKey(cell)) {
            if (!selected.remove(cell)) selected.add(cell);
        } else {
            clearSelection();
        }
    }

    private void commitBatchRelocate() {
        BatchMoveState.FinishResult result = batchMove.finish(selected, componentWidgets.keySet());
        if (result.status() == BatchMoveState.FinishStatus.INVALID) {
            ScreenSounds.deny();
            return;
        }
        BatchMoveState.MoveRequest request = result.request();
        if (request != null)
            PacketDistributor.sendToServer(new BatchMoveComponentPacket(
                    menu.controllerPos, request.sources(), request.dx(), request.dy()));
    }

    // ── Mouse interaction ──────────────────────────────────────────────────

    /** Enters "add connection" mode: the next board gauge clicked becomes an input to {@code target}. */
    public void beginConnectionMode(VirtualComponentPosition target) {
        clearConnectionHover();
        connectionMode.begin(target);

        setPersistentPrompt(Component.translatable("createfactorycontroller.connection.mode_prompt")
                .withStyle(ChatFormatting.WHITE));
    }

    /** Enters "relocate" mode: the next empty cell clicked becomes {@code target}'s new position. */
    public void beginRelocateMode(VirtualComponentPosition target) {
        pendingRelocateTarget = target;
        VirtualComponentBehaviour behaviour = componentAt(target);
        Component name = behaviour == null ? Component.empty() : behaviour.getName();
        setPersistentPrompt(Component.translatable("createfactorycontroller.gui.relocate_mode_prompt", name)
                .withStyle(ChatFormatting.WHITE));
    }

    @Nullable
    public Component itemTransferDeniedReason() {
        if (!(menu instanceof FactoryControllerTerminalMenu term)) return null;
        if (!term.hasSignal()) return Component.translatable("createfactorycontroller.terminal.unable_to_access");
        if (term.placementAllowed) return null;
        var player = Minecraft.getInstance().player;
        if (player != null && player.isCreative()) return null;
        return Component.translatable("createfactorycontroller.terminal.unable_to_transfer");
    }

    public boolean canTransferItems() {
        return itemTransferDeniedReason() == null;
    }

    /**
     * Asks the server to remove the component at {@code pos}.
     */
    public void sendRemoveComponent(VirtualComponentPosition pos) {
        if (isRemovalDenied()) return;
        PacketDistributor.sendToServer(new RemoveComponentPacket(menu.controllerPos, pos, isComponentSupplyMode()));
    }

    private boolean isComponentSupplyMode() {
        return playerInventory != null && playerInventory.isComponentSupply();
    }

    /** Whether Component Supply mode has adjacent containers to draw on and refund into, past a terminal's gate. */
    public boolean usesAdjacentStock() {
        return isComponentSupplyMode() && menu.componentSupplyStock.present();
    }

    /** Like {@link #isItemTransferDenied()}, but Component Supply refunds into adjacent containers pass a terminal. */
    private boolean isRemovalDenied() {
        return denyFor(stockAwareDeniedReason());
    }

    /** {@link #itemTransferDeniedReason()}, except a live terminal may still use adjacent containers (Component Supply). */
    @Nullable
    public Component stockAwareDeniedReason() {
        Component reason = itemTransferDeniedReason();
        if (reason == null || !menu.hasSignal()) return reason;
        return usesAdjacentStock() ? null : reason;
    }

    /** Material counts a blueprint placement may spend. */
    public Map<Item, Integer> blueprintMaterialCounts() {
        Map<Item, Integer> counts = new HashMap<>();
        if (usesAdjacentStock()) counts.putAll(menu.componentSupplyStock.counts());
        var player = Minecraft.getInstance().player;
        if (player != null && canTransferItems()) {
            Map<Item, Integer> invCounts = new HashMap<>();
            for (ItemStack stack : player.getInventory().items)
                if (!stack.isEmpty() && !ComponentRegistry.isPreconfigured(stack))
                    invCounts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            invCounts.forEach((item, count) -> counts.merge(item, count, Integer::sum));
        }
        return counts;
    }

    /** Networks of tuned items in the adjacent containers when they supply blueprint placement. */
    public Collection<UUID> blueprintAdjacentNetworks() {
        return usesAdjacentStock() ? menu.componentSupplyStock.networks() : List.of();
    }

    public boolean isItemTransferDenied() {
        return denyFor(itemTransferDeniedReason());
    }

    private boolean denyFor(@Nullable Component reason) {
        if (reason == null) return false;
        setTimedPrompt(reason.copy().withStyle(ChatFormatting.RED), 3000);
        ScreenSounds.deny();
        return true;
    }

    public void beginBlueprintPlacement(BlueprintPlacement placement) {
        if (denyFor(stockAwareDeniedReason())) return;
        clearSelection();
        connectionMode.clear();
        pendingRelocateTarget = null;
        pendingPlacement = placement;
        componentSupplyCursor.release();
        PacketDistributor.sendToServer(ReturnCarriedPacket.DROP_OVERFLOW);
        setPersistentPrompt(
                Component.translatable("createfactorycontroller.gui.blueprint.placement_prompt.place_key",
                        CreateFactoryControllerClient.PLACE_COMPONENT.getTranslatedKeyMessage())
                        .withStyle(ChatFormatting.WHITE),
                Component.translatable("createfactorycontroller.gui.blueprint.placement_prompt.abort_key",
                        CreateFactoryControllerClient.RETURN_COMPONENT.getTranslatedKeyMessage())
                        .withStyle(ChatFormatting.WHITE));
    }

    /** Opens the placement confirmation when the blueprint fits at {@code cell}. */
    private boolean tryConfirmBlueprintPlacement(VirtualComponentPosition cell) {
        VirtualComponentPosition anchor = pendingPlacement.anchorFor(cell);
        if (!pendingPlacement.fits(anchor, menu)) return false;
        Minecraft.getInstance().setScreen(new BlueprintPlaceScreen(this, pendingPlacement, anchor));
        return true;
    }

    public void abortBlueprintPlacement() {
        if (pendingPlacement == null) return;
        pendingPlacement = null;
        clearPersistentPrompt();
    }

    private void cancelBlueprintPlacement() {
        abortBlueprintPlacement();
        setTimedPrompt(Component.translatable("createfactorycontroller.gui.blueprint.placement_aborted")
                .withStyle(ChatFormatting.RED), 3000);
        ScreenSounds.deny();
    }

    private void renderPlacementGhost(GuiGraphics graphics) {
        if (pendingPlacement == null || hoveredPosition == null) return;
        VirtualComponentPosition anchor = pendingPlacement.anchorFor(hoveredPosition);
        // The reconstructed components + the blueprint's internal wires, anchored under the cursor.
        pendingPlacement.ghostPreview().render(graphics, anchor, componentRenderingHelper, occupiedCells());
        for (BlueprintStorage.Placement placement : pendingPlacement.info().placements()) {
            VirtualComponentPosition cell = BlueprintPlacement.cellFor(placement, anchor);
            renderTransientTargetAboveGhost(graphics, cell,
                    pendingPlacement.cellFree(cell, menu) ? TARGET_WHITE : TARGET_RED);
        }
        graphics.flush();
    }

    /** A prompt that stays until the mode ends (no fade). */
    private void setPersistentPrompt(Component... lines) {
        persistentActionPrompt = List.of(lines);
    }

    private void clearPersistentPrompt() {
        persistentActionPrompt = List.of();
    }

    /** Replaces the transient channel with a prompt that fades out after {@code durationMs}. */
    private void setTimedPrompt(Component prompt, long durationMs) {
        temporaryActionPrompt = prompt;
        temporaryActionPromptExpiry = Util.getMillis() + durationMs;
    }

    /** Called by the blueprint editor after its atomic file write succeeds. */
    public void showBlueprintSaved(String fileName) {
        setTimedPrompt(Component.translatable("createfactorycontroller.gui.blueprint.saved", fileName)
                .withStyle(ChatFormatting.GREEN), 4000);
    }


    /**
     * The network a stack gauge would attach to, or {@code null} if placement isn't possible: a
     * tuned gauge brings its own network, an untuned one needs a known network selected.
     */
    @Nullable
    private UUID networkForAttaching(ItemStack stack) {
        return LogisticallyLinkedBlockItem.isTuned(stack) ? LogisticallyLinkedBlockItem.networkFromStack(stack) : null;
    }

    /** Attaches a carried component at the empty {@code cell} (board-full / network checks, then the packet). No-op
     *  when not carrying a component. Reached from the drag-selection release path (every empty-cell press starts one). */
    private void attachCarriedAt(VirtualComponentPosition cell, ItemStack carried) {
        if (componentSupplyCursor.isHolding()) {
            attachComponentSupplyAt(cell);
            return;
        }
        if (!ComponentRegistry.containsItem(carried) || componentWidgetAt(cell) != null) return;
        if (isItemTransferDenied()) return;
        if (menu.components.size() >= FactoryControllerBlockEntity.maxComponents()) {
            setTimedPrompt(Component.translatable("createfactorycontroller.gui.prompt.component_limit",
                    FactoryControllerBlockEntity.maxComponents()).withStyle(ChatFormatting.RED), 3000);
            ScreenSounds.deny();
            return;
        }
        boolean needsNet = ComponentRegistry.needsNetwork(BuiltInRegistries.ITEM.getKey(carried.getItem()));
        UUID network = needsNet ? networkForAttaching(carried) : null;
        if (needsNet && network == null) {   // a gauge with no usable network → surface the requirement, don't send
            setTimedPrompt(Component.translatable(menu.knownNetworks.isEmpty() ?
                    "createfactorycontroller.gui.prompt.no_first_network" :
                    "createfactorycontroller.gui.prompt.no_network_tuned").withStyle(ChatFormatting.RED), 3000);
            ScreenSounds.deny();
            return;
        }
        PacketDistributor.sendToServer(new AttachComponentPacket(menu.controllerPos, cell, network));
    }

    // ── Component Supply ───────────────────────────────────────────────────────

    /** What the cursor shows: the Component Supply phantom if one is held, else the real carried stack. */
    public ItemStack heldStack() {
        return componentSupplyCursor.isHolding() ? componentSupplyCursor.displayStack() : menu.getCarried();
    }

    private boolean componentSupplyHoldUsable() {
        ComponentSupplyEntry held = componentSupplyCursor.entry();
        return held == null || unlimited() || available(held) > 0;
    }

    /** Component Supply mode never holds a real item: return it to the inventory (overflow drops at the player). */
    private void returnRealCarriedInComponentSupply() {
        if (playerInventory == null || !playerInventory.isComponentSupply() || menu.getCarried().isEmpty()) return;
        menu.setCarried(ItemStack.EMPTY);   // client prediction; the server re-syncs the cursor
        PacketDistributor.sendToServer(ReturnCarriedPacket.DROP_OVERFLOW);
    }

    private void attachComponentSupplyAt(VirtualComponentPosition cell) {
        ComponentSupplyEntry entry = componentSupplyCursor.entry();
        if (entry == null || componentWidgetAt(cell) != null) return;
        // No transfer check: a terminal's gate only zeroes the inventory share of available().
        if (menu.components.size() >= FactoryControllerBlockEntity.maxComponents()) {
            setTimedPrompt(Component.translatable("createfactorycontroller.gui.prompt.component_limit",
                    FactoryControllerBlockEntity.maxComponents()).withStyle(ChatFormatting.RED), 3000);
            ScreenSounds.deny();
            return;
        }
        UUID network = componentSupplyCursor.network();
        if (entry.networked() && network == null) {
            setTimedPrompt(Component.translatable(menu.knownNetworks.isEmpty() && componentSupplyTuneOptions().isEmpty() ?
                    "createfactorycontroller.gui.prompt.no_first_network" :
                    "createfactorycontroller.gui.prompt.no_network_tuned").withStyle(ChatFormatting.RED), 3000);
            ScreenSounds.deny();
            return;
        }
        if (!componentSupplyHoldUsable()) {
            denyComponentSupplyNone(entry);
            return;
        }
        PacketDistributor.sendToServer(new ComponentSupplyAttachPacket(menu.controllerPos, cell, entry.id(), network));
    }

    /** Puts {@code target}'s item on the cursor (a phantom in Component Supply mode), tuned to its network. */
    private void pickComponent(VirtualComponentBehaviour target) {
        ComponentSupplyEntry entry = ComponentSupplyCatalog.byId(BuiltInRegistries.ITEM.getKey(target.getItem()));
        if (entry == null) return;
        UUID network = entry.networked() ? target.networkId() : null;
        if (entry.networked() && network == null) return;
        if (playerInventory != null && playerInventory.isComponentSupply()) {
            componentSupplyCursor.take(entry);
            componentSupplyCursor.retune(network);
            return;
        }
        ItemStack carried = menu.getCarried();
        if (PickComponentPacket.isPicked(carried, entry, network)) return;
        // Inventory-mode Pick only moves the player's own items, so a terminal's transfer gate does not apply.
        if (!unlimited() && inventoryCount(entry) == 0 && !carried.is(entry.item())) {
            denyComponentSupplyNone(entry);
            return;
        }
        PacketDistributor.sendToServer(new PickComponentPacket(entry.id(), network));
    }

    /** Empties the cursor into the inventory; outside creative it must fit entirely. */
    private void returnHeld() {
        if (componentSupplyCursor.isHolding()) {
            componentSupplyCursor.release();
            return;
        }
        ItemStack carried = menu.getCarried();
        var player = Minecraft.getInstance().player;
        if (carried.isEmpty() || player == null) return;
        if (!unlimited() && !ReturnCarriedPacket.canFullyInsert(player.getInventory(), carried)) {
            setTimedPrompt(Component.translatable("createfactorycontroller.gui.prompt.inventory_full")
                    .withStyle(ChatFormatting.RED), 3000);
            ScreenSounds.deny();
            return;
        }
        PacketDistributor.sendToServer(ReturnCarriedPacket.KEEP_IF_FULL);
    }

    private void denyComponentSupplyNone(ComponentSupplyEntry entry) {
        setTimedPrompt(Component.translatable("createfactorycontroller.gui.prompt.component_supply_none",
                new ItemStack(entry.item()).getHoverName()).withStyle(ChatFormatting.RED), 3000);
        ScreenSounds.deny();
    }

    private void renderComponentSupplyPhantom(GuiGraphics graphics, int mouseX, int mouseY) {
        ComponentSupplyEntry held = componentSupplyCursor.entry();
        if (held == null) return;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 232);   // vanilla carried-item depth
        int x = mouseX - 8;
        int y = mouseY - 8;
        graphics.renderItem(componentSupplyCursor.displayStack(), x, y);
        CollapsiblePlayerInventory.renderStockCount(graphics, x, y, available(held),
                componentSupplyHoldUsable() ? 0xFFFFFFFF : UNAVAILABLE_COUNT_COLOR);
        graphics.pose().popPose();
    }

    /** Adjacent stock plus the inventory, which a terminal that may not move items leaves out. */
    public int available(ComponentSupplyEntry entry) {
        return adjacentStock(entry) + (inventoryUsable() ? inventoryCount(entry) : 0);
    }

    public int adjacentStock(ComponentSupplyEntry entry) {
        return menu.componentSupplyStock.count(entry.item());
    }

    /** False in a terminal that may not move items to and from the player. */
    public boolean inventoryUsable() {
        return canTransferItems();
    }

    public int inventoryCount(ComponentSupplyEntry entry) {
        var player = Minecraft.getInstance().player;
        return player == null ? 0 : PlayerInventorySource.count(player.getInventory(), entry.item());
    }

    /** While holding a networked Component Supply item, the adjacent stock's and inventory's networks it may be tuned to. */
    private Collection<UUID> componentSupplyTuneOptions() {
        ComponentSupplyEntry held = componentSupplyCursor.entry();
        var player = Minecraft.getInstance().player;
        if (held == null || !held.networked() || player == null) return List.of();
        Set<UUID> options = new LinkedHashSet<>(menu.componentSupplyStock.networks());
        options.addAll(PlayerInventorySource.networks(player.getInventory()));
        return options;
    }

    /** Creative: placing never consumes, so a zero count does not block. */
    private boolean unlimited() {
        var player = Minecraft.getInstance().player;
        return player != null && player.isCreative();
    }

    @Nullable
    public ComponentSupplyEntry heldEntry() {
        return componentSupplyCursor.entry();
    }

    /** Takes {@code entry}, or puts it back when it is already held. */
    public void onComponentSupplySlotClicked(ComponentSupplyEntry entry) {
        if (entry.equals(componentSupplyCursor.entry())) {
            releaseComponentSupply();
            return;
        }
        takeComponentSupply(entry);
    }

    /** Takes {@code entry}; already holding it keeps the current tuning. */
    public void takeComponentSupply(ComponentSupplyEntry entry) {
        if (entry.equals(componentSupplyCursor.entry())) return;
        componentSupplyCursor.take(entry);
    }

    public void releaseComponentSupply() {
        componentSupplyCursor.release();
    }

    public boolean useAdjacentContainers() {
        return menu.useAdjacentContainers;
    }

    public void setUseAdjacentContainers(boolean enabled) {
        menu.useAdjacentContainers = enabled;   // prediction; the header sync confirms it
        PacketDistributor.sendToServer(new SetAdjacentContainersPacket(menu.controllerPos, enabled));
    }

    public void onComponentSupplyToggled(boolean componentSupply) {
        ClientSettings.setComponentSupplyMode(componentSupply);
        if (componentSupply) returnRealCarriedInComponentSupply();
        else componentSupplyCursor.release();
    }

    private void completeConnection(VirtualComponentPosition clickedPos,
                                    @Nullable VirtualComponentWidget clickedWidget) {
        ConnectionModeState.Completion completion = connectionMode.finish(
                menu, clickedPos, clickedWidget == null ? null : clickedWidget.behaviour());
        clearPersistentPrompt();
        if (completion.status() == ConnectionModeState.CompletionStatus.ABORTED) {
            setTimedPrompt(CreateLang.translate("factory_panel.connection_aborted")
                    .style(ChatFormatting.WHITE).component(), 3000);
            return;
        }
        if (completion.status() == ConnectionModeState.CompletionStatus.INVALID) {
            ScreenSounds.deny();
            return;
        }

        ConnectionResolver.Result result = completion.result();
        assert result != null;
        if (!result.ok()) {
            showConnectionMessage(result);
            ScreenSounds.deny();
            return;
        }
        // A loop with no chosen orientation stays auto (-1): the renderer re-picks a clear orientation each frame,
        // just like an auto-bend normal wire, so it dodges components placed on its path later.
        PacketDistributor.sendToServer(new AddConnectionPacket(menu.controllerPos, result.type().name(),
                result.source(), result.sink(), completion.bendMode()));
        showConnectionMessage(result);
    }

    private void showConnectionMessage(ConnectionResolver.Result result) {
        if (result.validation().message() != null)
            setTimedPrompt(result.validation().message().get(), 3000);
    }

    private void completeRelocate(VirtualComponentPosition clicked, @Nullable VirtualComponentWidget widget) {
        VirtualComponentPosition from = pendingRelocateTarget;
        pendingRelocateTarget = null;
        clearPersistentPrompt();
        VirtualComponentBehaviour moving = componentAt(from);
        Component name = moving == null ? Component.empty() : moving.getName();
        if (widget == null && !FactoryControllerBlockEntity.isOutBoard(clicked)) {
            PacketDistributor.sendToServer(new MoveComponentPacket(menu.controllerPos, from, clicked));
            setTimedPrompt(Component.translatable("createfactorycontroller.gui.relocated", name)
                    .withStyle(ChatFormatting.GREEN), 3000);
        } else {
            setTimedPrompt(Component.translatable("createfactorycontroller.gui.relocation_aborted", name)
                    .withStyle(ChatFormatting.WHITE), 3000);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (pendingPlacement != null) {
            if (mouseMatches(CreateFactoryControllerClient.PLACE_COMPONENT, button) && isInCanvasArea(mouseX, mouseY)
                    && tryConfirmBlueprintPlacement(cellAt(mouseX, mouseY)))
                return true;
            cancelBlueprintPlacement();
            return true;
        }

        if (search.mouseClicked(mouseX, mouseY, button)) return true;

        if (nameBox != null) {
            boolean inNameBar = nameAreaBounds != null && nameAreaBounds.contains(
                    (int) mouseX, (int) mouseY, Rect2i.Boundary.HALF_OPEN);
            if (!nameBox.isFocused() && inNameBar && menu.hasSignal()) {
                nameBox.setFocused(true);
                nameBox.setCursorPosition(nameBox.getValue().length());
                nameBox.setHighlightPos(0);   // select all
                setFocused(nameBox);
                return true;
            }
            if (nameBox.isFocused() && !inNameBar)
                commitName();
        }

        if (menu.hasSignal() && heldStack().isEmpty() && networkSelector.isMouseOver(mouseX, mouseY)) {
            UUID net = networkSelector.getSelectedNetwork();
            if (net != null && menu.knownNetworks.contains(net)) {
                clearSelection();
                Minecraft.getInstance().setScreen(new NetworkSettingsScreen(this, net));
                return true;
            }
        }
        if (menu.hasSignal() && indicatorColumn.isMouseOver(mouseX, mouseY)) return true;

        if (isInCanvasArea(mouseX, mouseY)) {
            if (!menu.hasSignal()) return true;
            Vector2i center = canvasCenter();
            VirtualComponentPosition clicked = at(mouseX, mouseY, center.x, center.y);
            ItemStack carried = heldStack();
            VirtualComponentWidget widget = componentWidgetAt(clicked);
            boolean leftOrRight = button == 0 || button == 1;

            if (hoveredConn != null && leftOrRight && hasShiftDown()) {
                revealConnectionTooltip();
                PacketDistributor.sendToServer(new RemoveConnectionPacket(menu.controllerPos,
                        hoveredConn.connection.from, hoveredConn.connection.to, hoveredConn.connection.type.name()));
                selectedConnection = null;   // it's gone; let the hover re-resolve next frame
                ScreenSounds.wrench();
                return true;
            }

            if (mouseMatches(CreateFactoryControllerClient.PICK_COMPONENT, button) && widget != null && isBoardIdle()) {
                pickComponent(widget.behaviour());
                return true;
            }

            boolean isPreserved = isKeyHeld(CreateFactoryControllerClient.SELECTION_MODE);
            if (isPreserved && CreateFactoryControllerClient.DRAG_SELECTION.matchesMouse(button) && carried.isEmpty()
                    && !connectionMode.isActive() && pendingRelocateTarget == null) {
                beginDragSelection(mouseX, mouseY, true);
                return true;
            }

            if (leftOrRight && widget == null && carried.isEmpty() && !selected.isEmpty()
                    && !connectionMode.isActive() && pendingRelocateTarget == null && !isPreserved) {
                if (CreateFactoryControllerClient.PAN_VIEW.matchesMouse(button))
                    beginPan(mouseX, mouseY, true);
                else
                    clearSelection();
                return true;
            }
            if (CreateFactoryControllerClient.DRAG_SELECTION.matchesMouse(button)
                    && !CreateFactoryControllerClient.PAN_VIEW.matchesMouse(button) && carried.isEmpty()
                    && !connectionMode.isActive() && pendingRelocateTarget == null
                    && (isPreserved || widget == null)) {
                beginDragSelection(mouseX, mouseY, isPreserved);
                return true;
            }

            if (mouseMatches(CreateFactoryControllerClient.PLACE_COMPONENT, button) && !carried.isEmpty()
                    && widget == null && !connectionMode.isActive() && pendingRelocateTarget == null) {
                clearSelection();
                attachCarriedAt(clicked, carried);
                return true;
            }
            if (mouseMatches(CreateFactoryControllerClient.RETURN_COMPONENT, button) && !carried.isEmpty()
                    && widget == null && !connectionMode.isActive() && pendingRelocateTarget == null) {
                returnHeld();
                return true;
            }

            // Connection mode: the clicked cell is the other end of the pending wire (handled in completeConnection).
            if (connectionMode.isActive() && leftOrRight) {
                completeConnection(clicked, widget);
                return true;
            }

            // Relocate mode: the clicked cell is the pending component's destination (handled in completeRelocate).
            if (pendingRelocateTarget != null && leftOrRight) {
                completeRelocate(clicked, widget);
                return true;
            }

            // Selection handling — suppressed when hovering a connection (connection takes priority).
            if (leftOrRight && widget != null && hoveredConn == null) {
                if (componentSupplyCursor.isHolding()) return true;   // a phantom never acts on an existing component

                Vector2d world = screenToCanvas(new Vector2d(mouseX, mouseY), new Vector2d(center));
                if (hasShiftDown()) {
                    // Check once so a blocked terminal gives one prompt and keeps the selection.
                    if (isRemovalDenied()) return true;
                    if (selected.contains(clicked)){
                        for (VirtualComponentPosition p : new ArrayList<>(selected)) {
                            VirtualComponentWidget w = componentWidgetAt(p);
                            if (w != null) w.remove(this);
                        }
                        clearSelection();
                    } else {
                        widget.remove(this);
                    }
                    return true;
                }
                if (button == 0 && selected.contains(clicked)) {
                    batchMove.begin(widget.position());
                    return true;
                }
                return widget.onClick(this, carried, world.x, world.y, button);
            }

            // Pan-view button → start a drag-pan.
            if (CreateFactoryControllerClient.PAN_VIEW.matchesMouse(button)) {
                beginPan(mouseX, mouseY, false);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        // A few pixels of travel from the board-anchored origin promotes the click to a drag.
        if (CreateFactoryControllerClient.DRAG_SELECTION.matchesMouse(button) && dragSelection != null) {
            updateDragSelectionMovement(mouseX, mouseY);
            return true;
        }
        // Batch relocate: just consume the drag — the delta is recomputed every frame by BatchMoveState,
        // which also tracks camera pans made without moving the mouse.
        if (button == 0 && batchMove.isActive())
            return true;
        if (isDragging && CreateFactoryControllerClient.PAN_VIEW.matchesMouse(button)) {
            if (mouseX != panStartX || mouseY != panStartY) panMoved = true;
            viewport.translate(new Vector2d(-deltaX / viewport.getZoomFactor(), -deltaY / viewport.getZoomFactor()));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && heldPress != null) {
            releaseHeldPress();
            return true;
        }
        if (CreateFactoryControllerClient.DRAG_SELECTION.matchesMouse(button) && dragSelection != null) {
            DragSelectionState completed = dragSelection;
            dragSelection = null;
            if (completed.hasMoved()) {
                completed.applyTo(
                        selected, componentWidgets.keySet(), screenToCanvas(new Vector2d(mouseX, mouseY), new Vector2d(canvasCenter())), CANVAS_COMPONENT_SIZE);
            } else if (completed.isPreserved()) {
                // A Selection-Mode click toggles the component, or clears on empty.
                toggleOrClearAt(mouseX, mouseY);
            } else {
                // a normal-mode click on empty space → drop the selection, then place a carried component if any
                clearSelection();
                attachCarriedAt(cellAt(mouseX, mouseY), heldStack());
            }
            return true;
        }
        if (button == 0 && batchMove.isActive()) {
            commitBatchRelocate();
            return true;
        }
        if (CreateFactoryControllerClient.PAN_VIEW.matchesMouse(button) && isDragging) {
            boolean shouldClearSelection = clearSelectionOnPanClick && !panMoved
                    && mouseX == panStartX && mouseY == panStartY;
            isDragging = false;
            panMoved = false;
            clearSelectionOnPanClick = false;
            if (shouldClearSelection) clearSelection();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void beginPan(double mouseX, double mouseY, boolean clearSelectionIfClicked) {
        isDragging = true;
        panMoved = false;
        clearSelectionOnPanClick = clearSelectionIfClicked;
        panStartX = mouseX;
        panStartY = mouseY;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!menu.hasSignal()) return false;
        if (networkSelector.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        if (search.mouseScrolled(mouseX, mouseY, scrollY)) return true;

        if (isInCanvasArea(mouseX, mouseY)) {
            Vector2i center = canvasCenter();

            if (hasShiftDown()) {
                if (connectionMode.isActive()) {
                    connectionMode.cycleType(menu, hoveredPosition, (int) Math.signum(-scrollY));
                    return true;
                }
                // A scroll releases the arrow-mode lock; reconcile then resolves the tooltip to the hovered wire.
                if (connArrowLocked) {
                    revealConnectionTooltip();
                    connArrowLocked = false;
                    return true;
                }
                if (!hoverHits.isEmpty()) {
                    int idx = 0;
                    for (int i = 0; i < hoverHits.size(); i++)
                        if (Connection.sameConnection(hoverHits.get(i).connection, selectedConnection)) { idx = i; break; }
                    idx = Math.floorMod(idx + (int) Math.signum(-scrollY), hoverHits.size());
                    selectedConnection = hoverHits.get(idx).connection;   // timer keeps running across the switch
                    revealConnectionTooltip();
                    return true;
                }
                networkSelector.scrollSelection(scrollY);
                return true;
            }

            int level = Math.clamp(viewport.getZoomLevel() + (int) Math.signum(scrollY), MIN_ZOOM_LEVEL, MAX_ZOOM_LEVEL);
            zoomAt(level, mouseX, mouseY, center.x, center.y);
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Zoom around a screen point, keeping the world point beneath it stationary. */
    private void zoomAt(int level, double x, double y, double centerX, double centerY) {
        Viewport next = new Viewport(viewport);
        double oldZoom = viewport.getZoomFactor();
        next.setZoomLevel(level);
        double offset = 1.0 / oldZoom - 1.0 / next.getZoomFactor();
        next.translate(new Vector2d((x - centerX) * offset, (y - centerY) * offset));
        viewport.set(next);
    }

    /**
     * Pans the view from the game's movement keybindings (Forward/Back/Left/Right — WASD by default)
     * currently held. Called once per frame and scaled by the real frame-delta time so movement stays
     * smooth at any framerate; the speed is constant in screen pixels (divided by the zoom to get world
     * px), so it feels the same at any zoom. Skipped while renaming so typed letters don't move the board.
     */
    private void tickKeyboardPan() {
        long now = Util.getMillis();
        long previous = lastPanFrameMs;
        lastPanFrameMs = now;
        if (previous == 0) return;

        if (nameBox != null && nameBox.isFocused() || search.isFocused()) return;
        Minecraft mc = Minecraft.getInstance();
        double dx = 0, dy = 0;
        if (panActive(mc.options.keyLeft))  dx -= 1;
        if (panActive(mc.options.keyRight)) dx += 1;
        if (panActive(mc.options.keyUp))    dy -= 1;
        if (panActive(mc.options.keyDown))  dy += 1;
        if (dx == 0 && dy == 0) return;

        // Seconds since the last frame, clamped so a hitch / paused frame can't fling the view.
        double elapsedSec = Math.min((now - previous) / 1000.0, 0.1);
        double step = KEY_PAN_SPEED * elapsedSec / viewport.getZoomFactor();
        viewport.translate(new Vector2d(dx * step, dy * step));
    }

    /** Whether {@code mapping}'s bound keyboard key is physically held.
      * Matches the binding's key and modifier; extra held modifiers are ignored when it has none (Shift-Place). */
    private static boolean keyMatches(KeyMapping mapping, InputConstants.Key key) {
        return mapping.getKey().equals(key) && mapping.getKeyModifier().isActive(null);
    }

    private static boolean mouseMatches(KeyMapping mapping, int button) {
        return keyMatches(mapping, InputConstants.Type.MOUSE.getOrCreate(button));
    }

    /** No connection, relocate, batch-move or drag-selection gesture is in progress. */
    private boolean isBoardIdle() {
        return !connectionMode.isActive() && pendingRelocateTarget == null && !batchMove.isActive()
                && dragSelection == null;
    }

    /** Pick / Place / Return bound to a keyboard key: act on the hovered cell. */
    private boolean handleComponentKey(InputConstants.Key key) {
        if (pendingPlacement != null) {
            if (keyMatches(CreateFactoryControllerClient.PLACE_COMPONENT, key)) {
                if (hoveredPosition == null || !tryConfirmBlueprintPlacement(hoveredPosition))
                    cancelBlueprintPlacement();
                return true;
            }
            if (keyMatches(CreateFactoryControllerClient.RETURN_COMPONENT, key)) {
                cancelBlueprintPlacement();
                return true;
            }
            return false;
        }
        if (hoveredPosition == null || !isBoardIdle()) return false;
        VirtualComponentWidget widget = componentWidgetAt(hoveredPosition);
        if (keyMatches(CreateFactoryControllerClient.PICK_COMPONENT, key) && widget != null) {
            pickComponent(widget.behaviour());
            return true;
        }
        ItemStack carried = heldStack();
        if (widget != null || carried.isEmpty()) return false;
        if (keyMatches(CreateFactoryControllerClient.PLACE_COMPONENT, key)) {
            clearSelection();
            attachCarriedAt(hoveredPosition, carried);
            return true;
        }
        if (keyMatches(CreateFactoryControllerClient.RETURN_COMPONENT, key)) {
            returnHeld();
            return true;
        }
        return false;
    }

    private static boolean isKeyHeld(KeyMapping mapping) {
        InputConstants.Key key = mapping.getKey();
        if (key.getType() != InputConstants.Type.KEYSYM || key.getValue() == InputConstants.UNKNOWN.getValue())
            return false;
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key.getValue());
    }

    private boolean panActive(KeyMapping mapping) {
        InputConstants.Key key = mapping.getKey();
        if (key.getType() != InputConstants.Type.KEYSYM || key.getValue() == InputConstants.UNKNOWN.getValue())
            return false;
        int code = key.getValue();
        if (!heldPanKeys.contains(code)) return false;
        if (!isKeyHeld(mapping)) { heldPanKeys.remove(code); return false; }
        return true;
    }

    /** Whether {@code keyCode} is bound to one of the four movement (pan) keybindings. */
    private static boolean isPanKey(int keyCode) {
        var o = Minecraft.getInstance().options;
        return isBoundTo(o.keyUp, keyCode) || isBoundTo(o.keyDown, keyCode)
            || isBoundTo(o.keyLeft, keyCode) || isBoundTo(o.keyRight, keyCode);
    }

    private static boolean isBoundTo(KeyMapping mapping, int keyCode) {
        InputConstants.Key key = mapping.getKey();
        return key.getType() == InputConstants.Type.KEYSYM && key.getValue() == keyCode
            && keyCode != InputConstants.UNKNOWN.getValue();
    }

    private void onViewportChanged(Viewport.ObservableViewport changed) {
        clampView();
        // Cache a snapshot, not the observed instance, so retargeting cannot alter another controller's view.
        VIEW_CACHE.put(viewKey(), new Viewport(changed));
    }

    /**
     * Clamps the pan so the visible canvas never extends past the finite board. When the viewport is
     * wider than the board on an axis (zoomed far out), that axis is centred on the board instead.
     * Call after any change to the viewport or the window size.
     */
    private void clampView() {
        Vector2d center = new Vector2d(viewport.getCenter());
        Vector2d halfView = new Vector2d(
                imageWidth - 2 * CANVAS_SIDE_PADDING,
                imageHeight - CANVAS_TOP_PADDING - CANVAS_BOTTOM_PADDING)
                .div(2 * viewport.getZoomFactor());
        // Collapse bounds to the board midpoint on axes where the viewport is wider than the board.
        double mid = (BOARD_MIN_PX + BOARD_MAX_PX) / 2.0;
        Vector2d midpoint = new Vector2d(mid, mid);
        Vector2d lower = new Vector2d(BOARD_MIN_PX, BOARD_MIN_PX).add(halfView).min(midpoint);
        Vector2d upper = new Vector2d(BOARD_MAX_PX, BOARD_MAX_PX).sub(halfView).max(midpoint);
        center.max(lower).min(upper);
        if (!center.equals(viewport.getCenter())) viewport.setCenter(center);
    }

    /** Pans so {@code pos}'s cell is at the canvas centre (as near as the board edge allows); zoom unchanged. */
    private void centreOn(VirtualComponentPosition pos) {
        viewport.setCenter(new Vector2d(pos.x() + 0.5, pos.y() + 0.5).mul(CANVAS_COMPONENT_SIZE));
        clampView();
    }

    /** Maps a screen position to canvas-world coordinates. */
    private Vector2d screenToCanvas(Vector2dc screen, Vector2dc screenCenter) {
        return viewport.screenToCanvas(new Vector2d(screen).sub(screenCenter));
    }

    /** Maps canvas-world coordinates back to the current screen position. */
    private Vector2d canvasToScreen(Vector2dc world, Vector2dc screenCenter) {
        return viewport.canvasToScreen(world).add(screenCenter);
    }

    private static VirtualComponentPosition cellAtWorld(double worldX, double worldY) {
        return new VirtualComponentPosition(
                (int) Math.floor(worldX / CANVAS_COMPONENT_SIZE),
                (int) Math.floor(worldY / CANVAS_COMPONENT_SIZE));
    }

    /** Maps a screen position to the canvas cell it falls into. */
    private VirtualComponentPosition at(double posX, double posY, int centerX, int centerY) {
        Vector2d world = screenToCanvas(new Vector2d(posX, posY), new Vector2d(centerX, centerY));
        return cellAtWorld(world.x, world.y);
    }

    // ── JEI ghost drop (drag an item/fluid/gas from JEI onto an empty board gauge to set its filter) ──────────────

    /** A board gauge offered as a JEI ghost drop target: its on-screen cell rect + the resolver that converts a dragged
     *  ingredient into its filter. */
    public record GhostGaugeTarget(net.minecraft.client.renderer.Rect2i area, VirtualComponentPosition pos,
                                   GaugeFilterResolver resolver) {}

    /** The ghost drop hitbox is the central {@value #GHOST_TARGET_SIZE}×{@value #GHOST_TARGET_SIZE} of the gauge (the
     *  gauge body), not the whole {@link #CANVAS_COMPONENT_SIZE} cell — so a drop only registers over the gauge itself. */
    private static final int GHOST_TARGET_SIZE = 8;

    /** Screen rect of the gauge's central drop area, inverting {@link #at}: {@code screen = (world − view)·zoom + center},
     *  where the world span is the middle {@link #GHOST_TARGET_SIZE} of the cell. */
    private net.minecraft.client.renderer.Rect2i cellScreenRect(VirtualComponentPosition pos) {
        Vector2i center = canvasCenter();
        double zoom = viewport.getZoomFactor();
        double margin = (CANVAS_COMPONENT_SIZE - GHOST_TARGET_SIZE) / 2.0;   // centre the 8×8 area in the 16 cell
        Vector2d screen = viewport.canvasToScreen(new Vector2d(pos.x() * (double) CANVAS_COMPONENT_SIZE + margin,
                pos.y() * (double) CANVAS_COMPONENT_SIZE + margin));
        int sx = (int) Math.round(screen.x) + center.x;
        int sy = (int) Math.round(screen.y) + center.y;
        int size = (int) Math.ceil(GHOST_TARGET_SIZE * zoom);
        return new net.minecraft.client.renderer.Rect2i(sx, sy, size, size);
    }

    /** Every empty, on-screen gauge, as a JEI drop target. Only empty gauges (setting a filter), and only those whose
     *  cell centre lies in the canvas (so off-board / panel-covered gauges get no stray target). */
    public List<GhostGaugeTarget> ghostGaugeTargets() {
        List<GhostGaugeTarget> out = new ArrayList<>();
        for (VirtualComponentWidget w : componentWidgets.values()) {
            if (!(w.behaviour() instanceof VirtualGaugeBehaviour g) || !g.filter.isEmpty()) continue;
            net.minecraft.client.renderer.Rect2i area = cellScreenRect(w.position());
            if (!isInCanvasArea(area.getX() + area.getWidth() / 2.0,
                    area.getY() + area.getHeight() / 2.0)) continue;
            out.add(new GhostGaugeTarget(area, w.position(), g.filterResolver()));
        }
        return out;
    }

    /** JEI drop of a filter built by the gauge's {@link GaugeFilterResolver#fromIngredient} onto {@code pos}: set it
     *  if it's still an empty gauge that accepts it. Reuses the same {@link GaugeSetItemPacket} the carried-item click path sends. */
    public void setGaugeFilterFromJei(VirtualComponentPosition pos, ItemStack stack) {
        if (!(componentAt(pos) instanceof VirtualGaugeBehaviour g) || !g.filter.isEmpty()) return;
        if (!g.filterResolver().acceptsFilter(stack)) return;
        PacketDistributor.sendToServer(new GaugeSetItemPacket(menu.controllerPos, pos, stack.copyWithCount(1), false));
    }

    private Rect2i canvasArea() {
        return Rect2i.fromXYWH(leftPos + CANVAS_SIDE_PADDING, topPos + CANVAS_TOP_PADDING,
                imageWidth - 2 * CANVAS_SIDE_PADDING,
                imageHeight - CANVAS_TOP_PADDING - CANVAS_BOTTOM_PADDING);
    }

    private Vector2i canvasCenter() {
        Rect2i canvas = canvasArea();
        return canvas.topLeft().add(canvas.bottomRight()).div(2);
    }

    private boolean isInCanvasArea(double x, double y) {
        if (!canvasArea().contains((int) x, (int) y, Rect2i.Boundary.HALF_OPEN)) return false;

        if (playerInventory != null && playerInventory.blocksCanvas(x, y)) return false;

        if (networkSelector.isMouseOver(x, y)) return false;
        if (indicatorColumn.isMouseOver(x, y)) return false;

        // Settings button — let its click reach the widget (via super.mouseClicked) instead of panning.
        if (settingsButton != null && x >= settingsButtonX() && x < settingsButtonX() + SETTINGS_BTN_W
                && y >= settingsButtonY() && y < settingsButtonY() + SETTINGS_BTN_H) return false;
        if (x >= settingsButtonX() && x < settingsButtonX() + SETTINGS_BTN_W
                && y >= blueprintButtonY() && y < blueprintButtonY() + SETTINGS_BTN_H) return false;
        if (search.isMouseOver(x, y)) return false;

        return true;
    }

    @Override
    public FactoryControllerScreen boardScreen() {
        return this;
    }

    /** Return true if cancel the key pressed */
    public boolean onKeyPressedPre(int keyCode) {
        return search.focusShortcut(keyCode);
    }
    /** Called by SyncPanelStatePacket after menu.gauges/knownNetworks are refreshed. */
    @Override
    public void onPanelSync() {
        rebuildGaugeWidgets();   // components were replaced with fresh instances; re-index them
        if (indicatorColumn != null) indicatorColumn.refresh();
    }

    public int guiWidth()  { return imageWidth; }
    public int guiHeight() { return imageHeight; }

    /** JEI exclusion zones: the cosmetic controller model in the bottom-left corner, and the terminal tab strip. */
    @Override
    public List<net.minecraft.client.renderer.Rect2i> getExtraAreas() {
        var model = new net.minecraft.client.renderer.Rect2i(leftPos - 74, topPos + imageHeight - 80, 74, 80);
        if (tabStrip == null || !tabStrip.visible) return List.of(model);
        return List.of(model, tabStrip.area());
    }

    @Override
    @Nullable
    public ComponentPath nextFocusPath(FocusNavigationEvent event) {
        return null;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (nameBox != null && nameBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER
                    || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                commitName();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                nameBox.setValue(menu.controllerName);
                nameBox.setFocused(false);
                collapseNameSelection();
                return true;
            }
            if (nameBox.keyPressed(keyCode, scanCode, modifiers) || nameBox.canConsumeInput())
                return true;
        }

        if (search.keyPressed(keyCode, scanCode, modifiers)) return true;

        if (!menu.hasSignal()) return super.keyPressed(keyCode, scanCode, modifiers);

        if (componentSupplyCursor.isHolding() && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            componentSupplyCursor.release();
            return true;
        }

        if (pendingPlacement != null && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            cancelBlueprintPlacement();
            return true;
        }

        if (connectionMode.isActive() && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            connectionMode.clear();
            clearPersistentPrompt();
            setTimedPrompt(CreateLang.translate("factory_panel.connection_aborted")
                    .style(ChatFormatting.WHITE).component(), 3000);
            return true;
        }

        if (pendingRelocateTarget != null && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            VirtualComponentBehaviour moving = componentAt(pendingRelocateTarget);
            Component name = moving == null ? Component.empty() : moving.getName();
            pendingRelocateTarget = null;
            clearPersistentPrompt();
            setTimedPrompt(Component.translatable("createfactorycontroller.gui.relocation_aborted", name)
                    .withStyle(ChatFormatting.WHITE), 3000);
            return true;
        }

        if (batchMove.isActive() && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            batchMove.cancel();
            return true;
        }

        if (search.shortcutPressed(keyCode)) return true;

        if (pendingPlacement == null && playerInventory != null) {
            if (playerInventory.componentSupplyKeyPressed(keyCode, scanCode)) return true;
        }

        if (isPanKey(keyCode)) heldPanKeys.add(keyCode);

        if (handleComponentKey(InputConstants.getKey(keyCode, scanCode))) return true;

        VirtualComponentBehaviour hover = componentAt(hoveredPosition);

        if (CreateFactoryControllerClient.START_CONNECTION.matches(keyCode, scanCode) && hover != null
                && !connectionMode.isActive() && pendingRelocateTarget == null && selected.isEmpty()) {
            beginConnectionMode(hoveredPosition);
            return true;
        }

        if (CreateFactoryControllerClient.RELOCATE_COMPONENT.matches(keyCode, scanCode) && hover != null
                && !connectionMode.isActive() && pendingRelocateTarget == null && selected.isEmpty()) {
            beginRelocateMode(hoveredPosition);
            return true;
        }

        if (CreateFactoryControllerClient.TOGGLE_ALWAYS_SHOW_LABEL.matches(keyCode, scanCode)) {
            ClientConfig.toggleAlwaysShowLabel();
            return true;
        }

        if (CreateFactoryControllerClient.CYCLE_ARROW_MODE.matches(keyCode, scanCode)) {
            if (hoveredConn != null) {
                revealConnectionTooltip();
                connArrowLocked = true;
                ScreenSounds.wrench();
                PacketDistributor.sendToServer(new CycleConnectionArrowModePacket(menu.controllerPos,
                        hoveredConn.connection.from, hoveredConn.connection.to, hoveredConn.connection.type.name(),
                        CycleConnectionArrowModePacket.PATH));
                return true;
            }

            if (connectionMode.isActive()) {
                if (connectionMode.cyclePath(menu, hoveredPosition, () ->
                        ConnectionPathResolver.autoLoopOrientation(connectionMode.initiator(), occupiedCells()))) {
                    ScreenSounds.wrench();
                }
                return true;
            }

            if (hover != null) {
                Integer mode = outgoingArrowBendMode(hoveredPosition);
                if (mode != null) {
                    char[] dots = {'□', '□', '□', '□'};   // □□□□
                    dots[(mode + 1) % 4] = '■';                         // ■ marks the active mode (auto -1 → 0)
                    setTimedPrompt(CreateLang.translate("factory_panel.cycled_arrow_path", new String(dots))
                            .style(ChatFormatting.WHITE).component(), 3000);
                    ScreenSounds.wrench();
                    PacketDistributor.sendToServer(new CycleArrowModePacket(menu.controllerPos, hoveredPosition));
                }
                return true;
            }
        }

        if (CreateFactoryControllerClient.CYCLE_OPERATION_MODE.matches(keyCode, scanCode)) {
            // Loop preview: switch-mode flips the arrow direction instead of cycling the initiator's op mode.
            if (connectionMode.flipLoopDirection(menu, hoveredPosition, () ->
                    ConnectionPathResolver.autoLoopOrientation(connectionMode.initiator(), occupiedCells()))) {
                ScreenSounds.wrench();
                return true;
            }
            // A committed loop wire: switch-mode flips its arrow direction (reverse is a no-op for a self-edge).
            if (hoveredConn != null && hoveredConn.connection.isLoop()) {
                revealConnectionTooltip();
                connArrowLocked = true;
                Connection conn = hoveredConn.connection;
                ScreenSounds.wrench();
                PacketDistributor.sendToServer(new CycleConnectionArrowModePacket(menu.controllerPos,
                        conn.from, conn.to, conn.type.name(), CycleConnectionArrowModePacket.DIRECTION));
                return true;
            }
            if (hoveredConn != null && hoveredConn.connection.type.reversible()) {
                revealConnectionTooltip();
                Connection conn = hoveredConn.connection;
                if (conn.canReverse(this::componentAt)) {
                    ScreenSounds.wrench();
                    PacketDistributor.sendToServer(new ReverseConnectionPacket(menu.controllerPos, conn.from, conn.to, conn.type.name()));
                } else {
                    ScreenSounds.deny();
                }
                return true;
            }
            if (hover == null) return super.keyPressed(keyCode, scanCode, modifiers);
            ScreenSounds.wrench();
            PacketDistributor.sendToServer(new CycleOperationModePacket(menu.controllerPos, hoveredPosition));
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        heldPanKeys.remove(keyCode);
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Nullable
    private Integer outgoingArrowBendMode(VirtualComponentPosition pos) {
        VirtualComponentBehaviour self = componentAt(pos);
        if (self == null) return null;
        List<Connection> toCycle = self.connectionsToCycle();
        return toCycle.isEmpty() ? null : toCycle.getFirst().arrowBendMode;
    }

    /** Builds a {@link ConnectionWidget} for every visible incoming connection this frame.
      * Board cells holding a component — the obstacle set connection paths route around (endpoints excepted). */
    private Set<VirtualComponentPosition> occupiedCells() {
        Set<VirtualComponentPosition> occupied = new java.util.HashSet<>();
        for (VirtualComponentWidget w : componentWidgets.values()) occupied.add(w.position());
        return occupied;
    }

    private List<ConnectionWidget> buildConnectionWidgets(Rect2i visibleArea) {
        Set<VirtualComponentPosition> occupied = occupiedCells();

        List<ConnectionWidget> result = new ArrayList<>();
        for (VirtualComponentWidget sink : componentWidgets.values()) {
            for (var conn : sink.behaviour().incomingConnections()) {
                if (!ConnectionPathResolver.spanVisible(conn.from, conn.to, visibleArea)) continue;
                List<org.joml.Vector2i> path = ConnectionPathResolver.resolvePath(conn, occupied);
                result.add(new ConnectionWidget(conn, path));
            }
        }
        return result;
    }

    /** Rebuilds the position→widget index from the synced component list, preserving widget-owned client state. */
    private void rebuildGaugeWidgets() {
        movePreview = null;   // the live components it was reconstructed from just changed
        movePreviewKey = null;
        Map<VirtualComponentPosition, VirtualComponentWidget> previousWidgets = new LinkedHashMap<>(componentWidgets);
        componentWidgets.clear();
        // Cells whose component is new or a fresh instance (full upsert), then the ones left empty; STATE deltas
        // mutate existing instances, so those cells don't count.
        Set<VirtualComponentPosition> changed = new HashSet<>();
        for (VirtualComponentBehaviour b : menu.components) {
            VirtualComponentWidget previous = previousWidgets.remove(b.position());
            if (previous == null || previous.behaviour() != b) changed.add(b.position());
            VirtualComponentWidget widget = ComponentWidgetRegistry.create(b, previous);
            if (widget != null) componentWidgets.put(b.position(), widget);
        }
        changed.addAll(previousWidgets.keySet());
        search.componentsChanged(changed);
        batchMove.reconcile(componentWidgets.keySet()).ifPresent(reconciled -> {
            selected.clear();
            selected.addAll(reconciled);
        });
        // Drop selected cells that no longer hold a component
        selected.retainAll(componentWidgets.keySet());
    }

    /** The widget at {@code pos}, or {@code null} if the cell is empty (O(1)). */
    @Nullable
    public VirtualComponentWidget componentWidgetAt(@Nullable VirtualComponentPosition pos) {
        return pos == null ? null : componentWidgets.get(pos);
    }

    /** The component at {@code pos} (any type), or {@code null} if the cell is empty. */
    @Nullable
    private VirtualComponentBehaviour componentAt(@Nullable VirtualComponentPosition pos) {
        VirtualComponentWidget w = componentWidgetAt(pos);
        return w == null ? null : w.behaviour();
    }
}
