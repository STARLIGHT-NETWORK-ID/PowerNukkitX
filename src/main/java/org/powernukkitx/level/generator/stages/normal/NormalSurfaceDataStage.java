package org.powernukkitx.level.generator.stages.normal;

import org.powernukkitx.block.*;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.format.UnsafeChunk;
import org.powernukkitx.level.generator.ChunkGenerateContext;
import org.powernukkitx.level.generator.GenerateStage;
import org.powernukkitx.level.generator.holder.NormalObjectHolder;
import org.powernukkitx.level.generator.noise.minecraft.noise.NormalNoise;
import org.powernukkitx.registry.Registries;
import it.unimi.dsi.fastutil.Pair;
import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.protocol.bedrock.data.biome.BiomeDefinitionChunkGenData;
import org.cloudburstmc.protocol.bedrock.data.biome.BiomeDefinitionData;
import org.cloudburstmc.protocol.bedrock.data.biome.BiomeSurfaceBuilderData;
import org.cloudburstmc.protocol.bedrock.data.biome.BiomeSurfaceMaterialAdjustmentData;
import org.cloudburstmc.protocol.bedrock.data.biome.BiomeSurfaceMaterialData;

import static org.powernukkitx.level.biome.BiomeID.*;
import static org.powernukkitx.level.generator.stages.normal.NormalTerrainStage.SEA_LEVEL;

@Slf4j
public class NormalSurfaceDataStage extends GenerateStage {

    public static final String NAME = "normal_surface";

    private static final long STONE_HASH = BlockStone.PROPERTIES.getDefaultState().blockStateHash();
    private static final long WATER_HASH = BlockWater.PROPERTIES.getDefaultState().blockStateHash();
    private static final long FLOWING_WATER_HASH = BlockFlowingWater.PROPERTIES.getDefaultState().blockStateHash();

    private static final BlockState STONE = BlockStone.PROPERTIES.getDefaultState();
    private static final BlockState DIRT = BlockDirt.PROPERTIES.getDefaultState();
    private static final BlockState COARSE_DIRT = BlockCoarseDirt.PROPERTIES.getDefaultState();
    private static final BlockState PODZOL = BlockPodzol.PROPERTIES.getDefaultState();
    private static final BlockState GRASS = BlockGrassBlock.PROPERTIES.getDefaultState();
    private static final BlockState SAND = BlockSand.PROPERTIES.getDefaultState();
    private static final BlockState SANDSTONE = BlockSandstone.PROPERTIES.getDefaultState();
    private static final BlockState GRAVEL = BlockGravel.PROPERTIES.getDefaultState();
    private static final BlockState CALCITE = BlockCalcite.PROPERTIES.getDefaultState();
    private static final BlockState SNOW_BLOCK = BlockSnow.PROPERTIES.getDefaultState();
    private static final BlockState POWDER_SNOW = BlockPowderSnow.PROPERTIES.getDefaultState();
    private static final BlockState PACKED_ICE = BlockPackedIce.PROPERTIES.getDefaultState();
    private static final BlockState ICE = BlockIce.PROPERTIES.getDefaultState();

