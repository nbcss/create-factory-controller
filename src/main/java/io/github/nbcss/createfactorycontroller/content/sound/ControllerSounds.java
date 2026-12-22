package io.github.nbcss.createfactorycontroller.content.sound;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/** Server side of a controller's sounds. Queued sounds play at the end of the tick, each at most once. */
public final class ControllerSounds {
    private final Set<BoardSound> forViewers = new LinkedHashSet<>();
    private final Set<BoardSound> inWorld = new LinkedHashSet<>();

    /** A board edit, heard by everyone with the controller open. */
    public void playToViewers(BoardSound sound) {
        forViewers.add(sound);
    }

    /** The controller at work, heard around the block and by viewers too far away for that. */
    public void playInWorld(List<BoardSound> sounds) {
        inWorld.addAll(sounds);
    }

    /** A rejected action, heard only by the player who tried it. */
    public static void deny(Player player) {
        if (player instanceof ServerPlayer actor) send(actor, BoardSound.DENY);
    }

    public void flush(ServerLevel level, BlockPos pos, Supplier<List<ServerPlayer>> viewers) {
        if (forViewers.isEmpty() && inWorld.isEmpty()) return;
        Vec3 center = Vec3.atCenterOf(pos);
        for (BoardSound sound : inWorld)
            level.playSound(null, pos, sound.event(), sound.source(), sound.volume(), sound.pitch());
        for (ServerPlayer viewer : viewers.get()) {
            for (BoardSound sound : forViewers) send(viewer, sound);
            for (BoardSound sound : inWorld)
                if (viewer.level() != level || !viewer.position().closerThan(center, sound.event().getRange(sound.volume())))
                    send(viewer, sound);
        }
        forViewers.clear();
        inWorld.clear();
    }

    /** Plays at the player's own position, so a terminal hears it anywhere. */
    private static void send(ServerPlayer player, BoardSound sound) {
        player.playNotifySound(sound.event(), sound.source(), sound.volume(), sound.pitch());
    }
}
