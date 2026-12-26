package org.powernukkitx.level.generator.feature.decoration;

import org.powernukkitx.block.*;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.generator.ChunkGenerateContext;
import org.powernukkitx.level.generator.GenerateFeature;
import org.powernukkitx.level.generator.object.BlockManager;
import org.powernukkitx.level.structure.AabbVolumes;
import org.powernukkitx.math.BlockFace;

import java.util.ArrayList;
import java.util.List;

import static org.powernukkitx.block.property.CommonBlockProperties.MINECRAFT_BLOCK_FACE;

public class AmethystGeodeFeature extends GenerateFeature {

    protected static final BlockState SMOOTH_BASALT = BlockSmoothBasalt.PROPERTIES.getDefaultState();
    protected static final BlockState CALCITE = BlockCalcite.PROPERTIES.getDefaultState();
    protected static final BlockState AMETHYST_BLOCK = BlockAmethystBlock.PROPERTIES.getDefaultState();
    protected static final BlockState AMETHYST_BUDDING = BlockBuddingAmethyst.PROPERTIES.getDefaultState();
    protected static final BlockProperties AMETHYST_CLUSTER = BlockAmethystCluster.PROPERTIES;
    protected static final BlockProperties LARGE_BUD = BlockLargeAmethystBud.PROPERTIES;
    protected static final BlockProperties MEDIUM_BUD = BlockMediumAmethystBud.PROPERTIES;
    protected static final BlockProperties SMALL_BUD = BlockSmallAmethystBud.PROPERTIES;

    public static final String NAME = "minecraft:overworld_amethyst_geode_feature";
    private static final double SMOOTH_MIN_K = 1.4;
    private static final int INVALID_CORNER_THRESHOLD = 2;

