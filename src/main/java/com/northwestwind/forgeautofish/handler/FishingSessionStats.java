package com.northwestwind.forgeautofish.handler;

import java.util.concurrent.TimeUnit;

/** Counts confirmed automatic reels and measures elapsed session time. */
final class FishingSessionStats {
    private long startedNanos;
    private long confirmedReels;

    void start() {
        startedNanos = System.nanoTime();
        confirmedReels = 0;
    }

    void recordReel() {
        confirmedReels++;
    }

    long confirmedReels() {
        return confirmedReels;
    }

    long elapsedSeconds() {
        return TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startedNanos);
    }
}
