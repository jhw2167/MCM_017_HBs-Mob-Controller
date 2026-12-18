package com.holybuckets.mobcontrol.config.model;

import com.google.gson.JsonObject;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;

import javax.annotation.Nullable;

public class BiomeMobSpawn {

    private final String mobId;
    private final int groupSize;
    private final int weight;
    private final boolean canSpawnInDay;
    private final float weatherSpawnModifier;

    private EntityType<?> entityType;

    public BiomeMobSpawn(String mobId, int groupSize, int weight, boolean canSpawnInDay, float weatherSpawnModifier) {
        this.mobId = (mobId == null) ? "" : mobId.trim();
        this.groupSize = Math.max(1, groupSize);
        this.weight = Math.max(0, weight);
        this.canSpawnInDay = canSpawnInDay;
        this.weatherSpawnModifier = Math.max(0f, weatherSpawnModifier);
        this.entityType = null;
    }

    public BiomeMobSpawn(String mobId, int weight) {
        this(mobId, 1, weight, true, 1f);
    }

    public String getMobId() {
        return mobId;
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
        if (groupSize <= 1) return 1;
        long size = Math.round(groupSize + random.nextGaussian());
        return (int) Math.max(1, size);
    }


    //** SERIALIZERS **//

    public JsonObject serialize() {
        JsonObject obj = new JsonObject();
        obj.addProperty("mob", mobId);
        obj.addProperty("groupSize", groupSize);
        obj.addProperty("weight", weight);
        obj.addProperty("canSpawnInDay", canSpawnInDay);
        obj.addProperty("weatherSpawnModifier", weatherSpawnModifier);
        return obj;
    }

    public static BiomeMobSpawn deserialize(JsonObject obj) {
        String mob = obj.has("mob") ? obj.get("mob").getAsString() : "";
        int groupSize = obj.has("groupSize") ? obj.get("groupSize").getAsInt() : 1;
        int weight = obj.has("weight") ? obj.get("weight").getAsInt() : 1;
        boolean canSpawnInDay = !obj.has("canSpawnInDay") || obj.get("canSpawnInDay").getAsBoolean();
        float weatherMod = obj.has("weatherSpawnModifier") ? obj.get("weatherSpawnModifier").getAsFloat() : 1f;
        return new BiomeMobSpawn(mob, groupSize, weight, canSpawnInDay, weatherMod);
    }
}
