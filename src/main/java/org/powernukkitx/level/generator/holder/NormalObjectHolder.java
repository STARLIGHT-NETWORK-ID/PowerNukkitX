package org.powernukkitx.level.generator.holder;

import org.powernukkitx.block.BlockState;
import org.powernukkitx.block.BlockStone;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.generator.densityfunction.*;
import org.powernukkitx.level.generator.material.MaterialFiller;
import org.powernukkitx.level.generator.material.Aquifer;
import org.powernukkitx.level.generator.material.MultiMaterial;
import org.powernukkitx.level.generator.material.OreVeinifier;
import org.powernukkitx.level.generator.noise.f.SimplexF;
import org.powernukkitx.level.generator.noise.minecraft.noise.NormalNoise;
import org.powernukkitx.level.generator.noise.minecraft.simplex.SimplexNoise;
import org.powernukkitx.utils.random.RandomSourceProvider;
import org.powernukkitx.utils.random.Xoroshiro128;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

@Getter
public class NormalObjectHolder extends RandomizedObjectHolder {

    private final Xoroshiro128.PositionalRandomFactory positional;
    private BiomeHolder biomeHolder;
    private TerrainHolder terrainHolder;
    private SurfaceHolder surfaceHolder;
    private SurfaceOverwriteHolder surfaceOverwriteHolder;
    private FeatureHolder featureHolder;

    public NormalObjectHolder(RandomSourceProvider randomSourceProvider) {
        super(randomSourceProvider);
        Xoroshiro128 root = (randomSourceProvider instanceof Xoroshiro128 x)
                ? x.identical()
                : new Xoroshiro128(randomSourceProvider.getSeed());
        this.positional = root.forkPositional();
        this.biomeHolder = new BiomeHolder(randomSourceProvider, this.positional);
        this.terrainHolder = new TerrainHolder(randomSourceProvider, this.positional);
        this.surfaceHolder = new SurfaceHolder(randomSourceProvider, this.positional);
        this.surfaceOverwriteHolder = new SurfaceOverwriteHolder(randomSourceProvider, this.positional);
        this.featureHolder = new FeatureHolder(randomSourceProvider);
    }

    private static NormalNoise noise(Xoroshiro128.PositionalRandomFactory pos, String id, int firstOctave, double... amplitudes) {
        return new NormalNoise(pos.fromHashOf(id), firstOctave, amplitudes);
    }

    @Getter
    public class TerrainHolder extends RandomizedObjectHolder {

        private NormalNoise surfaceNoise;
        private NormalNoise jagged;
        private DensityFunction densityFunction;
        private DensityFunction continents;
        private DensityFunction temperature;
        private DensityFunction humidity;
        private DensityFunction erosion;
        private DensityFunction ridges;
        private DensityFunction ridgesFolded;
        private DensityFunction offset;
        private DensityFunction depth;
        private DensityFunction factor;
        private DensityFunction jaggedness;
        private DensityFunction base3d;
        private DensityFunction slopedCheese;
        private NormalNoise barrierNoise;
        private NormalNoise fluidLevelFloodednessNoise;
        private NormalNoise fluidLevelSpreadNoise;
        private NormalNoise lavaNoise;
        private NormalNoise pillar;
        private NormalNoise pillarRareness;
        private NormalNoise pillarThickness;
        private NormalNoise spaghetti2d;
        private NormalNoise spaghetti2dElevation;
        private NormalNoise spaghetti2dModulator;
        private NormalNoise spaghetti2dThickness;
        private NormalNoise spaghetti3dFirst;
        private NormalNoise spaghetti3dSecond;
        private NormalNoise spaghetti3dRarity;
        private NormalNoise spaghetti3dThickness;
        private NormalNoise spaghettiRoughness;
        private NormalNoise spaghettiRoughnessModulator;
        private NormalNoise caveEntrance;
        private NormalNoise caveLayer;
        private NormalNoise caveCheese;
        private NormalNoise noodle;
        private NormalNoise noodleThickness;
        private NormalNoise noodleRidgeA;
        private NormalNoise noodleRidgeB;
        private NormalNoise veinToggleNoise;
        private NormalNoise veinANoise;
        private NormalNoise veinBNoise;
        private NormalNoise oreGapNoise;

