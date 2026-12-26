package org.powernukkitx.level.generator.populator.normal;

import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.block.BlockLeaves;
import org.powernukkitx.block.BlockLiquid;
import org.powernukkitx.block.BlockSnowLayer;
import org.powernukkitx.block.BlockState;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityID;
import org.powernukkitx.entity.passive.EntityAnimal;
import org.powernukkitx.entity.passive.EntityBat;
import org.powernukkitx.entity.passive.EntityBee;
import org.powernukkitx.entity.EntitySwimmable;
import org.powernukkitx.level.GameRule;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.generator.ChunkGenerateContext;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.registry.Registries;
import org.powernukkitx.tags.BiomeTags;
import org.powernukkitx.utils.random.RandomSourceProvider;
import org.powernukkitx.utils.random.Xoroshiro128;

import java.util.ArrayList;
import java.util.List;

import static org.powernukkitx.level.generator.stages.normal.NormalTerrainStage.SEA_LEVEL;

/**
 * Spawns initial vanilla/BDS-parity passive animal herds during Overworld chunk generation.
 *
 * <p>In official Bedrock/Java generation, ~10% of Overworld chunks generate a biome-appropriate
 * passive herd (cows, sheep, pigs, chickens, horses, wolves, foxes, rabbits, goats, llamas,
 * armadillos, frogs, pandas, parrots, ocelots, polar bears, turtles, mooshrooms) so players
 * immediately encounter wildlife when exploring instead of relying solely on slow ambient
 * respawning.</p>
 */
public final class OverworldAnimalHerdSpawner {

    private static final long HERD_SEED_SALT = 0x517CC1B727220A95L;
    private static final float CHUNK_CREATURE_PROBABILITY = 0.10f;
    private static final int MAX_HERDS_PER_CHUNK = 2;

    private OverworldAnimalHerdSpawner() {
    }

    public record HerdEntry(String entityId, int minCount, int maxCount, int weight, SurfaceKind surfaceKind, int heightClearance) {
    }

    public enum SurfaceKind {
        GRASS,
        TAIGA_GROUND,
        SAND,
        SNOW_OR_GRASS,
        MOUNTAIN_GOAT,
        BADLANDS,
        SWAMP,
        MYCELIUM,
        BEACH_TURTLE
    }

    public static void populateChunk(ChunkGenerateContext context) {
        IChunk chunk = context.getChunk();
        if (chunk == null) {
            return;
        }
        Level level = chunk.getLevel();
        if (level == null || level.getDimension() != Level.DIMENSION_OVERWORLD) {
            return;
        }
        if (!level.getGameplaySettings().enableEntitySpawning()
                || !level.getGameRules().getBoolean(GameRule.DO_MOB_SPAWNING)) {
            return;
        }

        // Skip chunks that already received structure/village land animals to avoid overcrowding pens.
        int existingLandAnimals = 0;
        for (Entity entity : chunk.getEntities().values()) {
            if (entity instanceof EntityAnimal
                    && !(entity instanceof EntitySwimmable)
                    && !(entity instanceof EntityBat)
                    && !(entity instanceof EntityBee)) {
                existingLandAnimals++;
                if (existingLandAnimals >= 2) {
                    return;
                }
            }
        }

        int chunkX = chunk.getX();
        int chunkZ = chunk.getZ();
        long seed = level.getSeed() ^ HERD_SEED_SALT
                ^ (chunkX * 341873128712L)
                ^ (chunkZ * 132897987541L);
        RandomSourceProvider random = new Xoroshiro128(seed);

        int herdsSpawned = 0;
        while (herdsSpawned < MAX_HERDS_PER_CHUNK && random.nextFloat() < CHUNK_CREATURE_PROBABILITY) {
            herdsSpawned++;
            int anchorLocalX = 2 + random.nextExclusiveInt(12);
            int anchorLocalZ = 2 + random.nextExclusiveInt(12);
            int topY = Math.max(level.getMinHeight() + 2, chunk.getHeightMap(anchorLocalX, anchorLocalZ));
            int biomeId = chunk.getBiomeId(anchorLocalX, Math.min(topY, level.getMaxHeight() - 1), anchorLocalZ);

            List<HerdEntry> entries = getBiomeHerdTable(biomeId);
            if (entries.isEmpty()) {
                continue;
            }

            HerdEntry selected = pickWeighted(entries, random);
            if (selected == null) {
                continue;
            }

            int count = selected.minCount() + random.nextExclusiveInt(selected.maxCount() - selected.minCount() + 1);
            int spawned = 0;
            for (int attempt = 0; attempt < count * 3 && spawned < count; attempt++) {
                int lx = clampLocal(anchorLocalX + random.nextExclusiveInt(5) - 2);
                int lz = clampLocal(anchorLocalZ + random.nextExclusiveInt(5) - 2);
                int spawnY = findValidSurfaceY(chunk, lx, lz, selected.surfaceKind(), selected.heightClearance());
                if (spawnY == Integer.MIN_VALUE) {
                    continue;
                }

                double wx = (chunkX << 4) + lx + 0.5;
                double wz = (chunkZ << 4) + lz + 0.5;
                CompoundTag nbt = Entity.getDefaultNBT(new Vector3(wx, spawnY, wz));
                nbt.putBoolean("Persistent", true);
                nbt.putString("SpawnReason", "CHUNK_GEN");

                Entity entity = Entity.createEntity(selected.entityId(), chunk, nbt);
                if (entity == null) {
                    continue;
                }
                if (spawned > 0 && random.nextExclusiveInt(10) == 0 && supportsBaby(selected.entityId())) {
                    entity.setBaby(true);
                }
                entity.setPersistent(true);
                entity.spawnToAll();
                spawned++;
            }
        }
    }

