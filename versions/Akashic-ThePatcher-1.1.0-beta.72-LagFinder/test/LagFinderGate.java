import com.akashic.thepatcher.module.profiler.Rehearsal;

/** The new parts of the debugger's report, from a recording with frames of known lengths. */
public final class LagFinderGate {

    public static void main(String[] args) throws Exception {
        final String text = Rehearsal.report();
        try {
            has(text, "O QUE O JOGADOR FEZ E QUANTO CUSTOU");
            has(text, "virando a câmera 40.0 ms por quadro (10 quadros); parada 10.0 ms");
            has(text, "entrada no mundo (dimensão 7) (1x): pior quadro 300.0 ms, tempo perdido 290.0 ms por vez");
            has(text, "abrir GuiInventory (1x): pior quadro 120.0 ms, tempo perdido 110.0 ms por vez");
            has(text, "soma 200.0 ms; pior quadro 200.0 ms; tarefa mais longa 100.0 ms");
            has(text, "maior fila 9");
            has(text, "300.0 ms aos 1.0 s, depois de entrada no mundo (dimensão 7)");
            has(text, "120.0 ms aos 17.3 s, depois de abrir GuiInventory");
            has(text, "40.0 ms aos 19.4 s, virando a câmera");
            has(text, "O que o jogador fazia nessas quedas");
            has(text, "quem mais cria objetos");
            // The gate's own heap is small.
            has(text, "o TEOF precisa de 6 GB");
        } catch (AssertionError e) {
            System.out.println(text);
            throw e;
        }
        System.out.println("BETA72_LAGFINDER PASS java " + System.getProperty("java.version"));
        System.exit(0);
    }

    private static void has(String text, String part) {
        if (!text.contains(part)) throw new AssertionError("missing: " + part);
    }
}