        private DensityFunction caveDetector;
        private DensityFunction veinToggle;
        private DensityFunction veinRidged;
        private DensityFunction veinGap;
        private DensityFunction preliminarySurfaceDensity;
        private DensityFunction preliminarySurfaceUpperBound;
        private DensityFunction terrainDensity;
        private OreVeinifier oreVeinifier;
        private BlockState terrainStone;
        private MultiMaterial multiMaterial;
        private final ThreadLocal<Aquifer> aquifer = new ThreadLocal<>();

        public TerrainHolder(RandomSourceProvider randomSourceProvider, Xoroshiro128.PositionalRandomFactory pos) {
            super(randomSourceProvider);
            this.surfaceNoise = noise(pos, "minecraft:surface", -6, 1, 1, 1);
            this.jagged = noise(pos, "minecraft:jagged", -16, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1);
            BiomeHolder noises = NormalObjectHolder.this.getBiomeHolder();

            NormalNoise shiftNoise = noises.getOffsetNoise();
            NormalNoise continentalness = noises.getContinentalNoise();
            NormalNoise temperatureNoise = noises.getTemperatureNoise();
            NormalNoise humidityNoise = noises.getHumidityNoise();
            NormalNoise erosionNoise = noises.getErosionNoise();
            NormalNoise ridgeNoise = noises.getWeirdnessNoise();
            NormalNoise jaggedNoise = noises.getJaggedNoise();

            DensityFunction shiftX = DensityCommon.flatCache(DensityCommon.shiftA(shiftNoise));
            DensityFunction shiftZ = DensityCommon.flatCache(DensityCommon.shiftB(shiftNoise));
            continents = DensityContinents.overworldContinents(continentalness, shiftX, shiftZ);
            temperature = DensityCommon.flatCache(new DensityCommon.ShiftedNoise(
                    shiftX,
                    DensityCommon.zero(),
                    shiftZ,
                    0.25,
                    0.0,
                    new DensityFunction.NoiseHolder(temperatureNoise)
            ));
            humidity = DensityCommon.flatCache(new DensityCommon.ShiftedNoise(
                    shiftX,
                    DensityCommon.zero(),
                    shiftZ,
                    0.25,
                    0.0,
                    new DensityFunction.NoiseHolder(humidityNoise)
            ));
            erosion = DensityErosion.overworldErosion(erosionNoise, shiftX, shiftZ);
            ridges = DensityRidges.overworldRidges(ridgeNoise, shiftX, shiftZ);
            ridgesFolded = DensityRidgesFolded.overworldRidgesFolded(ridges);

            offset = DensityOffset.overworldOffset(continents, erosion, ridgesFolded);
            depth = DensityDepth.overworldDepth(offset);
            factor = DensityFactor.overworldFactor(continents, erosion, ridges, ridgesFolded);
            jaggedness = DensityJaggedness.overworldJaggedness(continents, erosion, ridges, ridgesFolded);
            base3d = DensityBase3dNoise.overworld(pos.fromHashOf("minecraft:terrain"));
            barrierNoise = noise(pos, "minecraft:aquifer_barrier", -3, 1);
            fluidLevelFloodednessNoise = noise(pos, "minecraft:aquifer_fluid_level_floodedness", -7, 1);
            fluidLevelSpreadNoise = noise(pos, "minecraft:aquifer_fluid_level_spread", -5, 1);
            lavaNoise = noise(pos, "minecraft:aquifer_lava", -1, 1);
            pillar = noise(pos, "minecraft:pillar", -7, 1, 1);
            pillarRareness = noise(pos, "minecraft:pillar_rareness", -8, 1);
            pillarThickness = noise(pos, "minecraft:pillar_thickness", -8, 1);
            spaghetti2d = noise(pos, "minecraft:spaghetti_2d", -7, 1);
            spaghetti2dElevation = noise(pos, "minecraft:spaghetti_2d_elevation", -8, 1);
            spaghetti2dModulator = noise(pos, "minecraft:spaghetti_2d_modulator", -11, 1);
            spaghetti2dThickness = noise(pos, "minecraft:spaghetti_2d_thickness", -11, 1);
            spaghetti3dFirst = noise(pos, "minecraft:spaghetti_3d_1", -7, 1);
            spaghetti3dSecond = noise(pos, "minecraft:spaghetti_3d_2", -7, 1);
            spaghetti3dRarity = noise(pos, "minecraft:spaghetti_3d_rarity", -11, 1);
            spaghetti3dThickness = noise(pos, "minecraft:spaghetti_3d_thickness", -8, 1);
            spaghettiRoughness = noise(pos, "minecraft:spaghetti_roughness", -5, 1);
            spaghettiRoughnessModulator = noise(pos, "minecraft:spaghetti_roughness_modulator", -8, 1);
            caveEntrance = noise(pos, "minecraft:cave_entrance", -7, 0.4, 0.5, 1);
            caveLayer = noise(pos, "minecraft:cave_layer", -8, 1);
            caveCheese = noise(pos, "minecraft:cave_cheese", -8, 0.5, 1, 2, 1, 2, 1, 0, 2, 0);
            noodle = noise(pos, "minecraft:noodle", -8, 1);
            noodleThickness = noise(pos, "minecraft:noodle_thickness", -8, 1);
            noodleRidgeA = noise(pos, "minecraft:noodle_ridge_a", -7, 1);
            noodleRidgeB = noise(pos, "minecraft:noodle_ridge_b", -7, 1);
            veinToggleNoise = noise(pos, "minecraft:ore_veininess", -8, 1);
            veinANoise = noise(pos, "minecraft:ore_vein_a", -7, 1);
            veinBNoise = noise(pos, "minecraft:ore_vein_b", -7, 1);
            oreGapNoise = noise(pos, "minecraft:ore_gap", -5, 1);

            slopedCheese = DensitySlopedCheese.overworldSlopedCheese(
                    depth, jaggedness, factor, base3d, jaggedNoise
            );
            densityFunction = OverworldCavesDensity.finalDensity(
                    slopedCheese,
                    spaghettiRoughness,
                    spaghettiRoughnessModulator,
                    spaghetti2dThickness,
                    spaghetti2dModulator,
                    spaghetti2d,
                    spaghetti2dElevation,
                    spaghetti3dRarity,
                    spaghetti3dThickness,
                    spaghetti3dFirst,
                    spaghetti3dSecond,
                    caveEntrance,
                    caveLayer,
                    caveCheese,
                    pillar,
                    pillarRareness,
                    pillarThickness,
                    noodle,
                    noodleThickness,
                    noodleRidgeA,
                    noodleRidgeB
            );
            preliminarySurfaceDensity = OverworldCavesDensity.preliminarySurfaceLevel(offset, factor);
            preliminarySurfaceUpperBound = OverworldCavesDensity.preliminarySurfaceLevelUpperBound(offset, factor);
            terrainStone = BlockStone.PROPERTIES.getDefaultState();
            veinToggle = DensityOreVeins.overworldVeinToggle(veinToggleNoise);
            veinRidged = DensityOreVeins.overworldVeinRidged(veinANoise, veinBNoise);
            veinGap = DensityOreVeins.overworldVeinGap(oreGapNoise);
            oreVeinifier = new OreVeinifier(veinToggle, veinRidged, veinGap, randomSourceProvider.nextLong());
            List<MaterialFiller> builder = new ArrayList<>();
            terrainDensity = DensityCommon.cacheAllInCell(densityFunction);
            builder.add(context -> {
                Aquifer currentAquifer = aquifer.get();
                return currentAquifer == null ? null : currentAquifer.computeSubstance(context, terrainDensity.compute(context));
            });
            builder.add(oreVeinifier::calculate);
            builder.add(context -> terrainDensity.compute(context) > 0.0d ? terrainStone : null);
            multiMaterial = new MultiMaterial(builder.toArray(new MaterialFiller[0]));
        }