    public static List<HerdEntry> getBiomeHerdTable(int biomeId) {
        List<String> tags = Registries.BIOME.getTags(biomeId);
        if (tags.isEmpty()) {
            return List.of();
        }
        String biomeName = Registries.BIOME.getBiomeName(biomeId);
        if (biomeName == null) {
            biomeName = "";
        }

        // Oceans, rivers, underground caves, and deep dark never spawn surface land herds.
        if (tags.contains(BiomeTags.OCEAN)
                || tags.contains(BiomeTags.RIVER)
                || tags.contains(BiomeTags.CAVES)
                || tags.contains(BiomeTags.DEEP_DOWN)
                || tags.contains(BiomeTags.NETHER)
                || tags.contains(BiomeTags.THE_END)
                || tags.contains(BiomeTags.PALE_GARDEN)) {
            return List.of();
        }

        List<HerdEntry> list = new ArrayList<>();

        if (tags.contains(BiomeTags.MOOSHROOM_ISLAND)) {
            list.add(new HerdEntry(EntityID.MOOSHROOM, 4, 8, 10, SurfaceKind.MYCELIUM, 2));
            return list;
        }

        if (tags.contains(BiomeTags.BEACH)) {
            if (!tags.contains(BiomeTags.FROZEN) && !tags.contains(BiomeTags.COLD)) {
                list.add(new HerdEntry(EntityID.TURTLE, 2, 5, 6, SurfaceKind.BEACH_TURTLE, 2));
            }
            return list;
        }

        if (tags.contains(BiomeTags.DESERT)) {
            list.add(new HerdEntry(EntityID.RABBIT, 2, 3, 10, SurfaceKind.SAND, 2));
            return list;
        }

        if (tags.contains(BiomeTags.SNOWY_SLOPES)
                || tags.contains(BiomeTags.JAGGED_PEAKS)
                || tags.contains(BiomeTags.FROZEN_PEAKS)) {
            list.add(new HerdEntry(EntityID.GOAT, 1, 3, 8, SurfaceKind.MOUNTAIN_GOAT, 2));
            if (tags.contains(BiomeTags.SNOWY_SLOPES)) {
                list.add(new HerdEntry(EntityID.RABBIT, 2, 3, 4, SurfaceKind.SNOW_OR_GRASS, 2));
            }
            return list;
        }

        if (tags.contains(BiomeTags.GROVE)) {
            list.add(new HerdEntry(EntityID.WOLF, 2, 4, 6, SurfaceKind.SNOW_OR_GRASS, 2));
            list.add(new HerdEntry(EntityID.FOX, 2, 4, 6, SurfaceKind.SNOW_OR_GRASS, 2));
            list.add(new HerdEntry(EntityID.RABBIT, 2, 3, 6, SurfaceKind.SNOW_OR_GRASS, 2));
            return list;
        }

        if (tags.contains(BiomeTags.ICE_PLAINS) || (tags.contains(BiomeTags.FROZEN) && !tags.contains(BiomeTags.TAIGA))) {
            list.add(new HerdEntry(EntityID.RABBIT, 2, 3, 10, SurfaceKind.SNOW_OR_GRASS, 2));
            list.add(new HerdEntry(EntityID.POLAR_BEAR, 1, 2, 2, SurfaceKind.SNOW_OR_GRASS, 2));
            return list;
        }

        if (tags.contains(BiomeTags.MESA)) {
            list.add(new HerdEntry(EntityID.ARMADILLO, 1, 2, 8, SurfaceKind.BADLANDS, 2));
            if (tags.contains(BiomeTags.PLATEAU)) {
                list.add(new HerdEntry(EntityID.WOLF, 2, 4, 4, SurfaceKind.BADLANDS, 2));
            }
            return list;
        }

        if (tags.contains(BiomeTags.MEADOW)) {
            list.add(new HerdEntry(EntityID.SHEEP, 2, 4, 8, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.RABBIT, 2, 4, 6, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.DONKEY, 1, 2, 2, SurfaceKind.GRASS, 3));
            return list;
        }

        if (tags.contains(BiomeTags.CHERRY_GROVE)) {
            list.add(new HerdEntry(EntityID.PIG, 2, 4, 8, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.SHEEP, 2, 4, 8, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.RABBIT, 2, 4, 4, SurfaceKind.GRASS, 2));
            return list;
        }

        if (tags.contains(BiomeTags.MANGROVE_SWAMP)) {
            list.add(new HerdEntry(EntityID.FROG, 2, 5, 10, SurfaceKind.SWAMP, 2));
            return list;
        }

        if (tags.contains(BiomeTags.SWAMP)) {
            list.add(new HerdEntry(EntityID.FROG, 2, 5, 10, SurfaceKind.SWAMP, 2));
            list.add(new HerdEntry(EntityID.SHEEP, 2, 4, 8, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.PIG, 2, 4, 8, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.CHICKEN, 2, 4, 8, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.COW, 2, 4, 6, SurfaceKind.GRASS, 2));
            return list;
        }

        if (tags.contains(BiomeTags.JUNGLE)) {
            list.add(new HerdEntry(EntityID.CHICKEN, 2, 4, 10, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.PIG, 2, 4, 10, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.SHEEP, 2, 4, 10, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.COW, 2, 4, 8, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.PARROT, 1, 2, 8, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.OCELOT, 1, 2, 4, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.PANDA, 1, 2, tags.contains(BiomeTags.BAMBOO) ? 8 : 2, SurfaceKind.GRASS, 2));
            return list;
        }

        if (tags.contains(BiomeTags.SAVANNA)) {
            list.add(new HerdEntry(EntityID.SHEEP, 2, 4, 12, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.PIG, 2, 4, 10, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.CHICKEN, 2, 4, 10, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.COW, 2, 4, 8, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.HORSE, 2, 6, 4, SurfaceKind.GRASS, 3));
            list.add(new HerdEntry(EntityID.LLAMA, 4, 4, 8, SurfaceKind.GRASS, 3));
            list.add(new HerdEntry(EntityID.ARMADILLO, 2, 3, 10, SurfaceKind.GRASS, 2));
            return list;
        }

        if (tags.contains(BiomeTags.TAIGA)) {
            list.add(new HerdEntry(EntityID.SHEEP, 2, 4, 12, SurfaceKind.TAIGA_GROUND, 2));
            list.add(new HerdEntry(EntityID.PIG, 2, 4, 10, SurfaceKind.TAIGA_GROUND, 2));
            list.add(new HerdEntry(EntityID.CHICKEN, 2, 4, 10, SurfaceKind.TAIGA_GROUND, 2));
            list.add(new HerdEntry(EntityID.COW, 2, 4, 8, SurfaceKind.TAIGA_GROUND, 2));
            list.add(new HerdEntry(EntityID.WOLF, 2, 4, 8, SurfaceKind.TAIGA_GROUND, 2));
            list.add(new HerdEntry(EntityID.FOX, 2, 4, 8, SurfaceKind.TAIGA_GROUND, 2));
            if (!tags.contains(BiomeTags.MEGA)) {
                list.add(new HerdEntry(EntityID.RABBIT, 2, 3, 4, SurfaceKind.TAIGA_GROUND, 2));
            }
            return list;
        }

        if (tags.contains(BiomeTags.PLAINS)) {
            list.add(new HerdEntry(EntityID.SHEEP, 2, 4, 12, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.PIG, 2, 4, 10, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.CHICKEN, 2, 4, 10, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.COW, 2, 4, 8, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.HORSE, 2, 6, 5, SurfaceKind.GRASS, 3));
            list.add(new HerdEntry(EntityID.DONKEY, 1, 3, 1, SurfaceKind.GRASS, 3));
            return list;
        }

        if (tags.contains(BiomeTags.EXTREME_HILLS)) {
            list.add(new HerdEntry(EntityID.SHEEP, 2, 4, 12, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.PIG, 2, 4, 10, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.CHICKEN, 2, 4, 10, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.COW, 2, 4, 8, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.LLAMA, 4, 6, 5, SurfaceKind.GRASS, 3));
            return list;
        }

        if (tags.contains(BiomeTags.ANIMAL)) {
            list.add(new HerdEntry(EntityID.SHEEP, 2, 4, 12, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.PIG, 2, 4, 10, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.CHICKEN, 2, 4, 10, SurfaceKind.GRASS, 2));
            list.add(new HerdEntry(EntityID.COW, 2, 4, 8, SurfaceKind.GRASS, 2));
            if (tags.contains(BiomeTags.FLOWER_FOREST)) {
                list.add(new HerdEntry(EntityID.RABBIT, 2, 3, 4, SurfaceKind.GRASS, 2));
            } else if ("forest".equals(biomeName) || "forest_hills".equals(biomeName)) {
                list.add(new HerdEntry(EntityID.WOLF, 2, 4, 5, SurfaceKind.GRASS, 2));
            }
            return list;
        }

        return list;
    }

