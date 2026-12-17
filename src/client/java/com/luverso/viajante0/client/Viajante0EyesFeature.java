package com.luverso.viajante0.client;

import com.luverso.viajante0.entity.Viajante0Entity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.util.Identifier;

/** Olhos e sorriso que brilham no escuro. */
public class Viajante0EyesFeature extends EyesFeatureRenderer<Viajante0Entity, Viajante0Model> {
    private static final RenderLayer EYES =
            RenderLayer.getEyes(new Identifier("viajante0", "textures/entity/viajante0_eyes.png"));

    public Viajante0EyesFeature(FeatureRendererContext<Viajante0Entity, Viajante0Model> ctx) { super(ctx); }

    @Override
    public RenderLayer getEyesTexture() { return EYES; }
}
