package journeymap.client.model.block;

import com.google.common.base.Objects;
import net.minecraft.block.Block;

public class BlockMD {
    public static final class BlockMDCacheKey {
        final Block block;
        final int meta;

        public BlockMDCacheKey(Block block, int meta) {
            this.block = block;
            this.meta = meta;
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(block, meta);
        }
    }
}