    @Override
    public void apply(ChunkGenerateContext context) {
        IChunk chunk = context.getChunk();
        NormalObjectHolder holder = (NormalObjectHolder) chunk.getLevel().getGeneratorObjectHolder();
        NormalNoise surfaceNoise = holder.getSurfaceHolder().getNoise();
        NormalObjectHolder.SurfaceOverwriteHolder overwrite = holder.getSurfaceOverwriteHolder();
        NormalNoise calciteNoise = overwrite.getCalciteNoise();
        NormalNoise gravelNoise = overwrite.getGravelNoise();
        NormalNoise packedIceNoise = overwrite.getPackedIceNoise();
        NormalNoise iceNoise = overwrite.getIceNoise();
        NormalNoise powderSnowNoise = overwrite.getPowderSnowNoise();

        final int minY = chunk.getLevel().getMinHeight();
        final int scanFloorY = Math.max(minY + 1, 0);
        final int chunkBaseX = chunk.getX() << 4;
        final int chunkBaseZ = chunk.getZ() << 4;

        chunk.batchProcess(unsafeChunk -> {
            for (int x = 0; x < 16; x++) {
                final int worldX = chunkBaseX + x;
                for (int z = 0; z < 16; z++) {
                    final int worldZ = chunkBaseZ + z;
                    final int topY = unsafeChunk.getHeightMap(x, z) - 1;
                    if (topY < scanFloorY) {
                        continue;
                    }

                    final boolean steep = isSteep(unsafeChunk, x, z);
                    final double surfNoise = surfaceNoise.getValueDouble(worldX, 0.0, worldZ);
                    final int surfaceDepth = Math.max(1, Math.min(5, (int) Math.floor(surfNoise * 2.75 + 3.0 + columnJitter(worldX, worldZ) * 0.25)));

                    int stoneDepthAbove = 0;
                    int waterDepth = 0;
                    boolean passedPrimarySurface = false;

                    int cachedBiomeId = Integer.MIN_VALUE;
                    BlockState topState = null;
                    BlockState midState = null;
                    BlockState seaFloorState = null;
                    int seaFloorDepth = 7;

                    for (int y = topY; y >= scanFloorY; y--) {
                        BlockState current = unsafeChunk.getBlockState(x, y, z);
                        if (current == BlockAir.STATE) {
                            stoneDepthAbove = 0;
                            waterDepth = 0;
                            continue;
                        }
                        long currentHash = current.blockStateHash();
                        if (currentHash == WATER_HASH || currentHash == FLOWING_WATER_HASH) {
                            stoneDepthAbove = 0;
                            waterDepth++;
                            continue;
                        }
                        if (currentHash != STONE_HASH) {
                            if (current.toBlock().isSolid()) {
                                stoneDepthAbove++;
                                passedPrimarySurface = true;
                            } else {
                                stoneDepthAbove = 0;
                            }
                            continue;
                        }

                        stoneDepthAbove++;
                        if (stoneDepthAbove > surfaceDepth + 5) {
                            passedPrimarySurface = true;
                            continue;
                        }

                        int biomeId = unsafeChunk.getBiomeId(x, y, z);
                        if (biomeId != cachedBiomeId) {
                            cachedBiomeId = biomeId;
                            Pair<Short, BiomeDefinitionData> definition = Registries.BIOME.get(biomeId);
                            BiomeDefinitionData biome = definition.second();
                            BiomeDefinitionChunkGenData chunkGenData = biome.getChunkGenData();
                            topState = null;
                            midState = null;
                            seaFloorState = null;
                            seaFloorDepth = 7;
                            if (chunkGenData != null) {
                                BiomeSurfaceBuilderData surfaceBuilderData = chunkGenData.getSurfaceBuilderData();
                                BiomeSurfaceMaterialData surfaceMaterialData = surfaceBuilderData == null ? null : surfaceBuilderData.getSurfaceMaterial();
                                if (surfaceMaterialData != null
                                        && surfaceMaterialData.getTopBlock() != null
                                        && surfaceMaterialData.getMidBlock() != null
                                        && surfaceMaterialData.getSeaFloorBlock() != null) {
                                    int topBlockId = surfaceMaterialData.getTopBlock().getRuntimeId();
                                    int midBlockId = surfaceMaterialData.getMidBlock().getRuntimeId();
                                    int seaFloorBlockId = surfaceMaterialData.getSeaFloorBlock().getRuntimeId();
                                    seaFloorDepth = surfaceMaterialData.getSeaFloorDepth();

                                    BiomeSurfaceMaterialAdjustmentData adjustment = chunkGenData.getSurfaceMaterialAdjustment();
                                    if (adjustment != null) {
                                        float adjNoise = (float) surfNoise;
                                        for (var element : adjustment.getBiomeElements()) {
                                            if (adjNoise < element.getNoiseUpperBound() && adjNoise > element.getNoiseLowerBound()) {
                                                int _top = element.getAdjustedMaterials().getTopBlock().getRuntimeId();
                                                int _mid = element.getAdjustedMaterials().getMidBlock().getRuntimeId();
                                                int _sea = element.getAdjustedMaterials().getSeaFloorBlock().getRuntimeId();
                                                if (_top != -1) topBlockId = _top;
                                                if (_mid != -1) midBlockId = _mid;
                                                if (_sea != -1) seaFloorBlockId = _sea;
                                            }
                                        }
                                    }
                                    topState = Registries.BLOCKSTATE.get(topBlockId);
                                    midState = Registries.BLOCKSTATE.get(midBlockId);
                                    seaFloorState = Registries.BLOCKSTATE.get(seaFloorBlockId);
                                }
                            } else {
                                log.warn("No chunkGenData for biome {}", definition.first());
                            }
                        }

                        if (topState == null) {
                            passedPrimarySurface = true;
                            continue;
                        }

                        BlockState replacement = resolveSurfaceBlock(
                                biomeId, worldX, y, worldZ,
                                stoneDepthAbove, waterDepth, surfaceDepth,
                                steep, passedPrimarySurface, surfNoise,
                                calciteNoise, gravelNoise, packedIceNoise, iceNoise, powderSnowNoise,
                                topState, midState, seaFloorState, seaFloorDepth
                        );
                        if (replacement != null && replacement != STONE) {
                            unsafeChunk.setBlockState(x, y, z, replacement, 0);
                        }
                        if (stoneDepthAbove >= surfaceDepth) {
                            passedPrimarySurface = true;
                        }
                    }
                }
            }
        });
    }

