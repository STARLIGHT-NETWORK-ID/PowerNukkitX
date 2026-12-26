package org.powernukkitx.level.generator.object.structures.jigsaw.village;

import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockAir;
import org.powernukkitx.block.BlockChest;
import org.powernukkitx.block.BlockDirt;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.block.BlockFlowingWater;
import org.powernukkitx.block.BlockJigsaw;
import org.powernukkitx.block.BlockLeaves;
import org.powernukkitx.block.BlockOakLeaves;
import org.powernukkitx.block.BlockOakLog;
import org.powernukkitx.block.BlockSnow;
import org.powernukkitx.block.BlockSnowLayer;
import org.powernukkitx.block.BlockState;
import org.powernukkitx.block.BlockUnknown;
import org.powernukkitx.block.property.CommonBlockProperties;
import org.powernukkitx.blockentity.BlockEntity;
import org.powernukkitx.blockentity.BlockEntityChest;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityID;
import org.powernukkitx.entity.passive.EntityCat;
import org.powernukkitx.entity.passive.EntitySheep;
import org.powernukkitx.entity.passive.EntityVillagerV2;
import org.powernukkitx.inventory.Inventory;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemID;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Position;
import org.powernukkitx.level.format.Chunk;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.generator.ChunkGenerationState;
import org.powernukkitx.level.generator.biome.OverworldBiomePicker;
import org.powernukkitx.level.generator.object.BlockManager;
import org.powernukkitx.level.generator.object.ObjectSavannaTree;
import org.powernukkitx.level.generator.object.RandomizableContainer;
import org.powernukkitx.level.generator.object.structures.StructureHelper;
import org.powernukkitx.level.generator.object.structures.jigsaw.Beardifier;
import org.powernukkitx.level.generator.object.structures.jigsaw.JigsawStructure;
import org.powernukkitx.level.generator.object.structures.jigsaw.pool.StructurePool;
import org.powernukkitx.level.generator.object.structures.jigsaw.pool.StructurePoolCollection;
import org.powernukkitx.level.generator.object.structures.utils.BoundingBox;
import org.powernukkitx.level.generator.holder.NormalObjectHolder;
import org.powernukkitx.level.generator.noise.minecraft.noise.NormalNoise;
import org.powernukkitx.level.structure.PNXStructure;
import org.powernukkitx.math.BlockFace;
import org.powernukkitx.math.BlockVector3;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.ListTag;
import org.powernukkitx.registry.Registries;
import org.powernukkitx.utils.DyeColor;
import org.powernukkitx.utils.random.RandomSourceProvider;
import org.powernukkitx.utils.random.Xoroshiro128;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import org.cloudburstmc.protocol.bedrock.data.biome.BiomeDefinitionChunkGenData;
import org.cloudburstmc.protocol.bedrock.data.biome.BiomeSurfaceMaterialAdjustmentData;
import org.cloudburstmc.protocol.bedrock.data.biome.BiomeSurfaceMaterialData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.powernukkitx.block.BlockID.*;

/**
 * Villages for PowerNukkitX
 * @author Buddelbubi
 */
public abstract class VillageStructure extends JigsawStructure {

    private static final double BEARD_THRESHOLD = 0.03;
    private static final double BEARD_CARVE_THRESHOLD = 0.08;
    private static final int VILLAGE_CHEST_SLOTS = 27;
    private static final Object2ObjectMap<String, String> VILLAGE_LOOT_CATEGORY_LOOKUP;
    private static final ThreadLocal<Map<BlockVector3, RandomizableContainer>> PENDING_CHEST_LOOT =
            ThreadLocal.withInitial(HashMap::new);
    private static final ThreadLocal<List<VillageMobSpawn>> PENDING_VILLAGE_MOBS =
            ThreadLocal.withInitial(ArrayList::new);
    private static final ThreadLocal<List<VillageTreeSpawn>> PENDING_VILLAGE_TREES =
            ThreadLocal.withInitial(ArrayList::new);

    private record VillageMobSpawn(String entityId, int x, int y, int z, boolean baby, boolean nitwit, boolean persistent, int variant) {
    }

    private record VillageTreeSpawn(int x, int y, int z, boolean acacia) {
    }

    protected static void registerCommonPools(StructurePoolCollection collection) {
        collection.put("village/common/animals", new StructurePool(
                "village/common/animals",
                new StructurePool.Entry("village/common/animals/cows_1", 7),
                new StructurePool.Entry("village/common/animals/pigs_1", 7),
                new StructurePool.Entry("village/common/animals/horses_1", 1),
                new StructurePool.Entry("village/common/animals/horses_2", 1),
                new StructurePool.Entry("village/common/animals/horses_3", 1),
                new StructurePool.Entry("village/common/animals/horses_4", 1),
                new StructurePool.Entry("village/common/animals/horses_5", 1),
                new StructurePool.Entry("village/common/animals/sheep_1", 1),
                new StructurePool.Entry("village/common/animals/sheep_2", 1)
        ));

        collection.put("village/common/sheep", new StructurePool(
                "village/common/sheep",
                new StructurePool.Entry("village/common/animals/sheep_1", 1),
                new StructurePool.Entry("village/common/animals/sheep_2", 1)
        ));

        collection.put("village/common/cats", new StructurePool(
                "village/common/cats",
                new StructurePool.Entry("village/common/animals/cat_black", 1),
                new StructurePool.Entry("village/common/animals/cat_british", 1),
                new StructurePool.Entry("village/common/animals/cat_calico", 1),
                new StructurePool.Entry("village/common/animals/cat_persian", 1),
                new StructurePool.Entry("village/common/animals/cat_ragdoll", 1),
                new StructurePool.Entry("village/common/animals/cat_red", 1),
                new StructurePool.Entry("village/common/animals/cat_siamese", 1),
                new StructurePool.Entry("village/common/animals/cat_tabby", 1),
                new StructurePool.Entry("village/common/animals/cat_white", 1),
                new StructurePool.Entry("village/common/animals/cat_jellie", 1)
        ));

        collection.put("village/common/butcher_animals", new StructurePool(
                "village/common/butcher_animals",
                new StructurePool.Entry("village/common/animals/cows_1", 3),
                new StructurePool.Entry("village/common/animals/pigs_1", 3),
                new StructurePool.Entry("village/common/animals/sheep_1", 1),
                new StructurePool.Entry("village/common/animals/sheep_2", 1)
        ));

        collection.put("village/common/iron_golem", new StructurePool(
                "village/common/iron_golem",
                new StructurePool.Entry("village/common/iron_golem", 1)
        ));

        collection.put("village/common/well_bottoms", new StructurePool(
                "village/common/well_bottoms",
                new StructurePool.Entry("village/common/well_bottom", 1)
        ));
    }

