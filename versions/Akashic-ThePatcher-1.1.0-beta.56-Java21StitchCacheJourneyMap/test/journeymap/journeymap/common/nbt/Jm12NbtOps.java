package journeymap.common.nbt;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;

/**
 * Test stub with the relevant shape of JourneyMap 6.0.2's Jm12NbtOps: a DynamicOps with getNumberValue and no
 * getBooleanValue. Compiled against dfu-old, like the real class was built against its embedded DataFixerUpper.
 * Its "not a number" error goes through reflection so it runs on both DataResult shapes (in the pack, Akashic Chromatic
 * Expansion's JourneyMapDfuTransformer bridges JourneyMap's own DataResult calls the same way).
 */
public class Jm12NbtOps implements DynamicOps<Object> {
    public static final Jm12NbtOps INSTANCE = new Jm12NbtOps();

    @Override
    public DataResult<Number> getNumberValue(Object input) {
        return input instanceof Number ? DataResult.success((Number) input) : notNumber();
    }

    @SuppressWarnings("unchecked")
    private static DataResult<Number> notNumber() {
        try {
            try {
                final java.util.function.Supplier<String> message = () -> "Not a number";
                return (DataResult<Number>) DataResult.class.getMethod("error", java.util.function.Supplier.class)
                    .invoke(null, message);
            } catch (NoSuchMethodException oldShape) {
                return (DataResult<Number>) DataResult.class.getMethod("error", String.class).invoke(null, "Not a number");
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
