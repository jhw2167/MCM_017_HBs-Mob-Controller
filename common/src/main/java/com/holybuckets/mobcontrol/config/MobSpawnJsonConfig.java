package com.holybuckets.mobcontrol.config;

import com.google.gson.*;
import com.holybuckets.foundation.modelInterface.IStringSerializable;
import com.holybuckets.mobcontrol.config.model.BiomeMobSpawn;

import java.util.*;

public class MobSpawnJsonConfig implements IStringSerializable {

    public static final String DEF_CONFIG_FILE_PATH = "config/HBMobControllerSpawnConfig.json";

    public static final String COMMENT_KEY = "comment";
    private static final String MAINTAINED_COMMENT = "Mob spawns that reset daily to ensure the target number of mob is always present at a structure. e.g. make sure there are always two zombies at a dungeon";
    private static final String CYCLE_COMMENT = "Mobs spawned once per cycle (8 days) at this target count and not reset until next cycle";
    private static final String BIOME_COMMENT = "Each field is a registered vanilla or modded biome name followed by an array of mobs, the groupSize of mobs to be spawned, the minGroupSize a group will never fall below and the spawn weight for them. doesSpawnUnderground: 0 spawns above ground only, 1 spawns above ground and in caves, 2 spawns in caves only. mobLimit caps how many of this mob may be near the player, -1 for no limit";

    private final Map<String, Map<String, Integer>> maintainedSpawns = new LinkedHashMap<>();
    private final Map<String, Map<String, Integer>> cycleSpawns = new LinkedHashMap<>();
    private final Map<String, List<BiomeMobSpawn>> biomeSpawns = new LinkedHashMap<>();

    public MobSpawnJsonConfig() {
    }

    public MobSpawnJsonConfig(String jsonString) {
        deserialize(jsonString);
    }

    public Map<String, Map<String, Integer>> getMaintainedSpawns() {
        return Collections.unmodifiableMap(maintainedSpawns);
    }

    public Map<String, Map<String, Integer>> getCycleSpawns() {
        return Collections.unmodifiableMap(cycleSpawns);
    }

    public Map<String, List<BiomeMobSpawn>> getBiomeSpawns() {
        return Collections.unmodifiableMap(biomeSpawns);
    }

    public void putMaintainedSpawn(String structureId, String mobId, int count) {
        maintainedSpawns.computeIfAbsent(structureId, k -> new LinkedHashMap<>()).put(mobId, count);
    }

    public void putCycleSpawn(String structureId, String mobId, int count) {
        cycleSpawns.computeIfAbsent(structureId, k -> new LinkedHashMap<>()).put(mobId, count);
    }

    public void addBiomeSpawn(String biomeId, BiomeMobSpawn spawn) {
        biomeSpawns.computeIfAbsent(biomeId, k -> new ArrayList<>()).add(spawn);
    }


    //** SERIALIZERS **//

    @Override
    public String serialize() {
        JsonObject structureSpawns = new JsonObject();
        structureSpawns.add("maintainedSpawns", serializeCountMap(maintainedSpawns, MAINTAINED_COMMENT));
        structureSpawns.add("cycleSpawns", serializeCountMap(cycleSpawns, CYCLE_COMMENT));

        JsonObject biomes = new JsonObject();
        biomes.addProperty(COMMENT_KEY, BIOME_COMMENT);
        for (Map.Entry<String, List<BiomeMobSpawn>> entry : biomeSpawns.entrySet()) {
            JsonArray arr = new JsonArray();
            entry.getValue().forEach(s -> arr.add(s.serialize()));
            biomes.add(entry.getKey(), arr);
        }

        JsonObject root = new JsonObject();
        root.add("structureSpawns", structureSpawns);
        root.add("biomeSpawns", biomes);

        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        return gson.toJson(root);
    }

    private static JsonObject serializeCountMap(Map<String, Map<String, Integer>> map, String comment) {
        JsonObject obj = new JsonObject();
        obj.addProperty(COMMENT_KEY, comment);
        for (Map.Entry<String, Map<String, Integer>> structure : map.entrySet()) {
            JsonObject mobs = new JsonObject();
            structure.getValue().forEach(mobs::addProperty);
            obj.add(structure.getKey(), mobs);
        }
        return obj;
    }

    @Override
    public void deserialize(String jsonString) throws RuntimeException {
        if (jsonString == null || jsonString.isBlank()) return;

        try {
            JsonElement parsed = JsonParser.parseString(jsonString);
            if (!parsed.isJsonObject()) {
                throw new JsonParseException("Expected a JSON object at the root of the config");
            }
            JsonObject root = parsed.getAsJsonObject();

            if (root.has("structureSpawns") && root.get("structureSpawns").isJsonObject()) {
                JsonObject structureSpawns = root.getAsJsonObject("structureSpawns");
                parseCountMap(structureSpawns.get("maintainedSpawns"), maintainedSpawns);
                parseCountMap(structureSpawns.get("cycleSpawns"), cycleSpawns);
            }

            if (root.has("biomeSpawns") && root.get("biomeSpawns").isJsonObject()) {
                parseBiomeSpawns(root.getAsJsonObject("biomeSpawns"));
            }
        } catch (Exception e) {
            throw new RuntimeException("Invalid JSON format for MobSpawnJsonConfig", e);
        }
    }

    private static void parseCountMap(JsonElement element, Map<String, Map<String, Integer>> target) {
        if (element == null || !element.isJsonObject()) return;
        for (Map.Entry<String, JsonElement> structure : element.getAsJsonObject().entrySet()) {
            if (structure.getKey().equals(COMMENT_KEY) || !structure.getValue().isJsonObject()) continue;
            Map<String, Integer> mobs = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> mob : structure.getValue().getAsJsonObject().entrySet()) {
                if (mob.getKey().equals(COMMENT_KEY) || !mob.getValue().isJsonPrimitive()) continue;
                mobs.put(mob.getKey(), mob.getValue().getAsInt());
            }
            target.put(structure.getKey(), mobs);
        }
    }

    private void parseBiomeSpawns(JsonObject obj) {
        for (Map.Entry<String, JsonElement> biome : obj.entrySet()) {
            if (biome.getKey().equals(COMMENT_KEY) || !biome.getValue().isJsonArray()) continue;
            List<BiomeMobSpawn> spawns = new ArrayList<>();
            for (JsonElement elem : biome.getValue().getAsJsonArray()) {
                if (elem.isJsonObject()) spawns.add(BiomeMobSpawn.deserialize(elem.getAsJsonObject()));
            }
            biomeSpawns.put(biome.getKey(), spawns);
        }
    }


    //** DEFAULTS **//

    public static MobSpawnJsonConfig buildDefaultConfig() {
        MobSpawnJsonConfig config = new MobSpawnJsonConfig();

        config.putMaintainedSpawn("minecraft:monster_room", "minecraft:zombie", 2);
        config.putMaintainedSpawn("minecraft:monster_room", "minecraft:skeleton", 1);

        config.putCycleSpawn("minecraft:mansion", "minecraft:evoker", 2);

        config.addBiomeSpawn("minecraft:plains", new BiomeMobSpawn("minecraft:zombie", 1, 2, 10, false, 1f, BiomeMobSpawn.SPAWNS_ANYWHERE, -1));
        config.addBiomeSpawn("minecraft:plains", new BiomeMobSpawn("minecraft:skeleton", 2));

        return config;
    }
}
