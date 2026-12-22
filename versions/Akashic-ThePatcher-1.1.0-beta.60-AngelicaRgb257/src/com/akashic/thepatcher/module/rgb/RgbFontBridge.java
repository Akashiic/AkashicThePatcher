package com.akashic.thepatcher.module.rgb;

import com.akashic.thepatcher.util.BundleLog;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public final class RgbFontBridge {
   private static final ClassValue<RgbFontBridge.Mode> MODES = new ClassValue<RgbFontBridge.Mode>() {
      protected RgbFontBridge.Mode computeValue(Class<?> var1) {
         return new RgbFontBridge.Mode(var1);
      }
   };

   private static final String[] LIST_MODE_OWNERS = new String[]{
      "com.gtnewhorizons.angelica.glsm.GLStateManager",
      "com.gtnewhorizons.angelica.glsm.GLSMDraws",
      "com.gtnewhorizons.angelica.glsm.DisplayListManager"
   };

   private RgbFontBridge() {
   }

   public static String prepare(Object var0, String var1) {
      String var2 = var1;
      if (var0 != null && var1 != null && var1.indexOf(38) >= 0 && (var1.indexOf("<g:") >= 0 || var1.indexOf("<gradient:") >= 0)) {
         var2 = MODES.get(var0.getClass()).preprocessGradient(var1);
      }

      String var3 = RgbMarkup.normalize(var2);
      if (var3 != null && (var3.indexOf("§x") >= 0 || var3.indexOf("§X") >= 0)) {
         return var0 != null && MODES.get(var0.getClass()).nativeRgb() ? var3 : RgbMarkup.legacyFallback(var3);
      } else {
         return var3;
      }
   }

   public static boolean nativeRgb(Object var0) {
      return var0 != null && MODES.get(var0.getClass()).nativeRgb();
   }

   private static final class Mode {
      final Field rgb;
      final Method listMode;
      final Method converter;
      boolean warned;

      Mode(Class<?> var1) {
         Object var2 = null;
         Object var3 = null;

         try {
            var1.getMethod("angelica$getBatcher");
            ClassLoader var4 = var1.getClassLoader();
            var2 = Class.forName("com.gtnewhorizons.angelica.config.AngelicaConfig", false, var4).getField("enableRGBColors");
            var3 = findListMode(var4);
         } catch (RuntimeException | LinkageError | ReflectiveOperationException var7) {
            var2 = null;
            var3 = null;
         }

         Method var10 = null;

         try {
            var10 = Class.forName("com.gtnewhorizons.angelica.client.font.ColorCodeUtils", false, var1.getClassLoader())
               .getMethod("convertAmpersandToSectionX", String.class);
         } catch (RuntimeException | LinkageError | ReflectiveOperationException var6) {
         }

         this.rgb = (Field)var2;
         this.listMode = (Method)var3;
         this.converter = var10;
      }

      private static Method findListMode(ClassLoader var0) throws ReflectiveOperationException {
         for (String var4 : LIST_MODE_OWNERS) {
            try {
               Method var5 = Class.forName(var4, false, var0).getMethod("getListMode");
               if (Modifier.isStatic(var5.getModifiers()) && var5.getReturnType() == int.class) {
                  return var5;
               }
            } catch (ClassNotFoundException | NoSuchMethodException var6) {
            }
         }

         throw new NoSuchMethodException("Angelica getListMode");
      }

      String preprocessGradient(String var1) {
         if (this.converter == null) {
            return var1;
         } else {
            try {
               return (String)this.converter.invoke(null, var1);
            } catch (InvocationTargetException var4) {
               Throwable var3 = var4.getCause();
               if (var3 instanceof VirtualMachineError) {
                  throw (VirtualMachineError)var3;
               } else if (var3 instanceof ThreadDeath) {
                  throw (ThreadDeath)var3;
               } else if (var3 instanceof RuntimeException) {
                  throw (RuntimeException)var3;
               } else if (var3 instanceof Error) {
                  throw (Error)var3;
               } else {
                  throw new IllegalStateException("Angelica text preprocessor failed", var3);
               }
            } catch (ReflectiveOperationException var5) {
               return var1;
            }
         }
      }

      boolean nativeRgb() {
         try {
            if (this.rgb != null && this.rgb.getBoolean(null) && (Integer)this.listMode.invoke(null) == 0) {
               return true;
            }
         } catch (InvocationTargetException var3) {
            Throwable var2 = var3.getCause();
            if (var2 instanceof VirtualMachineError) {
               throw (VirtualMachineError)var2;
            }

            if (var2 instanceof ThreadDeath) {
               throw (ThreadDeath)var2;
            }
         } catch (RuntimeException | LinkageError | ReflectiveOperationException var4) {
         }

         if (!this.warned) {
            this.warned = true;
            BundleLog.warn(
               "RGB text: native Angelica font/RGB path unavailable (or display-list path); using 16-color fallback without changing font configuration."
            );
         }

         return false;
      }
   }
}
