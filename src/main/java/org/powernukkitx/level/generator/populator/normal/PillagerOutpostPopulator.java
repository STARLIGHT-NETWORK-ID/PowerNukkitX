package org.powernukkitx.level.generator.populator.normal;

import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockAir;
import org.powernukkitx.block.BlockChest;
import org.powernukkitx.block.BlockJigsaw;
import org.powernukkitx.block.BlockState;
import org.powernukkitx.block.BlockWallBanner;
import org.powernukkitx.blockentity.BlockEntityBanner;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityID;
import org.powernukkitx.entity.mob.EntityPillager;
import org.powernukkitx.item.Item;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Position;
import org.powernukkitx.level.biome.BiomeID;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.generator.ChunkGenerateContext;
import org.powernukkitx.level.generator.object.BlockManager;
import org.powernukkitx.level.generator.object.RandomizableContainer;
import org.powernukkitx.level.generator.object.structures.StructureHelper;
import org.powernukkitx.level.generator.object.structures.jigsaw.Beardifier;
import org.powernukkitx.level.generator.object.structures.utils.BoundingBox;
import org.powernukkitx.level.generator.object.structures.utils.StructureAabbVolumes;
import org.powernukkitx.level.generator.populator.Populator;
import org.powernukkitx.level.generator.populator.PopulatorStructure;
import org.powernukkitx.level.generator.populator.placement.StructureRandomSpreadPlacement;
import org.powernukkitx.level.generator.populator.placement.StructurePlacement;
import org.powernukkitx.level.structure.PNXStructure;
import org.powernukkitx.math.BlockVector3;
import org.powernukkitx.network.protocol.types.BannerPattern;
import org.powernukkitx.network.protocol.types.BannerPatternType;
import org.powernukkitx.registry.Registries;
import org.powernukkitx.utils.DyeColor;
import org.powernukkitx.utils.random.NukkitRandom;
import org.powernukkitx.utils.random.RandomSourceProvider;

import java.util.ArrayList;
import java.util.List;

import static org.powernukkitx.block.BlockID.*;
import static org.powernukkitx.block.property.CommonBlockProperties.HEIGHT;

public class PillagerOutpostPopulator extends Populator implements PopulatorStructure {

    public static final String NAME = "normal_pillager_outpost";

    protected static final ChestPopulator CHEST_POPULATOR = new ChestPopulator();
    private static final double BEARD_THRESHOLD = 0.03;
    private static final BlockState BEARD_TOP = Registries.BLOCK.get(GRASS_BLOCK).getBlockState();
    private static final BlockState BEARD_MID = Registries.BLOCK.get(DIRT).getBlockState();

    protected static final PNXStructure WATCHTOWER = (PNXStructure) Registries.STRUCTURE.get("pillager_outpost/watchtower");
    protected static final PNXStructure WATCHTOWER_OVERGROWN = (PNXStructure) Registries.STRUCTURE.get("pillager_outpost/watchtower_overgrown");

    protected static final PNXStructure[] FEATURES = new PNXStructure[]{
            (PNXStructure) Registries.STRUCTURE.get("pillager_outpost/feature_cage1"),
            (PNXStructure) Registries.STRUCTURE.get("pillager_outpost/feature_cage2"),
            (PNXStructure) Registries.STRUCTURE.get("pillager_outpost/feature_logs"),
            (PNXStructure) Registries.STRUCTURE.get("pillager_outpost/feature_tent1"),
            (PNXStructure) Registries.STRUCTURE.get("pillager_outpost/feature_tent2"),
            (PNXStructure) Registries.STRUCTURE.get("pillager_outpost/feature_targets"),
            (PNXStructure) Registries.STRUCTURE.get("pillager_outpost/feature_cage_with_allays")
    };

    public static final BannerPattern[] BANNER = new BannerPattern[] {
            new BannerPattern(BannerPatternType.RHOMBUS, DyeColor.CYAN),
            new BannerPattern(BannerPatternType.STRIPE_BOTTOM, DyeColor.LIGHT_GRAY),
            new BannerPattern(BannerPatternType.STRIPE_CENTER, DyeColor.GRAY),
            new BannerPattern(BannerPatternType.BORDER, DyeColor.LIGHT_GRAY),
            new BannerPattern(BannerPatternType.STRIPE_MIDDLE, DyeColor.BLACK),
            new BannerPattern(BannerPatternType.HALF_HORIZONTAL, DyeColor.LIGHT_GRAY),
            new BannerPattern(BannerPatternType.CIRCLE, DyeColor.LIGHT_GRAY),
            new BannerPattern(BannerPatternType.BORDER, DyeColor.BLACK)
    };

