import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

/** A world with nothing but machines, made without its constructor. */
public abstract class SmallWorld extends World {

    private Map<Long, Chunk> chunks;
    private Map<String, TileEntity> tiles;
    private IChunkProvider provider;
    public long time;
    public int asked;

    private SmallWorld() {
        super(null, null, (net.minecraft.world.WorldProvider) null, null, null);
    }

    public static SmallWorld create() throws Exception {
        final SmallWorld world = (SmallWorld) make(Filled.class);
        world.chunks = new HashMap<>();
        world.tiles = new HashMap<>();
        world.provider = (IChunkProvider) java.lang.reflect.Proxy.newProxyInstance(SmallWorld.class.getClassLoader(), new Class<?>[] {IChunkProvider.class},
            (proxy, method, args) -> {
                if (method.getName().equals("func_73149_a")) return world.chunks.containsKey(key((Integer) args[0], (Integer) args[1]));
                throw new AssertionError(method.getName());
            });
        return world;
    }

    private static Object make(Class<?> type) throws Exception {
        final java.lang.reflect.Field field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return ((sun.misc.Unsafe) field.get(null)).allocateInstance(type);
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    public void load(int x, int z) throws Exception {
        final Chunk chunk = (Chunk) make(Chunk.class);
        chunk.field_150816_i = new HashMap();
        chunks.put(key(x, z), chunk);
    }

    public void unload(int x, int z) {
        for (Object te : chunks.remove(key(x, z)).field_150816_i.values()) tiles.values().remove(te);
    }

    public void put(TileEntity te, int x, int y, int z) {
        te.field_145851_c = x;
        te.field_145848_d = y;
        te.field_145849_e = z;
        tiles.put(x + "," + y + "," + z, te);
        chunks.get(key(x >> 4, z >> 4)).field_150816_i.put(x + "," + y + "," + z, te);
    }

    public void take(TileEntity te) {
        tiles.values().remove(te);
        chunks.get(key(te.field_145851_c >> 4, te.field_145849_e >> 4)).field_150816_i.values().remove(te);
    }

    @Override
    public TileEntity func_147438_o(int x, int y, int z) {
        asked++;
        return tiles.get(x + "," + y + "," + z);
    }

    @Override
    public Chunk func_72964_e(int x, int z) {
        final Chunk chunk = chunks.get(key(x, z));
        if (chunk == null) throw new AssertionError("loads a chunk");
        return chunk;
    }

    @Override
    public IChunkProvider func_72863_F() {
        return provider;
    }

    @Override
    public long func_82737_E() {
        return time;
    }

    private static final class Filled extends SmallWorld {
        @Override
        protected IChunkProvider func_72970_h() {
            return null;
        }

        @Override
        protected int func_152379_p() {
            return 0;
        }

        @Override
        public Entity func_73045_a(int id) {
            return null;
        }
    }
}
