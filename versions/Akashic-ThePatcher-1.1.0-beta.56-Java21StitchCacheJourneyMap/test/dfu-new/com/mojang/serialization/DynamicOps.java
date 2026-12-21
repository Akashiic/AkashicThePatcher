package com.mojang.serialization;

/** Test stub: getBooleanValue is abstract, as in GTNHLib's DataFixerUpper-J8 10.x. */
public interface DynamicOps<T> {
    DataResult<Number> getNumberValue(T input);

    DataResult<Boolean> getBooleanValue(T input);
}
