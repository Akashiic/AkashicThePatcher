package com.akashic.thepatcher.module.startupspeed;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineFactory;

/**
 * CustomNPC+ creates one engine of every script language only to see that put() works, then drops it. Forge ships the
 * Scala compiler, which registers itself as a script engine, so that test starts a whole Scala compiler. The Scala test
 * gets an empty engine; the language stays in CustomNPC+'s list and scripts still create real engines when used.
 */
public final class ScalaEngineStub {

    private ScalaEngineStub() {
    }

    public static ScriptEngine probe(ScriptEngineFactory factory) {
        if (!factory.getClass().getName().startsWith("scala.tools.nsc.")) {
            return factory.getScriptEngine();
        }
        return (ScriptEngine) Proxy.newProxyInstance(ScalaEngineStub.class.getClassLoader(),
            new Class<?>[] {ScriptEngine.class}, new InvocationHandler() {
                @Override
                public Object invoke(Object proxy, Method method, Object[] args) {
                    if ("put".equals(method.getName())) {
                        return null;
                    }
                    throw new UnsupportedOperationException(method.getName());
                }
            });
    }
}