    protected EntityVillagerV2.Clothing getVillageClothing() {
        return EntityVillagerV2.Clothing.PLAINS;
    }

    static {
        VILLAGE_LOOT_CATEGORY_LOOKUP = new Object2ObjectArrayMap<>();
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("armorer", "armorer");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("butcher", "butcher");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("cartographer", "cartographer");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("fisher", "fisher");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("fletcher", "fletcher");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("mason", "mason");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("shepherd", "shepherd");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("tannery", "tannery");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("temple", "temple");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("tool_smith", "toolsmith");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("toolsmith", "toolsmith");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("weapon_smith", "weaponsmith");
        VILLAGE_LOOT_CATEGORY_LOOKUP.put("weaponsmith", "weaponsmith");
    }

    @Override
    protected void postProcessStructure(StructureHelper helper) {
        List<Block> placedBlocks = new ArrayList<>(helper.getBlocks());
        Level level = helper.getLevel();
        Map<BlockVector3, RandomizableContainer> pendingChests = PENDING_CHEST_LOOT.get();
        Map<BlockVector3, RandomizableContainer> lootSnapshot = pendingChests.isEmpty() ? Map.of() : new HashMap<>(pendingChests);
        pendingChests.clear();

        List<VillageMobSpawn> pendingMobs = PENDING_VILLAGE_MOBS.get();
        List<VillageMobSpawn> mobSnapshot = pendingMobs.isEmpty() ? List.of() : new ArrayList<>(pendingMobs);
        pendingMobs.clear();

        List<VillageTreeSpawn> pendingTrees = PENDING_VILLAGE_TREES.get();
        List<VillageTreeSpawn> treeSnapshot = pendingTrees.isEmpty() ? List.of() : new ArrayList<>(pendingTrees);
        pendingTrees.clear();

        // Queue pre-populated Chest BlockEntity NBT via BlockManager so loot survives deferred chunks
        // (NEEDS_INSTATICKING) as well as already-finalized chunks.
        for (Map.Entry<BlockVector3, RandomizableContainer> entry : lootSnapshot.entrySet()) {
            BlockVector3 pos = entry.getKey();
            ListTag<CompoundTag> itemsTag = entry.getValue().createItemsTag(
                    VILLAGE_CHEST_SLOTS,
                    createVillageLootRandom(level, pos)
            );
            CompoundTag chestNbt = new CompoundTag()
                    .putString("id", BlockEntity.CHEST)
                    .putInt("x", pos.getX())
                    .putInt("y", pos.getY())
                    .putInt("z", pos.getZ())
                    .putList("Items", itemsTag);
            helper.queueBlockEntityAfterApply(chestNbt);
        }

        helper.applySubChunkUpdate();

        placedBlocks.stream()
            .filter(BlockUnknown.class::isInstance)
            .forEach(block -> level.setBlock(block, BlockAir.STATE.toBlock(block), true, true));

        if (!treeSnapshot.isEmpty()) {
            BlockManager treeManager = new BlockManager(level);
            for (VillageTreeSpawn tree : treeSnapshot) {
                placeVillageTree(level, treeManager, tree);
            }
            treeManager.applySubChunkUpdate();
        }

        int villagerCount = 0;
        int golemCount = 0;
        double villagerSumX = 0;
        double villagerSumZ = 0;
        EntityVillagerV2.Clothing villageClothing = getVillageClothing();

        for (VillageMobSpawn spawn : mobSnapshot) {
            IChunk chunk = level.getChunk(spawn.x() >> 4, spawn.z() >> 4, true);
            int entityHeight = (EntityID.IRON_GOLEM.equals(spawn.entityId()) || EntityID.CAMEL.equals(spawn.entityId())) ? 3 : 2;
            int safeY = findSafeSpawnY(level, spawn.x(), spawn.y(), spawn.z(), entityHeight);
            CompoundTag nbt = Entity.getDefaultNBT(new Vector3(spawn.x() + 0.5, safeY, spawn.z() + 0.5));
            if (EntityID.VILLAGER_V2.equals(spawn.entityId()) || EntityID.ZOMBIE_VILLAGER_V2.equals(spawn.entityId())) {
                nbt.putInt("clothing", villageClothing.ordinal());
            }
            if (spawn.persistent()) {
                nbt.putBoolean("Persistent", true);
            }
            Entity entity = Entity.createEntity(spawn.entityId(), chunk, nbt);
            if (entity == null) {
                continue;
            }
            if (spawn.baby()) {
                entity.setBaby(true);
            }
            if (spawn.nitwit() && entity instanceof EntityVillagerV2 villager) {
                villager.setProfession(14, true);
            }
            if (spawn.variant() >= 0) {
                if (entity instanceof EntityCat cat) {
                    cat.setVariant(spawn.variant());
                } else if (entity instanceof EntitySheep sheep) {
                    sheep.setColor(spawn.variant());
                }
            }
            if (spawn.persistent()) {
                entity.setPersistent(true);
            }
            entity.spawnToAll();

            if (EntityID.VILLAGER_V2.equals(spawn.entityId())) {
                villagerCount++;
                villagerSumX += spawn.x();
                villagerSumZ += spawn.z();
            } else if (EntityID.IRON_GOLEM.equals(spawn.entityId())) {
                golemCount++;
            }
        }

        for (Block block : placedBlocks) {
            if (!(block instanceof BlockJigsaw)) {
                continue;
            }
            level.setBlock(block, BlockAir.STATE.toBlock(block), true, true);
            helper.setBlockStateAt(
                    block.getFloorX() - helper.getOrigin().getX(),
                    block.getFloorY() - helper.getOrigin().getY(),
                    block.getFloorZ() - helper.getOrigin().getZ(),
                    BlockAir.STATE
            );
            int spawnX = block.getFloorX();
            int spawnZ = block.getFloorZ();
            int safeY = findSafeSpawnY(level, spawnX, block.getFloorY(), spawnZ, 2);
            Entity villager = Entity.createEntity(
                Entity.VILLAGER_V2,
                new Position(spawnX + 0.5, safeY, spawnZ + 0.5, level)
            );
            if (villager != null) {
                villager.setPersistent(true);
                villager.spawnToAll();
            }
            villagerSumX += spawnX;
            villagerSumZ += spawnZ;
            villagerCount++;
        }

        if (villagerCount > 0 && golemCount == 0) {
            int centerX = (int) (villagerSumX / villagerCount);
            int centerZ = (int) (villagerSumZ / villagerCount);
            level.getChunk(centerX >> 4, centerZ >> 4, true);
            int baseY = level.getHighestBlockAt(centerX, centerZ) + 1;
            if (baseY <= level.getMinHeight() + 1) {
                baseY = helper.getOrigin().getY() + 1;
            }
            int golemY = findSafeSpawnY(level, centerX, baseY, centerZ, 3);
            Entity golem = Entity.createEntity(EntityID.IRON_GOLEM,
                new Position(centerX + 0.5, golemY, centerZ + 0.5, level));
            if (golem != null) {
                golem.setPersistent(true);
                golem.spawnToAll();
            }
        }

        helper.applySubChunkUpdate();
    }

