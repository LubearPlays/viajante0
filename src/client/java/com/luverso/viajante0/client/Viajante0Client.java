package com.luverso.viajante0.client;

import com.luverso.viajante0.entity.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.util.Identifier;

public class Viajante0Client implements ClientModInitializer {
    public static final EntityModelLayer LAYER = new EntityModelLayer(new Identifier("viajante0", "viajante0"), "main");

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(LAYER, Viajante0Model::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.VIAJANTE0, Viajante0Renderer::new);
    }
}
