package com.luverso.viajante0;

import com.luverso.viajante0.command.Viajante0Commands;
import com.luverso.viajante0.config.Viajante0Config;
import com.luverso.viajante0.director.Viajante0Director;
import com.luverso.viajante0.entity.ModEntities;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public class Viajante0Mod implements ModInitializer {
    public static final String MOD_ID = "viajante0";

    @Override
    public void onInitialize() {
        Viajante0Config.load();
        ModEntities.register();
        Viajante0Commands.register();
        ServerTickEvents.END_SERVER_TICK.register(Viajante0Director::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> Viajante0Director.clear());
    }
}
