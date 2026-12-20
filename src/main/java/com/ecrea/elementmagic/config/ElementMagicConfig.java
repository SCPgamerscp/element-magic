package com.ecrea.elementmagic.config;

import net.minecraftforge.common.ForgeConfigSpec;

public class ElementMagicConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec.BooleanValue USE_IRONS_SPELLS_ANIMATIONS_FOR_ASTERIA;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("boss_animations");
        USE_IRONS_SPELLS_ANIMATIONS_FOR_ASTERIA = builder
                .comment(
                        "If true, Asteria (星読みの魔女 アステリア) uses Iron's Spells 'n Spellbooks' built-in casting & movement animations",
                        "with bone-aligned model (asteria_irons.geo.json). If false, uses her custom animations (asteria.animation.json).",
                        "Default: true"
                )
                .define("useIronsSpellsAnimationsForAsteria", true);
        builder.pop();

        COMMON_SPEC = builder.build();
    }

    public static boolean useIronsSpellsAnimationsForAsteria() {
        try {
            return USE_IRONS_SPELLS_ANIMATIONS_FOR_ASTERIA.get();
        } catch (IllegalStateException e) {
            // Config not yet loaded; return default true
            return true;
        }
    }
}
