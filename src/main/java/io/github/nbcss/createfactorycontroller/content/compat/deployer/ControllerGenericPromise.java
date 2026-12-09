package io.github.nbcss.createfactorycontroller.content.compat.deployer;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.MapLike;
import net.liukrast.deployer.lib.logistics.packagerLink.GenericRequestPromise;
import org.jetbrains.annotations.Nullable;

/**
 * A Deployer {@link GenericRequestPromise} tagged with the gauge (and target address) that minted it, so the promise
 * limit can count it. The generic analogue of {@code ControllerPromise}.
 */
public class ControllerGenericPromise<V> extends GenericRequestPromise<V> {

    private static final String KEY_OWNER = "CfcOwner";
    private static final String KEY_ADDRESS = "CfcAddress";

    /** The minting gauge's id; "" when unattributed. */
    final String ownerKey;
    final String targetAddress;

    ControllerGenericPromise(V promisedStack, @Nullable String ownerKey, @Nullable String targetAddress) {
        this(0, promisedStack, ownerKey, targetAddress);
    }

    ControllerGenericPromise(int ticksExisted, V promisedStack, @Nullable String ownerKey,
                             @Nullable String targetAddress) {
        super(ticksExisted, promisedStack);
        this.ownerKey = ownerKey == null ? "" : ownerKey;
        this.targetAddress = targetAddress == null ? "" : targetAddress;
    }

    /**
     * Wraps a stock type's promise codec so the tags survive save/load: unchanged output for plain promises, and the
     * subclass is rebuilt only when the owner key is present. Installed by {@code GenericPromiseCodecMixin}.
     */
    public static <V> Codec<GenericRequestPromise<V>> wrapCodec(Codec<GenericRequestPromise<V>> base) {
        return Codec.of(
            new Encoder<>() {
                @Override
                public <T> DataResult<T> encode(GenericRequestPromise<V> input, DynamicOps<T> ops, T prefix) {
                    DataResult<T> enc = base.encode(input, ops, prefix);
                    if (!(input instanceof ControllerGenericPromise<V> cp)) return enc;
                    return enc
                        .flatMap(t -> ops.mergeToMap(t, ops.createString(KEY_OWNER), ops.createString(cp.ownerKey)))
                        .flatMap(t -> ops.mergeToMap(t, ops.createString(KEY_ADDRESS), ops.createString(cp.targetAddress)));
                }
            },
            new Decoder<>() {
                @Override
                public <T> DataResult<Pair<GenericRequestPromise<V>, T>> decode(DynamicOps<T> ops, T input) {
                    return base.decode(ops, input).map(pair -> {
                        MapLike<T> map = ops.getMap(input).result().orElse(null);
                        if (map == null || map.get(KEY_OWNER) == null) return pair;
                        GenericRequestPromise<V> b = pair.getFirst();
                        return Pair.of(new ControllerGenericPromise<>(b.ticksExisted, b.promisedStack,
                            str(ops, map, KEY_OWNER), str(ops, map, KEY_ADDRESS)), pair.getSecond());
                    });
                }
            });
    }

    private static <T> String str(DynamicOps<T> ops, MapLike<T> map, String key) {
        T v = map.get(key);
        return v == null ? "" : ops.getStringValue(v).result().orElse("");
    }
}
