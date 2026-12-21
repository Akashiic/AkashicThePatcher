package com.mojang.serialization;

import java.util.Optional;

/** Test stub: the DataResult shape of the DataFixerUpper embedded in JourneyMap 6.0.2 (error takes a String). */
public final class DataResult<R> {
    private final Optional<R> result;
    private final String error;

    private DataResult(Optional<R> result, String error) {
        this.result = result;
        this.error = error;
    }

    public static <R> DataResult<R> success(R value) {
        return new DataResult<>(Optional.of(value), null);
    }

    public static <R> DataResult<R> error(String message) {
        return new DataResult<>(Optional.<R>empty(), message);
    }

    public Optional<R> result() {
        return result;
    }

    public Optional<String> error() {
        return Optional.ofNullable(error);
    }
}