    private static HerdEntry pickWeighted(List<HerdEntry> entries, RandomSourceProvider random) {
        int totalWeight = 0;
        for (HerdEntry entry : entries) {
            totalWeight += Math.max(1, entry.weight());
        }
        if (totalWeight <= 0) {
            return null;
        }
        int pick = random.nextExclusiveInt(totalWeight);
        for (HerdEntry entry : entries) {
            pick -= Math.max(1, entry.weight());
            if (pick < 0) {
                return entry;
            }
        }
        return entries.get(entries.size() - 1);
    }

    private static int findValidSurfaceY(IChunk chunk, int lx, int lz, SurfaceKind surfaceKind, int clearance) {
        int minY = Math.max(chunk.getDimensionData().getMinHeight() + 1, SEA_LEVEL - 2);
        int maxY = chunk.getDimensionData().getMaxHeight() - clearance - 1;
        int startY = Math.min(chunk.getHeightMap(lx, lz) + 1, maxY);

        for (int y = startY; y >= minY; y--) {
            BlockState groundState = chunk.getBlockState(lx, y, lz);
            Block ground = groundState.toBlock();
            if (ground.isAir() || ground instanceof BlockLeaves || ground instanceof BlockSnowLayer || ground.canBeReplaced()) {
                continue;
            }
            if (ground instanceof BlockLiquid) {
                return Integer.MIN_VALUE;
            }
            if (!isValidSurfaceBlock(groundState.getIdentifier(), y, surfaceKind)) {
                return Integer.MIN_VALUE;
            }

            int spawnY = y + 1;
            if (spawnY + clearance >= chunk.getDimensionData().getMaxHeight()) {
                return Integer.MIN_VALUE;
            }
            for (int dy = 0; dy < clearance; dy++) {
                Block above = chunk.getBlockState(lx, spawnY + dy, lz).toBlock();
                if (above.isSolid() || above instanceof BlockLiquid) {
                    return Integer.MIN_VALUE;
                }
            }
            return spawnY;
        }
        return Integer.MIN_VALUE;
    }

