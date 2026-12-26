package org.powernukkitx.level.generator.biome.result;

import lombok.Getter;
import org.jetbrains.annotations.ApiStatus;

import static org.powernukkitx.level.biome.BiomeID.DEEP_DARK;
import static org.powernukkitx.level.biome.BiomeID.DRIPSTONE_CAVES;
import static org.powernukkitx.level.biome.BiomeID.LUSH_CAVES;
import static org.powernukkitx.level.biome.BiomeID.SULFUR_CAVES;

@Getter
public class OverworldBiomeResult extends BiomeResult {

    final float continental;
    final float temperature;
    final float humidity;
    final float erosion;
    final float weirdness;
    final float pv;

    final int original;

    public OverworldBiomeResult(int biomeId, float continental, float temperature, float humidity, float erosion, float weirdness, float pv) {
        super(biomeId);
        this.original = biomeId;
        this.continental = continental;
        this.temperature = temperature;
        this.humidity = humidity;
        this.erosion = erosion;
        this.weirdness = weirdness;
        this.pv = pv;
    }

    /**
     * @param y The Y-offset relative to surface height (negative = underground)
     */
    @ApiStatus.Internal
    public OverworldBiomeResult correct(int y) {
        float depth = (-y / 128f);

        if (depth >= 0.2f) {
            if (depth >= 0.99f) {
                if (erosion < -0.2225f) {
                    biomeId = DEEP_DARK;
                }
            } else {
                // Match vanilla 6D climate nearest-distance check between surface (depth 0 or 1)
                // and underground cave biomes (depth [0.2, 0.9]).
                float surfaceDist = Math.min(depth, 1.0f - depth);
                float dripstoneDist = continental >= 0.8f ? 0.0f : (0.8f - continental);
                float lushDist = humidity >= 0.7f ? 0.0f : (0.7f - humidity);

                if (dripstoneDist < surfaceDist && dripstoneDist <= lushDist) {
                    biomeId = DRIPSTONE_CAVES;
                } else if (lushDist < surfaceDist) {
                    biomeId = LUSH_CAVES;
                } else if (temperature > 0.55f && humidity < -0.1f) {
                    biomeId = SULFUR_CAVES;
                }
            }
        }
        return this;
    }

    public void reset() {
        biomeId = original;
    }

}
