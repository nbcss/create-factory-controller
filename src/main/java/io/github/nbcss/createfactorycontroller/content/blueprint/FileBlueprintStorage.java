package io.github.nbcss.createfactorycontroller.content.blueprint;

import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** The client's local blueprint directory. */
public final class FileBlueprintStorage extends BlueprintStorage {
    private final Path directory;

    public FileBlueprintStorage(Path directory) {
        this.directory = directory;
    }

    private Path path(String name) {
        return directory.resolve(fileName(name));
    }

    @Override
    public List<String> names() {
        if (!Files.isDirectory(directory)) return List.of();
        try (var files = Files.list(directory)) {
            return blueprintNames(files.filter(Files::isRegularFile).map(path -> path.getFileName().toString()));
        } catch (IOException ignored) {
            return List.of();
        }
    }

    @Override
    public void openFolder() {
        try {
            Files.createDirectories(directory);
        } catch (IOException ignored) {
            return;
        }
        Util.getPlatform().openUri(directory.toUri());
    }

    @Override
    public boolean exists(String name) {
        return isValidBlueprintName(name) && Files.isRegularFile(path(name));
    }

    @Override
    public boolean sameBlueprint(String first, String second) {
        Path a = path(first), b = path(second);
        if (a.equals(b)) return true;
        try {
            return Files.isRegularFile(a) && Files.isRegularFile(b) && Files.isSameFile(a, b);
        } catch (IOException ignored) {
            return false;
        }
    }

    @Override
    public long size(String name) throws IOException {
        return Files.size(path(name));
    }

    @Override
    public byte[] payload(String name) throws IOException {
        return Files.readAllBytes(path(name));
    }

    @Override
    protected CompoundTag readTag(String name) throws IOException {
        return NbtIo.readCompressed(path(name), NbtAccounter.unlimitedHeap());
    }

    @Override
    protected void writeTag(String name, CompoundTag root) throws IOException {
        Path target = path(name);
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".saving-", EXTENSION + ".tmp");
        boolean moved = false;
        try {
            NbtIo.writeCompressed(root, temporary);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            moved = true;
        } finally {
            if (!moved) Files.deleteIfExists(temporary);
        }
    }

    @Override
    protected void delete(String name) throws IOException {
        Files.deleteIfExists(path(name));
    }
}