        /**
         * Resolves the terrain material for a density sample.
         *
         * @param context density-function context
         * @param currentAquifer aquifer used for fluid material resolution
         * @return resolved block state, or {@code null} when the position remains empty
         */
        public BlockState calculateTerrainMaterial(DensityFunction.FunctionContext context, Aquifer currentAquifer) {
            final double density = terrainDensity.compute(context);
            BlockState state = currentAquifer == null ? null : currentAquifer.computeSubstance(context, density);
            if (state != null) return state;

            state = oreVeinifier.calculate(context);
            if (state != null) return state;

            return density > 0.0d ? terrainStone : null;
        }

        public void beginAquifer(IChunk chunk, Level level, DensityCommon.ChunkCache chunkCache, int minY, int yBlockSize, int seaLevel) {
            aquifer.set(
                    new Aquifer(
                            chunk,
                            level,
                            chunkCache,
                            DensityCommon.noise(barrierNoise, 1.0, 0.5),
                            DensityCommon.noise(fluidLevelFloodednessNoise, 1.0, 0.67),
                            DensityCommon.noise(fluidLevelSpreadNoise, 1.0, 0.7142857142857143),
                            DensityCommon.noise(lavaNoise, 1.0, 1.0),
                            erosion,
                            depth,
                            preliminarySurfaceDensity,
                            preliminarySurfaceUpperBound,
                            -64,
                            8,
                            minY,
                            yBlockSize,
                            Aquifer.overworldFluidPicker(seaLevel)
                    )
            );
        }

