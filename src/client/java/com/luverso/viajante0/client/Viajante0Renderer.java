package com.luverso.viajante0.client;

import com.luverso.viajante0.entity.Viajante0Entity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.util.Identifier;

public class Viajante0Renderer extends MobEntityRenderer<Viajante0Entity, Viajante0Model> {
    private static final Identifier TEXTURE = new Identifier("viajante0", "textures/entity/viajante0.png");

    public Viajante0Renderer(EntityRendererFactory.Context ctx) {
        super(ctx, new Viajante0Model(ctx.getPart(Viajante0Client.LAYER)), 0.0f);
        this.addFeature(new Viajante0EyesFeature(this));
    }

    @Override
    public Identifier getTexture(Viajante0Entity entity) { return TEXTURE; }
}
