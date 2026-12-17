package com.luverso.viajante0.director;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * ETAPAS 8–9: PLACEHOLDER. A entidade, o modelo e a sequência cinematográfica de Lubear
 * AINDA NÃO FORAM IMPLEMENTADOS. Hoje só encerra a perseguição e envia mensagens.
 */
public class Rescue {
    public static void start(MinecraftServer server, ProgressionState st) {
        st.rescueDone = true;
        st.markDirty();
        Viajante0Director.removeAll(server);
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            p.sendMessage(Text.literal("Lubear chegou."), true);
        }
    }
}
