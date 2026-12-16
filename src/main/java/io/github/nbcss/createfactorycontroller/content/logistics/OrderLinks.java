package io.github.nbcss.createfactorycontroller.content.logistics;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import org.apache.commons.lang3.mutable.MutableBoolean;

import java.util.BitSet;

/**
 * Link numbers of one shared order id, handed out at dispatch: one per packager, contiguous from 0 in dispatch order.
 * Packagers must not share a number, as each counts its own fragments from 0 and a Re-Packager reads only one of them
 * before removing every box of the order.
 */
public final class OrderLinks {

    @FunctionalInterface
    public interface Stamp<R> {
        R apply(R request, int linkIndex, MutableBoolean finalLink);
    }

    private final BitSet used;
    /** Old saves only: the final link went out before the others, so each pending task has exactly one number left. */
    private final boolean finalSent;

    public OrderLinks() {
        this(new BitSet(), false);
    }

    public OrderLinks(BitSet used, boolean finalSent) {
        this.used = used;
        this.finalSent = finalSent;
    }

    public long[] used() {
        return used.toLongArray();
    }

    public boolean finalSent() {
        return finalSent;
    }

    /** Restamps the requests of one dispatch; {@code last} when nothing of the order is left to dispatch after it. */
    public <P, R> Multimap<P, R> stamp(Multimap<P, R> found, boolean last, Stamp<R> stamp) {
        Multimap<P, R> stamped = HashMultimap.create();
        int remaining = found.keySet().size();
        int link = -1;
        for (P packager : found.keySet()) {
            if (link == -1 || !finalSent) {
                link = used.nextClearBit(0);
                used.set(link);
            }
            // an old save can leave a gap below a sent link; closing the order there would drop the links above it
            MutableBoolean finalLink = new MutableBoolean(last && --remaining == 0 && link == used.length() - 1);
            for (R request : found.get(packager))
                stamped.put(packager, stamp.apply(request, link, finalLink));
        }
        return stamped;
    }
}
