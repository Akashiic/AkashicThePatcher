package cpw.mods.fml.common;

import java.util.Collections;
import java.util.List;

public class Loader {

    public static Loader instance() {
        return new Loader();
    }

    public List<ModContainer> getModList() {
        return Collections.emptyList();
    }
}
