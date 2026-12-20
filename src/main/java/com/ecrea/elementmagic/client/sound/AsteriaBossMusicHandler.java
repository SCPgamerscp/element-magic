package com.ecrea.elementmagic.client.sound;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.boss.AsteriaBossEntity;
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
 * Plays Asteria's custom looping boss BGM (from zoltraak_master_spark_celtic.mid)
 * whenever an AsteriaBossEntity is alive within 72 blocks of the local player.
 */
@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID, value = Dist.CLIENT)
public class AsteriaBossMusicHandler {
    private static AsteriaMusicInstance activeMusic;
    private static volatile boolean asteriaNearby = false;

    public static boolean isAsteriaActiveNearby() {
        return asteriaNearby;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) {
            asteriaNearby = false;
            stopMusic(mc);
            return;
        }

        AABB searchBox = player.getBoundingBox().inflate(72.0D);
        List<AsteriaBossEntity> bosses = mc.level.getEntitiesOfClass(
                AsteriaBossEntity.class,
                searchBox,
                b -> b != null && b.isAlive() && !b.isRemoved()
        );

        asteriaNearby = !bosses.isEmpty();
        if (asteriaNearby) {
            if (activeMusic == null || activeMusic.isStopped() || !mc.getSoundManager().isActive(activeMusic)) {
                mc.getMusicManager().stopPlaying();
                activeMusic = new AsteriaMusicInstance(bosses.get(0));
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

    private static final class AsteriaMusicInstance extends AbstractTickableSoundInstance {
        private final AsteriaBossEntity boss;

        public AsteriaMusicInstance(AsteriaBossEntity boss) {
            super(ModSounds.ASTERIA_BOSS_BGM.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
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
            if (boss.distanceToSqr(mc.player) > 76.0D * 76.0D) {
                this.stop();
            }
        }
    }
}
