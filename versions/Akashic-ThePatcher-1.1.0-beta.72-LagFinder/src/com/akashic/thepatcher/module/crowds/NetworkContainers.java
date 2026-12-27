package com.akashic.thepatcher.module.crowds;

/**
 * If an open container belongs to a storage network, where Ars Magica 2 keeps soulbound items out.
 *
 * It asked for a method "getItemMonitor" by name on each tick while a chest or a machine is open. Without that method each question
 * made an exception. The answer is the same for all containers of one class, so it is kept with the class.
 */
public final class NetworkContainers {

    private static final ClassValue<Boolean> ANSWERS = new ClassValue<Boolean>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            final String name = type.getName();
            if (name.startsWith("appeng.") || name.startsWith("thaumicenergistics.") || name.startsWith("com.glodblock.")) return true;
            try {
                type.getMethod("getItemMonitor");
                return true;
            } catch (NoSuchMethodException | LinkageError error) {
                return false;
            }
        }
    };

    private NetworkContainers() {}

    /** In place of TrueSoulboundHandler.isVirtualNetworkContainer. */
    public static boolean is(Object container) {
        if (container == null) return false;
        try {
            return ANSWERS.get(container.getClass());
        } catch (Throwable error) {
            // Such as a full memory: no answer to keep, and the same one as before for now.
            return false;
        }
    }
}