    @Override
    public void apply(ChunkGenerateContext context) {
        IChunk chunk = context.getChunk();
        Level level = chunk.getLevel();
        this.random.setSeed(level.getSeed() ^ (((long) chunk.getX() << 8) ^ chunk.getZ()));
        // Vanilla: each chunk has a 1/24 chance to attempt a geode.
        if (random.nextBoundedInt(24) != 0) {
            return;
        }

        int centerX = (chunk.getX() << 4) + random.nextBoundedInt(16);
        int centerZ = (chunk.getZ() << 4) + random.nextBoundedInt(16);

        int geodeMinY = Math.max(level.getMinHeight() + 2, -58);
        int geodeMaxY = Math.min(level.getMaxHeight() - 2, 30);
        int padding = 7;
        int minCenterY = geodeMinY + padding;
        int maxCenterY = geodeMaxY - padding;
        if (minCenterY > maxCenterY) {
            return;
        }
        int centerY = minCenterY + random.nextBoundedInt(maxCenterY - minCenterY + 1);

        int lobeCount = 3 + random.nextBoundedInt(3);
        double[][] lobes = new double[lobeCount][3];
        int minX = centerX;
        int maxX = centerX;
        int minY = centerY;
        int maxY = centerY;
        int minZ = centerZ;
        int maxZ = centerZ;
        for (int i = 0; i < lobeCount; i++) {
            double ox = (random.nextDouble() - 0.5) * 4.4;
            double oy = (random.nextDouble() - 0.5) * 3.6;
            double oz = (random.nextDouble() - 0.5) * 4.4;
            lobes[i][0] = centerX + 0.5 + ox;
            lobes[i][1] = centerY + 0.5 + oy;
            lobes[i][2] = centerZ + 0.5 + oz;
            minX = Math.min(minX, (int) Math.floor(lobes[i][0]));
            maxX = Math.max(maxX, (int) Math.ceil(lobes[i][0]));
            minY = Math.min(minY, (int) Math.floor(lobes[i][1]));
            maxY = Math.max(maxY, (int) Math.ceil(lobes[i][1]));
            minZ = Math.min(minZ, (int) Math.floor(lobes[i][2]));
            maxZ = Math.max(maxZ, (int) Math.ceil(lobes[i][2]));
        }

        double innerAirRadius = 1.6 + random.nextDouble() * 0.5;
        double amethystOuter = innerAirRadius + 1.05;
        double calciteOuter = amethystOuter + 1.05;
        double basaltOuter = calciteOuter + 1.2;
        int extent = (int) Math.ceil(basaltOuter + 1.0);
        minX -= extent;
        maxX += extent;
        minY = Math.max(level.getMinHeight() + 1, minY - extent);
        maxY = Math.min(level.getMaxHeight() - 2, maxY + extent);
        minZ -= extent;
        maxZ += extent;

        if (intersectsProtectedStructure(level, minX, minY, minZ, maxX, maxY, maxZ)) {
            return;
        }
        if (hasTooManyInvalidCorners(level, minX, minY, minZ, maxX, maxY, maxZ)) {
            return;
        }

        boolean hasCrack = random.nextBoundedInt(100) < 95;
        double crackAngle = random.nextDouble() * Math.PI * 2.0;
        double crackDirX = Math.cos(crackAngle);
        double crackDirZ = Math.sin(crackAngle);
        double crackHalfWidth = 1.35;
        double crackHalfHeight = 1.85;
        long noiseSeed = level.getSeed() ^ (chunk.getX() * 341873128712L) ^ (chunk.getZ() * 132897987541L);

        BlockManager object = new BlockManager(level);
        List<int[]> cavityAir = new ArrayList<>();

        for (int worldX = minX; worldX <= maxX; worldX++) {
            for (int worldZ = minZ; worldZ <= maxZ; worldZ++) {
                for (int y = minY; y <= maxY; y++) {
                    double px = worldX + 0.5;
                    double py = y + 0.5;
                    double pz = worldZ + 0.5;

                    double expSum = 0.0;
                    for (double[] lobe : lobes) {
                        double dx = px - lobe[0];
                        double dy = py - lobe[1];
                        double dz = pz - lobe[2];
                        expSum += Math.exp(-Math.sqrt(dx * dx + dy * dy + dz * dz) / SMOOTH_MIN_K);
                    }
                    double smoothDist = -SMOOTH_MIN_K * Math.log(Math.max(expSum, 1e-12))
                            + valueNoise3D(px * 0.28, py * 0.28, pz * 0.28, noiseSeed) * 0.65;

                    if (smoothDist > basaltOuter) {
                        continue;
                    }

                    // Keep bedrock intact.
                    String existingId = object.getBlockIdIfCachedOrLoaded(worldX, y, worldZ);
                    if (BlockID.BEDROCK.equals(existingId)) {
                        continue;
                    }

                    if (hasCrack) {
                        double dx = px - (centerX + 0.5);
                        double dy = py - (centerY + 0.5);
                        double dz = pz - (centerZ + 0.5);
                        double along = dx * crackDirX + dz * crackDirZ;
                        double side = Math.abs(dx * -crackDirZ + dz * crackDirX);
                        if (along > 0.0 && along <= basaltOuter + 2.5 && side <= crackHalfWidth && Math.abs(dy) <= crackHalfHeight) {
                            object.setBlockStateAt(worldX, y, worldZ, BlockAir.STATE);
                            continue;
                        }
                    }

                    if (smoothDist > calciteOuter) {
                        object.setBlockStateAt(worldX, y, worldZ, SMOOTH_BASALT);
                    } else if (smoothDist > amethystOuter) {
                        object.setBlockStateAt(worldX, y, worldZ, CALCITE);
                    } else if (smoothDist > innerAirRadius) {
                        // Vanilla: ~8.3% of inner amethyst layer is budding amethyst.
                        object.setBlockStateAt(worldX, y, worldZ,
                                random.nextBoundedInt(1000) < 83 ? AMETHYST_BUDDING : AMETHYST_BLOCK);
                    } else {
                        object.setBlockStateAt(worldX, y, worldZ, BlockAir.STATE);
                        cavityAir.add(new int[]{worldX, y, worldZ});
                    }
                }
            }
        }

        // Second pass ensures buds face solid amethyst walls placed in any iteration order.
        for (int[] pos : cavityAir) {
            int wx = pos[0];
            int wy = pos[1];
            int wz = pos[2];
            if (random.nextBoundedInt(100) >= 24) {
                continue;
            }
            BlockFace facing = findAmethystWallFace(object, wx, wy, wz);
            if (facing != null) {
                int roll = random.nextBoundedInt(4);
                BlockProperties bud = switch (roll) {
                    case 0 -> SMALL_BUD;
                    case 1 -> MEDIUM_BUD;
                    case 2 -> LARGE_BUD;
                    default -> AMETHYST_CLUSTER;
                };
                object.setBlockStateAt(wx, wy, wz, bud.getBlockState(MINECRAFT_BLOCK_FACE.createValue(facing)));
            }
        }

        queueObject(chunk, object);
    }

