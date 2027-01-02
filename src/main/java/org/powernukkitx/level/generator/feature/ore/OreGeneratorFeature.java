package org.powernukkitx.level.generator.feature.ore;

import org.powernukkitx.block.BlockAir;
import org.powernukkitx.block.BlockDeepslate;
import org.powernukkitx.block.BlockNetherrack;
import org.powernukkitx.block.BlockState;
import org.powernukkitx.block.BlockStone;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.generator.ChunkGenerateContext;
import org.powernukkitx.level.generator.GenerateFeature;
import org.powernukkitx.level.generator.object.BlockManager;
import org.powernukkitx.math.MathHelper;
import org.powernukkitx.math.NukkitMath;
import org.powernukkitx.utils.random.RandomSourceProvider;

public abstract class OreGeneratorFeature extends GenerateFeature {

    protected static final BlockState STONE = BlockStone.PROPERTIES.getDefaultState();
    protected static final BlockState DEEPSLATE = BlockDeepslate.PROPERTIES.getDefaultState();
    protected static final BlockState NETHERRACK = BlockNetherrack.PROPERTIES.getDefaultState();

    public abstract BlockState getState(BlockState original);
    public abstract int getClusterCount();
    public abstract int getClusterSize();
    public abstract int getMinHeight();
    public abstract int getMaxHeight();

    public float getSkipAir() {
        return 0;
    }

    public ConcentrationType getConcentration() {
        return ConcentrationType.UNIFORM;
    }

    public boolean isRare() {
        return false;
    }

    public boolean canBeReplaced(BlockState state) {
        return state == STONE || state == DEEPSLATE || state == NETHERRACK;
    }

    protected boolean isAdjacentToAir(BlockManager manager, int x, int y, int z) {
        return isAirState(manager, x + 1, y, z)
                || isAirState(manager, x - 1, y, z)
                || isAirState(manager, x, y + 1, z)
                || isAirState(manager, x, y - 1, z)
                || isAirState(manager, x, y, z + 1)
                || isAirState(manager, x, y, z - 1);
    }

    private static boolean isAirState(BlockManager manager, int x, int y, int z) {
        BlockState state = manager.getBlockStateIfCachedOrLoaded(x, y, z);
        return state == null || state == BlockAir.STATE;
    }

    protected boolean shouldDiscardOnAirExposure(BlockManager manager, RandomSourceProvider rand, int x, int y, int z) {
        float skipAir = getSkipAir();
        if (skipAir <= 0f) {
            return false;
        }
        if (!isAdjacentToAir(manager, x, y, z)) {
            return false;
        }
        return skipAir >= 1.0f || rand.nextFloat() < skipAir;
    }

    @Override
    public final void apply(ChunkGenerateContext context) {
        IChunk chunk = context.getChunk();
        int chunkX = chunk.getX();
        int chunkZ = chunk.getZ();
        Level level = chunk.getLevel();
        this.random.setSeed(Level.chunkHash(chunkX, chunkZ) ^ (level.getSeed() + (long) name().hashCode() * 341873128712L));
        int sx = chunkX << 4;
        int sz = chunkZ << 4;
        BlockManager manager = new BlockManager(level);

        int attempts = this.isRare()
                ? (random.nextExclusiveInt(Math.max(1, getClusterCount())) == 0 ? 1 : 0)
                : getClusterCount();
        int maxY = Math.min(this.getMaxHeight(), level.getMaxHeight());
        int minY = Math.max(this.getMinHeight(), level.getMinHeight());
        if (minY > maxY) {
            return;
        }

        for (int i = 0; i < attempts; i++) {
            int x = sx + random.nextExclusiveInt(16);
            int z = sz + random.nextExclusiveInt(16);
            int y = switch (getConcentration()) {
                case TRIANGLE -> NukkitMath.randomRangeTriangle(random, minY, maxY);
                default -> minY + random.nextExclusiveInt((maxY - minY) + 1);
            };

            RandomSourceProvider clusterRand = random.fork();
            if (this.getClusterSize() <= 1) {
                BlockState original = manager.getBlockStateIfCachedOrLoaded(x, y, z);
                if (canBeReplaced(original) && !shouldDiscardOnAirExposure(manager, clusterRand, x, y, z)) {
                    manager.setBlockStateAt(x, y, z, getState(original));
                }
            } else {
                spawn(manager, clusterRand, x, y, z);
            }
        }

        queueObject(chunk, manager);
    }

