package com.holybuckets.mobcontrol.config;

import com.holybuckets.mobcontrol.Constants;
import net.blay09.mods.balm.api.config.reflection.Comment;
import net.blay09.mods.balm.api.config.reflection.Config;
import net.blay09.mods.balm.api.config.reflection.NestedType;

import java.util.List;

@Config(Constants.MOD_ID)
public class MobControlConfig {

    @Comment("File path to the mob spawn JSON config that defines structureSpawns and biomeSpawns")
    public String mobSpawnConfig = "config/HBMobControllerSpawnConfig.json";

    public static class BiomeSpawnSettings {

        @Comment("Ticks between spawn attempts for each player. 400 ticks is 20 seconds")
        public int spawnIntervalTicks = 400;

        @Comment("Closest horizontal distance in blocks from the player that a mob group may spawn")
        public int spawnRingInnerRadius = 24;

        @Comment("Furthest horizontal distance in blocks from the player that a mob group may spawn")
        public int spawnRingOuterRadius = 48;
    }

    public static class StructureSpawnSettings {

        @Comment("Days between maintainedSpawns top-ups at each structure")
        public int maintainedSpawnResetDays = 1;

        @Comment("Days in one cycleSpawns cycle. 8 days matches a full moon cycle")
        public int cycleSpawnLengthDays = 8;
    }

    public BiomeSpawnSettings biomeSpawns = new BiomeSpawnSettings();
    public StructureSpawnSettings structureSpawns = new StructureSpawnSettings();
}
