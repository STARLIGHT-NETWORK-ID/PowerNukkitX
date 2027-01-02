package org.powernukkitx.entity.ai.sensor;

import org.powernukkitx.Player;
import org.powernukkitx.block.Block;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.math.Vector3;
import lombok.Getter;


@Getter
public class PlayerStaringSensor implements ISensor {

    protected double range;
    protected double triggerDiff;
    protected boolean ignoreRotation;

    public PlayerStaringSensor(double range, double triggerDiff, boolean ignoreRotation) {
        this.range = range;
        this.triggerDiff = triggerDiff;
        this.ignoreRotation = ignoreRotation;
    }

    @Override
    public void sense(EntityIntelligent entity) {
        double rangeSquared = this.range * this.range;
        Vector3 eyePosition = entity.add(0, entity.getEyeHeight(), 0);
        for (Player player : entity.getViewers().values()) {
            if (!player.isOnline() || !player.isAlive() || (!player.isSurvival() && !player.isAdventure())) {
                continue;
            }
            if (player.getInventory() != null && Block.CARVED_PUMPKIN.equals(player.getInventory().getHelmet().getId())) {
                continue;
            }
            if (player.distanceSquared(entity) > rangeSquared) {
                continue;
            }
            Vector3 playerEye = player.add(0, player.getEyeHeight(), 0);
            Vector3 toEntityEye = eyePosition.subtract(playerEye);
            double dist = toEntityEye.length();
            if (dist < 1.0e-3 || dist > this.range) {
                continue;
            }
            Vector3 lookDir = player.getDirectionVector();
            double lookLen = lookDir.length();
            if (lookLen < 1.0e-6) {
                continue;
            }
            double dot = lookDir.divide(lookLen).dot(toEntityEye.divide(dist));
            // Exact Vanilla Minecraft Enderman eye-contact formula: dot > 1.0 - 0.025 / dist
            if (dot > 1.0 - (0.025 / dist)) {
                boolean sightBlocked = entity.getLevel().raycastBlocks(playerEye, eyePosition).stream()
                        .anyMatch(block -> entity.getLevel().blocksBlockSight(block, false, false));
                if (!sightBlocked) {
                    entity.getMemoryStorage().put(CoreMemoryTypes.STARING_PLAYER, player);
                    return;
                }
            }
        }
        entity.getMemoryStorage().clear(CoreMemoryTypes.STARING_PLAYER);
    }

}
