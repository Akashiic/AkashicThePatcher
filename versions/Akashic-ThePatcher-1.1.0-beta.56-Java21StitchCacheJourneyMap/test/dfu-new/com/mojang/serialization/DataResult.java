package com.mojang.serialization;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Test stub: the error/success API of GTNHLib's DataFixerUpper-J8 10.x (error takes a Supplier, no error(String)).
 * The real one is an interface; this stub is an abstract class so the Jm12NbtOps stub, compiled against dfu-old, can
 * call success() on Java 21 without Akashic Chromatic Expansion's bridge (the beta.56 helper uses reflection and works
 * with either).
 */
public abstract class DataResult<R> {
    public abstract Optional<R> result();

    public abstract Optional<String> errorMessage();

    public static <R> DataResult<R> success(final R value) {
        return new DataResult<R>() {
            public Optional<R> result() { return Optional.of(value); }
            public Optional<String> errorMessage() { return Optional.empty(); }
        };
    }

    public static <R> DataResult<R> error(final Supplier<String> message) {
        return new DataResult<R>() {
            public Optional<R> result() { return Optional.empty(); }
            public Optional<String> errorMessage() { return Optional.of(message.get()); }
        };
    }
}
