package com.akashic.thepatcher.module.profiler;

import java.lang.management.MemoryUsage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.akashic.thepatcher.module.framecost.DrawStates;

/** Writes what a recording saw, for people first: verdict, drops, parts of the frame, mods, then the full tree. */
final class Report {

    private static final int WORST = 20;
    private static final double SMALL = 0.004;
    /** Below this the collector has no room for a pack of this size. With 6 GB the collector of Java 8 says 5461 MB. */
    private static final long ENOUGH = 5300L << 20;
    /** Threads busy compiling, on average, from which the numbers are not those of a warm game. */
    private static final double COMPILING = 0.5;

    private final Recording rec;
    private final Owners owners = new Owners();
    private final StringBuilder out = new StringBuilder(1 << 16);
    /** Lines for the chat. */
    final List<String> summary = new ArrayList<String>();

    private final Map<String, Integer> parts = new HashMap<String, Integer>();
    private final Map<String, Integer> mods = new HashMap<String, Integer>();
    private final Map<String, Integer> self = new HashMap<String, Integer>();
    private final List<Map<String, Integer>> lists = new ArrayList<Map<String, Integer>>();
    private int seen;

    Report(Recording rec) {
        this.rec = rec;
        for (int i = 0; i < Kinds.TITLES.length; i++) lists.add(new HashMap<String, Integer>());
    }

    String write(String header) {
        out.append("DEPURADOR DO AKASHIC-THEPATCHER\n").append(header).append('\n');
        out.append(rec.place).append("\n\n");
        frames();
        walk(rec.tree.root, null, -1, null, new HashSet<String>());
        parts();
        moments();
        building();
        machine();
        table("MODS (o mod mais perto do que estava rodando; o resto é do jogo)", mods, seen, 30);
        for (int i = 0; i < lists.size(); i++) table(Kinds.TITLES[i].toUpperCase(new Locale("pt", "BR")), lists.get(i), seen, 25);
        table("MÉTODOS ONDE O TEMPO FOI GASTO", self, seen, 40);
        out.append("ÁRVORE DE CHAMADAS DO JOGO (partes a partir de 1%)\n");
        tree(rec.tree.root, 0, Math.max(1, rec.tree.root.total / 100));
        out.append("\nOUTRAS LINHAS DE EXECUÇÃO (as que mais usaram o processador)\n");
        tree(rec.others.root, 0, Math.max(1, rec.others.root.total / 50));
        return out.toString();
    }

    private static String ms(double nanos) {
        return String.format(Locale.ROOT, "%.1f ms", nanos / 1e6);
    }

    private static String percent(double part, double whole) {
        return whole <= 0 ? "-" : String.format(Locale.ROOT, "%.1f%%", 100 * part / whole);
    }

    private static void add(Map<String, Integer> map, String key, int count) {
        final Integer now = map.get(key);
        map.put(key, now == null ? count : now + count);
    }

    // Frames and drops.

