package org.powernukkitx.level.generator.populator.nether;

public class AncientDebrisLargePopulator extends AncientDebrisSmallPopulator {

    public static final String NAME = "nether_ancientdebris_large";

    @Override
    public int getClusterCount() {
        return 1;
    }

    @Override
    public int getClusterSize() {
        return 3;
    }

    @Override
    public int getMinHeight() {
        return 8;
    }

    @Override
    public int getMaxHeight() {
        return 24;
    }

    @Override
    public ConcentrationType getConcentration() {
        return ConcentrationType.TRIANGLE;
    }

    @Override
    public String name() {
        return NAME;
    }
}