    private boolean intersectsProtectedStructure(Level level, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        int minChunkX = minX >> 4;
        int maxChunkX = maxX >> 4;
        int minChunkZ = minZ >> 4;
        int maxChunkZ = maxZ >> 4;
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                IChunk c = level.getChunk(cx, cz, false);
                if (c == null) {
                    continue;
                }
                AabbVolumes volumes = c.getAabbVolumes();
                if (volumes == null || volumes.isEmpty()) {
                    continue;
                }
                for (AabbVolumes.BoundingBox box : volumes.getBoundingBoxes()) {
                    if (box.maxX() < minX || box.minX() > maxX
                            || box.maxY() < minY || box.minY() > maxY
                            || box.maxZ() < minZ || box.minZ() > maxZ) {
                        continue;
                    }
                    for (AabbVolumes.DynamicSpawnArea area : volumes.getDynamicSpawnAreas()) {
                        if (area.boundingBoxId() != box.id()) {
                            continue;
                        }
                        for (AabbVolumes.StructureType type : volumes.getStructureTypes()) {
                            if (type.id() != area.structureId()) {
                                continue;
                            }
                            if (isProtectedStructureType(type.type())) {
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean isProtectedStructureType(String type) {
        return "minecraft:ancient_city".equals(type)
                || "minecraft:trial_chambers".equals(type)
                || "minecraft:stronghold".equals(type);
    }

    private boolean hasTooManyInvalidCorners(Level level, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        int[] xs = {minX, maxX};
        int[] ys = {minY, maxY};
        int[] zs = {minZ, maxZ};
        int invalid = 0;
        for (int x : xs) {
            for (int y : ys) {
                for (int z : zs) {
                    IChunk c = level.getChunk(x >> 4, z >> 4, false);
                    if (c == null) {
                        continue;
                    }
                    BlockState state = c.getBlockState(x & 0x0f, y, z & 0x0f);
                    String id = state.getIdentifier();
                    if (BlockID.AIR.equals(id) || BlockID.WATER.equals(id) || BlockID.FLOWING_WATER.equals(id)
                            || BlockID.LAVA.equals(id) || BlockID.FLOWING_LAVA.equals(id) || BlockID.BEDROCK.equals(id)) {
                        invalid++;
                        if (invalid > INVALID_CORNER_THRESHOLD) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private BlockFace findAmethystWallFace(BlockManager manager, int x, int y, int z) {
        if (isAmethystShell(manager, x, y - 1, z)) return BlockFace.UP;
        if (isAmethystShell(manager, x, y + 1, z)) return BlockFace.DOWN;
        if (isAmethystShell(manager, x + 1, y, z)) return BlockFace.WEST;
        if (isAmethystShell(manager, x - 1, y, z)) return BlockFace.EAST;
        if (isAmethystShell(manager, x, y, z + 1)) return BlockFace.NORTH;
        if (isAmethystShell(manager, x, y, z - 1)) return BlockFace.SOUTH;
        return null;
    }

    private boolean isAmethystShell(BlockManager level, int x, int y, int z) {
        if (y < level.getMinHeight() || y >= level.getMaxHeight()) return false;

        BlockState state = level.getBlockStateIfCachedOrLoaded(x, y, z);
        return state.equals(AMETHYST_BLOCK) || state.equals(AMETHYST_BUDDING);
    }

    private static double valueNoise3D(double x, double y, double z, long seed) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int iz = (int) Math.floor(z);
        double fx = fade(x - ix);
        double fy = fade(y - iy);
        double fz = fade(z - iz);

        double n000 = hashToUnit(ix, iy, iz, seed);
        double n100 = hashToUnit(ix + 1, iy, iz, seed);
        double n010 = hashToUnit(ix, iy + 1, iz, seed);
        double n110 = hashToUnit(ix + 1, iy + 1, iz, seed);
        double n001 = hashToUnit(ix, iy, iz + 1, seed);
        double n101 = hashToUnit(ix + 1, iy, iz + 1, seed);
        double n011 = hashToUnit(ix, iy + 1, iz + 1, seed);
        double n111 = hashToUnit(ix + 1, iy + 1, iz + 1, seed);

        double nx00 = lerp(n000, n100, fx);
        double nx10 = lerp(n010, n110, fx);
        double nx01 = lerp(n001, n101, fx);
        double nx11 = lerp(n011, n111, fx);
        double nxy0 = lerp(nx00, nx10, fy);
        double nxy1 = lerp(nx01, nx11, fy);
        return lerp(nxy0, nxy1, fz);
    }

    private static double fade(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double hashToUnit(int x, int y, int z, long seed) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xBF58476D1CE4E5B9L) ^ (z * 0x94D049BB133111EBL);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h = h ^ (h >>> 31);
        return ((h >>> 11) * (1.0 / (1L << 53))) * 2.0 - 1.0;
    }

    @Override
    public String name() {
        return NAME;
    }
}
