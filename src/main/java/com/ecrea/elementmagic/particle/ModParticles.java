package com.ecrea.elementmagic.particle;

import com.ecrea.elementmagic.ElementMagicMod;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, ElementMagicMod.MOD_ID);

    public static final RegistryObject<SimpleParticleType> RAILGUN_SPARK =
            PARTICLE_TYPES.register("railgun_spark", () -> new SimpleParticleType(true));

    public static final RegistryObject<SimpleParticleType> RAILGUN_RING =
            PARTICLE_TYPES.register("railgun_ring", () -> new SimpleParticleType(true));

    public static final RegistryObject<SimpleParticleType> RAILGUN_BEAM_NODE =
            PARTICLE_TYPES.register("railgun_beam_node", () -> new SimpleParticleType(true));

    private ModParticles() {}

    public static void register(IEventBus eventBus) {
        PARTICLE_TYPES.register(eventBus);
    }
}