    @Override
    protected void postProcessStructure(
            StructureHelper helper,
            List<Beardifier.TerrainAdaptationPiece> terrainAdaptationPieces
    ) {
        applyBiomeSurfaceBeardification(helper, terrainAdaptationPieces);
        postProcessStructure(helper);
    }

    @Override
    protected void postProcessStructurePiece(String structureName, BlockManager blockManager, PNXStructure.Jigsaw[] jigsaws) {
        if (registerVillageMobSpawn(structureName, jigsaws)) {
            return;
        }
        if (isDecorPiece(structureName)) {
            shiftWholePieceToTerrain(blockManager, jigsaws);
            int lampHeightOffset = getLampHeightOffset(structureName);
            if (lampHeightOffset != 0) {
                shiftWholePiece(blockManager, jigsaws, lampHeightOffset);
            }
            for(Block block : blockManager.getBlocks()) {
                if(block.isAir()) blockManager.unsetBlockStateAt(block);
            }
            return;
        }
        if (structureName.contains("/streets/") || structureName.contains("/terminators/")) {
            adaptStreetColumnsToTerrain(blockManager, jigsaws);
            return;
        }
        registerVillageTreeJigsaws(jigsaws);
        registerVillageChestLoot(structureName, blockManager);
    }

    protected void registerVillageTreeJigsaws(PNXStructure.Jigsaw[] jigsaws) {
        if (jigsaws == null || jigsaws.length == 0) {
            return;
        }
        List<VillageTreeSpawn> pendingTrees = PENDING_VILLAGE_TREES.get();
        for (PNXStructure.Jigsaw jigsaw : jigsaws) {
            if (jigsaw == null || jigsaw.getPool() == null) {
                continue;
            }
            String pool = jigsaw.getPool();
            if (pool.endsWith("village/plains/trees")) {
                pendingTrees.add(new VillageTreeSpawn(jigsaw.getX(), jigsaw.getY() + 1, jigsaw.getZ(), false));
            } else if (pool.endsWith("village/savanna/trees")) {
                pendingTrees.add(new VillageTreeSpawn(jigsaw.getX(), jigsaw.getY() + 1, jigsaw.getZ(), true));
            }
        }
    }

