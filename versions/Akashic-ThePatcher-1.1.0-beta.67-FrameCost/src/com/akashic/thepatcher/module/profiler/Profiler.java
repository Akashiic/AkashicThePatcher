package com.akashic.thepatcher.module.profiler;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.zip.GZIPOutputStream;

import com.akashic.thepatcher.util.BundleLog;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

import net.minecraft.client.Minecraft;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandHandler;
import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.ClientCommandHandler;

import org.lwjgl.opengl.GL11;

/**
 * The frame rate debugger: /depurador [seconds], /depurador vigiar, /depurador parar. It runs on the player's own
 * computer, writes to logs/akashic-depurador and sends nothing anywhere. No listener or thread exists until it is asked.
 */
public final class Profiler extends CommandBase {

    static final String DISABLE = "akashic.profiler.disable";
    private static final int DEFAULT_SECONDS = 60;
    private static final int LONGEST_SECONDS = 1800;
    private static final String FOLDER = "logs/akashic-depurador";

    private Recording recording;
    private volatile List<String> answer;

    /** Called by the mod's initialization, on the client. */
    public static void install() {
        if (Boolean.getBoolean(DISABLE)) return;
        try {
            ((CommandHandler) (Object) ClientCommandHandler.instance).func_71560_a(new Profiler());
        } catch (Throwable e) {
            BundleLog.warn("Frame rate debugger not available: " + e);
        }
    }

    @Override
    public String func_71517_b() {
        return "depurador";
    }

    @Override
    public String func_71518_a(ICommandSender sender) {
        return "/depurador [segundos] | vigiar | parar";
    }

    @Override
    public int func_82362_a() {
        return 0;
    }

    @Override
    public int compareTo(Object other) {
        return func_71517_b().compareTo(((ICommand) other).func_71517_b());
    }

    @Override
    public boolean func_71519_b(ICommandSender sender) {
        return true;
    }

    @Override
    public List func_71516_a(ICommandSender sender, String[] words) {
        return words.length == 1 ? func_71530_a(words, "60", "vigiar", "parar") : Collections.emptyList();
    }

    @Override
    public void func_71515_b(ICommandSender sender, String[] words) {
        final String word = words.length == 0 ? "" : words[0];
        if ("parar".equals(word)) {
            if (recording == null) say("Nenhuma gravação em andamento.");
            else recording.finish();
            return;
        }
        if (recording != null) {
            say("Já estou gravando. Use /depurador parar para terminar.");
            return;
        }
        final boolean watch = "vigiar".equals(word);
        int seconds = watch ? 0 : DEFAULT_SECONDS;
        if (!watch && !word.isEmpty()) {
            try {
                seconds = Math.max(5, Math.min(LONGEST_SECONDS, Integer.parseInt(word)));
            } catch (NumberFormatException e) {
                say("Uso: " + func_71518_a(sender));
                return;
            }
        }
        recording = new Recording(Thread.currentThread(), seconds, watch);
        FMLCommonHandler.instance().bus().register(recording);
        FMLCommonHandler.instance().bus().register(this);
        final Thread sampler = new Thread(recording, "Akashic-Depurador");
        sampler.setDaemon(true);
        sampler.setPriority(Thread.MAX_PRIORITY);
        sampler.start();
        say(watch ? "Vigiando as quedas de FPS. Jogue normalmente e use /depurador parar para ver o relatório."
            : "Gravando por " + seconds + " segundos. Jogue normalmente.");
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        final Recording done = recording;
        if (done != null && done.finished && answer == null) {
            FMLCommonHandler.instance().bus().unregister(done);
            done.gpu.close();
            done.place = place();
            final String header = header(done);
            final File folder = new File(Minecraft.func_71410_x().field_71412_D, FOLDER);
            answer = Collections.emptyList();
            final Thread writer = new Thread(new Runnable() {
                @Override
                public void run() {
                    answer = save(done, header, folder);
                }
            }, "Akashic-DepuradorRelatorio");
            writer.setDaemon(true);
            writer.setPriority(Thread.MIN_PRIORITY);
            writer.start();
        } else if (answer != null && !answer.isEmpty()) {
            for (String line : answer) say(line);
            answer = null;
            recording = null;
            FMLCommonHandler.instance().bus().unregister(this);
        }
    }

    private static List<String> save(Recording done, String header, File folder) {
        try {
            final Report report = new Report(done);
            final String text = report.write(header);
            if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("sem acesso a " + folder);
            final String name = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date(done.startMs));
            // With the mark at the start, the Notepad of any Windows shows the accents.
            Files.write(new File(folder, name + ".txt").toPath(), ("\uFEFF" + text.replace("\n", "\r\n")).getBytes(StandardCharsets.UTF_8));
            final StringBuilder stacks = new StringBuilder();
            StackTree.collapsed(done.tree.root, "[Client thread]", stacks);
            StackTree.collapsed(done.others.root, "[outras]", stacks);
            final ByteArrayOutputStream packed = new ByteArrayOutputStream();
            try (GZIPOutputStream zip = new GZIPOutputStream(packed)) {
                zip.write(stacks.toString().getBytes(StandardCharsets.UTF_8));
            }
            Files.write(new File(folder, name + ".col.gz").toPath(), packed.toByteArray());
            report.summary.add("Relatório completo: " + FOLDER + "/" + name + ".txt");
            return report.summary;
        } catch (Throwable e) {
            BundleLog.error("Frame rate debugger report failed.", e);
            return Arrays.asList("Não consegui escrever o relatório: " + e);
        }
    }

    private static String header(Recording done) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm:ss").format(new Date(done.startMs)) + ", "
            + (done.endNs - done.startNs) / 1000000000L + " s, " + done.samples.size() + " amostras"
            + (done.watch ? " (modo vigia: só das quedas)" : "") + "\nJava " + System.getProperty("java.version") + ", "
            + System.getProperty("os.name") + ", placa de vídeo " + GL11.glGetString(GL11.GL_RENDERER);
    }

    private static String place() {
        final Minecraft game = Minecraft.func_71410_x();
        final StringBuilder text = new StringBuilder("Janela ").append(game.field_71443_c).append('x').append(game.field_71440_d)
            .append(", distância ").append(game.field_71474_y.field_151451_c).append(", limite ")
            .append(game.field_71474_y.field_74350_i).append(" FPS, vsync ").append(game.field_71474_y.field_74352_v ? "ligado" : "desligado");
        if (game.field_71441_e != null && game.field_71439_g != null) {
            text.append("\nDimensão ").append(game.field_71441_e.field_73011_w.field_76574_g).append(" (")
                .append(game.field_71441_e.field_73011_w.func_80007_l()).append("), ")
                .append(game.field_71441_e.field_72996_f.size()).append(" criaturas e itens, ")
                .append(game.field_71441_e.field_147482_g.size()).append(" blocos especiais; ")
                .append(game.field_71438_f.func_72723_d()).append("; partículas ").append(game.field_71452_i.func_78869_b());
        }
        return text.toString();
    }

    private static void say(String text) {
        final Minecraft game = Minecraft.func_71410_x();
        if (game.field_71439_g != null) game.field_71439_g.func_145747_a(new ChatComponentText("§3[Depurador]§r " + text));
        BundleLog.info("Frame rate debugger: " + text);
    }
}
