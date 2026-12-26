package org.powernukkitx.level.portal;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.powernukkitx.level.generator.densityfunction.DensityCommon;
import org.powernukkitx.level.generator.holder.NormalObjectHolder;
import org.powernukkitx.level.generator.object.structures.jigsaw.Beardifier;
import org.powernukkitx.utils.random.Xoroshiro128;

public class BdsWorldgenAndPortalRegressionTest {

    @Test
    void xoroshiroPositionalMatchesMojangMd5Seed757() {
        long seed = 757068912397384417L;
        NormalObjectHolder holder = new NormalObjectHolder(new Xoroshiro128(seed));
        var terrain = holder.getTerrainHolder();
        var cache = new DensityCommon.ChunkCache();
        var ctx = new DensityCommon.CellFunctionContext(cache);

        // BDS 1.26.71.1 chunk (0, 2) center (8, 64, 40) is CHERRY_GROVE (high cont, mid temp, low hum, mid erosion, weird > 0)
        ctx.set(8, 64, 40);
        double cont = terrain.getContinents().compute(ctx);
        double temp = terrain.getTemperature().compute(ctx);
        double hum = terrain.getHumidity().compute(ctx);
        double ridge = terrain.getRidges().compute(ctx);
        Assertions.assertTrue(cont > 0.3, "Expected far inland continentalness at (8,40), got " + cont);
        Assertions.assertTrue(temp > -0.45 && temp < 0.2, "Expected temperate-cool at (8,40), got " + temp);
        Assertions.assertTrue(hum < -0.1, "Expected dry plateau at (8,40), got " + hum);
        Assertions.assertTrue(ridge > 0.0, "Expected positive weirdness for Cherry Grove at (8,40), got " + ridge);

        // BDS 1.26.71.1 chunk (1, 1) center (24, y, 24) ground is EXACTLY y=84
        Assertions.assertEquals(84, findTopSolidY(terrain, cache, ctx, 24, 24), "Expected exact BDS terrain+cave top Y=84 at (24,24)");

        // BDS 1.26.71.1 chunk (-18, 52) (-288, 832) is Y=98 and (-17, 51) (-272, 824) is Y=94
        // (regression check for OldBlendedNoise mainSmearScale = smearScale / yFactor)
        Assertions.assertEquals(98, findTopSolidY(terrain, cache, ctx, -288, 832), "Expected exact BDS terrain top Y=98 at (-288,832)");
        Assertions.assertEquals(94, findTopSolidY(terrain, cache, ctx, -272, 824), "Expected exact BDS terrain top Y=94 at (-272,824)");

        // BDS 1.26.71.1 chunk (308, 313) center (4936, 64, 5016) is DEEP_COLD_OCEAN (cont < -0.455)
        cache.clear();
        double oceanCont = terrain.getContinents().compute(ctx.set(4936, 64, 5016));
        Assertions.assertTrue(oceanCont < -0.455, "Expected deep ocean continentalness at (4936,5016), got " + oceanCont);
    }

    private static int findTopSolidY(
            NormalObjectHolder.TerrainHolder terrain,
            DensityCommon.ChunkCache cache,
            DensityCommon.CellFunctionContext ctx,
            int x,
            int z
    ) {
        cache.clear();
        for (int y = 160; y >= 50; y--) {
            if (terrain.getDensityFunction().compute(ctx.set(x, y, z)) > 0.0) {
                return y;
            }
        }
        return -64;
    }

    @Test
    void beardifierCarvesAboveAndFillsBelowGround() {
        double above = Beardifier.getContribution(0, 0, 0, 0) * 0.8;
        double above3 = Beardifier.getContribution(0, 3, 0, 3) * 0.8;
        double below = Beardifier.getContribution(0, 1, 0, -1) * 0.8;
        Assertions.assertTrue(above < -0.08, "Expected strong negative carve contribution at groundY, got " + above);
        Assertions.assertTrue(above3 < -0.08, "Expected negative carve contribution 3 blocks above box, got " + above3);
        Assertions.assertTrue(below > 0.03, "Expected positive fill contribution below groundY, got " + below);
    }

    @Test
    void portalNegativeCoordinateFloorDivScaling() {
        // Verify Java Math.floorDiv handles negative Overworld -> Nether coordinates consistently
        Assertions.assertEquals(-1, Math.floorDiv(-1, 8));
        Assertions.assertEquals(-2, Math.floorDiv(-9, 8));
        Assertions.assertEquals(0, Math.floorDiv(7, 8));
    }
}