        public void endAquifer() {
            aquifer.remove();
        }
    }

    @Getter
    public static class SurfaceHolder extends RandomizedObjectHolder {

        private NormalNoise noise;
        private NormalNoise secondaryNoise;

        public SurfaceHolder(RandomSourceProvider randomSourceProvider, Xoroshiro128.PositionalRandomFactory pos) {
            super(randomSourceProvider);
            this.noise = noise(pos, "minecraft:surface", -6, 1, 1, 1);
            this.secondaryNoise = noise(pos, "minecraft:surface_secondary", -6, 1, 1, 0, 1);
        }
    }

    @Getter
    public static class SurfaceOverwriteHolder extends RandomizedObjectHolder {

        private NormalNoise surfaceNoise;
        private NormalNoise surfaceSecondaryNoise;
        private NormalNoise swampNoise;
        private NormalNoise clayBandsOffsetNoise;
        private NormalNoise badlandsPillarNoise;
        private NormalNoise badlandsPillarRoofNoise;
        private NormalNoise badlandsSurfaceNoise;
        private NormalNoise icebergPillarNoise;
        private NormalNoise icebergPillarRoofNoise;
        private NormalNoise icebergSurfaceNoise;
        private NormalNoise calciteNoise;
        private NormalNoise gravelNoise;
        private NormalNoise packedIceNoise;
        private NormalNoise iceNoise;
        private NormalNoise powderSnowNoise;
        private org.powernukkitx.block.BlockState[] clayBandsCache;