    public static final StructurePlacement PLACEMENT = new StructureRandomSpreadPlacement(StructurePlacement.PlacementSettings.builder()
            .salt(165745296L)
            .minDistance(24)
            .maxDistance(80)
            .isBiomeValid(biome -> biome == BiomeID.PLAINS
                    || biome == BiomeID.DESERT
                    || biome == BiomeID.SAVANNA
                    || biome == BiomeID.TAIGA
                    || biome == BiomeID.ICE_PLAINS
                    || biome == BiomeID.COLD_TAIGA
                    || biome == BiomeID.SUNFLOWER_PLAINS
                    || biome == BiomeID.MEADOW
                    || biome == BiomeID.GROVE
                    || biome == BiomeID.SNOWY_SLOPES
                    || biome == BiomeID.JAGGED_PEAKS
                    || biome == BiomeID.FROZEN_PEAKS
                    || biome == BiomeID.STONY_PEAKS
                    || biome == BiomeID.CHERRY_GROVE)
            .build(), StructureRandomSpreadPlacement.SpreadType.TRIANGULAR);

    @Override
    public void apply(ChunkGenerateContext context) {
        if(!shouldGenerateStructures(context)) return;

        IChunk chunk = context.getChunk();
        int chunkX = chunk.getX();
        int chunkZ = chunk.getZ();
        Level level = chunk.getLevel();
        int biome = chunk.getBiomeId(7, chunk.getHeightMap(7, 7) - 1, 7);
        if (PLACEMENT.canGenerate(level.getSeed(), random, chunkX, chunkZ, biome)) {
            random.setSeed(level.getSeed() ^ Level.chunkHash(chunkX, chunkZ));
            int y = chunk.getHeightMap(0, 0);

            BlockState state = chunk.getBlockState(0, y, 0);
            while (isReplaceableSurface(chunk, 0, y, 0, state) && y > 1) {
                state = chunk.getBlockState(0, --y, 0);
            }
            Position vec = new Position(chunkX << 4, y+1, chunkZ << 4);
            List<BoundingBox> structurePieces = new ArrayList<>(6);
            StructureHelper helper = new StructureHelper(level, vec.asBlockVector3());
            Position relativeOrigin = new Position(0, 0, 0, level);
            WATCHTOWER.preparePlace(relativeOrigin, helper);
            structurePieces.add(structureBounds(vec, WATCHTOWER));
            StructureHelper helper2 = new StructureHelper(level, vec.asBlockVector3());
            WATCHTOWER_OVERGROWN.preparePlace(relativeOrigin, helper2);
            structurePieces.add(structureBounds(vec, WATCHTOWER_OVERGROWN));
            for(Block b : helper2.getBlocks()) {
                if(random.nextInt(20) != 0) helper2.unsetBlockStateAt(b);
            }
            helper.merge(helper2);

            BlockVector3 size = new BlockVector3(WATCHTOWER.getSizeX(), WATCHTOWER.getSizeY(), WATCHTOWER.getSizeZ());
            Beardifier.apply(
                    helper,
                    List.of(Beardifier.TerrainAdaptationPiece.atBoundingBoxFloor(
                            new BoundingBox(0, 0, 0, size.getX() - 1, size.getY() - 1, size.getZ() - 1)
                    )),
                    Beardifier.surface(BEARD_TOP, BEARD_MID, BEARD_THRESHOLD)
            );
            BlockManager manager = new BlockManager(level);
            manager.merge(helper);
            fillBase(chunk, y, 0, 0, size.getX(), size.getZ());
            random.setSeed(level.getSeed() ^ Level.chunkHash(chunkX, chunkZ) ^ 0x5DEECE66DL);
            tryPlaceAdjacentFeature(level, chunkX - 1, chunkZ - 1, random, manager, structurePieces);
            tryPlaceAdjacentFeature(level, chunkX - 1, chunkZ + 1, random, manager, structurePieces);
            tryPlaceAdjacentFeature(level, chunkX + 1, chunkZ - 1, random, manager, structurePieces);
            tryPlaceAdjacentFeature(level, chunkX + 1, chunkZ + 1, random, manager, structurePieces);
            for(Block block1 : manager.getBlocks()) {
                if(block1.isAir()) manager.unsetBlockStateAt(block1);
                if(block1 instanceof BlockChest chest) {
                    manager.addHook(() -> {
                        CHEST_POPULATOR.create(chest.getOrCreateBlockEntity().getInventory(), random);
                    });
                }
                if(block1 instanceof BlockJigsaw) {
                    manager.unsetBlockStateAt(block1);
                }
                if(block1 instanceof BlockWallBanner banner) {
                    manager.addHook(() -> {
                        BlockEntityBanner be = banner.getOrCreateBlockEntity();
                        be.setType(1);
                        be.spawnToAll();
                    });
                }
            }
            int garrisonCount = 5 + random.nextInt(3);
            int towerCenterX = vec.getFloorX() + size.getX() / 2;
            int towerBaseY = vec.getFloorY();
            int towerCenterZ = vec.getFloorZ() + size.getZ() / 2;
            long garrisonSeed = level.getSeed() ^ Level.chunkHash(chunkX, chunkZ) ^ 0x6A09E667L;
            manager.addHook(() -> spawnInitialGarrison(level, towerCenterX, towerBaseY, towerCenterZ, garrisonCount, garrisonSeed));
            StructureAabbVolumes.addDynamic(level, "minecraft:pillager_outpost", structurePieces);
            queueObject(chunk, manager);
        }
    }

