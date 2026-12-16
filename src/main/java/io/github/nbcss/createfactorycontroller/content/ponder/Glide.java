package io.github.nbcss.createfactorycontroller.content.ponder;

import net.minecraft.util.Mth;

/** An eased move between two targets, driven by scene ticks so that skipping through a scene stays exact. */
final class Glide<T> {
    private T from;
    private T to;
    private int duration;
    private int age;

    Glide(T start) {
        from = to = start;
    }

    void start(T target, int ticks) {
        from = to;
        to = target;
        duration = ticks;
        age = 0;
    }

    void tick() {
        if (age < duration) age++;
    }

    T from() {
        return from;
    }

    T to() {
        return to;
    }

    float progress(float partialTicks) {
        return age >= duration ? 1 : (float) Mth.smoothstep((age + partialTicks) / duration);
    }
}
