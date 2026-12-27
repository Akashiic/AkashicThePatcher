package com.seibel.distanthorizons.common.util.threading;

import java.util.function.Supplier;

public class ServerThreadTaskHandler {
    public static final ServerThreadTaskHandler INSTANCE = new ServerThreadTaskHandler();
    public int queued;

    public Object queueTask(Supplier<Object> task) {
        queued++;
        return task.get();
    }
}
