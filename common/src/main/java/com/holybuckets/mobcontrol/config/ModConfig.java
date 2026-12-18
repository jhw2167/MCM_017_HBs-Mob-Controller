package com.holybuckets.mobcontrol.config;

import com.holybuckets.foundation.HBUtil;
import com.holybuckets.foundation.event.EventRegistrar;
import com.holybuckets.mobcontrol.LoggerProject;
import com.holybuckets.mobcontrol.config.model.BiomeMobSpawn;
import net.blay09.mods.balm.api.Balm;
import net.blay09.mods.balm.api.event.EventPriority;
import net.blay09.mods.balm.api.event.server.ServerStartingEvent;
import net.blay09.mods.balm.api.event.server.ServerStoppedEvent;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;

import javax.annotation.Nullable;
import java.io.File;
import java.util.*;

public class ModConfig {

    private static final String CLASS_ID = "002";
    private static ModConfig INSTANCE;

    private MobControlConfig config;
    private MobSpawnJsonConfig spawnJsonConfig;

    private final Map<ResourceLocation, Map<EntityType<?>, Integer>> maintainedSpawns = new HashMap<>();
    private final Map<ResourceLocation, Map<EntityType<?>, Integer>> cycleSpawns = new HashMap<>();
    private final Map<ResourceLocation, List<BiomeMobSpawn>> biomeSpawns = new HashMap<>();
    private final Set<MobCategory> controlledCategories = EnumSet.noneOf(MobCategory.class);
    private static final TreeMap<Integer, Integer> spawnYRangeByDepth = new TreeMap<>();