    private void tryPlaceAdjacentFeature(
            Level level,
            int chunkX,
            int chunkZ,
            RandomSourceProvider random,
            BlockManager manager,
            List<BoundingBox> structurePieces
    ) {
        if (!random.nextBoolean()) {
            return;
        }
        IChunk adjacent;
        if (level.getChunkLoaders(chunkX, chunkZ).length > 0 || level.isChunkGenerating(chunkX, chunkZ)) {
            adjacent = level.getChunk(chunkX, chunkZ, false);
            if (adjacent == null) {
                return;
            }
        } else {
            adjacent = level.getOrGenerateChunk(chunkX, chunkZ);
        }
        BoundingBox box = this.tryPlaceFeatureWithBounds(adjacent, random, manager);
        if (box != null) {
            structurePieces.add(box);
        }
    }

    private static void spawnInitialGarrison(Level level, int centerX, int baseY, int centerZ, int count, long seed) {
        NukkitRandom spawnRandom = new NukkitRandom((int) (seed ^ (seed >>> 32)));
        for (int i = 0; i < count; i++) {
            int offsetX = spawnRandom.nextBoundedInt(15) - 7;
            int offsetZ = spawnRandom.nextBoundedInt(15) - 7;
            int x = centerX + offsetX;
            int z = centerZ + offsetZ;
            int y = level.getHighestBlockAt(x, z) + 1;
            if (y <= level.getMinHeight() + 1 || Math.abs(y - baseY) > 16) {
                y = baseY + 1;
            }
            for (int dy = 0; dy < 3; dy++) {
                if (!level.getBlock(x, y + dy, z).isSolid() && !level.getBlock(x, y + dy + 1, z).isSolid()) {
                    y += dy;
                    break;
                }
            }
            Entity entity = Entity.createEntity(EntityID.PILLAGER, new Position(x + 0.5, y, z + 0.5, level));
            if (entity instanceof EntityPillager pillager) {
                if (i == 0) {
                    pillager.setIllagerCaptain();
                }
                pillager.setPersistent(true);
                pillager.spawnToAll();
            }
        }
    }

    protected static void fillBase(IChunk chunk, int baseY, int startX, int startZ, int sizeX, int sizeZ) {
        if (chunk == null) {
            return;
        }
        for (int x = startX; x < startX + sizeX; x++) {
            for (int z = startZ; z < startZ + sizeZ; z++) {
                String baseId = chunk.getBlockState(x, baseY, z).getIdentifier();

                switch (baseId) {
                    case COBBLESTONE:
                    case MOSSY_COBBLESTONE:
                    case OAK_LOG:
                    case DARK_OAK_LOG:
                    case OAK_PLANKS:
                    case DARK_OAK_PLANKS:
                    case OAK_FENCE:
                    case DARK_OAK_FENCE:
                        int y = baseY - 1;
                        BlockState state = chunk.getBlockState(x, y, z);
                        while (isReplaceableSurface(chunk, x, y, z, state) && y > 1) {
                            chunk.setBlockState(x, y, z, Registries.BLOCK.get(baseId).getBlockState());
                            state = chunk.getBlockState(x, --y, z);
                        }
                }
            }
        }
    }

    private static boolean isReplaceableSurface(IChunk chunk, int x, int y, int z, BlockState state) {
        if (SNOW_LAYER.equals(state.getIdentifier())) {
            return state.getPropertyValue(HEIGHT) < HEIGHT.getMax() && chunk.getBlockState(x, y, z, 1).equals(BlockAir.STATE);
        }
        return state.toBlock().canBeReplaced();
    }

