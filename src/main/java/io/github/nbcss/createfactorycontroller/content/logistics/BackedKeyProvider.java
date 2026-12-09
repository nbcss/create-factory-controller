package io.github.nbcss.createfactorycontroller.content.logistics;

/** A key provider whose keys move through their own backend instead of Create's item logistics. */
public interface BackedKeyProvider {
    LogisticsBackend backend();
}
