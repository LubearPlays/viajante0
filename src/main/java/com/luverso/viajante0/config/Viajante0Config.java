package com.luverso.viajante0.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class Viajante0Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static Viajante0Config INSTANCE = new Viajante0Config();

    /** Multiplicador de frequência das aparições (0.1 a 3.0). */
    public double spawnFrequency = 1.0;
    /** 0.0 a 1.0. Abaixo de 0.15 não há manipulação; abaixo de 0.3 não há perseguição. */
    public double terrorIntensity = 1.0;
    public double soundVolume = 1.0;
    /** Duração total da experiência (tempo com jogadores online) até a fase 5. */
    public int durationMinutes = 40;
    public boolean reduceVisualEffects = false;
    /** Reservado: ainda não existem efeitos de flash implementados. */
    public boolean reduceFlashes = false;

    public static void load() {
        Path p = FabricLoader.getInstance().getConfigDir().resolve("viajante0.json");
        try {
            if (Files.exists(p)) {
                try (Reader r = Files.newBufferedReader(p)) {
                    Viajante0Config c = GSON.fromJson(r, Viajante0Config.class);
                    if (c != null) INSTANCE = c;
                }
            }
            INSTANCE.spawnFrequency = Math.max(0.1, Math.min(3.0, INSTANCE.spawnFrequency));
            INSTANCE.terrorIntensity = Math.max(0.0, Math.min(1.0, INSTANCE.terrorIntensity));
            INSTANCE.soundVolume = Math.max(0.0, Math.min(2.0, INSTANCE.soundVolume));
            INSTANCE.durationMinutes = Math.max(4, INSTANCE.durationMinutes);
            try (Writer w = Files.newBufferedWriter(p)) {
                GSON.toJson(INSTANCE, w);
            }
        } catch (Exception e) {
            System.err.println("[viajante0] Falha ao ler config: " + e);
        }
    }
}