    protected void spawn(BlockManager level, RandomSourceProvider rand, int x, int y, int z) {
        int size = getClusterSize();
        int minWorldY = level.getLevel().getMinHeight();
        int maxWorldY = level.getLevel().getMaxHeight();

        float piScaled = rand.nextFloat() * (float) Math.PI;
        double scaleMaxX = (float) (x + 8) + MathHelper.sin(piScaled) * (float) size / 8.0F;
        double scaleMinX = (float) (x + 8) - MathHelper.sin(piScaled) * (float) size / 8.0F;
        double scaleMaxZ = (float) (z + 8) + MathHelper.cos(piScaled) * (float) size / 8.0F;
        double scaleMinZ = (float) (z + 8) - MathHelper.cos(piScaled) * (float) size / 8.0F;
        double scaleMaxY = y + rand.nextExclusiveInt(3) - 2;
        double scaleMinY = y + rand.nextExclusiveInt(3) - 2;

        for (int i = 0; i < size; ++i) {
            float sizeIncr = (float) i / (float) size;
            double scaleX = scaleMaxX + (scaleMinX - scaleMaxX) * (double) sizeIncr;
            double scaleY = scaleMaxY + (scaleMinY - scaleMaxY) * (double) sizeIncr;
            double scaleZ = scaleMaxZ + (scaleMinZ - scaleMaxZ) * (double) sizeIncr;
            double randSizeOffset = rand.nextDouble() * (double) size / 16.0D;
            double randVec1 = (double) (MathHelper.sin((float) Math.PI * sizeIncr) + 1.0F) * randSizeOffset + 1.0D;
            double randVec2 = (double) (MathHelper.sin((float) Math.PI * sizeIncr) + 1.0F) * randSizeOffset + 1.0D;
            int minX = MathHelper.floor(scaleX - randVec1 / 2.0D);
            int minY = MathHelper.floor(scaleY - randVec2 / 2.0D);
            int minZ = MathHelper.floor(scaleZ - randVec1 / 2.0D);
            int maxX = MathHelper.floor(scaleX + randVec1 / 2.0D);
            int maxY = MathHelper.floor(scaleY + randVec2 / 2.0D);
            int maxZ = MathHelper.floor(scaleZ + randVec1 / 2.0D);

            for (int xSeg = minX; xSeg <= maxX; ++xSeg) {
                double xVal = ((double) xSeg + 0.5D - scaleX) / (randVec1 / 2.0D);

                if (xVal * xVal < 1.0D) {
                    for (int ySeg = minY; ySeg <= maxY; ++ySeg) {
                        if (ySeg < minWorldY || ySeg > maxWorldY) continue;
                        double yVal = ((double) ySeg + 0.5D - scaleY) / (randVec2 / 2.0D);

                        if (xVal * xVal + yVal * yVal < 1.0D) {
                            for (int zSeg = minZ; zSeg <= maxZ; ++zSeg) {
                                double zVal = ((double) zSeg + 0.5D - scaleZ) / (randVec1 / 2.0D);

                                if (xVal * xVal + yVal * yVal + zVal * zVal < 1.0D) {
                                    BlockState original = level.getBlockStateIfCachedOrLoaded(xSeg, ySeg, zSeg);
                                    if (canBeReplaced(original) && !shouldDiscardOnAirExposure(level, rand, xSeg, ySeg, zSeg)) {
                                        level.setBlockStateAt(xSeg, ySeg, zSeg, getState(original));
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    public enum ConcentrationType {
        UNIFORM,
        TRIANGLE
    }

}
