package org.powernukkitx.level.generator.populator.normal;

import org.powernukkitx.level.Level;
import org.powernukkitx.level.biome.BiomeID;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.generator.ChunkGenerateContext;
import org.powernukkitx.level.generator.biome.OverworldBiomePicker;
import org.powernukkitx.level.generator.object.structures.StructureHelper;
import org.powernukkitx.level.generator.object.structures.jigsaw.village.DesertVillageStructure;
import org.powernukkitx.level.generator.object.structures.jigsaw.village.PlainsVillageStructure;
import org.powernukkitx.level.generator.object.structures.jigsaw.village.SavannaVillageStructure;
import org.powernukkitx.level.generator.object.structures.jigsaw.village.SnowyVillageStructure;
import org.powernukkitx.level.generator.object.structures.jigsaw.village.TaigaVillageStructure;
import org.powernukkitx.level.generator.object.structures.jigsaw.village.VillageStructure;
import org.powernukkitx.level.generator.object.structures.utils.StructureAabbVolumes;
import org.powernukkitx.level.generator.populator.Populator;
import org.powernukkitx.level.generator.populator.PopulatorStructure;
import org.powernukkitx.level.generator.populator.placement.StructureRandomSpreadPlacement;
import org.powernukkitx.level.generator.populator.placement.StructurePlacement;
import org.powernukkitx.math.BlockVector3;

import static org.powernukkitx.level.generator.stages.normal.NormalTerrainStage.SEA_LEVEL;

public class VillagePopulator extends Populator implements PopulatorStructure {

    public static final String NAME = "normal_village";

    public static final StructureRandomSpreadPlacement PLACEMENT = new StructureRandomSpreadPlacement(StructurePlacement.PlacementSettings.builder()
            .salt(10387312L)
            .minDistance(8)
            .maxDistance(34)
            .isBiomeValid(biome -> getVillageForBiome(biome) != null)
            .build(), StructureRandomSpreadPlacement.SpreadType.TRIANGULAR);

    protected static final VillageStructure PLAINS_VILLAGE = new PlainsVillageStructure();
    protected static final VillageStructure DESERT_VILLAGE = new DesertVillageStructure();
    protected static final VillageStructure SAVANNA_VILLAGE = new SavannaVillageStructure();
    protected static final VillageStructure TAIGA_VILLAGE = new TaigaVillageStructure();
    protected static final VillageStructure SNOWY_VILLAGE = new SnowyVillageStructure();

    @Override
    public void apply(ChunkGenerateContext context) {
        if(!shouldGenerateStructures(context)) return;

        IChunk chunk = context.getChunk();
        int chunkX = chunk.getX();
        int chunkZ = chunk.getZ();
        Level level = chunk.getLevel();
        int biome = chunk.getBiomeId(7, chunk.getHeightMap(7, 7) - 1, 7);

        if (!PLACEMENT.canGenerate(level.getSeed(), random, chunkX, chunkZ, biome)) {
            return;
        }

        VillageStructure village = getVillageForBiome(biome);
        if (village == null) {
            return;
        }

        int originX = chunkX << 4;
        int originZ = chunkZ << 4;
        int originY = findGenerationY(chunk, level);
        StructureHelper helper = new StructureHelper(level, new BlockVector3(originX, originY, originZ));
        var pieceBounds = village.placeWithBounds(helper, PLACEMENT.createPostSpreadRandom(level.getSeed(), chunkX, chunkZ));
        StructureAabbVolumes.addDynamic(level, "minecraft:village", pieceBounds);
        if(level.getAutoSave()) {
            chunk.getProvider().saveChunk(chunkX, chunkZ, chunk);
        }
    }

    protected int findGenerationY(IChunk chunk, Level level) {
        int minSurfaceY = Math.max(level.getMinHeight() + 1, SEA_LEVEL - 8);
        int[][] samples = {{7, 7}, {2, 2}, {13, 2}, {2, 13}, {13, 13}};
        int bestY = Integer.MIN_VALUE;

        for (int[] sample : samples) {
            int lx = sample[0];
            int lz = sample[1];
            int y = chunk.getHeightMap(lx, lz);
            while (y > minSurfaceY && chunk.getBlockState(lx, y, lz).toBlock().canBeReplaced()) {
                y--;
            }
            if (y >= minSurfaceY && !chunk.getBlockState(lx, y, lz).toBlock().canBeReplaced()) {
                bestY = Math.max(bestY, y);
            }
        }

        if (bestY != Integer.MIN_VALUE) {
            return bestY;
        }
        int worldX = (chunk.getX() << 4) + 7;
        int worldZ = (chunk.getZ() << 4) + 7;
        if (level.getBiomePicker() instanceof OverworldBiomePicker picker) {
            return Math.max(minSurfaceY, picker.predictSurfaceHeight(worldX, worldZ));
        }
        return SEA_LEVEL;
    }

    protected static VillageStructure getVillageForBiome(int biome) {
        return switch (biome) {
            case BiomeID.DESERT -> DESERT_VILLAGE;
            case BiomeID.SAVANNA -> SAVANNA_VILLAGE;
            case BiomeID.TAIGA -> TAIGA_VILLAGE;
            case BiomeID.ICE_PLAINS,
                 BiomeID.COLD_TAIGA -> SNOWY_VILLAGE;
            case BiomeID.PLAINS,
                 BiomeID.SUNFLOWER_PLAINS,
                 BiomeID.MEADOW -> PLAINS_VILLAGE;
            default -> null;
        };
    }

    @Override
    public String name() {
        return NAME;
    }
}