    protected void tryPlaceFeature(IChunk chunk, RandomSourceProvider random, BlockManager manager) {
        this.tryPlaceFeatureWithBounds(chunk, random, manager);
    }

    private BoundingBox tryPlaceFeatureWithBounds(IChunk chunk, RandomSourceProvider random, BlockManager manager) {
        PNXStructure template = FEATURES[random.nextInt(FEATURES.length)];
        int seed = random.nextInt();
        return this.placeFeatureWithBounds(template, chunk, seed, manager);
    }

    protected void placeFeature(PNXStructure template, IChunk chunk, int seed, BlockManager manager) {
        this.placeFeatureWithBounds(template, chunk, seed, manager);
    }

    private BoundingBox placeFeatureWithBounds(PNXStructure template, IChunk chunk, int seed, BlockManager manager) {
        NukkitRandom random = new NukkitRandom(seed);

        BlockVector3 size = new BlockVector3(template.getSizeX(), template.getSizeY(), template.getSizeZ());
        int x = random.nextBoundedInt(16 - size.getX());
        int z = random.nextBoundedInt(16 - size.getZ());
        int y = chunk.getHeightMap(x, z) - 1;
        if (y <= manager.getLevel().getMinHeight() + 1) {
            return null;
        }

        Position base = new Position((chunk.getX() << 4) + x, y, (chunk.getZ() << 4) + z, manager.getLevel());
        template.preparePlace(base, manager);
        switch (template.getName()) {
            case "pillager_outpost/feature_cage1",
                 "pillager_outpost/feature_cage2" -> manager.addHook(() -> {
                Entity entity = Entity.createEntity(Entity.IRON_GOLEM, base.add(3.5, 1, 3.5));
                if (entity != null) {
                    entity.setPersistent(true);
                    entity.spawnToAll();
                }
            });
            case "pillager_outpost/feature_cage_with_allays" -> manager.addHook(() -> {
                Entity entity = Entity.createEntity(Entity.ALLAY, base.add(4.5, 2, 4.5));
                if (entity != null) {
                    entity.setPersistent(true);
                    entity.spawnToAll();
                }
            });
        }
        fillBase(chunk, y, x, z, size.getX(), size.getZ());
        return structureBounds(base, template);
    }

    private static BoundingBox structureBounds(Position base, PNXStructure template) {
        return new BoundingBox(
                base.getFloorX(),
                base.getFloorY(),
                base.getFloorZ(),
                base.getFloorX() + template.getSizeX() - 1,
                base.getFloorY() + template.getSizeY() - 1,
                base.getFloorZ() + template.getSizeZ() - 1
        );
    }

    @Override
    public String name() {
        return NAME;
    }

    protected static class ChestPopulator extends RandomizableContainer {
        public ChestPopulator() {
            PoolBuilder pool1 = new PoolBuilder()
                    .register(new ItemEntry(Item.CROSSBOW, 1));
            this.pools.put(pool1.build(), new RollEntry(1, 0, pool1.getTotalWeight()));

            PoolBuilder pool2 = new PoolBuilder()
                    .register(new ItemEntry(Block.WHEAT, 0, 5, 3, 7))
                    .register(new ItemEntry(Item.POTATO, 0, 5, 2, 5))
                    .register(new ItemEntry(Item.CARROT, 0, 5, 3, 5));
            this.pools.put(pool2.build(), new RollEntry(3, 2, pool2.getTotalWeight()));

            PoolBuilder pool3 = new PoolBuilder()
                    .register(new ItemEntry(DARK_OAK_LOG, 0, 3, 2, 1));
            this.pools.put(pool3.build(), new RollEntry(3, 1, pool3.getTotalWeight()));

            PoolBuilder pool4 = new PoolBuilder()
                    .register(new ItemEntry(Item.EXPERIENCE_BOTTLE, 7))
                    .register(new ItemEntry(Item.STRING, 0, 6, 4))
                    .register(new ItemEntry(Item.ARROW, 0, 7, 2, 4))
                    .register(new ItemEntry(Block.TRIPWIRE_HOOK, 0, 3, 3))
                    .register(new ItemEntry(Item.IRON_INGOT, 0, 3, 3))
                    .register(new ItemEntry(Item.ENCHANTED_BOOK, 0,1, 1, 1, getDefaultEnchantments()));
            this.pools.put(pool4.build(), new RollEntry(3, 2, pool4.getTotalWeight()));
        }
    }
}