    private static BlockState resolveSurfaceBlock(
            int biomeId,
            int worldX,
            int y,
            int worldZ,
            int stoneDepthAbove,
            int waterDepth,
            int surfaceDepth,
            boolean steep,
            boolean passedPrimarySurface,
            double surfNoise,
            NormalNoise calciteNoise,
            NormalNoise gravelNoise,
            NormalNoise packedIceNoise,
            NormalNoise iceNoise,
            NormalNoise powderSnowNoise,
            BlockState defaultTop,
            BlockState defaultMid,
            BlockState defaultSeaFloor,
            int seaFloorDepth
    ) {
        // Deep underground dry caves stay raw stone/deepslate
        if (waterDepth == 0 && (y < SEA_LEVEL - 4 || (passedPrimarySurface && y < SEA_LEVEL + 4))) {
            return null;
        }

        // Underwater ocean/river/aquifer floor rules
        if (waterDepth > 0) {
            if (stoneDepthAbove == 1) {
                if (waterDepth > seaFloorDepth) {
                    return defaultSeaFloor;
                }
                return defaultMid;
            }
            if (stoneDepthAbove <= Math.min(3, surfaceDepth)) {
                return defaultMid;
            }
            if ((biomeId == DESERT || biomeId == BEACH || biomeId == COLD_BEACH)
                    && stoneDepthAbove <= surfaceDepth + 3
                    && defaultMid == SAND) {
                return SANDSTONE;
            }
            return null;
        }

        // Dry surface above/near sea level — biome-specific vanilla BDS surface rules
        switch (biomeId) {
            case STONY_PEAKS -> {
                if (y >= SEA_LEVEL && stoneDepthAbove <= surfaceDepth) {
                    double c = calciteNoise.getValueDouble(worldX, 0.0, worldZ);
                    if (c >= -0.0125 && c <= 0.0125) {
                        return CALCITE;
                    }
                }
                return STONE;
            }
            case JAGGED_PEAKS -> {
                if (!steep && y >= 110 && stoneDepthAbove <= 2) {
                    return SNOW_BLOCK;
                }
                return STONE;
            }
            case FROZEN_PEAKS -> {
                if (y >= 70 && stoneDepthAbove <= 3) {
                    double pi = packedIceNoise.getValueDouble(worldX, 0.0, worldZ);
                    if (pi >= -0.5 && pi <= 0.2) {
                        return PACKED_ICE;
                    }
                    double ic = iceNoise.getValueDouble(worldX, 0.0, worldZ);
                    if (ic >= -0.0625 && ic <= 0.025) {
                        return ICE;
                    }
                    if (!steep) {
                        return SNOW_BLOCK;
                    }
                }
                return STONE;
            }
            case SNOWY_SLOPES -> {
                if (steep) {
                    return STONE;
                }
                if (y >= SEA_LEVEL && stoneDepthAbove <= surfaceDepth) {
                    double ps = powderSnowNoise.getValueDouble(worldX, 0.0, worldZ);
                    if (stoneDepthAbove <= 2 && ps >= 0.45 && ps <= 0.58) {
                        return POWDER_SNOW;
                    }
                    return SNOW_BLOCK;
                }
                return null;
            }
            case GROVE -> {
                if (steep) {
                    return STONE;
                }
                if (y >= SEA_LEVEL) {
                    if (stoneDepthAbove == 1) {
                        double ps = powderSnowNoise.getValueDouble(worldX, 0.0, worldZ);
                        return (ps >= 0.45 && ps <= 0.58) ? POWDER_SNOW : SNOW_BLOCK;
                    }
                    if (stoneDepthAbove <= surfaceDepth) {
                        return DIRT;
                    }
                }
                return null;
            }
            case STONE_BEACH -> {
                if (stoneDepthAbove <= 3 && y <= SEA_LEVEL + 4) {
                    double g = gravelNoise.getValueDouble(worldX, 0.0, worldZ);
                    if (g >= -0.05 && g <= 0.05) {
                        return GRAVEL;
                    }
                }
                return STONE;
            }
            case EXTREME_HILLS_MUTATED -> {
                if (steep) {
                    return STONE;
                }
                if (stoneDepthAbove <= surfaceDepth) {
                    if (surfNoise > 0.12) {
                        return STONE;
                    }
                    if (surfNoise > -0.2) {
                        return GRAVEL;
                    }
                    return stoneDepthAbove == 1 ? GRASS : DIRT;
                }
                return null;
            }
            case EXTREME_HILLS, EXTREME_HILLS_PLUS_TREES -> {
                if (steep || (y >= 97 && surfNoise > 0.12)) {
                    return STONE;
                }
                if (stoneDepthAbove == 1) {
                    return defaultTop;
                }
                if (stoneDepthAbove <= surfaceDepth) {
                    return defaultMid;
                }
                return null;
            }
            case MEGA_TAIGA, REDWOOD_TAIGA_MUTATED -> {
                if (steep) {
                    return STONE;
                }
                if (stoneDepthAbove == 1) {
                    if (surfNoise > 0.21) return COARSE_DIRT;
                    if (surfNoise > -0.115) return PODZOL;
                    return GRASS;
                }
                if (stoneDepthAbove <= surfaceDepth) {
                    return DIRT;
                }
                return null;
            }
            case DESERT, BEACH, COLD_BEACH -> {
                if (stoneDepthAbove <= surfaceDepth) {
                    return stoneDepthAbove == 1 ? defaultTop : defaultMid;
                }
                if (stoneDepthAbove <= surfaceDepth + 4 && defaultMid == SAND) {
                    return SANDSTONE;
                }
                return null;
            }
            case CHERRY_GROVE, MEADOW, SAVANNA_PLATEAU -> {
                if (steep) {
                    return STONE;
                }
                if (stoneDepthAbove == 1) return defaultTop;
                if (stoneDepthAbove <= surfaceDepth) return defaultMid;
                return null;
            }
            default -> {
                if (stoneDepthAbove == 1) {
                    return defaultTop;
                }
                if (stoneDepthAbove <= surfaceDepth) {
                    return defaultMid;
                }
                return null;
            }
        }
    }

    private static boolean isSteep(UnsafeChunk chunk, int x, int z) {
        int north = chunk.getHeightMap(x, Math.max(0, z - 1));
        int south = chunk.getHeightMap(x, Math.min(15, z + 1));
        if (Math.abs(south - north) >= 4) {
            return true;
        }
        int west = chunk.getHeightMap(Math.max(0, x - 1), z);
        int east = chunk.getHeightMap(Math.min(15, x + 1), z);
        return Math.abs(east - west) >= 4;
    }

    private static double columnJitter(int x, int z) {
        long h = (long) x * 341873128712L ^ (long) z * 132897987541L;
        h ^= (h >>> 33);
        h *= 0xff51afd7ed558ccdL;
        h ^= (h >>> 33);
        return (double) (h & 0xFFFFL) / 65536.0;
    }

    @Override
    public String name() {
        return NAME;
    }
}
