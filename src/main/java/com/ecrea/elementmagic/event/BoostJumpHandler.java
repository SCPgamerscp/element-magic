package com.ecrea.elementmagic.event;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.effect.ModMobEffects;
import com.ecrea.elementmagic.network.BoostJumpPacket;
import com.ecrea.elementmagic.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Handles the ブースト (Boost) effect from 大天使の翼 (Archangel's Wings):
 * - Normal ground jumps behave completely normally.
 * - While gliding with Angel Wings / Elytra (isFallFlying), pressing Jump triggers a holy wing flight boost.
 */
@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID)
public final class BoostJumpHandler {

    private static final int FLIGHT_BOOST_COOLDOWN_TICKS = 8;
    private static final DustParticleOptions HOLY_GOLD =
            new DustParticleOptions(new Vector3f(1.0F, 0.88F, 0.35F), 1.25F);
    private static final DustParticleOptions HOLY_WHITE =
            new DustParticleOptions(new Vector3f(1.0F, 1.0F, 0.96F), 1.25F);

    private static final Map<UUID, Long> LAST_BOOST_TICK = new HashMap<>();

    private BoostJumpHandler() {
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        LAST_BOOST_TICK.clear();
    }

    public static Vec3 computeFlightBoostVelocity(LivingEntity entity, int level) {
        Vec3 look = entity.getLookAngle().normalize();
        Vec3 current = entity.getDeltaMovement();
        // Smooth firework-like thrust scaling gently with spell level, capped safely below chunk-freeze speeds
        double thrust = Math.min(1.85D, 1.15D + 0.07D * (level - 1));
        double maxSpeed = Math.min(3.15D, 2.25D + 0.09D * (level - 1));
        Vec3 boosted = current.scale(0.55D).add(look.scale(thrust));
        double len = boosted.length();
        if (len > maxSpeed) {
            boosted = boosted.scale(maxSpeed / len);
        }
        return boosted;
    }

    public static void performFlightBoostServer(ServerPlayer player) {
        if (!player.isAlive() || !player.isFallFlying()) {
            return;
        }
        MobEffectInstance eff = player.getEffect(ModMobEffects.BOOST.get());
        if (eff == null) {
            return;
        }
        ServerLevel serverLevel = player.serverLevel();
        long now = serverLevel.getGameTime();
        Long last = LAST_BOOST_TICK.get(player.getUUID());
        if (last != null && now - last < FLIGHT_BOOST_COOLDOWN_TICKS) {
            return;
        }
        LAST_BOOST_TICK.put(player.getUUID(), now);

        int level = eff.getAmplifier() + 1;
        Vec3 boosted = computeFlightBoostVelocity(player, level);
        player.setDeltaMovement(boosted);
        player.fallDistance = 0.0F;
        player.hasImpulse = true;
        player.hurtMarked = true;

        Vec3 look = player.getLookAngle().normalize();
        Vec3 behind = player.position().add(0.0D, player.getBbHeight() * 0.45D, 0.0D).subtract(look.scale(0.8D));
        Vec3 up = Math.abs(look.y) > 0.9D ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(up).normalize();
        Vec3 realUp = right.cross(look).normalize();

        for (int i = 0; i < 16; i++) {
            double angle = (Math.PI * 2.0D * i) / 16.0D;
            Vec3 offset = right.scale(Math.cos(angle) * 0.95D).add(realUp.scale(Math.sin(angle) * 0.95D));
            Vec3 p = behind.add(offset);
            serverLevel.sendParticles((i % 2 == 0) ? HOLY_GOLD : HOLY_WHITE, p.x, p.y, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        serverLevel.sendParticles(ParticleTypes.END_ROD, behind.x, behind.y, behind.z, 8, 0.3D, 0.3D, 0.3D, 0.06D);
        serverLevel.sendParticles(ParticleTypes.CLOUD, behind.x, behind.y, behind.z, 4, 0.25D, 0.25D, 0.25D, 0.04D);

        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.65F, 1.45F);
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5F, 1.6F);
    }

    @Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID, value = Dist.CLIENT)
    public static final class ClientEvents {
        private static int clientCooldown = 0;

        private ClientEvents() {
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            if (clientCooldown > 0) {
                clientCooldown--;
            }
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null || mc.screen != null || !player.isAlive()) {
                return;
            }
            if (!player.isFallFlying()) {
                return;
            }
            MobEffectInstance eff = player.getEffect(ModMobEffects.BOOST.get());
            if (eff == null) {
                return;
            }
            if (mc.options.keyJump.isDown() && clientCooldown <= 0) {
                clientCooldown = FLIGHT_BOOST_COOLDOWN_TICKS;
                int level = eff.getAmplifier() + 1;
                player.setDeltaMovement(computeFlightBoostVelocity(player, level));
                ModNetwork.CHANNEL.sendToServer(new BoostJumpPacket());
            }
        }
    }
}