        public SurfaceOverwriteHolder(RandomSourceProvider randomSourceProvider, Xoroshiro128.PositionalRandomFactory pos) {
            super(randomSourceProvider);
            this.surfaceNoise = noise(pos, "minecraft:surface", -6, 1, 1, 1);
            this.surfaceSecondaryNoise = noise(pos, "minecraft:surface_secondary", -6, 1, 1, 0, 1);
            this.swampNoise = noise(pos, "minecraft:surface_swamp", -2, 1);
            this.clayBandsOffsetNoise = noise(pos, "minecraft:clay_bands_offset", -8, 1);
            this.badlandsPillarNoise = noise(pos, "minecraft:badlands_pillar", -2, 1, 1, 1, 1);
            this.badlandsPillarRoofNoise = noise(pos, "minecraft:badlands_pillar_roof", -8, 1);
            this.badlandsSurfaceNoise = noise(pos, "minecraft:badlands_surface", -6, 1, 1, 1);
            this.icebergPillarNoise = noise(pos, "minecraft:iceberg_pillar", -6, 1, 1, 1, 1);
            this.icebergPillarRoofNoise = noise(pos, "minecraft:iceberg_pillar_roof", -3, 1);
            this.icebergSurfaceNoise = noise(pos, "minecraft:iceberg_surface", -6, 1, 1, 1);
            this.calciteNoise = noise(pos, "minecraft:calcite", -9, 1, 1, 1, 1);
            this.gravelNoise = noise(pos, "minecraft:gravel", -8, 1, 1, 1, 1);
            this.packedIceNoise = noise(pos, "minecraft:packed_ice", -7, 1, 1, 1, 1);
            this.iceNoise = noise(pos, "minecraft:ice", -4, 1, 1, 1, 1);
            this.powderSnowNoise = noise(pos, "minecraft:powder_snow", -6, 1, 1, 1, 1);
            this.clayBandsCache = new org.powernukkitx.block.BlockState[192];
        }
    }

    @Getter
    public static class FeatureHolder extends RandomizedObjectHolder {

        private SimplexF randomClayWithDripleavesSnapToFloor;
        private SimplexF dripstoneCluster;
        private SimplexF mossPatchSnapToFloor;
        private SimplexF mossSnapToCeiling;
        private SimplexF sculkPatch;
        private SimplexNoise kelp;
        private SimplexNoise sulfurCaveGradient;

        public FeatureHolder(RandomSourceProvider randomSourceProvider) {
            super(randomSourceProvider);
            this.randomClayWithDripleavesSnapToFloor = new SimplexF(randomSourceProvider.identical(), 1f, 2 / 4f, 1 / 15f);
            this.dripstoneCluster = new SimplexF(randomSourceProvider.identical(), 30f, 1 / 99f, 1 / 15f);
            this.mossPatchSnapToFloor = new SimplexF(randomSourceProvider.identical(), 2f, 2 / 4f, 1 / 10f);
            this.mossSnapToCeiling = new SimplexF(randomSourceProvider.identical(), 2f, 2 / 4f, 1 / 30f);
            this.sculkPatch = new SimplexF(randomSourceProvider.identical(), 20f, 1 / 99f, 1 / 100f);
            this.kelp = new SimplexNoise(randomSourceProvider.identical(), -7, new float[]{ 1 });
            this.sulfurCaveGradient = new SimplexNoise(randomSourceProvider.fork(), -5, new float[]{1f, 0f, 1f});
        }
    }

    @Getter
    public static class BiomeHolder extends RandomizedObjectHolder {

        private final NormalNoise continentalNoise;
        private final NormalNoise temperatureNoise;
        private final NormalNoise humidityNoise;
        private final NormalNoise erosionNoise;
        private final NormalNoise weirdnessNoise;
        private final NormalNoise offsetNoise;
        private final NormalNoise jaggedNoise;

        public BiomeHolder(RandomSourceProvider randomSourceProvider, Xoroshiro128.PositionalRandomFactory pos) {
            super(randomSourceProvider);
            continentalNoise = noise(pos, "minecraft:continentalness", -9, 1, 1, 2, 2, 2, 1, 1, 1, 1);
            temperatureNoise = noise(pos, "minecraft:temperature", -10, 1.5, 0, 1, 0, 0, 0);
            humidityNoise = noise(pos, "minecraft:vegetation", -8, 1, 1, 0, 0, 0, 0);
            erosionNoise = noise(pos, "minecraft:erosion", -9, 1, 1, 0, 1, 1);
            weirdnessNoise = noise(pos, "minecraft:ridge", -7, 1, 2, 1, 0, 0, 0);
            offsetNoise = noise(pos, "minecraft:offset", -3, 1, 1, 1, 0);
            jaggedNoise = noise(pos, "minecraft:jagged", -16, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1);
        }

    }
}
