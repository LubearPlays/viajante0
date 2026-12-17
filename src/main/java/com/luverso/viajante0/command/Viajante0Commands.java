package com.luverso.viajante0.command;

import com.luverso.viajante0.director.HorrorEvents;
import com.luverso.viajante0.director.ProgressionState;
import com.luverso.viajante0.director.Viajante0Director;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.text.Text;

/** Comandos de teste/depuração (op nível 2). */
public class Viajante0Commands {
    public static void register() {
        CommandRegistrationCallback.EVENT.register((d, ra, env) -> d.register(
            CommandManager.literal("viajante0").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("status").executes(c -> {
                    ProgressionState st = ProgressionState.get(c.getSource().getServer());
                    String m = "Fase " + Viajante0Director.phase(st) + " | ticks=" + st.ticks
                            + " | resgate=" + st.rescueDone;
                    c.getSource().sendFeedback(() -> Text.literal(m), false);
                    return 1;
                }))
                .then(CommandManager.literal("spawn").executes(c -> {
                    var p = c.getSource().getPlayerOrThrow();
                    boolean ok = Viajante0Director.spawnNear(p, ProgressionState.get(c.getSource().getServer()));
                    c.getSource().sendFeedback(() -> Text.literal(ok ? "Viajante 0 apareceu." : "Sem local válido."), false);
                    return ok ? 1 : 0;
                }))
                .then(CommandManager.literal("evento").executes(c -> {
                    var p = c.getSource().getPlayerOrThrow();
                    ProgressionState st = ProgressionState.get(c.getSource().getServer());
                    HorrorEvents.fireRandom(p, Viajante0Director.phase(st));
                    return 1;
                }))
                .then(CommandManager.literal("reset").executes(c -> {
                    ProgressionState st = ProgressionState.get(c.getSource().getServer());
                    st.ticks = 0; st.rescueDone = false; st.lastManifestation = -1_000_000L; st.markDirty();
                    Viajante0Director.removeAll(c.getSource().getServer());
                    c.getSource().sendFeedback(() -> Text.literal("Progressão reiniciada."), true);
                    return 1;
                }))
                .then(CommandManager.literal("fase").then(
                    CommandManager.argument("n", IntegerArgumentType.integer(1, 5)).executes(c -> {
                        int n = IntegerArgumentType.getInteger(c, "n");
                        ProgressionState st = ProgressionState.get(c.getSource().getServer());
                        st.rescueDone = false;
                        st.ticks = n == 5 ? Viajante0Director.quarterTicks() * 4 : (n - 1) * Viajante0Director.quarterTicks();
                        st.markDirty();
                        c.getSource().sendFeedback(() -> Text.literal("Fase definida: " + n), true);
                        return 1;
                    })))
        ));
    }
}
