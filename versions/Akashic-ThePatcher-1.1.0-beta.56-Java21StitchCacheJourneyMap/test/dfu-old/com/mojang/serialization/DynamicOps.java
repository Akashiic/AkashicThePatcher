package com.mojang.serialization;

/** Test stub: getBooleanValue is a default method, as in the DFU JourneyMap 6.0.2 was built against. */
public interface DynamicOps<T> {
    DataResult<Number> getNumberValue(T input);

    default DataResult<Boolean> getBooleanValue(T input) {
        final java.util.Optional<Number> number = getNumberValue(input).result();
        return number.isPresent() ? DataResult.success(number.get().byteValue() != 0) : DataResult.<Boolean>error("Not a boolean");
    }
}