    private static boolean isValidSurfaceBlock(String blockId, int y, SurfaceKind kind) {
        return switch (kind) {
            case GRASS -> BlockID.GRASS_BLOCK.equals(blockId);
            case TAIGA_GROUND -> BlockID.GRASS_BLOCK.equals(blockId)
                    || BlockID.PODZOL.equals(blockId)
                    || BlockID.COARSE_DIRT.equals(blockId)
                    || BlockID.DIRT.equals(blockId)
                    || BlockID.SNOW.equals(blockId);
            case SAND -> BlockID.SAND.equals(blockId);
            case SNOW_OR_GRASS -> BlockID.GRASS_BLOCK.equals(blockId)
                    || BlockID.SNOW.equals(blockId)
                    || BlockID.DIRT.equals(blockId);
            case MOUNTAIN_GOAT -> BlockID.STONE.equals(blockId)
                    || BlockID.SNOW.equals(blockId)
                    || BlockID.POWDER_SNOW.equals(blockId)
                    || BlockID.PACKED_ICE.equals(blockId)
                    || BlockID.GRAVEL.equals(blockId)
                    || BlockID.GRASS_BLOCK.equals(blockId);
            case BADLANDS -> BlockID.RED_SAND.equals(blockId)
                    || BlockID.GRASS_BLOCK.equals(blockId)
                    || BlockID.COARSE_DIRT.equals(blockId)
                    || BlockID.HARDENED_CLAY.equals(blockId)
                    || blockId.endsWith("_terracotta");
            case SWAMP -> BlockID.GRASS_BLOCK.equals(blockId)
                    || BlockID.MUD.equals(blockId)
                    || BlockID.MUDDY_MANGROVE_ROOTS.equals(blockId);
            case MYCELIUM -> BlockID.MYCELIUM.equals(blockId);
            case BEACH_TURTLE -> BlockID.SAND.equals(blockId) && y >= SEA_LEVEL - 1 && y <= SEA_LEVEL + 4;
        };
    }

    private static boolean supportsBaby(String entityId) {
        return !EntityID.PARROT.equals(entityId) && !EntityID.FROG.equals(entityId);
    }

    private static int clampLocal(int coord) {
        return Math.max(0, Math.min(15, coord));
    }
}
