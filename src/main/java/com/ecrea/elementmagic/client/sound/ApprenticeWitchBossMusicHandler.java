package com.ecrea.elementmagic.client.sound;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.boss.ApprenticeWitchBossEntity;
import com.ecrea.elementmagic.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Plays Apprentice Witch Lumina's custom looping Celtic battle BGM
 * whenever an ApprenticeWitchBossEntity is alive within 72 blocks of the local player
 * (and Asteria's BGM is not already taking priority).
 */
@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID, value = Dist.CLIENT)
public class ApprenticeWitchBossMusicHandler {
    private static LuminaMusicInstance activeMusic;
    private static volatile boolean luminaNearby = false;

    public static boolean isLuminaActiveNearby() {
        return luminaNearby;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) {
            luminaNearby = false;
            stopMusic(mc);
            return;
        }

        // Avoid overlapping two boss tracks if Asteria is also active nearby
        if (AsteriaBossMusicHandler.isAsteriaActiveNearby()) {
            luminaNearby = false;
            stopMusic(mc);
            return;
        }

        AABB searchBox = player.getBoundingBox().inflate(72.0D);
        List<ApprenticeWitchBossEntity> bosses = mc.level.getEntitiesOfClass(
                ApprenticeWitchBossEntity.class,
                searchBox,
                b -> b != null && b.isAlive() && !b.isRemoved()
        );

        luminaNearby = !bosses.isEmpty();
        if (luminaNearby) {
            if (activeMusic == null || activeMusic.isStopped() || !mc.getSoundManager().isActive(activeMusic)) {
                mc.getMusicManager().stopPlaying();
                activeMusic = new LuminaMusicInstance(bosses.get(0));
                mc.getSoundManager().play(activeMusic);
            }
        } else {
            stopMusic(mc);
        }
    }

    private static void stopMusic(Minecraft mc) {
        if (activeMusic != null) {
            activeMusic.stopNow();
            mc.getSoundManager().stop(activeMusic);
            activeMusic = null;
        }
    }

    private static final class LuminaMusicInstance extends AbstractTickableSoundInstance {
        private final ApprenticeWitchBossEntity boss;

        public LuminaMusicInstance(ApprenticeWitchBossEntity boss) {
            super(ModSounds.APPRENTICE_WITCH_BGM.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.boss = boss;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.85F;
            this.pitch = 1.0F;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
        }

        public void stopNow() {
            this.stop();
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || boss.isRemoved() || !boss.isAlive()) {
                this.stop();
                return;
            }
            if (AsteriaBossMusicHandler.isAsteriaActiveNearby()
                    || boss.distanceToSqr(mc.player) > 76.0D * 76.0D) {
                this.stop();
            }
        }
    }
}
