package com.luverso.viajante0.director;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/** Progressão salva junto com o mundo (não reinicia ao fechar e abrir). */
public class ProgressionState extends PersistentState {
    public long ticks = 0;
    public long lastManifestation = -1_000_000L;
    public boolean rescueDone = false;

    public static ProgressionState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager()
                .getOrCreate(ProgressionState::fromNbt, ProgressionState::new, "viajante0_progress");
    }

    public static ProgressionState fromNbt(NbtCompound nbt) {
        ProgressionState s = new ProgressionState();
        s.ticks = nbt.getLong("ticks");
        s.lastManifestation = nbt.contains("last") ? nbt.getLong("last") : -1_000_000L;
        s.rescueDone = nbt.getBoolean("rescueDone");
        return s;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        nbt.putLong("ticks", ticks);
        nbt.putLong("last", lastManifestation);
        nbt.putBoolean("rescueDone", rescueDone);
        return nbt;
    }
}
