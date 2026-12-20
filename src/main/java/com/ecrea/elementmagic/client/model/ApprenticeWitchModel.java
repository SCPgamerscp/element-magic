package com.ecrea.elementmagic.client.model;

import com.ecrea.elementmagic.ElementMagicMod;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMobModel;
import net.minecraft.resources.ResourceLocation;

public class ApprenticeWitchModel extends AbstractSpellCastingMobModel {
    private static final ResourceLocation MODEL =
            new ResourceLocation(ElementMagicMod.MOD_ID, "geo/apprentice_witch.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElementMagicMod.MOD_ID, "textures/entity/apprentice_witch.png");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation(ElementMagicMod.MOD_ID, "animations/apprentice_witch.animation.json");

    @Override
    public ResourceLocation getModelResource(AbstractSpellCastingMob animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(AbstractSpellCastingMob animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(AbstractSpellCastingMob animatable) {
        return ANIMATION;
    }
}
