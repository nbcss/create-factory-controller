package io.github.nbcss.createfactorycontroller.content.sound;

import com.simibubi.create.AllSoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;

import java.util.List;

/**
 * A sound the server decides on. {@link ControllerSounds} picks who hears it; ponder scenes play it directly.
 * Create's entries scale their event's volume and pitch, so the ones used here have that scale applied.
 */
public record BoardSound(SoundEvent event, SoundSource source, float volume, float pitch) {

    public static final BoardSound MOVE = new BoardSound(SoundEvents.COPPER_BREAK, SoundSource.BLOCKS, 1f, 1f);
    public static final BoardSound CONNECT =
            new BoardSound(SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.5f, 0.5f);

    /** As loud as Create's own factory gauge. */
    public static final List<BoardSound> GAUGE_SATISFIED = List.of(
            new BoardSound(AllSoundEvents.CONFIRM.getMainEvent(), SoundSource.PLAYERS, 0.0375f, 0.8f),
            new BoardSound(AllSoundEvents.CONFIRM_2.getMainEvent(), SoundSource.PLAYERS, 0.125f, 0.575f));
    public static final List<BoardSound> REQUEST_SENT = List.of(
            new BoardSound(AllSoundEvents.CONFIRM.getMainEvent(), SoundSource.PLAYERS, 0.125f, 1.2f),
            new BoardSound(AllSoundEvents.STOCK_LINK.getMainEvent(), SoundSource.BLOCKS, 0.5f, 1f));
    public static final List<BoardSound> REQUEST_FAILED = List.of(
            new BoardSound(AllSoundEvents.DENY.getMainEvent(), SoundSource.PLAYERS, 0.25f, 0.5f));

    /** Same as {@code ScreenSounds.deny()}. */
    public static final BoardSound DENY =
            new BoardSound(AllSoundEvents.DENY.getMainEvent(), SoundSource.MASTER, 0.25f, 1f);

    /** The place sound of the component's underlying block (matches Create placing a gauge). */
    public static BoardSound place(Item item) {
        return new BoardSound(soundType(item).getPlaceSound(), SoundSource.BLOCKS, 1f, 1f);
    }

    public static BoardSound remove(Item item) {
        SoundType type = soundType(item);
        return new BoardSound(type.getBreakSound(), SoundSource.BLOCKS, (type.volume + 1f) / 2f, type.pitch * 0.8f);
    }

    @SuppressWarnings("deprecation")   // a board component has no block in the world
    private static SoundType soundType(Item item) {
        return Block.byItem(item).defaultBlockState().getSoundType();
    }
}