    private void frames() {
        final int count = rec.frames - 1;
        if (count < 2) {
            out.append("Poucos quadros para medir.\n\n");
            summary.add("Poucos quadros para medir.");
            return;
        }
        final long[] length = new long[count];
        long ticked = 0, free = 0;
        int withTick = 0;
        for (int i = 0; i < count; i++) {
            length[i] = rec.starts[i + 1] - rec.starts[i];
            if (rec.ticks[i] > 0) {
                withTick++;
                ticked += length[i];
            } else {
                free += length[i];
            }
        }
        final long[] sorted = length.clone();
        Arrays.sort(sorted);
        final double whole = rec.starts[count] - rec.starts[0];
        final double fps = count * 1e9 / whole;
        final long median = sorted[count / 2];
        long low = 0;
        final int hundredth = Math.max(1, count / 100);
        for (int i = count - hundredth; i < count; i++) low += sorted[i];
        final double lowFps = hundredth * 1e9 / low;
        out.append("QUADROS\n");
        out.append(String.format(Locale.ROOT, "  FPS médio %.1f; no pior 1%% dos quadros %.1f\n", fps, lowFps));
        out.append("  metade dos quadros até ").append(ms(median)).append("; 95% até ").append(ms(sorted[(int) (count * 0.95)]))
            .append("; 99% até ").append(ms(sorted[(int) (count * 0.99)])).append("; pior ").append(ms(sorted[count - 1])).append('\n');
        if (withTick > 0 && withTick < count) {
            out.append("  quadro com tick ").append(ms((double) ticked / withTick)).append("; sem tick ")
                .append(ms((double) free / (count - withTick))).append('\n');
        }
        final long limit = Math.max(2 * median, 33400000L);
        final List<Integer> slow = new ArrayList<Integer>();
        double lost = 0;
        for (int i = 0; i < count; i++) {
            if (length[i] > limit) {
                slow.add(i);
                lost += length[i] - median;
            }
        }
        Collections.sort(slow, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                return Long.compare(length[b], length[a]);
            }
        });
        out.append("  quedas (quadros acima de ").append(ms(limit)).append("): ").append(slow.size())
            .append(", tempo perdido ").append(ms(lost)).append("\n\n");
        summary.add(String.format(Locale.ROOT, "FPS médio %.0f, pior 1%% %.0f, %d quedas (pior %s).", fps, lowFps, slow.size(),
            ms(sorted[count - 1])));
        timeline(length, limit);
        if (slow.isEmpty()) return;

        out.append("QUEDAS, DA PIOR PARA A MENOR\n");
        final Map<Integer, List<StackTree.Node>> stacks = new HashMap<Integer, List<StackTree.Node>>();
        final Set<Integer> wanted = new HashSet<Integer>(slow);
        for (int i = 0; i < rec.samples.size(); i++) {
            final int frame = rec.sampleFrames[i];
            if (!wanted.contains(frame)) continue;
            List<StackTree.Node> list = stacks.get(frame);
            if (list == null) stacks.put(frame, list = new ArrayList<StackTree.Node>());
            list.add(rec.samples.get(i));
        }
        final Map<String, Integer> causes = new HashMap<String, Integer>();
        final Map<String, Integer> occasions = new HashMap<String, Integer>();
        for (int k = 0; k < slow.size(); k++) {
            final int frame = slow.get(k);
            final String cause = cause(frame, length[frame], stacks.get(frame));
            final String when = when(frame);
            if (!when.isEmpty()) add(occasions, when, (int) (length[frame] / 1000000));
            // The shares of a spread cause differ from one slow frame to the next.
            final int spread = cause.indexOf(SPREAD);
            final int cut = spread >= 0 ? spread + SPREAD.length() : cause.indexOf('\n');
            add(causes, cut < 0 ? cause : cause.substring(0, cut), (int) (length[frame] / 1000000));
            if (k >= WORST) continue;
            out.append(String.format(Locale.ROOT, "  %7s aos %.1f s%s%s: %s\n", ms(length[frame]),
                (rec.starts[frame] - rec.startNs) / 1e9, rec.ticks[frame] > 1 ? ", " + rec.ticks[frame] + " ticks juntos" : "",
                when.isEmpty() ? "" : ", " + when, cause));
        }
        out.append("\n  Causas somadas:\n");
        int shown = 0;
        for (Map.Entry<String, Integer> entry : sorted(causes)) {
            if (shown++ == 12) break;
            out.append(String.format(Locale.ROOT, "  %6d ms  %s\n", entry.getValue(), entry.getKey()));
        }
        if (!occasions.isEmpty()) {
            out.append("\n  O que o jogador fazia nessas quedas:\n");
            for (Map.Entry<String, Integer> entry : sorted(occasions).subList(0, Math.min(8, occasions.size()))) {
                out.append(String.format(Locale.ROOT, "  %6d ms  %s\n", entry.getValue(), entry.getKey()));
            }
        }
        summary.add("Maior causa das quedas: " + sorted(causes).get(0).getKey() + ".");
        out.append('\n');
    }

    /** Degrees in one frame that count as turning around, and not as aiming. */
    private static final float TURN = 3;
    private static final long AFTER_SCREEN = 500000000L;
    private static final long AFTER_WORLD = 15000000000L;

    /** What the player had just done when a frame began, or nothing. */
    private String when(int frame) {
        String text = "";
        for (Moments.Mark mark : rec.moments.marks) {
            if (mark.frame > frame) break;
            if (rec.starts[frame] - rec.starts[mark.frame] < (mark.world ? AFTER_WORLD : AFTER_SCREEN)) text = "depois de " + mark.what;
        }
        return text.isEmpty() && rec.moments.turned[frame] > TURN ? "virando a câmera" : text;
    }

    /** The cost of each thing the player did: the worst frame right after it and the time lost to frames above the median. */
    private void moments() {
        final int count = rec.frames - 1;
        if (count < 2 || rec.watch) return;
        final long[] sorted = new long[count];
        for (int i = 0; i < count; i++) sorted[i] = rec.starts[i + 1] - rec.starts[i];
        long turning = 0, still = 0;
        int turns = 0;
        for (int i = 0; i < count; i++) {
            if (rec.moments.turned[i] > TURN) {
                turns++;
                turning += sorted[i];
            } else {
                still += sorted[i];
            }
        }
        final long[] length = sorted.clone();
        Arrays.sort(sorted);
        final long median = sorted[count / 2];
        out.append("O QUE O JOGADOR FEZ E QUANTO CUSTOU\n");
        if (turns > 0 && turns < count) {
            out.append("  virando a câmera ").append(ms((double) turning / turns)).append(" por quadro (").append(turns)
                .append(" quadros); parada ").append(ms((double) still / (count - turns))).append('\n');
        }
        final Map<String, long[]> costs = new java.util.LinkedHashMap<String, long[]>();
        for (Moments.Mark mark : rec.moments.marks) {
            long[] cost = costs.get(mark.what);
            if (cost == null) costs.put(mark.what, cost = new long[3]);
            cost[0]++;
            for (int i = mark.frame; i < count && rec.starts[i] - rec.starts[mark.frame] < (mark.world ? AFTER_WORLD : AFTER_SCREEN); i++) {
                cost[1] = Math.max(cost[1], length[i]);
                cost[2] += Math.max(0, length[i] - median);
            }
        }
        for (Map.Entry<String, long[]> entry : costs.entrySet()) {
            final long[] cost = entry.getValue();
            out.append("  ").append(entry.getKey()).append(" (").append(cost[0]).append("x): pior quadro ").append(ms(cost[1]))
                .append(", tempo perdido ").append(ms((double) cost[2] / cost[0])).append(" por vez\n");
        }
        out.append('\n');
    }

    /** FPS and time lost along the recording, so a walk between two places can be told apart. */
    private void timeline(long[] length, long limit) {
        final double whole = (rec.starts[length.length] - rec.starts[0]) / 1e9;
        final int step = (int) Math.max(5, Math.ceil(whole / 24));
        if (rec.watch || whole < 2 * step) return;
        out.append("AO LONGO DA GRAVAÇÃO (a cada ").append(step).append(" s)\n");
        int frame = 0;
        for (int part = 0; part * step < whole && frame < length.length; part++) {
            final long end = rec.starts[0] + (part + 1) * step * 1000000000L;
            int frames = 0, drops = 0;
            long worst = 0, spent = 0;
            for (; frame < length.length && rec.starts[frame] < end; frame++) {
                frames++;
                spent += length[frame];
                worst = Math.max(worst, length[frame]);
                if (length[frame] > limit) drops++;
            }
            if (frames == 0) continue;
            out.append(String.format(Locale.ROOT, "  %4d s  %5.1f FPS, pior quadro %s, %d quedas\n", part * step, frames * 1e9 / spent, ms(worst), drops));
        }
        out.append('\n');
    }

    /** Blocks whose drawing code only runs on the client thread: they are the lag of turning around and of new terrain. */
    private void building() {
        final int count = rec.frames - 1;
        if (count < 2 || !rec.moments.queue) return;
        long total = 0;
        int worst = 0, used = 0;
        for (int i = 0; i < count; i++) {
            final int built = rec.moments.built[i];
            total += built;
            worst = Math.max(worst, built);
            if (built > 1000) used++;
        }
        out.append("BLOCOS QUE SÓ A LINHA PRINCIPAL MONTA\n");
        out.append("  soma ").append(ms(total * 1e3)).append("; pior quadro ").append(ms(worst * 1e3)).append("; tarefa mais longa ")
            .append(ms(rec.moments.longest * 1e3)).append("; quadros com mais de 1 ms: ").append(percent(used, count))
            .append("; maior fila ").append(rec.moments.waiting).append("\n");
        out.append("  (quem desenha cada um está na lista \"Blocos montados na linha principal\")\n\n");
    }

    private static final String SPREAD = "espalhado por vários mods";

    private String cause(int frame, long length, List<StackTree.Node> stacks) {
        final long fromMs = rec.startMs + (rec.starts[frame] - rec.startNs) / 1000000;
        final long toMs = fromMs + length / 1000000;
        long paused = 0;
        String collector = "";
        synchronized (rec.machine.pauses) {
            for (Machine.Pause pause : rec.machine.pauses) {
                final long both = Math.min(toMs + 2, pause.startMs + pause.lengthMs) - Math.max(fromMs - 2, pause.startMs);
                if (both > 0 && pause.lengthMs > 0) {
                    paused += Math.min(both, pause.lengthMs);
                    collector = pause.what;
                }
            }
        }
        if (paused * 1000000 > length * 0.4) return "coleta de memória do Java\n             " + paused + " ms, " + collector;
        if (stacks == null || stacks.isEmpty()) {
            return "sem amostra (o jogo ficou parado por fora: Windows, driver de vídeo ou coleta)";
        }
        // The part that took most of the frame, then the calls that at least half of its samples share.
        final Map<String, Integer> shares = new HashMap<String, Integer>();
        for (StackTree.Node leaf : stacks) add(shares, partOf(leaf), 1);
        final List<Map.Entry<String, Integer>> order = sorted(shares);
        final String part = order.get(0).getKey();
        final int whole = order.get(0).getValue();
        final Map<StackTree.Node, Integer> votes = new HashMap<StackTree.Node, Integer>();
        StackTree.Node deepest = null;
        for (StackTree.Node leaf : stacks) {
            if (!part.equals(partOf(leaf))) continue;
            for (StackTree.Node node = leaf; node.parent != null; node = node.parent) {
                final Integer now = votes.get(node);
                votes.put(node, now == null ? 1 : now + 1);
                if ((now == null ? 1 : now + 1) * 2 >= whole && (deepest == null || node.depth > deepest.depth)) deepest = node;
            }
        }
        StackTree.Node named = null;
        final StringBuilder path = new StringBuilder();
        int steps = 0;
        for (StackTree.Node node = deepest; node.parent != null; node = node.parent) {
            if (named == null && Owners.isMod(owners.of(node)) && !Owners.isWrapper(node)) named = node;
            if (steps++ < 7) path.append(steps == 1 ? "" : " < ").append(node.name());
        }
        String blame = named == null ? deepest.name() : owners.of(named) + " (" + named.name() + ")";
        if (named == null) {
            // Nothing in common past the game's own call: the time is spread, so the mods that took most of it are named.
            final Map<String, Integer> mods = new HashMap<String, Integer>();
            for (StackTree.Node leaf : stacks) {
                if (part.equals(partOf(leaf))) add(mods, modOf(leaf), 1);
            }
            final StringBuilder spread = new StringBuilder(SPREAD);
            for (Map.Entry<String, Integer> mod : sorted(mods).subList(0, Math.min(3, mods.size()))) {
                spread.append(", ").append(mod.getKey()).append(' ').append(100 * mod.getValue() / whole).append('%');
            }
            blame = spread.toString();
        }
        final StringBuilder rest = new StringBuilder();
        for (int i = 0; i < Math.min(3, order.size()); i++) {
            rest.append(i == 0 ? "" : ", ").append(order.get(i).getKey()).append(' ')
                .append(100 * order.get(i).getValue() / stacks.size()).append('%');
        }
        return part + ": " + blame + "\n             " + rest
            + "\n             " + path + " [" + votes.get(deepest) + " de " + stacks.size() + " amostras]";
    }

    /** The mod nearest to the running method, or the game. */
    private String modOf(StackTree.Node leaf) {
        for (StackTree.Node node = leaf; node.parent != null; node = node.parent) {
            final String owner = owners.of(node);
            if (Owners.isMod(owner) && !Owners.isWrapper(node)) return owner;
        }
        return Owners.GAME;
    }

    /** The outermost part of the frame a call is in. */
    private static String partOf(StackTree.Node leaf) {
        String part = Kinds.OTHER;
        for (StackTree.Node node = leaf; node.parent != null; node = node.parent) {
            final String here = Kinds.part(node);
            if (Kinds.WAITING.equals(here)) return here;
            if (here != null) part = here;
        }
        return part;
    }

    // Parts, mods and lists: one walk over the tree.

    private void walk(StackTree.Node node, String part, int list, String owner, Set<String> counted) {
        if (part == null) part = Kinds.part(node);
        else if (Kinds.WAITING.equals(Kinds.part(node))) part = Kinds.WAITING;
        final String here = node.parent == null ? null : owners.of(node);
        // What the game does under a mod's wrapper goes back to the one who called the game.
        final String below = here != null && Owners.isMod(here) && !Owners.isWrapper(node) ? here : owner;
        if (here != null && Owners.isMod(here)) owner = here;
        String added = null;
        if (list >= 0 && Kinds.item(list, node)) {
            final String name = node.name() + (list == 0 || here != null && Owners.isMod(here) ? "  [" + here + "]" : "");
            if (counted.add(list + name)) {
                added = list + name;
                add(lists.get(list), name, node.total);
            }
            list = -1;
        }
        final int opened = Kinds.list(node);
        if (opened >= 0) list = opened;
        if (node.self > 0) {
            seen += node.self;
            add(parts, part == null ? Kinds.OTHER : part, node.self);
            if (!Kinds.WAITING.equals(part)) add(mods, owner == null ? Owners.GAME : owner, node.self);
            add(self, node.name() + "  [" + here + "]", node.self);
        }
        for (StackTree.Node child : node.children.values()) walk(child, part, list, below, counted);
        if (added != null) counted.remove(added);
    }

    private void parts() {
        final Integer waited = parts.get(Kinds.WAITING);
        final double waiting = waited == null || seen == 0 ? 0 : (double) waited / seen;
        final double delay = rec.gpu.count == 0 ? -1 : (double) rec.gpu.total / rec.gpu.count;
        final double frame = rec.frames < 2 ? 0 : (double) (rec.starts[rec.frames - 1] - rec.starts[0]) / (rec.frames - 1);
        out.append("QUEM SEGURA O FPS\n");
        final String verdict;
        if (rec.watch) verdict = "modo vigia: as porcentagens abaixo são só das quedas";
        else if (waiting > 0.25) verdict = "o limite de FPS ou o vsync: sobra tempo em cada quadro";
        else if (delay > 0.6 * frame) verdict = "a placa de vídeo";
        else verdict = "o processador (a linha principal do jogo)";
        out.append("  ").append(verdict).append('\n');
        out.append("  tempo de espera: ").append(percent(waiting, 1)).append('\n');
        out.append(delay < 0 ? "  placa de vídeo: sem medida\n"
            : "  a placa de vídeo termina cada quadro " + ms(delay) + " depois do jogo (pior " + ms(rec.gpu.worst) + ")\n");
        final int repairs = DrawStates.repairs;
        if (repairs > 0) out.append("  faces do avesso corrigidas desde que o jogo abriu: ").append(repairs).append(" (o log diz quem deixou)\n");
        out.append('\n');
        if (!rec.watch) summary.add("Quem segura o FPS: " + verdict + ".");
        table("PARTES DO QUADRO", parts, seen, 20);
        final List<Map.Entry<String, Integer>> top = sorted(mods);
        final StringBuilder line = new StringBuilder("Mods que mais pesam:");
        int shown = 0;
        for (Map.Entry<String, Integer> entry : top) {
            if (Owners.GAME.equals(entry.getKey())) continue;
            line.append(shown == 0 ? " " : ", ").append(entry.getKey()).append(' ').append(percent(entry.getValue(), seen));
            if (++shown == 4) break;
        }
        summary.add(line.append('.').toString());
    }

    // The computer.

    private void machine() {
        final Machine machine = rec.machine;
        final double wall = Math.max(1, rec.endNs - rec.startNs);
        out.append("MEMÓRIA\n");
        final MemoryUsage heap = Machine.heap();
        long paused = 0, longest = 0;
        synchronized (machine.pauses) {
            for (Machine.Pause pause : machine.pauses) {
                paused += pause.lengthMs;
                longest = Math.max(longest, pause.lengthMs);
            }
        }
        out.append(String.format(Locale.ROOT, "  em uso %d de %d MB; o jogo cria %.1f MB por segundo (%.2f MB por quadro)\n",
            heap.getUsed() >> 20, heap.getMax() >> 20, machine.clientAllocated / 1048576.0 / (wall / 1e9),
            machine.clientAllocated / 1048576.0 / Math.max(1, rec.frames)));
        out.append(String.format(Locale.ROOT, "  pausas de coleta: %d, soma %d ms, maior %d ms\n", machine.pauses.size(), paused, longest));
        long made = 0;
        final List<Machine.Busy> makers = machine.busiest();
        for (Machine.Busy busy : makers) made += busy.made;
        Collections.sort(makers, new Comparator<Machine.Busy>() {
            @Override
            public int compare(Machine.Busy a, Machine.Busy b) {
                return Long.compare(b.made, a.made);
            }
        });
        out.append("  quem mais cria objetos (todas as linhas juntas: ").append(made >> 20).append(" MB):\n");
        for (Machine.Busy busy : makers.subList(0, Math.min(8, makers.size()))) {
            if (busy.made < 1 << 20) break;
            out.append(String.format(Locale.ROOT, "  %6d MB  %s\n", busy.made >> 20, busy.name));
        }
        if (heap.getMax() > 0 && heap.getMax() < ENOUGH) {
            final String text = "O Java tem só " + (heap.getMax() >> 20) + " MB para o jogo (-Xmx); o TEOF precisa de 6 GB (6144 MB).";
            out.append("  ATENÇÃO: ").append(text).append('\n');
            summary.add(text);
        }
        out.append('\n');

        out.append("PROCESSADOR (100% = um núcleo inteiro)\n");
        long java = 0;
        for (Machine.Busy busy : machine.busiest()) java += busy.used;
        final long[] code = Machine.code();
        out.append("  jogo inteiro ").append(percent(machine.processCpu, wall)).append(" em ")
            .append(Runtime.getRuntime().availableProcessors()).append(" núcleos lógicos; compilador do Java e coleta ")
            .append(percent(Math.max(0, machine.processCpu - java), wall)).append(" (compilador ativo ")
            .append(percent(machine.compilerMs * 1e6, wall)).append(" do tempo, código pronto ").append(code[0] >> 20)
            .append(" de ").append(code[1] >> 20).append(" MB)\n");
        if (code[1] > 0 && code[0] > code[1] * 0.9) {
            out.append("  ATENÇÃO: o espaço de código pronto está no fim; aumente -XX:ReservedCodeCacheSize\n");
        }
        if (machine.compilerMs * 1e6 > wall * COMPILING) {
            out.append("  ATENÇÃO: o Java ainda estava compilando o jogo, o que é normal nos primeiros minutos; depois disso o FPS sobe\n");
            summary.add("O Java ainda estava compilando o jogo: grave de novo depois de alguns minutos para comparar.");
        }
        if (!machine.systemLoad.isEmpty()) {
            double load = 0;
            for (double value : machine.systemLoad) load += value;
            out.append("  computador inteiro ocupado: ").append(percent(load / machine.systemLoad.size(), 1)).append('\n');
        }
        speed();
        int shown = 0;
        for (Machine.Busy busy : machine.busiest()) {
            if (busy.used < wall * SMALL || shown++ == 25) break;
            out.append(String.format(Locale.ROOT, "  %7s  %s\n", percent(busy.used, wall), busy.name));
        }
        out.append('\n');
    }

    private void speed() {
        List<Long> spins = rec.machine.spins;
        // The first ones ran before Java compiled the sum.
        if (spins.size() < 6) return;
        spins = spins.subList(3, spins.size());
        final List<Long> sorted = new ArrayList<Long>(spins);
        Collections.sort(sorted);
        final double best = sorted.get(0);
        final double middle = best / sorted.get(sorted.size() / 2);
        final double worst = best / sorted.get((int) (sorted.size() * 0.95));
        out.append(String.format(Locale.ROOT, "  velocidade do processador: metade do tempo a %.0f%% da melhor medida, 5%% do tempo abaixo de %.0f%%\n",
            100 * middle, 100 * worst));
        final int bins = Math.min(12, spins.size() / 3);
        if (bins > 1) {
            out.append("  ao longo da gravação:");
            for (int i = 0; i < bins; i++) {
                final List<Long> bin = new ArrayList<Long>(spins.subList(i * spins.size() / bins, (i + 1) * spins.size() / bins));
                Collections.sort(bin);
                out.append(String.format(Locale.ROOT, " %.0f%%", 100 * best / bin.get(bin.size() / 2)));
            }
            out.append('\n');
        }
        if (middle < 0.75) {
            out.append("  ATENÇÃO: o processador passa boa parte do tempo mais lento do que consegue (calor, bateria ou plano de energia)\n");
            summary.add(String.format(Locale.ROOT, "O processador está a %.0f%% da velocidade que alcança (calor, bateria ou energia).", 100 * middle));
        }
    }

    // Tables and trees.

    private static List<Map.Entry<String, Integer>> sorted(Map<String, Integer> map) {
        final List<Map.Entry<String, Integer>> list = new ArrayList<Map.Entry<String, Integer>>(map.entrySet());
        Collections.sort(list, new Comparator<Map.Entry<String, Integer>>() {
            @Override
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                final int order = b.getValue().compareTo(a.getValue());
                return order != 0 ? order : a.getKey().compareTo(b.getKey());
            }
        });
        return list;
    }

    private void table(String title, Map<String, Integer> map, int whole, int most) {
        if (map.isEmpty()) return;
        out.append(title).append('\n');
        int shown = 0;
        for (Map.Entry<String, Integer> entry : sorted(map)) {
            if (shown++ == most || shown > 5 && entry.getValue() < whole * SMALL / 4) break;
            out.append(String.format(Locale.ROOT, "  %6s  %s\n", percent(entry.getValue(), whole), entry.getKey()));
        }
        out.append('\n');
    }

    private void tree(StackTree.Node node, int level, int least) {
        for (StackTree.Node child : node.sorted()) {
            if (child.total < least) return;
            // A chain of single calls is shown once, at its end, so the tree fits a screen.
            StackTree.Node shown = child;
            while (shown.self == 0 && shown.children.size() == 1) shown = shown.children.values().iterator().next();
            out.append(String.format(Locale.ROOT, "%6s ", percent(shown.total, whole(shown))));
            for (int i = 0; i < level; i++) out.append("| ");
            out.append(shown.type.startsWith("[") ? shown.type : shown.name()).append('\n');
            if (level < 60) tree(shown, level + 1, least);
        }
    }

    private static int whole(StackTree.Node node) {
        while (node.parent != null) node = node.parent;
        return node.total;
    }
}
