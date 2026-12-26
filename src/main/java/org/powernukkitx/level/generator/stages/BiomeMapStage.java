package org.powernukkitx.level.generator.stages;

import org.powernukkitx.level.Level;
import org.powernukkitx.level.format.ChunkSection;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.generator.ChunkGenerateContext;
import org.powernukkitx.level.generator.GenerateStage;
import org.powernukkitx.level.generator.biome.BiomePicker;
import org.powernukkitx.level.generator.biome.OverworldBiomePicker;
import org.powernukkitx.level.generator.biome.result.BiomeResult;
import org.powernukkitx.level.generator.biome.result.OverworldBiomeResult;
import org.powernukkitx.level.generator.densityfunction.DensityCommon;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

import static org.powernukkitx.level.generator.stages.normal.NormalTerrainStage.SEA_LEVEL;

public class BiomeMapStage extends GenerateStage {

    public static final String NAME = "biome";

    @Override
    public void apply(ChunkGenerateContext context) {
        IChunk chunk = context.getChunk();
        int chunkX = chunk.getX();
        int chunkZ = chunk.getZ();
        Level level = chunk.getLevel();
        BiomePicker biomePicker = level.getBiomePicker();
        final int minHeight = level.getMinHeight();
        final int maxHeight = level.getMaxHeight();
        BiomeResult[] biomes = new BiomeResult[16*16];
        if (biomePicker instanceof OverworldBiomePicker overworldBiomePicker) {
            DensityCommon.ChunkCache chunkCache = DensityCommon.chunkCache(chunk);
            chunkCache.clear();
            DensityCommon.CellFunctionContext functionContext = new DensityCommon.CellFunctionContext(chunkCache);
            try {
                for(int _x = 0; _x < 16; _x++) {
                    int x = chunkX * 16 + _x;
                    for(int _z = 0; _z < 16; _z++) {
                        int z = chunkZ * 16 + _z;
                        biomes[_x * 16 + _z] = overworldBiomePicker.pickRaw(x, SEA_LEVEL, z, functionContext.set(x, SEA_LEVEL, z));
                    }
                }
            } finally {
                DensityCommon.releaseChunkCache(chunk);
            }
        } else {
            for(int _x = 0; _x < 16; _x++) {
                int x = chunkX * 16 + _x;
                for(int _z = 0; _z < 16; _z++) {
                    int z = chunkZ * 16 + _z;
                    biomes[_x * 16 + _z] = biomePicker.pick(x, SEA_LEVEL, z);
                }
            }
        }
        chunk.batchProcess(unsafeChunk -> {
            var assignedBiomeIds = new IntOpenHashSet();
            var featureBiomeIds = new IntOpenHashSet();
            int[] heights = new int[256];

            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    heights[x * 16 + z] = unsafeChunk.getHeightMap(x, z);
                }
            }

            int maxSectionY = maxHeight >> 4;
            int minSectionY = minHeight >> 4;
            for (int sectionY = maxSectionY; sectionY >= minSectionY; sectionY--) {
                ChunkSection section = unsafeChunk.getOrCreateSection(sectionY);
                int baseY = sectionY << 4;
                int yStart = Math.max(minHeight, baseY);
                int yEnd = Math.min(maxHeight, baseY + 15);
                int midY = (yStart + yEnd) >> 1;

                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        int index = x * 16 + z;
                        int height = heights[index];
                        BiomeResult result = biomes[index];
                        int biomeId;
                        if (result instanceof OverworldBiomeResult overworldResult) {
                            biomeId = overworldResult.correct(midY - height).getBiomeId();
                            overworldResult.reset();
                        } else {
                            biomeId = result.getBiomeId();
                        }

                        assignedBiomeIds.add(biomeId);
                        if (yStart <= height - 1 && yEnd >= minHeight + 1) {
                            featureBiomeIds.add(biomeId);
                        }
                        for (int y = yStart; y <= yEnd; y++) {
                            section.setBiomeId(x, y & 0x0f, z, biomeId);
                        }
                    }
                }
            }

            for (int biomeId : assignedBiomeIds) {
                unsafeChunk.getBiomeState().updateBiome(biomeId);
            }

            NormalChunkFeatureStage.cacheGeneratedBiomes(chunk, featureBiomeIds);
        });
    }

    @Override
    public String name() {
        return NAME;
    }
}
