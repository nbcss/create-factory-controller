package io.github.nbcss.createfactorycontroller.content.compat.deployer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.Hash;
import net.liukrast.deployer.lib.logistics.packager.StockInventoryType;
import net.liukrast.deployer.lib.registry.DeployerRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The {@code stock_key} item's payload: a Deployer stock type and one of its values (count 1), saved with that type's
 * own codecs. Equal when the type's hash strategy calls the values equal, so keys compare like the type's stacks.
 */
@SuppressWarnings("unchecked")
public record StockValue(StockInventoryType<?, ?, ?> type, Object value) {

    public static final Codec<StockValue> CODEC = DeployerRegistries.STOCK_INVENTORY.byNameCodec()
        .dispatch("type", StockValue::type, StockValue::valueCodec);

    public static final StreamCodec<RegistryFriendlyByteBuf, StockValue> STREAM_CODEC =
        ByteBufCodecs.registry(DeployerRegistries.STOCK_INVENTORY_KEY)
            .dispatch(StockValue::type, StockValue::valueStreamCodec);

    private static MapCodec<StockValue> valueCodec(StockInventoryType<?, ?, ?> type) {
        return ((Codec<Object>) type.valueHandler().codec()).fieldOf("value")
            .xmap(value -> new StockValue(type, value), StockValue::value);
    }

    private static StreamCodec<RegistryFriendlyByteBuf, StockValue> valueStreamCodec(StockInventoryType<?, ?, ?> type) {
        StreamCodec<? super RegistryFriendlyByteBuf, Object> codec =
            (StreamCodec<? super RegistryFriendlyByteBuf, Object>) type.valueHandler().streamCodec();
        return StreamCodec.of((buf, stock) -> codec.encode(buf, stock.value),
            buf -> new StockValue(type, codec.decode(buf)));
    }

    private Hash.Strategy<Object> strategy() {
        return (Hash.Strategy<Object>) type.valueHandler().hashStrategy();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof StockValue other && other.type == type && strategy().equals(value, other.value);
    }

    @Override
    public int hashCode() {
        return 31 * type.hashCode() + strategy().hashCode(value);
    }
}
