package com.akashic.thepatcher.module.rgb;

import com.akashic.thepatcher.core.ModuleGate;
import com.akashic.thepatcher.core.PatchModule;
import com.akashic.thepatcher.core.RuntimeSide;
import com.akashic.thepatcher.util.BundleLog;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class AngelicaDecorationPostProcessor {
   private static final String TARGET = "com.gtnewhorizons.angelica.client.font.BatchingFontRenderer";
   private static final String NAME = "drawString";
   private static final String DESC = "(FFIZZLjava/lang/CharSequence;II)F";
   private static final Map<String, int[]> PROFILES = new HashMap<>();
   private static volatile boolean warned;

   private AngelicaDecorationPostProcessor() {
   }

   public static byte[] postProcess(String var0, byte[] var1) {
      if (var1 == null || !"com.gtnewhorizons.angelica.client.font.BatchingFontRenderer".equals(var0)) {
         return var1;
      } else if (RuntimeSide.isClient() && ModuleGate.isActive(PatchModule.RGB_TEXT)) {
         try {
            ClassReader var2 = new ClassReader(var1);
            ClassNode var3 = new ClassNode(327680);
            var2.accept(var3, 0);
            MethodNode var4 = findTarget(var3);
            if (var4 == null) {
               warnOnce("Angelica whitespace decoration fix skipped: target missing or ambiguous.");
               return var1;
            } else if (hasEndpointFix(var4)) {
               return var1;
            } else {
               String var5 = fingerprint(var4);
               int[] var6 = PROFILES.get(var5);
               if (var6 == null) {
                  warnOnce("Angelica whitespace decoration fix skipped: unsupported drawString fingerprint " + var5 + ".");
                  return var1;
               } else if (!profileMatchesLocals(var4, var6)) {
                  warnOnce("Angelica whitespace decoration fix skipped: fingerprint matched but audited local-variable layout did not.");
                  return var1;
               } else {
                  VarInsnNode var7 = findWhitespaceAdvance(var4, var6[0]);
                  if (var7 == null) {
                     warnOnce("Angelica whitespace decoration fix skipped: whitespace anchor missing or ambiguous.");
                     return var1;
                  } else {
                     InsnList var8 = new InsnList();
                     var8.add(new VarInsnNode(23, var6[0]));
                     var8.add(new VarInsnNode(56, var6[1]));
                     var8.add(new VarInsnNode(23, var6[0]));
                     var8.add(new VarInsnNode(56, var6[2]));
                     var4.instructions.insert(var7, var8);
                     ClassWriter var9 = new ClassWriter(var2, 1);
                     var3.accept(var9);
                     BundleLog.info("Angelica whitespace decoration endpoint fix installed: BatchingFontRenderer.drawString.");
                     return var9.toByteArray();
                  }
               }
            }
         } catch (LinkageError | RuntimeException var10) {
            warnOnce("Angelica whitespace decoration fix rejected; previous bytecode retained.");
            return var1;
         }
      } else {
         return var1;
      }
   }

   static String targetFingerprint(byte[] var0) {
      ClassNode var1 = new ClassNode(327680);
      new ClassReader(var0).accept(var1, 0);
      MethodNode var2 = findTarget(var1);
      if (var2 == null) {
         throw new IllegalArgumentException("target missing or ambiguous");
      } else {
         return fingerprint(var2);
      }
   }

   static boolean hasEndpointFix(byte[] var0) {
      ClassNode var1 = new ClassNode(327680);
      new ClassReader(var0).accept(var1, 0);
      MethodNode var2 = findTarget(var1);
      return var2 != null && hasEndpointFix(var2);
   }

   private static MethodNode findTarget(ClassNode var0) {
      MethodNode var1 = null;

      for (Object var3 : var0.methods) {
         MethodNode var4 = (MethodNode)var3;
         if ("drawString".equals(var4.name) && "(FFIZZLjava/lang/CharSequence;II)F".equals(var4.desc)) {
            if (var1 != null) {
               return null;
            }

            var1 = var4;
         }
      }

      return var1;
   }

   private static AbstractInsnNode nextReal(AbstractInsnNode var0) {
      for (AbstractInsnNode var1 = var0 == null ? null : var0.getNext(); var1 != null; var1 = var1.getNext()) {
         if (!(var1 instanceof LabelNode) && !(var1 instanceof LineNumberNode) && !(var1 instanceof FrameNode)) {
            return var1;
         }
      }

      return null;
   }

   private static boolean profileMatchesLocals(MethodNode var0, int[] var1) {
      if (var0.localVariables == null) {
         return false;
      } else {
         boolean var2 = false;
         boolean var3 = false;
         boolean var4 = false;

         for (Object var6 : var0.localVariables) {
            LocalVariableNode var7 = (LocalVariableNode)var6;
            if ("curX".equals(var7.name) && var7.index == var1[0]) {
               var2 = true;
            }

            if ("underlineEndX".equals(var7.name) && var7.index == var1[1]) {
               var3 = true;
            }

            if ("strikethroughEndX".equals(var7.name) && var7.index == var1[2]) {
               var4 = true;
            }
         }

         return var2 && var3 && var4;
      }
   }

   private static VarInsnNode findWhitespaceAdvance(MethodNode var0, int var1) {
      VarInsnNode var2 = null;

      for (AbstractInsnNode var6 : var0.instructions.toArray()) {
         if (var6 instanceof VarInsnNode
            && var6.getOpcode() == 56
            && ((VarInsnNode)var6).var == var1
            && nextReal(var6) instanceof JumpInsnNode
            && nextReal(var6).getOpcode() == 167) {
            if (var2 != null) {
               return null;
            }

            var2 = (VarInsnNode)var6;
         }
      }

      return var2;
   }

   private static boolean hasEndpointFix(MethodNode var0) {
      return hasEndpointFix(var0, 10, 39, 42) || hasEndpointFix(var0, 10, 41, 44) || hasEndpointFix(var0, 11, 42, 45) || hasEndpointFix(var0, 12, 46, 49);
   }

   private static boolean hasEndpointFix(MethodNode var0, int var1, int var2, int var3) {
      for (AbstractInsnNode var7 : var0.instructions.toArray()) {
         if (var7 instanceof VarInsnNode && var7.getOpcode() == 56 && ((VarInsnNode)var7).var == var1) {
            AbstractInsnNode var8 = nextReal(var7);
            AbstractInsnNode var9 = nextReal(var8);
            AbstractInsnNode var10 = nextReal(var9);
            AbstractInsnNode var11 = nextReal(var10);
            AbstractInsnNode var12 = nextReal(var11);
            if (var8 instanceof VarInsnNode
               && var8.getOpcode() == 23
               && ((VarInsnNode)var8).var == var1
               && var9 instanceof VarInsnNode
               && var9.getOpcode() == 56
               && ((VarInsnNode)var9).var == var2
               && var10 instanceof VarInsnNode
               && var10.getOpcode() == 23
               && ((VarInsnNode)var10).var == var1
               && var11 instanceof VarInsnNode
               && var11.getOpcode() == 56
               && ((VarInsnNode)var11).var == var3
               && var12 instanceof JumpInsnNode
               && var12.getOpcode() == 167) {
               return true;
            }
         }
      }

      return false;
   }

   private static String fingerprint(MethodNode var0) {
      IdentityHashMap var1 = new IdentityHashMap();
      int var2 = 0;

      for (AbstractInsnNode var6 : var0.instructions.toArray()) {
         if (var6 instanceof LabelNode) {
            var1.put((LabelNode)var6, var2++);
         }
      }

      StringBuilder var11 = new StringBuilder(8192);

      for (AbstractInsnNode var7 : var0.instructions.toArray()) {
         if (!(var7 instanceof LabelNode) && !(var7 instanceof LineNumberNode) && !(var7 instanceof FrameNode)) {
            var11.append(var7.getOpcode()).append(':');
            if (var7 instanceof VarInsnNode) {
               var11.append(((VarInsnNode)var7).var);
            } else if (var7 instanceof IntInsnNode) {
               var11.append(((IntInsnNode)var7).operand);
            } else if (var7 instanceof TypeInsnNode) {
               var11.append(((TypeInsnNode)var7).desc);
            } else if (var7 instanceof FieldInsnNode) {
               FieldInsnNode var8 = (FieldInsnNode)var7;
               var11.append(var8.owner).append('.').append(var8.name).append(var8.desc);
            } else if (var7 instanceof MethodInsnNode) {
               MethodInsnNode var15 = (MethodInsnNode)var7;
               var11.append(var15.owner).append('.').append(var15.name).append(var15.desc).append(':').append(var15.itf);
            } else if (var7 instanceof JumpInsnNode) {
               var11.append(var1.get(((JumpInsnNode)var7).label));
            } else if (var7 instanceof LdcInsnNode) {
               appendConstant(var11, ((LdcInsnNode)var7).cst);
            } else if (var7 instanceof IincInsnNode) {
               IincInsnNode var16 = (IincInsnNode)var7;
               var11.append(var16.var).append(',').append(var16.incr);
            } else if (var7 instanceof MultiANewArrayInsnNode) {
               MultiANewArrayInsnNode var17 = (MultiANewArrayInsnNode)var7;
               var11.append(var17.desc).append(',').append(var17.dims);
            } else if (var7 instanceof TableSwitchInsnNode) {
               TableSwitchInsnNode var18 = (TableSwitchInsnNode)var7;
               var11.append(var18.min).append(',').append(var18.max).append(',').append(var1.get(var18.dflt));

               for (Object var10 : var18.labels) {
                  var11.append(',').append(var1.get((LabelNode)var10));
               }
            } else if (var7 instanceof LookupSwitchInsnNode) {
               LookupSwitchInsnNode var19 = (LookupSwitchInsnNode)var7;
               var11.append(var1.get(var19.dflt)).append(':').append(var19.keys);

               for (Object var21 : var19.labels) {
                  var11.append(',').append(var1.get((LabelNode)var21));
               }
            }

            var11.append(';');
         }
      }

      return sha(var11.toString());
   }

   private static void appendConstant(StringBuilder var0, Object var1) {
      if (var1 instanceof Type) {
         var0.append("TYPE:").append(((Type)var1).getDescriptor());
      } else if (var1 instanceof Handle) {
         Handle var2 = (Handle)var1;
         var0.append("HANDLE:").append(var2.getTag()).append(':').append(var2.getOwner()).append('.').append(var2.getName()).append(var2.getDesc());
      } else {
         var0.append(String.valueOf(var1));
      }
   }

   private static String sha(String var0) {
      try {
         byte[] var1 = MessageDigest.getInstance("SHA-256").digest(var0.getBytes(StandardCharsets.UTF_8));
         String var2 = "0123456789abcdef";
         StringBuilder var3 = new StringBuilder(64);

         for (byte var7 : var1) {
            var3.append(var2.charAt((var7 & 255) >>> 4)).append(var2.charAt(var7 & 15));
         }

         return var3.toString();
      } catch (NoSuchAlgorithmException var8) {
         throw new AssertionError(var8);
      }
   }

   private static synchronized void warnOnce(String var0) {
      if (!warned) {
         warned = true;
         BundleLog.warn(var0);
      }
   }

   static {
      PROFILES.put("1e3293812f41ccce719c61d7337a4692733c020368589eb76b639b5c8f35b415", new int[]{10, 39, 42});
      PROFILES.put("0a8921a9fe684b152ca885516edc0bb51d16804177516e85b23f14151e8a0bd9", new int[]{10, 41, 44});
      PROFILES.put("6515afe46950375931f75b00f7dd1d051c88aedbb3df2b2e6c061e9f2ffd9563", new int[]{10, 41, 44});
      PROFILES.put("e79b061107b9b31255e08eb202a7aeb8040e9566d413335df551aed23566a088", new int[]{11, 42, 45});
      PROFILES.put("dba827d81374f97b0de687e6fdc9e11b45b6a9ff79d2255cb73c12a74b1489a2", new int[]{12, 46, 49});
      PROFILES.put("6c03643341c816092906642c5f00b9b43a2eb017c46d2cc631618e91d0f97cd0", new int[]{12, 46, 49});
   }
}
