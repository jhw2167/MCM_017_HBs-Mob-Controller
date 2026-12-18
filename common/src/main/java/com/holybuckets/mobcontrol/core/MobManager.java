package com.holybuckets.mobcontrol.core;

import com.holybuckets.foundation.HBUtil;
import com.holybuckets.foundation.event.EventRegistrar;
import com.holybuckets.foundation.event.custom.PlayerNearStructureEvent;
import com.holybuckets.foundation.event.custom.ServerTickEvent;
import com.holybuckets.foundation.event.custom.TickType;
import com.holybuckets.foundation.structure.StructureInfo;
import com.holybuckets.mobcontrol.config.ModConfig;
import com.holybuckets.mobcontrol.config.model.BiomeMobSpawn;
import net.blay09.mods.balm.api.event.PlayerChangedDimensionEvent;
import net.blay09.mods.balm.api.event.PlayerLoginEvent;
import net.blay09.mods.balm.api.event.PlayerLogoutEvent;
import net.blay09.mods.balm.api.event.PlayerRespawnEvent;
import net.blay09.mods.balm.api.event.server.ServerStartedEvent;
import net.blay09.mods.balm.api.event.server.ServerStoppedEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class MobManager {

    private static final String CLASS_ID = "003";
    private static final int TICK_STEP = 20;
    private static final int INACTIVE_EXPIRY_TICKS = 6000;

    private static final Map<String, MobManager> ACTIVE_MANAGERS = new HashMap<>();
    private static final Set<MobManager> MANAGERS = new HashSet<>();
    private static ModConfig CONFIG;

    private final String playerId;
    private ServerPlayer player;
    private final ServerLevel level;
    private boolean active;
    private int inactiveTicks;
    private int ticksUntilSpawn;

    private MobManager(ServerPlayer player, ServerLevel level) {
        this.playerId = HBUtil.PlayerUtil.getId(player);
        this.player = player;
        this.level = level;
        this.active = false;
        this.inactiveTicks = 0;
        this.ticksUntilSpawn = CONFIG.getConfig().biomeSpawns.spawnIntervalTicks;
    }

    public static void init(EventRegistrar reg) {
        reg.registerOnServerStarted(MobManager::onServerStarted);
        reg.registerOnServerStopped(MobManager::onServerStopped);
        reg.registerOnPlayerLogin(MobManager::onPlayerLogin);
        reg.registerOnPlayerLogout(MobManager::onPlayerLogout);
        reg.registerOnPlayerRespawn(MobManager::onPlayerRespawn);
        reg.registerOnPlayerChangedDimension(MobManager::onPlayerChangedDimension);
        reg.registerOnPlayerNearStructure(null, MobManager::onPlayerNearStructure);
        reg.registerOnServerTick(TickType.ON_20_TICKS, MobManager::onServerTick);
    }


    //** UTILITY **//

    @Nullable
    public static MobManager getManager(Player player) {
        return ACTIVE_MANAGERS.get(HBUtil.PlayerUtil.getId(player));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MobManager other)) return false;
        return playerId.equals(other.playerId) && level == other.level;
    }

    @Override
    public int hashCode() {
        return Objects.hash(playerId, level);
    }


    //** LIFECYCLE **//

    private static MobManager activate(ServerPlayer player, ServerLevel level)
    {
        String playerId = HBUtil.PlayerUtil.getId(player);
        MobManager previous = ACTIVE_MANAGERS.get(playerId);
        if (previous != null) previous.active = false;

        MobManager manager = findManager(player, level);
        if (manager == null) {
            manager = new MobManager(player, level);
            MANAGERS.add(manager);
        }
        manager.player = player;
        manager.active = true;
        manager.inactiveTicks = 0;
        ACTIVE_MANAGERS.put(playerId, manager);
        return manager;
    }

    @Nullable
    private static MobManager findManager(ServerPlayer sp, ServerLevel level) {
        String playerId = HBUtil.PlayerUtil.getId(sp);
        for (MobManager m : MANAGERS) {
            if (m.playerId.equals(playerId) && m.level == level) return m;
        }
        return null;
    }


    private void tick() {
        ticksUntilSpawn -= TICK_STEP;
        if (ticksUntilSpawn > 0) return;
        ticksUntilSpawn = CONFIG.getConfig().biomeSpawns.spawnIntervalTicks;
        attemptBiomeSpawn();
    }


    //** SPAWNING **//

    private void attemptBiomeSpawn() {
    }

    private int countNearbyMobs(@Nullable EntityType<?> type) {
        return 0;
    }

    private void onNearStructure(StructureInfo info, PlayerNearStructureEvent event) {
    }


    //** EVENTS **//

    private static void onServerStarted(ServerStartedEvent event) {
        CONFIG = ModConfig.getInstance();
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE_MANAGERS.clear();
        MANAGERS.clear();
        CONFIG = null;
    }

    private static void onPlayerLogin(PlayerLoginEvent event) {
        if (CONFIG == null) return;
        ServerPlayer player = event.getPlayer();
        activate(player, player.serverLevel());
    }

    private static void onPlayerLogout(PlayerLogoutEvent event) {
        String playerId = HBUtil.PlayerUtil.getId(event.getPlayer());
        ACTIVE_MANAGERS.remove(playerId);
        MANAGERS.removeIf(m -> m.playerId.equals(playerId));
    }

    private static void onPlayerRespawn(PlayerRespawnEvent event) {
        if (CONFIG == null) return;
        ServerPlayer newPlayer = event.getNewPlayer();
        String playerId = HBUtil.PlayerUtil.getId(newPlayer);
        MANAGERS.stream().filter(m -> m.playerId.equals(playerId)).forEach(m -> m.player = newPlayer);
        activate(newPlayer, newPlayer.serverLevel());
    }

    private static void onPlayerChangedDimension(PlayerChangedDimensionEvent event) {
        if (CONFIG == null) return;
        Level to = HBUtil.LevelUtil.toLevel(HBUtil.LevelUtil.LevelNameSpace.SERVER, event.getToDim());
        if (!(to instanceof ServerLevel level)) return;
        activate(event.getPlayer(), level);
    }

    private static void onPlayerNearStructure(PlayerNearStructureEvent event) {
        if (CONFIG == null) return;
        StructureInfo info = event.getStructureInfo();
        if (info == null || !CONFIG.hasStructureSpawns(info.getId())) return;
        MobManager manager = getManager(event.getPlayer());
        if (manager == null || manager.level != event.getPlayer().level()) return;
        manager.onNearStructure(info, event);
    }

    private static void onServerTick(ServerTickEvent event) {
        if (CONFIG == null) return;
        MANAGERS.removeIf(MobManager::tickAndExpire);
    }
}