    private void placeVillageTree(Level level, BlockManager manager, VillageTreeSpawn tree) {
        int x = tree.x();
        int y = tree.y();
        int z = tree.z();
        level.getChunk(x >> 4, z >> 4, true);
        RandomSourceProvider rand = createVillageLootRandom(level, new BlockVector3(x, y, z));
        if (tree.acacia()) {
            if (!level.getBlock(x, y - 1, z).getId().equals(BlockID.GRASS_BLOCK)
                    && !level.getBlock(x, y - 1, z).getId().equals(BlockID.DIRT)) {
                manager.setBlockStateAt(x, y - 1, z, BlockDirt.PROPERTIES.getDefaultState());
            }
            new ObjectSavannaTree().generate(manager, rand, new Vector3(x, y, z));
            return;
        }
        int height = 4 + rand.nextExclusiveInt(3);
        BlockState log = BlockOakLog.PROPERTIES.getBlockState(CommonBlockProperties.PILLAR_AXIS.createValue(BlockFace.Axis.Y));
        BlockState leaves = BlockOakLeaves.PROPERTIES.getDefaultState();
        for (int dy = 0; dy <= height; dy++) {
            Block existing = level.getBlock(x, y + dy, z);
            if (existing.isSolid() && !(existing instanceof BlockLeaves)) {
                return;
            }
        }
        manager.setBlockStateAt(x, y - 1, z, BlockDirt.PROPERTIES.getDefaultState());
        for (int dy = y + height - 3; dy <= y + height; dy++) {
            int offset = dy - (y + height);
            int radius = 1 - offset / 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) == radius && Math.abs(dz) == radius
                            && (offset == 0 || rand.nextExclusiveInt(2) == 0)) {
                        continue;
                    }
                    Block cur = level.getBlock(x + dx, dy, z + dz);
                    if (cur.isAir() || cur instanceof BlockLeaves) {
                        manager.setBlockStateAt(x + dx, dy, z + dz, leaves);
                    }
                }
            }
        }
        for (int dy = 0; dy < height; dy++) {
            manager.setBlockStateAt(x, y + dy, z, log);
        }
    }

    protected boolean registerVillageMobSpawn(String structureName, PNXStructure.Jigsaw[] jigsaws) {
        if (jigsaws == null || jigsaws.length == 0) {
            return false;
        }
        String entityId;
        boolean baby = false;
        boolean nitwit = false;
        boolean persistent = true;
        int variant = -1;

        if (structureName.contains("/zombie/villagers/")) {
            entityId = EntityID.ZOMBIE_VILLAGER_V2;
        } else if (structureName.contains("/villagers/")) {
            entityId = EntityID.VILLAGER_V2;
            baby = structureName.endsWith("/baby");
            nitwit = structureName.endsWith("/nitwit");
        } else if (structureName.endsWith("/iron_golem")) {
            entityId = EntityID.IRON_GOLEM;
        } else if (structureName.endsWith("/camel_spawn")) {
            entityId = EntityID.CAMEL;
        } else if (structureName.contains("/animals/")) {
            if (structureName.contains("cows_")) {
                entityId = EntityID.COW;
            } else if (structureName.contains("pigs_")) {
                entityId = EntityID.PIG;
            } else if (structureName.contains("horses_")) {
                entityId = EntityID.HORSE;
            } else if (structureName.contains("sheep_")) {
                entityId = EntityID.SHEEP;
                if (structureName.endsWith("sheep_1")) {
                    variant = DyeColor.WHITE.getWoolData();
                }
            } else if (structureName.contains("cat_")) {
                entityId = EntityID.CAT;
                variant = resolveVillageCatVariant(structureName);
            } else {
                return false;
            }
        } else {
            return false;
        }

        PNXStructure.Jigsaw anchor = jigsaws[0];
        if (anchor != null) {
            PENDING_VILLAGE_MOBS.get().add(new VillageMobSpawn(
                    entityId, anchor.getX(), anchor.getY(), anchor.getZ(), baby, nitwit, persistent, variant
            ));
        }
        return true;
    }

    private static int resolveVillageCatVariant(String structureName) {
        if (structureName.endsWith("cat_white")) return 0;
        if (structureName.endsWith("cat_black")) return 9;
        if (structureName.endsWith("cat_red")) return 2;
        if (structureName.endsWith("cat_siamese")) return 3;
        if (structureName.endsWith("cat_british")) return 4;
        if (structureName.endsWith("cat_calico")) return 5;
        if (structureName.endsWith("cat_persian")) return 6;
        if (structureName.endsWith("cat_ragdoll")) return 7;
        if (structureName.endsWith("cat_tabby")) return 8;
        if (structureName.endsWith("cat_jellie")) return 10;
        return -1;
    }

    protected void registerVillageChestLoot(String structureName, BlockManager blockManager) {
        RandomizableContainer loot = resolveVillageChestLoot(structureName);
        if (loot == null) {
            loot = getDefaultHouseLoot();
        }
        if (loot == null) {
            return;
        }
        Map<BlockVector3, RandomizableContainer> pending = PENDING_CHEST_LOOT.get();
        for (Block block : blockManager.getBlocks()) {
            if (block instanceof BlockChest) {
                pending.put(block.asBlockVector3(), loot);
            }
        }
    }

    protected RandomizableContainer getDefaultHouseLoot() {
        return VillageChestLoot.PLAINS_HOUSE;
    }

    protected RandomizableContainer resolveVillageChestLoot(String structureName) {
        String lootCategory = getVillageLootCategory(structureName);
        if (lootCategory == null) {
            return null;
        }
        return switch (lootCategory) {
            case "armorer" -> VillageChestLoot.ARMORER;
            case "butcher" -> VillageChestLoot.BUTCHER;
            case "cartographer" -> VillageChestLoot.CARTOGRAPHER;
            case "fisher" -> VillageChestLoot.FISHER;
            case "fletcher" -> VillageChestLoot.FLETCHER;
            case "mason" -> VillageChestLoot.MASON;
            case "shepherd" -> VillageChestLoot.SHEPHERD;
            case "tannery" -> VillageChestLoot.TANNERY;
            case "temple" -> VillageChestLoot.TEMPLE;
            case "toolsmith" -> VillageChestLoot.TOOLSMITH;
            case "weaponsmith" -> VillageChestLoot.WEAPONSMITH;
            default -> null;
        };
    }

    protected String getVillageLootCategory(String structureName) {
        for (Map.Entry<String, String> entry : VILLAGE_LOOT_CATEGORY_LOOKUP.object2ObjectEntrySet()) {
            if (structureName.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    protected boolean isGenericVillageHouse(String structureName, String biome) {
        return structureName.contains("/houses/" + biome + "_small_house_")
            || structureName.contains("/houses/" + biome + "_medium_house_")
            || structureName.contains("/houses/" + biome + "_big_house_");
    }

    protected void populatePendingChestLoot(Level level) {
        Map<BlockVector3, RandomizableContainer> pending = PENDING_CHEST_LOOT.get();
        populatePendingChestLoot(level, pending);
        pending.clear();
    }

    protected void populatePendingChestLoot(Level level, Map<BlockVector3, RandomizableContainer> pending) {
        for (Map.Entry<BlockVector3, RandomizableContainer> entry : pending.entrySet()) {
            BlockVector3 pos = entry.getKey();
            Block block = level.getBlock(pos.getX(), pos.getY(), pos.getZ());
            if (!(block instanceof BlockChest chest)) {
                continue;
            }
            BlockEntityChest blockEntity = chest.getOrCreateBlockEntity();
            Inventory inventory = blockEntity.getInventory();
            inventory.clearAll();
            entry.getValue().create(inventory, createVillageLootRandom(level, pos));
        }
    }

    protected RandomSourceProvider createVillageLootRandom(Level level, BlockVector3 pos) {
        long seed = level.getSeed();
        seed ^= 0x9E3779B97F4A7C15L * pos.getX();
        seed ^= 0xC2B2AE3D27D4EB4FL * pos.getY();
        seed ^= 0x165667B19E3779F9L * pos.getZ();
        return new Xoroshiro128(seed);
    }

    @Override
    protected boolean strictlyIntersects(BoundingBox first, BoundingBox second) {
        return first.x1 >= second.x0 && first.x0 <= second.x1
                && first.z1 >= second.z0 && first.z0 <= second.z1;
    }

    protected int getLampHeightOffset(String structureName) {
        return 0;
    }

    protected boolean isDecorPiece(String structureName) {
        return structureName.contains("lamp") || structureName.contains("_decoration_");
    }

    protected boolean isMobPiece(String structureName) {
        return structureName.contains("/villagers/")
                || structureName.contains("/animals/")
                || structureName.endsWith("/iron_golem")
                || structureName.endsWith("/camel_spawn");
    }

    @Override
    protected boolean isNonCollidingPiece(String structureName) {
        return isMobPiece(structureName);
    }

    @Override
    protected boolean isLeafExpansionPool(String poolKey) {
        return poolKey.endsWith("/villagers")
                || poolKey.equals("village/common/animals")
                || poolKey.equals("village/common/sheep")
                || poolKey.equals("village/common/butcher_animals")
                || poolKey.equals("village/common/cats")
                || poolKey.equals("village/common/iron_golem")
                || poolKey.equals("village/desert/camel");
    }

    @Override
    protected boolean appliesTerrainAdaptation(String structureName) {
        return !isDecorPiece(structureName)
                && !isMobPiece(structureName)
                && !structureName.contains("/streets/")
                && !structureName.contains("/terminators/");
    }

    protected void shiftWholePieceToTerrain(BlockManager blockManager, PNXStructure.Jigsaw[] jigsaws) {
        List<Block> blocks = new ArrayList<>(blockManager.getBlocks());
        if (blocks.isEmpty()) {
            return;
        }

        Block anchor = blocks.stream()
            .filter(block -> !(block instanceof BlockJigsaw))
            .min(Comparator.comparingInt(Vector3::getFloorY))
            .orElse(blocks.getFirst());

        int targetY = getPlacementY(blockManager.getLevel(), anchor.getFloorX(), anchor.getFloorZ());
        int deltaY = targetY - anchor.getFloorY();
        if (deltaY == 0) {
            return;
        }

        shiftWholePiece(blockManager, jigsaws, deltaY);
    }

    protected void shiftWholePiece(BlockManager blockManager, PNXStructure.Jigsaw[] jigsaws, int deltaY) {
        List<Block> blocks = new ArrayList<>(blockManager.getBlocks());
        for (Block block : blocks) {
            blockManager.unsetBlockStateAt(block);
        }
        for (Block block : blocks) {
            if (block instanceof BlockJigsaw) {
                continue;
            }
            blockManager.setBlockStateAt(block.getFloorX(), block.getFloorY() + deltaY, block.getFloorZ(), block.getBlockState());
        }
        for (PNXStructure.Jigsaw jigsaw : jigsaws) {
            jigsaw.y += deltaY;
        }
    }

    protected void adaptStreetColumnsToTerrain(BlockManager blockManager, PNXStructure.Jigsaw[] jigsaws) {
        Level level = blockManager.getLevel();
        Map<Long, Integer> columnHeights = new HashMap<>();
        for (Block block : blockManager.getBlocks()) {
            if (block instanceof BlockJigsaw) {
                blockManager.unsetBlockStateAt(block);
                continue;
            }
            int height = resolveStreetColumnHeight(level, block.getFloorX(), block.getFloorZ(), block.getFloorY() - 1);
            columnHeights.put(columnKey(block.getFloorX(), block.getFloorZ()), height);
            blockManager.unsetBlockStateAt(block);
            if (isStreet(block)) {
                if (!blockManager.isCached(new BlockVector3(block.getFloorX(), height + 1, block.getFloorZ()))) {
                    blockManager.setBlockStateAt(block.getFloorX(), height + 1, block.getFloorZ(), BlockAir.STATE);
                    blockManager.setBlockStateAt(block.getFloorX(), height + 2, block.getFloorZ(), BlockAir.STATE);
                }
                blockManager.setBlockStateAt(block.getFloorX(), height, block.getFloorZ(), block.getBlockState());
            }
        }

        for (PNXStructure.Jigsaw jigsaw : jigsaws) {
            Integer height = columnHeights.get(columnKey(jigsaw.x, jigsaw.z));
            if (height == null) {
                height = resolveStreetColumnHeight(level, jigsaw.x, jigsaw.z, jigsaw.y - 1);
            }
            jigsaw.y = height + 1;
        }
    }

    private int resolveStreetColumnHeight(Level level, int x, int z, int fallbackY) {
        IChunk chunk = level.getChunk(x >> 4, z >> 4, false);
        if (chunk != null && (!(chunk instanceof Chunk concreteChunk)
                || concreteChunk.getGenerationState() != ChunkGenerationState.NEEDS_GENERATION)) {
            return getPlacementY(level, x, z) - 1;
        }
        if (level.getBiomePicker() instanceof OverworldBiomePicker picker) {
            return picker.predictSurfaceHeight(x, z);
        }
        return fallbackY;
    }

    protected long columnKey(int x, int z) {
        return (((long) x) << 32) | (z & 0xffffffffL);
    }

    private void applyBiomeSurfaceBeardification(
            StructureHelper helper,
            List<Beardifier.TerrainAdaptationPiece> terrainAdaptationPieces
    ) {
        Beardifier.applyBeardBoxSurfaceWithCarve(
                helper,
                terrainAdaptationPieces,
                this::getBiomeSurfaceMaterials,
                BEARD_CARVE_THRESHOLD,
                BEARD_THRESHOLD
        );
    }

    private Beardifier.SurfaceMaterials getBiomeSurfaceMaterials(Level level, int x, int y, int z) {
        var biomeDefinition = Registries.BIOME.get(level.getBiomeId(x, y, z)).second();
        BiomeDefinitionChunkGenData chunkGenData = biomeDefinition == null ? null : biomeDefinition.getChunkGenData();
        var surfaceBuilder = chunkGenData == null ? null : chunkGenData.getSurfaceBuilderData();
        BiomeSurfaceMaterialData surface = surfaceBuilder == null ? null : surfaceBuilder.getSurfaceMaterial();
        if (surface == null || surface.getTopBlock() == null || surface.getMidBlock() == null) {
            return null;
        }

        int topRuntimeId = surface.getTopBlock().getRuntimeId();
        int midRuntimeId = surface.getMidBlock().getRuntimeId();
        BiomeSurfaceMaterialAdjustmentData adjustment = chunkGenData.getSurfaceMaterialAdjustment();
        if (adjustment != null && level.getGeneratorObjectHolder() instanceof NormalObjectHolder holder) {
            NormalNoise noise = holder.getSurfaceHolder().getNoise();
            float value = noise.getValue(x, 0, z);
            for (var element : adjustment.getBiomeElements()) {
                if (value < element.getNoiseUpperBound() && value > element.getNoiseLowerBound()) {
                    int adjustedTop = element.getAdjustedMaterials().getTopBlock().getRuntimeId();
                    int adjustedMid = element.getAdjustedMaterials().getMidBlock().getRuntimeId();
                    if (adjustedTop != -1) {
                        topRuntimeId = adjustedTop;
                    }
                    if (adjustedMid != -1) {
                        midRuntimeId = adjustedMid;
                    }
                }
            }
        }
        return new Beardifier.SurfaceMaterials(
                Registries.BLOCKSTATE.get(topRuntimeId), Registries.BLOCKSTATE.get(midRuntimeId));
    }

    protected int getTerrainY(Level level, int x, int z) {
        int height = level.getHeightMap(x, z);
        while (height > level.getMinHeight()
            && (isReplaceableTerrainCover(level.getBlock(x, height, z))
            || level.getBlock(x, height, z).canBeReplaced()
            || level.getBlock(x, height, z).isTransparent())) {
            height--;
        }
        return height;
    }

    protected int getPlacementY(Level level, int x, int z) {
        int height = level.getHeightMap(x, z) - 1;
        Block topBlock = level.getBlock(x, height, z);
        if (topBlock instanceof BlockFlowingWater || topBlock.isWaterLogged()) {
            return height + 1;
        }
        return getTerrainY(level, x, z) + 1;
    }

    private int findSafeSpawnY(Level level, int x, int startY, int z, int entityHeight) {
        outer:
        for (int y = startY; y <= startY + 16; y++) {
            for (int dy = 0; dy < entityHeight; dy++) {
                if (level.getBlock(x, y + dy, z).isSolid()) continue outer;
            }
            return y;
        }
        return startY;
    }

    protected boolean isReplaceableTerrainCover(Block block) {
        return block instanceof BlockSnow || block instanceof BlockSnowLayer;
    }

    protected boolean isStreet(Block block) {
        return switch (block.getId()) {
            case GRASS_PATH,
                 GRASS_BLOCK -> true;
            default -> false;
        };
    }

    @Override
    protected int getMaxDepth() {
        return 7;
    }

    protected static class VillageChestLoot extends RandomizableContainer {
        static final VillageChestLoot ARMORER = create(false, 1, 5,
            item(ItemID.IRON_INGOT, 0, 3, 1, 2),
            item(ItemID.BREAD, 0, 4, 1, 4),
            item(ItemID.IRON_HELMET, 1),
            item(ItemID.EMERALD, 1)
        );
        static final VillageChestLoot BUTCHER = create(false, 1, 5,
            item(ItemID.EMERALD, 1),
            item(ItemID.PORKCHOP, 0, 3, 1, 6),
            item(WHEAT, 0, 3, 1, 6),
            item(ItemID.BEEF, 0, 3, 1, 6),
            item(ItemID.MUTTON, 0, 3, 1, 6),
            item(ItemID.COAL, 0, 3, 1, 3)
        );
        static final VillageChestLoot CARTOGRAPHER = create(true, 1, 5,
            item(ItemID.EMPTY_MAP, 0, 3, 1, 10),
            item(ItemID.PAPER, 0, 5, 1, 15),
            item(ItemID.COMPASS, 0, 1, 1, 5),
            item(ItemID.BREAD, 0, 4, 1, 15),
            item(BlockID.OAK_SAPLING, 0, 2, 1, 5)
        );
        static final VillageChestLoot DESERT_HOUSE = create(true, 3, 8,
            item(ItemID.CLAY_BALL, 1),
            item(ItemID.GREEN_DYE, 0, 1, 1, 1),
            item(CACTUS, 0, 4, 1, 10),
            item(WHEAT, 0, 7, 1, 10),
            item(ItemID.BREAD, 0, 4, 1, 10),
            item(ItemID.BOOK, 1),
            item(DEADBUSH, 0, 3, 1, 2),
            item(ItemID.EMERALD, 0, 3, 1, 1)
        );
        static final VillageChestLoot FISHER = create(false, 1, 5,
            item(ItemID.COD, 0, 3, 1, 2),
            item(ItemID.SALMON, 0, 3, 1, 1),
            item(ItemID.WATER_BUCKET, 0, 1, 1, 1),
            item(BlockID.BARREL, 0, 3, 1, 1),
            item(ItemID.WHEAT_SEEDS, 0, 3, 1, 3),
            item(ItemID.EMERALD, 0, 1, 1, 2),
            item(ItemID.COAL, 0, 3, 1, 6),
            item(ItemID.FISHING_ROD, 0, 1, 1, 1)
        );
        static final VillageChestLoot FLETCHER = create(false, 1, 5,
            item(ItemID.EMERALD, 1),
            item(ItemID.ARROW, 0, 3, 1, 2),
            item(ItemID.FEATHER, 0, 3, 1, 6),
            item(ItemID.EGG, 0, 3, 1, 2),
            item(ItemID.FLINT, 0, 3, 1, 6),
            item(ItemID.STICK, 0, 3, 1, 6)
        );
        static final VillageChestLoot MASON = create(false, 1, 5,
            item(ItemID.CLAY_BALL, 0, 3, 1, 1),
            item(BlockID.FLOWER_POT, 1),
            item(STONE, 0, 1, 1, 2),
            item(STONE_BRICKS, 0, 1, 1, 2),
            item(ItemID.BREAD, 0, 4, 1, 4),
            item(ItemID.YELLOW_DYE, 1),
            item(SMOOTH_STONE, 1),
            item(ItemID.EMERALD, 1)
        );
        static final VillageChestLoot PLAINS_HOUSE = create(true, 3, 8,
            item(ItemID.GOLD_NUGGET, 0, 3, 1, 1),
            item(DANDELION, 0, 1, 1, 2),
            item(POPPY, 1),
            item(ItemID.POTATO, 0, 7, 1, 10),
            item(ItemID.BREAD, 0, 4, 1, 10),
            item(ItemID.APPLE, 0, 5, 1, 10),
            item(ItemID.BOOK, 1),
            item(ItemID.FEATHER, 1),
            item(ItemID.EMERALD, 0, 4, 1, 2),
            item(BlockID.OAK_SAPLING, 0, 2, 1, 5)
        );
        static final VillageChestLoot SAVANNA_HOUSE = create(true, 3, 8,
            item(ItemID.GOLD_NUGGET, 0, 3, 1, 1),
            item(SHORT_GRASS, 0, 1, 1, 5),
            item(TALL_GRASS, 0, 1, 1, 5),
            item(ItemID.BREAD, 0, 4, 1, 10),
            item(ItemID.WHEAT_SEEDS, 0, 5, 1, 10),
            item(ItemID.EMERALD, 0, 4, 1, 2),
            item(ACACIA_SAPLING, 0, 2, 1, 10),
            item(ItemID.SADDLE, 1),
            item(TORCH, 0, 2, 1, 1),
            item(ItemID.BUCKET, 1)
        );
        static final VillageChestLoot SHEPHERD = create(false, 1, 5,
            item(WHITE_WOOL, 0, 8, 1, 6),
            item(BlockID.BLACK_WOOL, 0, 3, 1, 3),
            item(BlockID.GRAY_WOOL, 0, 3, 1, 2),
            item(BROWN_WOOL, 0, 3, 1, 2),
            item(LIGHT_GRAY_WOOL, 0, 3, 1, 2),
            item(ItemID.EMERALD, 1),
            item(ItemID.SHEARS, 1),
            item(WHEAT, 0, 6, 1, 6)
        );
        static final VillageChestLoot SNOWY_HOUSE = create(true, 3, 8,
            item(BLUE_ICE, 1),
            item(SNOW, 0, 1, 1, 4),
            item(ItemID.POTATO, 0, 7, 1, 10),
            item(ItemID.BREAD, 0, 4, 1, 10),
            item(ItemID.BEETROOT_SEEDS, 0, 5, 1, 10),
            item(ItemID.BEETROOT_SOUP, 1),
            item(BlockID.FURNACE, 1),
            item(ItemID.EMERALD, 0, 4, 1, 1),
            item(ItemID.SNOWBALL, 0, 7, 1, 10),
            item(ItemID.COAL, 0, 4, 1, 5)
        );
        static final VillageChestLoot TAIGA_HOUSE = create(true, 3, 8,
            item(ItemID.IRON_NUGGET, 0, 5, 1, 1),
            item(FERN, 0, 1, 1, 2),
            item(LARGE_FERN, 0, 1, 1, 2),
            item(ItemID.POTATO, 0, 7, 1, 10),
            item(ItemID.BREAD, 0, 4, 1, 10),
            item(ItemID.PUMPKIN_SEEDS, 0, 5, 1, 5),
            item(ItemID.PUMPKIN_PIE, 1),
            item(ItemID.EMERALD, 0, 4, 1, 2),
            item(SPRUCE_SAPLING, 0, 5, 1, 5),
            item(ItemID.OAK_SIGN, 1, 1, 1, 1),
            item(SPRUCE_LOG, 0, 5, 1, 10)
        );
        static final VillageChestLoot TANNERY = create(true, 1, 5,
            item(ItemID.LEATHER, 0, 3, 1, 1),
            item(ItemID.LEATHER_CHESTPLATE, 0, 1, 1, 2),
            item(ItemID.LEATHER_BOOTS, 0, 1, 1, 2),
            item(ItemID.LEATHER_HELMET, 0, 1, 1, 2),
            item(ItemID.BREAD, 0, 4, 1, 5),
            item(ItemID.LEATHER_LEGGINGS, 0, 1, 1, 2),
            item(ItemID.SADDLE, 1),
            item(ItemID.EMERALD, 0, 4, 1, 1)
        );
        static final VillageChestLoot TEMPLE = create(false, 3, 8,
            item(ItemID.REDSTONE, 0, 4, 1, 2),
            item(ItemID.BREAD, 0, 4, 1, 7),
            item(ItemID.ROTTEN_FLESH, 0, 4, 1, 7),
            item(ItemID.LAPIS_LAZULI, 0, 4, 1, 1),
            item(ItemID.GOLD_INGOT, 0, 4, 1, 1),
            item(ItemID.EMERALD, 0, 4, 1, 1)
        );
        static final VillageChestLoot TOOLSMITH = create(false, 3, 8,
            item(ItemID.DIAMOND, 0, 3, 1, 1),
            item(ItemID.IRON_INGOT, 0, 5, 1, 5),
            item(ItemID.GOLD_INGOT, 0, 3, 1, 1),
            item(ItemID.BREAD, 0, 3, 1, 15),
            item(ItemID.IRON_PICKAXE, 0, 1, 1, 5),
            item(ItemID.COAL, 0, 3, 1, 1),
            item(ItemID.STICK, 0, 3, 1, 20),
            item(ItemID.IRON_SHOVEL, 0, 1, 1, 5)
        );
        static final VillageChestLoot WEAPONSMITH = create(true, 3, 8,
            item(ItemID.DIAMOND, 0, 3, 1, 3),
            item(ItemID.IRON_INGOT, 0, 5, 1, 10),
            item(ItemID.GOLD_INGOT, 0, 3, 1, 5),
            item(ItemID.BREAD, 0, 3, 1, 15),
            item(ItemID.APPLE, 0, 3, 1, 15),
            item(ItemID.IRON_PICKAXE, 0, 1, 1, 5),
            item(ItemID.IRON_SWORD, 0, 1, 1, 5),
            item(ItemID.IRON_CHESTPLATE, 0, 1, 1, 5),
            item(ItemID.IRON_HELMET, 0, 1, 1, 5),
            item(ItemID.IRON_LEGGINGS, 0, 1, 1, 5),
            item(ItemID.IRON_BOOTS, 0, 1, 1, 5),
            item(BlockID.OBSIDIAN, 0, 7, 3, 5),
            item(BlockID.OAK_SAPLING, 0, 7, 3, 5),
            item(ItemID.SADDLE, 0, 1, 1, 3),
            item(ItemID.IRON_HORSE_ARMOR, 1),
            item(ItemID.GOLDEN_HORSE_ARMOR, 1),
            item(ItemID.DIAMOND_HORSE_ARMOR, 1)
        );

        private final boolean includesBundle;

        private VillageChestLoot(boolean includesBundle) {
            this.includesBundle = includesBundle;
        }

        @Override
        protected void populateSlots(Item[] slots, RandomSourceProvider random) {
            super.populateSlots(slots, random);
            if (includesBundle && slots.length > 0 && random.nextExclusiveInt(4) == 0) {
                slots[random.nextExclusiveInt(slots.length)] = Item.get(ItemID.BUNDLE);
            }
        }

        private static VillageChestLoot create(boolean includesBundle, int minRolls, int maxRolls, ItemEntry... entries) {
            VillageChestLoot loot = new VillageChestLoot(includesBundle);
            PoolBuilder pool = new PoolBuilder();
            for (ItemEntry entry : entries) {
                pool.register(entry);
            }
            loot.pools.put(pool.build(), new RollEntry(maxRolls, minRolls, pool.getTotalWeight()));
            return loot;
        }

        private static ItemEntry item(String id, int weight) {
            return new ItemEntry(id, 0, 1, 1, weight);
        }

        private static ItemEntry item(String id, int meta, int maxCount, int minCount, int weight) {
            return new ItemEntry(id, meta, maxCount, minCount, weight);
        }
    }
}
