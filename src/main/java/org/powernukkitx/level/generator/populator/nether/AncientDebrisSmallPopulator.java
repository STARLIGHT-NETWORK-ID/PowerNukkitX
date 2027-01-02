package org.powernukkitx.level.generator.populator.nether;

import org.powernukkitx.block.BlockAncientDebris;
import org.powernukkitx.block.BlockBasalt;
import org.powernukkitx.block.BlockBlackstone;
import org.powernukkitx.block.BlockState;
import org.powernukkitx.level.generator.feature.ore.OreGeneratorFeature;
import org.powernukkitx.level.generator.object.BlockManager;
import org.powernukkitx.utils.random.RandomSourceProvider;

public class AncientDebrisSmallPopulator extends OreGeneratorFeature {

    public static final String NAME = "nether_ancientdebris_small";

    protected static final BlockState STATE = BlockAncientDebris.PROPERTIES.getDefaultState();
    protected static final BlockState BASALT = BlockBasalt.PROPERTIES.getDefaultState();
    protected static final BlockState BLACKSTONE = BlockBlackstone.PROPERTIES.getDefaultState();

    @Override
    public BlockState getState(BlockState original) {
        return STATE;
    }

    @Override
    public boolean canBeReplaced(BlockState state) {
        return state == NETHERRACK || state == BASALT || state == BLACKSTONE;
    }

    @Override
    public int getClusterCount() {
        return 1;
    }

    @Override
    public int getClusterSize() {
        return 2;
    }

    @Override
    public int getMinHeight() {
        return 8;
    }

    @Override
    public int getMaxHeight() {
        return 119;
    }

    @Override
    public float getSkipAir() {
        return 1f;
    }

    @Override
    protected void spawn(BlockManager manager, RandomSourceProvider rand, int x, int y, int z) {
        // Exact Vanilla NoSurfaceOreFeature (ScatteredOreFeature) random-walk placement:
        // picks 1..getClusterSize() blocks clustered tightly around (x, y, z) and NEVER touches air.
        int count = rand.nextExclusiveInt(getClusterSize()) + 1;
        int minY = Math.max(getMinHeight(), manager.getLevel().getMinHeight() + 1);
        int maxY = Math.min(getMaxHeight(), manager.getLevel().getMaxHeight() - 1);

        for (int i = 0; i < count; i++) {
            int spread = Math.min(i, 7);
            int px = x + offsetTriangular(rand, spread);
            int py = y + offsetTriangular(rand, spread);
            int pz = z + offsetTriangular(rand, spread);
            if (py < minY || py > maxY) {
                continue;
            }
            BlockState original = manager.getBlockStateIfCachedOrLoaded(px, py, pz);
            if (canBeReplaced(original) && !shouldDiscardOnAirExposure(manager, rand, px, py, pz)) {
                manager.setBlockStateAt(px, py, pz, STATE);
            }
        }
    }

    private static int offsetTriangular(RandomSourceProvider rand, int spread) {
        if (spread <= 0) {
            return 0;
        }
        return Math.round((rand.nextFloat() - rand.nextFloat()) * spread);
    }

    @Override
    public String name() {
        return NAME;
    }
}
