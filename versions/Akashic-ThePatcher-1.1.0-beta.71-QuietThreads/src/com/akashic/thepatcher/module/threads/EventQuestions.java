package com.akashic.thepatcher.module.threads;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;

import com.akashic.thepatcher.util.BundleLog;

import Reika.ChromatiCraft.Block.BlockFakeSky;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventBus;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.IEventListener;
import cpw.mods.fml.common.eventhandler.ListenerList;

import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;

import noppes.npcs.CustomNpcs;
import noppes.npcs.controllers.ScriptController;

/**
 * "Does this block see the sky?", "how bright is it here?" and "this block changed", without an event for each block.
 *
 * DragonAPI turns those questions of the game into Forge events, posted for every block that light, rain, plants, creatures, the sea
 * and the maps look at, and for each block that changes or gets another light, thousands per tick where new land is made. In the pack two mods hear them: ChromatiCraft, for its blocks of false sky, and CustomNPC+, which hears every
 * event of the game to hand it to the scripts of the world, and does nothing while there are none. As long as nobody else listens,
 * ChromatiCraft is asked directly and no event is made. Forge makes another array of listeners when somebody registers, so a new one
 * is seen on the next question, and then the event is posted as before.
 */
public final class EventQuestions {

    private static final String EVENTS = "Reika.DragonAPI.Instantiable.Event.";
    private static final String SKY_HANDLER = "ASM: Reika.ChromatiCraft.ChromaticEventManager@",
        SKY_METHOD = " applyFakeSkyBlocks(LReika/DragonAPI/Instantiable/Event/CanSeeSkyEvent;)V";
    private static final String SCRIPT_HANDLER = "ASM: noppes.npcs.ScriptForgeEventHandler@",
        SCRIPT_METHOD = " forgeEntity(Lcpw/mods/fml/common/eventhandler/Event;)V";

    private static final int BUS = bus();

    /** Each one is only looked for with its first question: the two about brightness are not on a server. */
    private static final class Sky {
        static final Ear EAR = new Ear("CanSeeSkyEvent");
    }

    private static final class Light {
        static final Ear EAR = new Ear("Client.LightVisualBrightnessEvent");
    }

    private static final class Mixed {
        static final Ear EAR = new Ear("Client.LightVisualBrightnessEvent$LightMixedBrightnessEvent");
    }

    private static final class Blocks {
        static final Ear EAR = new Ear("BlockUpdateEvent");
    }

    private static final class Audience {
        final IEventListener[] listeners;
        final boolean strangers, falseSky, scripts;

        Audience(IEventListener[] listeners, boolean strangers, boolean falseSky, boolean scripts) {
            this.listeners = listeners;
            this.strangers = strangers;
            this.falseSky = falseSky;
            this.scripts = scripts;
        }
    }

    /** Who hears one event. */
    private static final class Ear {
        private final String event;
        private final ListenerList list;
        volatile Audience audience = new Audience(null, true, false, false);

        Ear(String name) {
            event = name;
            ListenerList found = null;
            if (BUS >= 0) {
                try {
                    // As Forge itself finds the listeners of an event when a mod registers.
                    final Constructor<?> maker = Class.forName(EVENTS + name, false, EventQuestions.class.getClassLoader()).getConstructor();
                    maker.setAccessible(true);
                    found = ((Event) maker.newInstance()).getListenerList();
                } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                    BundleLog.error("Quiet threads: " + name + " is posted as before.", error);
                }
            }
            list = found;
        }

        boolean silent() {
            if (list == null) return false;
            final IEventListener[] now = list.getListeners(BUS);
            Audience last = audience;
            if (last.listeners != now) audience = last = look(now);
            return !last.strangers && !(last.scripts && Scripts.running());
        }

        private Audience look(IEventListener[] listeners) {
            boolean falseSky = false, scripts = false;
            String stranger = null;
            for (IEventListener each : listeners) {
                // The priorities are in the array too.
                if (each instanceof EventPriority) continue;
                final String name = String.valueOf(each);
                if (name.startsWith(SCRIPT_HANDLER) && name.endsWith(SCRIPT_METHOD)) scripts = true;
                else if (!falseSky && name.startsWith(SKY_HANDLER) && name.endsWith(SKY_METHOD)) falseSky = true;
                else stranger = name;
            }
            if (stranger != null) BundleLog.info("Quiet threads: " + event + " is posted as before, for " + stranger + ".");
            return new Audience(listeners, stranger != null, falseSky, scripts);
        }
    }

    /** Only touched when CustomNPC+ is there. */
    private static final class Scripts {
        static boolean running() {
            return CustomNpcs.getServer() != null && (ScriptController.Instance == null || ScriptController.Instance.forgeScripts.isEnabled());
        }
    }

    private EventQuestions() {}

    private static int bus() {
        try {
            final Field id = EventBus.class.getDeclaredField("busID");
            id.setAccessible(true);
            return id.getInt(MinecraftForge.EVENT_BUS);
        } catch (ReflectiveOperationException | RuntimeException error) {
            BundleLog.error("Quiet threads: the sky and the light are asked for with events, as before.", error);
            return -1;
        }
    }

    /** If falseSky has the whole answer. */
    public static boolean sky() {
        return Sky.EAR.silent();
    }

    /** x and z inside the chunk, like the question. */
    public static boolean falseSky(Chunk chunk, int x, int y, int z) {
        return Sky.EAR.audience.falseSky
            && BlockFakeSky.isForcedSky(chunk.field_76637_e, x + (chunk.field_76635_g << 4), y, z + (chunk.field_76647_h << 4));
    }

    /** If nobody changes the brightness of a place. */
    public static boolean light() {
        return Light.EAR.silent();
    }

    public static boolean mixed() {
        return Mixed.EAR.silent();
    }

    /** If nobody wants to know that a block changed. */
    public static boolean blocks() {
        return Blocks.EAR.silent();
    }
}
