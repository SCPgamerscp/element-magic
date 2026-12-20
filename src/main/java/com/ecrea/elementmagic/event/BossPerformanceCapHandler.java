package com.ecrea.elementmagic.event;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.boss.AsteriaBossEntity;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.ref.WeakReference;
import java.util.*;

/**
 * Caps entities spawned by Asteria boss's spells to at most 500 active entities per dimension.
 * Does NOT limit player-cast spells or non-boss entities.
 * Also tracks active boss attack controller entities so Asteria executes spells strictly one by one.
 */
@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID)
public class BossPerformanceCapHandler {
    public static final int BOSS_MAX_ENTITIES = 500;

    private static final Set<String> LONG_PERSISTENT_FIELD_PATHS = Set.of(
            "hell_domain",
            "hyper_black_hole",
            "sea_of_fire_bomb",
            "healing_crystal",
            "resource_glow_marker",
            "time_stop_field",
            "enhanced_dragon_breath_pool"
    );

    private static final Map<ResourceKey<Level>, ArrayDeque<WeakReference<Entity>>> BOSS_ENTITIES = new HashMap<>();

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity == null
                || entity instanceof Player
                || entity instanceof AsteriaBossEntity
                || entity instanceof ItemEntity
                || entity instanceof ExperienceOrb) {
            return;
        }

        if (!isBossSpawnedSpellEntity(serverLevel, entity)) {
            return;
        }

        ArrayDeque<WeakReference<Entity>> queue = BOSS_ENTITIES.computeIfAbsent(
                serverLevel.dimension(), k -> new ArrayDeque<>()
        );
        pruneDead(queue);

        if (queue.size() >= BOSS_MAX_ENTITIES) {
            event.setCanceled(true);
            return;
        }
        queue.addLast(new WeakReference<>(entity));
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel serverLevel)) {
            return;
        }
        if ((serverLevel.getGameTime() & 19L) != 0L) {
            return;
        }
        ArrayDeque<WeakReference<Entity>> queue = BOSS_ENTITIES.get(serverLevel.dimension());
        if (queue == null || queue.isEmpty()) {
            return;
        }
        pruneDead(queue);
        while (queue.size() > BOSS_MAX_ENTITIES) {
            WeakReference<Entity> ref = queue.pollFirst();
            Entity old = ref != null ? ref.get() : null;
            if (old != null && old.isAlive() && !old.isRemoved()) {
                old.discard();
            }
        }
    }

    /**
     * Returns true if Asteria currently has an active short-to-medium duration spell controller,
     * beam, sweep, or barrage entity running nearby, so she waits before casting her next spell.
     */
    public static boolean hasActiveBossAttackController(ServerLevel serverLevel, AsteriaBossEntity boss) {
        ArrayDeque<WeakReference<Entity>> queue = BOSS_ENTITIES.get(serverLevel.dimension());
        if (queue == null || queue.isEmpty()) {
            return false;
        }
        pruneDead(queue);
        for (WeakReference<Entity> ref : queue) {
            Entity e = ref.get();
            if (e == null || e.isRemoved() || !e.isAlive()) {
                continue;
            }
            // Individual projectiles fly independently; only wait for controller/beam/sweep/volley entities
            if (e instanceof Projectile) {
                continue;
            }
            if (e.distanceToSqr(boss) > 96.0D * 96.0D) {
                continue;
            }
            ResourceLocation key = EntityType.getKey(e.getType());
            if (key == null || !ElementMagicMod.MOD_ID.equals(key.getNamespace())) {
                continue;
            }
            if (LONG_PERSISTENT_FIELD_PATHS.contains(key.getPath())) {
                continue;
            }
            return true;
        }
        return false;
    }

    private static void pruneDead(ArrayDeque<WeakReference<Entity>> queue) {
        Iterator<WeakReference<Entity>> it = queue.iterator();
        while (it.hasNext()) {
            Entity e = it.next().get();
            if (e == null || e.isRemoved() || !e.isAlive()) {
                it.remove();
            }
        }
    }

    private static boolean isBossSpawnedSpellEntity(ServerLevel serverLevel, Entity entity) {
        // Direct projectile owned by Asteria
        if (entity instanceof Projectile projectile) {
            Entity owner = projectile.getOwner();
            if (owner instanceof AsteriaBossEntity) {
                return true;
            }
            if (owner instanceof Player) {
                return false;
            }
        }

        // Element Magic or Iron's Spells spell/controller/effect entity near an active Asteria boss
        ResourceLocation key = EntityType.getKey(entity.getType());
        if (key == null) {
            return false;
        }
        String ns = key.getNamespace();
        if (!ElementMagicMod.MOD_ID.equals(ns) && !"irons_spellbooks".equals(ns)) {
            return false;
        }

        // Check if an Asteria boss is alive near this newly spawned spell entity
        AABB checkBox = entity.getBoundingBox().inflate(64.0D);
        List<AsteriaBossEntity> nearbyBosses = serverLevel.getEntitiesOfClass(
                AsteriaBossEntity.class,
                checkBox,
                b -> b != null && b.isAlive() && !b.isRemoved()
        );
        if (nearbyBosses.isEmpty()) {
            return false;
        }

        // If a non-projectile entity has an explicit player owner in NBT, do not cap it
        if (entity.getPersistentData().hasUUID("Owner")) {
            UUID ownerUuid = entity.getPersistentData().getUUID("Owner");
            Entity resolved = serverLevel.getEntity(ownerUuid);
            if (resolved instanceof Player) {
                return false;
            }
        }
        return true;
    }
}
