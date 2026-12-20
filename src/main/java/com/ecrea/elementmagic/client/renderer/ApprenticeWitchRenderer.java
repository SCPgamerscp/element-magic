package com.ecrea.elementmagic.client.renderer;

import com.ecrea.elementmagic.client.model.ApprenticeWitchModel;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import javax.annotation.Nullable;

public class ApprenticeWitchRenderer extends GeoEntityRenderer<AbstractSpellCastingMob> {
    public ApprenticeWitchRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new ApprenticeWitchModel());
        this.shadowRadius = 0.5F;
    }

    @Override
    public RenderType getRenderType(AbstractSpellCastingMob animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }
}
