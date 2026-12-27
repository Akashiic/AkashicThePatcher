package com.akashic.thepatcher.module.profiler;

/** Reads a stack as parts of a frame: which piece of the game, which creature, block or listener. */
final class Kinds {

    static final String[] TITLES = { "Eventos do Forge (quem escuta)", "Criaturas e itens: atualização",
        "Criaturas e itens: desenho", "Blocos especiais: atualização", "Blocos especiais: desenho", "Partículas",
        "Blocos montados na linha principal (quem desenha)" };

    static final String WAITING = "Espera (vsync ou limite de FPS)";
    static final String OTHER = "Outros";

    static final String BUILDING = "Montagem de blocos na linha principal";

    private Kinds() {}

    /** The part of the frame a call starts, or null. The outermost part that is found is the one that counts. */
    static String part(StackTree.Node node) {
        final String type = node.type;
        final String method = node.method;
        if (type.endsWith(".Minecraft")) {
            if ("func_71407_l".equals(method)) return "Tick do cliente (20 por segundo)";
            if ("func_147120_f".equals(method)) return WAITING;
        } else if (type.endsWith(".RenderGlobal")) {
            if ("func_72719_a".equals(method)) return "Terreno";
            if ("func_147589_a".equals(method)) return "Criaturas e blocos especiais";
            if ("func_72714_a".equals(method) || method.contains("renderClouds") || "func_72718_b".equals(method)) return "Céu e nuvens";
            if ("func_72729_a".equals(method)) return "Escolha do que está à vista";
            if ("func_72716_a".equals(method)) return BUILDING;
        } else if (type.endsWith(".AngelicaRenderQueue") && "processTasks".equals(method)) {
            return BUILDING;
        } else if (type.endsWith(".EntityRenderer")) {
            if ("func_78476_b".equals(method)) return "Mão";
            if ("func_78474_d".equals(method)) return "Chuva e neve";
            if ("func_78472_g".equals(method)) return "Mapa de luz";
        } else if (type.endsWith("EffectRenderer")) {
            if ("func_78874_a".equals(method) || "func_78872_b".equals(method) || "doRenderParticles".equals(method)) return "Partículas";
        } else if (type.endsWith(".GuiIngameForge") && "func_73830_a".equals(method)) {
            return "HUD (barras, minimapa, textos)";
        } else if (type.endsWith(".ForgeHooksClient") && "drawScreen".equals(method) || "func_73863_a".equals(method)) {
            return "Tela aberta (inventário, menu)";
        } else if (type.endsWith(".Framebuffer")) {
            return "Passar a imagem para a janela";
        } else if (type.endsWith("PacerCore") || type.endsWith("PacerSleeper") || type.endsWith("opengl.Display")) {
            return WAITING;
        }
        return null;
    }

    /** Index in TITLES of the list where "next", called by "node", is an item; -1 for none. */
    static int list(StackTree.Node node) {
        final String type = node.type;
        final String method = node.method;
        if (type.startsWith("com.akashic.thepatcher.module.framecost.Lane_") && method.startsWith("run") && method.length() > 3) return 0;
        if (type.startsWith("cpw.mods.fml.common.eventhandler.ASMEventHandler_") && "invoke".equals(method)) return 0;
        if (type.endsWith(".World")) {
            if ("func_72866_a".equals(method)) return 1;
            if ("func_72939_s".equals(method)) return 3;
        }
        if (type.endsWith(".RenderManager") && "func_147939_a".equals(method)) return 2;
        if (type.endsWith(".TileEntityRendererDispatcher") && "func_147549_a".equals(method)) return 4;
        if (type.endsWith("EffectRenderer") && ("func_78868_a".equals(method) || "func_78874_a".equals(method)
            || "doRenderParticles".equals(method))) return 5;
        if (type.endsWith(".DeferredSectionMesh")) return 6;
        return -1;
    }

    /** Whether a call is the one that names an item of the list. */
    static boolean item(int list, StackTree.Node node) {
        switch (list) {
            case 0: return true;
            case 1: return "func_70071_h_".equals(node.method) || "func_70098_U".equals(node.method);
            case 2: return "func_76986_a".equals(node.method);
            case 3: return "func_145845_h".equals(node.method);
            case 4: return "func_147500_a".equals(node.method);
            case 6: return "renderWorldBlock".equals(node.method);
            default: return "func_70071_h_".equals(node.method) || "func_70539_a".equals(node.method);
        }
    }
}
