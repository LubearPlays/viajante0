package com.luverso.viajante0.entity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModEntities {
    public static final EntityType<Viajante0Entity> VIAJANTE0 = Registry.register(
            Registries.ENTITY_TYPE,
            new Identifier("viajante0", "viajante0"),
            FabricEntityTypeBuilder.create(SpawnGroup.MISC, Viajante0Entity::new)
                    .dimensions(EntityDimensions.fixed(0.6f, 2.5f))
                    .trackRangeBlocks(128)
                    .build());

    public static void register() {
        FabricDefaultAttributeRegistry.register(VIAJANTE0, Viajante0Entity.createAttributes());
    }
}
