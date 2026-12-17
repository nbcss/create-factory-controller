package io.github.nbcss.createfactorycontroller.content.ponder;

import io.github.nbcss.createfactorycontroller.content.blueprint.BlueprintStorage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Compressed blueprints owned by a single replay. */
final class PonderBlueprintStorage extends BlueprintStorage {
    private final Map<String, byte[]> files = new HashMap<>();

    @Override
    public List<String> names() {
        return blueprintNames(files.keySet().stream());
    }

    @Override
    public void openFolder() {}

    @Override
    public boolean exists(String name) {
        return isValidBlueprintName(name) && files.containsKey(fileName(name));
    }

    @Override
    public boolean sameBlueprint(String first, String second) {
        return fileName(first).equals(fileName(second));
    }

    @Override
    public long size(String name) throws IOException {
        return payload(name).length;
    }

    @Override
    public byte[] payload(String name) throws IOException {
        byte[] bytes = files.get(fileName(name));
        if (bytes == null) throw new IOException("Missing blueprint: " + name);
        return bytes;
    }

    @Override
    protected CompoundTag readTag(String name) throws IOException {
        return NbtIo.readCompressed(new ByteArrayInputStream(payload(name)), NbtAccounter.unlimitedHeap());
    }

    @Override
    protected void writeTag(String name, CompoundTag root) throws IOException {
        files.put(fileName(name), compress(root));
    }

    @Override
    protected void delete(String name) {
        files.remove(fileName(name));
    }
}
