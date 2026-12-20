package com.ecrea.elementmagic.client.model;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.config.ElementMagicConfig;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMobModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.data.EntityModelData;

public class AsteriaModel extends AbstractSpellCastingMobModel {
    private static final ResourceLocation MODEL_CUSTOM =
            new ResourceLocation(ElementMagicMod.MOD_ID, "geo/asteria.geo.json");
    private static final ResourceLocation MODEL_IRONS =
            new ResourceLocation(ElementMagicMod.MOD_ID, "geo/asteria_irons.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElementMagicMod.MOD_ID, "textures/entity/asteria.png");
    private static final ResourceLocation ANIMATION_CUSTOM =
            new ResourceLocation(ElementMagicMod.MOD_ID, "animations/asteria.animation.json");
    private static final ResourceLocation ANIMATION_IRONS =
            new ResourceLocation(ElementMagicMod.MOD_ID, "animations/asteria_irons.animation.json");

    @Override
    public ResourceLocation getModelResource(AbstractSpellCastingMob animatable) {
        return ElementMagicConfig.useIronsSpellsAnimationsForAsteria() ? MODEL_IRONS : MODEL_CUSTOM;
    }

    @Override
    public ResourceLocation getTextureResource(AbstractSpellCastingMob animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(AbstractSpellCastingMob animatable) {
        return ElementMagicConfig.useIronsSpellsAnimationsForAsteria() ? ANIMATION_IRONS : ANIMATION_CUSTOM;
    }

    @Override
    public void setCustomAnimations(AbstractSpellCastingMob animatable, long instanceId,
                                    AnimationState<AbstractSpellCastingMob> animationState) {
        if (ElementMagicConfig.useIronsSpellsAnimationsForAsteria()) {
            super.setCustomAnimations(animatable, instanceId, animationState);
            return;
        }
        CoreGeoBone head = getAnimationProcessor().getBone("Head");
        if (head != null) {
            EntityModelData entityData = animationState.getData(DataTickets.ENTITY_MODEL_DATA);
            if (entityData != null) {
                float pitch = Mth.clamp(entityData.headPitch(), -45.0F, 45.0F);
                float yaw = Mth.clamp(entityData.netHeadYaw(), -65.0F, 65.0F);
                head.setRotX(pitch * Mth.DEG_TO_RAD * 0.65F);
                head.setRotY(yaw * Mth.DEG_TO_RAD * 0.75F);
            }
        }
    }
}