    public static ModConfig getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new ModConfig();
        }
        return INSTANCE;
    }

    private ModConfig() {
    }

    public static void init(EventRegistrar registrar) {
        INSTANCE = ModConfig.getInstance();
        registrar.registerOnBeforeServerStarted(ModConfig::onBeforeServerStarted, EventPriority.High);
        registrar.registerOnServerStopped(ModConfig::onServerStopped, EventPriority.Low);
    }


    //** GETTERS **//

    public MobControlConfig getConfig() {
        return config;
    }

    public MobSpawnJsonConfig getSpawnJsonConfig() {
        return spawnJsonConfig;
    }

    public boolean isControlledCategory(MobCategory category) {
        return controlledCategories.contains(category);
    }

    public boolean hasBiomeSpawns(ResourceLocation biome) {
        return biomeSpawns.containsKey(biome);
    }

    public List<BiomeMobSpawn> getBiomeSpawns(ResourceLocation biome) {
        return biomeSpawns.getOrDefault(biome, List.of());
    }

    public boolean hasStructureSpawns(ResourceLocation structure) {
        return maintainedSpawns.containsKey(structure) || cycleSpawns.containsKey(structure);
    }

    public Set<ResourceLocation> getStructuresWithSpawns() {
        Set<ResourceLocation> structures = new HashSet<>(maintainedSpawns.keySet());
        structures.addAll(cycleSpawns.keySet());
        return structures;
    }

    public Map<EntityType<?>, Integer> getMaintainedSpawns(ResourceLocation structure) {
        return maintainedSpawns.getOrDefault(structure, Map.of());
    }

    public Map<EntityType<?>, Integer> getCycleSpawns(ResourceLocation structure) {
        return cycleSpawns.getOrDefault(structure, Map.of());
    }

    public int getSpawnYRange(int y) {
        if(y >= 96) return 32;
        if(y >= 32) return 48;
        return 32;
    }


    //** LOADING **//

    private void handleServerStart(ServerStartingEvent event)
    {
        this.config = Balm.getConfig().getActiveConfig(MobControlConfig.class);
        loadJsonConfig();

        RegistryAccess reg = event.getServer().registryAccess();
        loadControlledCategories();
        loadStructureSpawns(reg, spawnJsonConfig.getMaintainedSpawns(), maintainedSpawns, "maintainedSpawns");
        loadStructureSpawns(reg, spawnJsonConfig.getCycleSpawns(), cycleSpawns, "cycleSpawns");
        loadBiomeSpawns(reg);

        LoggerProject.logInfo(CLASS_ID + "001", "Loaded mob spawn config: " + maintainedSpawns.size() + " maintained structure(s), "
            + cycleSpawns.size() + " cycle structure(s), " + biomeSpawns.size() + " biome(s)");
    }

    private void loadJsonConfig()
    {
        File configFile = new File(config.mobSpawnConfig);
        File defaultConfigFile = new File(MobSpawnJsonConfig.DEF_CONFIG_FILE_PATH);

        LoggerProject.logInfo(CLASS_ID + "000", "Loading mob spawn config from: " + configFile.getAbsolutePath());

        String json = HBUtil.FileIO.loadJsonConfigs(configFile, defaultConfigFile, MobSpawnJsonConfig.buildDefaultConfig());
        try {
            this.spawnJsonConfig = new MobSpawnJsonConfig(json);
        } catch (RuntimeException e) {
            String msg = String.format("Failed to parse mob spawn config JSON: %s. Error:\n %s.\n\n Default configs will be applied",
                configFile.getAbsolutePath(), e.getCause());
            LoggerProject.logError(CLASS_ID + "002", msg);
            this.spawnJsonConfig = MobSpawnJsonConfig.buildDefaultConfig();
        }
    }

    private static final String CONTROLLED_CATEGORY = "monsters";
    private void loadControlledCategories()
    {
        controlledCategories.clear();
        MobCategory category = Arrays.stream(MobCategory.values())
            .filter(c -> c.getName().equalsIgnoreCase(CONTROLLED_CATEGORY))
            .findFirst().orElse(null);
        if (category != null) controlledCategories.add(category);

    }

    private void loadStructureSpawns(RegistryAccess reg, Map<String, Map<String, Integer>> source,
                                     Map<ResourceLocation, Map<EntityType<?>, Integer>> target, String section)
    {
        target.clear();
        Registry<Structure> structures = reg.registryOrThrow(Registries.STRUCTURE);
        Registry<EntityType<?>> entities = reg.registryOrThrow(Registries.ENTITY_TYPE);

        for (Map.Entry<String, Map<String, Integer>> entry : source.entrySet())
        {
            ResourceLocation structureLoc = ResourceLocation.tryParse(entry.getKey().trim());
            if (structureLoc == null || !structures.containsKey(structureLoc)) {
                if (structureLoc != null && reg.registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(structureLoc)) {
                    LoggerProject.logWarning(CLASS_ID + "005", section + ": '" + entry.getKey()
                        + "' is a world feature, not a structure, so PlayerNearStructure never fires for it. Skipping");
                } else {
                    LoggerProject.logWarning(CLASS_ID + "006", section + ": structure '" + entry.getKey() + "' not found in registry. Skipping");
                }
                continue;
            }

            Map<EntityType<?>, Integer> mobs = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> mob : entry.getValue().entrySet()) {
                EntityType<?> type = getEntity(entities, mob.getKey());
                if (type == null) {
                    LoggerProject.logWarning(CLASS_ID + "007", section + ": entity '" + mob.getKey() + "' at structure '"
                        + entry.getKey() + "' not found in registry. Skipping");
                    continue;
                }
                if (mob.getValue() <= 0) continue;
                mobs.put(type, mob.getValue());
            }
            if (!mobs.isEmpty()) target.put(structureLoc, mobs);
        }
    }

    private void loadBiomeSpawns(RegistryAccess reg)
    {
        biomeSpawns.clear();
        Registry<Biome> biomes = reg.registryOrThrow(Registries.BIOME);
        Registry<EntityType<?>> entities = reg.registryOrThrow(Registries.ENTITY_TYPE);

        for (Map.Entry<String, List<BiomeMobSpawn>> entry : spawnJsonConfig.getBiomeSpawns().entrySet())
        {
            ResourceLocation biomeLoc = ResourceLocation.tryParse(entry.getKey().trim());
            if (biomeLoc == null || !biomes.containsKey(biomeLoc)) {
                LoggerProject.logWarning(CLASS_ID + "008", "biomeSpawns: biome '" + entry.getKey() + "' not found in registry. Skipping");
                continue;
            }

            List<BiomeMobSpawn> spawns = new ArrayList<>();
            for (BiomeMobSpawn spawn : entry.getValue()) {
                EntityType<?> type = getEntity(entities, spawn.getMobId());
                if (type == null) {
                    LoggerProject.logWarning(CLASS_ID + "009", "biomeSpawns: entity '" + spawn.getMobId() + "' in biome '"
                        + entry.getKey() + "' not found in registry. Skipping");
                    continue;
                }
                if (!controlledCategories.contains(type.getCategory())) {
                    LoggerProject.logWarning(CLASS_ID + "010", "biomeSpawns: entity '" + spawn.getMobId() + "' has category '"
                        + type.getCategory().getName() + "' which is not controlled, it will spawn in addition to its vanilla spawns");
                }
                if (spawn.getWeight() <= 0) continue;
                spawn.setEntityType(type);
                spawns.add(spawn);
            }
            biomeSpawns.put(biomeLoc, spawns);
        }
    }

    @Nullable
    private static EntityType<?> getEntity(Registry<EntityType<?>> registry, String id) {
        ResourceLocation loc = ResourceLocation.tryParse(id.trim());
        if (loc == null || !registry.containsKey(loc)) return null;
        return registry.get(loc);
    }

    private void onServerStopped() {
        INSTANCE = null;
    }


    //** STATIC EVENT ADAPTERS **//

    private static void onBeforeServerStarted(ServerStartingEvent event) {
        getInstance().handleServerStart(event);
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        getInstance().onServerStopped();
    }
}
