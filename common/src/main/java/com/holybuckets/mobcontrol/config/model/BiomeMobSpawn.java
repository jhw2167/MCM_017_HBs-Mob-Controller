package com.holybuckets.mobcontrol.config.model;

import com.google.gson.JsonObject;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;

import javax.annotation.Nullable;

public class BiomeMobSpawn {

    public static final int SPAWNS_ABOVE_GROUND = 0;
    public static final int SPAWNS_ANYWHERE = 1;
    public static final int SPAWNS_UNDERGROUND = 2;

    private final String mobId;
    private final int minGroupSize;
    private final int groupSize;
    private final int weight;
    private final boolean canSpawnInDay;
    private final float weatherSpawnModifier;
    private final int doesSpawnUnderground;
    private final int mobLimit;

    private EntityType<?> entityType;

    public BiomeMobSpawn(String mobId, int minGroupSize, int groupSize, int weight, boolean canSpawnInDay,
                         float weatherSpawnModifier, int doesSpawnUnderground, int mobLimit) {
        this.mobId = (mobId == null) ? "" : mobId.trim();
        this.minGroupSize = Math.max(1, minGroupSize);
        this.groupSize = Math.max(this.minGroupSize, groupSize);
        this.weight = Math.max(0, weight);
        this.canSpawnInDay = canSpawnInDay;
        this.weatherSpawnModifier = Math.max(0f, weatherSpawnModifier);
        this.doesSpawnUnderground = Math.max(SPAWNS_ABOVE_GROUND, Math.min(SPAWNS_UNDERGROUND, doesSpawnUnderground));
        this.mobLimit = (mobLimit < 0) ? -1 : mobLimit;
        this.entityType = null;
    }

    public BiomeMobSpawn(String mobId, int weight) {
        this(mobId, 1, 1, weight, true, 1f, SPAWNS_ANYWHERE, -1);
    }

    public String getMobId() {
        return mobId;
    }

    public int getMinGroupSize() {
        return minGroupSize;
    }

    public int getGroupSize() {
        return groupSize;
    }

    public int getWeight() {
        return weight;
    }

    public boolean canSpawnInDay() {
        return canSpawnInDay;
    }

    public float getWeatherSpawnModifier() {
        return weatherSpawnModifier;
    }

    public int getDoesSpawnUnderground() {
        return doesSpawnUnderground;
    }

    public int getMobLimit() {
        return mobLimit;
    }

    public boolean hasMobLimit() {
        return mobLimit >= 0;
    }

    public boolean canSpawnAt(boolean isUnderground) {
        if (isUnderground) return doesSpawnUnderground != SPAWNS_ABOVE_GROUND;
        return doesSpawnUnderground != SPAWNS_UNDERGROUND;
    }

    public int getWeight(boolean isRaining) {
        if (!isRaining) return weight;
        return Math.round(weight * weatherSpawnModifier);
    }

    @Nullable
    public EntityType<?> getEntityType() {
        return entityType;
    }

    public void setEntityType(EntityType<?> entityType) {
        this.entityType = entityType;
    }

    public int rollGroupSize(RandomSource random) {
        if (groupSize <= minGroupSize) return minGroupSize;
        long size = Math.round(groupSize + random.nextGaussian());
        return (int) Math.max(minGroupSize, size);
    }


    //** SERIALIZERS **//

    public JsonObject serialize() {
        JsonObject obj = new JsonObject();
        obj.addProperty("mob", mobId);
        obj.addProperty("minGroupSize", minGroupSize);
        obj.addProperty("groupSize", groupSize);
        obj.addProperty("weight", weight);
        obj.addProperty("canSpawnInDay", canSpawnInDay);
        obj.addProperty("weatherSpawnModifier", weatherSpawnModifier);
        obj.addProperty("doesSpawnUnderground", doesSpawnUnderground);
        obj.addProperty("mobLimit", mobLimit);
        return obj;
    }

    public static BiomeMobSpawn deserialize(JsonObject obj) {
        String mob = obj.has("mob") ? obj.get("mob").getAsString() : "";
        int minGroupSize = obj.has("minGroupSize") ? obj.get("minGroupSize").getAsInt() : 1;
        int groupSize = obj.has("groupSize") ? obj.get("groupSize").getAsInt() : minGroupSize;
        int weight = obj.has("weight") ? obj.get("weight").getAsInt() : 1;
        boolean canSpawnInDay = !obj.has("canSpawnInDay") || obj.get("canSpawnInDay").getAsBoolean();
        float weatherMod = obj.has("weatherSpawnModifier") ? obj.get("weatherSpawnModifier").getAsFloat() : 1f;
        int underground = obj.has("doesSpawnUnderground") ? obj.get("doesSpawnUnderground").getAsInt() : SPAWNS_ANYWHERE;
        int mobLimit = (obj.has("mobLimit") && !obj.get("mobLimit").isJsonNull()) ? obj.get("mobLimit").getAsInt() : -1;
        return new BiomeMobSpawn(mob, minGroupSize, groupSize, weight, canSpawnInDay, weatherMod, underground, mobLimit);
    }
}
