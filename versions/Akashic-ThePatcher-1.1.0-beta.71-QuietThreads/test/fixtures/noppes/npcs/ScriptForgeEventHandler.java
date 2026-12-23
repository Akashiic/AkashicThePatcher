package noppes.npcs;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.IEventListener;
import noppes.npcs.controllers.ScriptController;

/** Hears every event, for the scripts. */
public class ScriptForgeEventHandler implements IEventListener {
    public static int heard;

    @Override
    public void invoke(Event event) {
        if (CustomNpcs.getServer() != null && ScriptController.Instance.forgeScripts.isEnabled()) heard++;
    }

    /** The name Forge gives to its handler. */
    @Override
    public String toString() {
        return "ASM: noppes.npcs.ScriptForgeEventHandler@2b forgeEntity(Lcpw/mods/fml/common/eventhandler/Event;)V";
    }
}
