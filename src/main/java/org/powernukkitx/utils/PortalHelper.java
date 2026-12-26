package org.powernukkitx.utils;

import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.block.BlockState;
import org.powernukkitx.block.property.CommonBlockProperties;
import org.powernukkitx.block.property.enums.PortalAxis;
import org.powernukkitx.level.DimensionData;
import org.powernukkitx.level.DimensionEnum;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Location;
import org.powernukkitx.level.Position;
import org.powernukkitx.math.AxisAlignedBB;
import org.powernukkitx.math.BlockVector3;
import org.powernukkitx.math.NukkitMath;
import org.powernukkitx.math.SimpleAxisAlignedBB;
import org.powernukkitx.math.Vector2;
import org.powernukkitx.math.Vector3;
import lombok.extern.slf4j.Slf4j;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;

import static org.powernukkitx.level.Level.DIMENSION_NETHER;
import static org.powernukkitx.level.Level.DIMENSION_OVERWORLD;
import static org.powernukkitx.level.Level.DIMENSION_THE_END;

/**
 * Utility class for portal-related operations (Nether/End portals) in the Nukkit server.
 * Provides methods to spawn portals, find the nearest portal, and convert positions between dimensions.
 */
@Slf4j
public final class PortalHelper implements BlockID {

    /**
     * Maximum horizontal distance (in blocks) around the current position to search for an existing portal.
     * <p>
     * A radius of 128 blocks roughly mirrors vanilla Minecraft's portal search behavior and provides a
     * balance between finding nearby portals and keeping the block scan performant on large worlds.
     */
    private static final int OVERWORLD_PORTAL_SEARCH_RADIUS = 128;
    private static final int NETHER_PORTAL_SEARCH_RADIUS = 16;
    private static final int FALLBACK_OVERWORLD_SCAN_RADIUS = 48;

    private static int searchRadiusFor(Level level) {
        return level.getDimension() == DIMENSION_NETHER
                ? NETHER_PORTAL_SEARCH_RADIUS
                : OVERWORLD_PORTAL_SEARCH_RADIUS;
    }

    /**
     * Spawns a Nether portal at the given position.
     * The portal is built with obsidian and air blocks, and the portal blocks are placed inside.
     *
     * @param pos The position where the portal should be spawned (bottom-left interior floor anchor).
     */
    public static void spawnPortal(Position pos) {
        if (pos == null || pos.level == null) {
            log.warn("Cannot spawn portal: position or level is null");
            return;
        }
        Level lvl = pos.level;
        int baseX = pos.getFloorX();
        int baseY = pos.getFloorY();
        int baseZ = pos.getFloorZ();

        // Ensure chunks covering the portal frame and cleared area are loaded
        for (int cx = (baseX - 2) >> 4; cx <= (baseX + 3) >> 4; cx++) {
            for (int cz = (baseZ - 2) >> 4; cz <= (baseZ + 2) >> 4; cz++) {
                lvl.loadChunk(cx, cz, true);
            }
        }

        Block obsidian = Block.get(OBSIDIAN);
        Block netherPortal = Block.get(PORTAL).setPropertyValue(CommonBlockProperties.PORTAL_AXIS, PortalAxis.X);
        int x = baseX - 1;
        int y = baseY;
        int z = baseZ - 1;

        // 1. Clear a 4x4x3 safe chamber around the portal (keeping bedrock untouched) without neighbor updates
        //    so adjacent lava/gravel cannot disturb construction.
        for (int xx = 0; xx <= 3; xx++) {
            for (int yy = 1; yy <= 4; yy++) {
                for (int zz = 0; zz <= 2; zz++) {
                    Block block = lvl.getBlock(x + xx, y + yy, z + zz);
                    if (!BlockID.BEDROCK.equals(block.getId())) {
                        lvl.setBlock(x + xx, y + yy, z + zz, Block.get(AIR), true, false);
                    }
                }
            }
        }

        // 2. Build the ENTIRE obsidian frame & floor apron first (direct=true, update=false).
        //    Floor apron (z = baseZ - 1, baseZ, baseZ + 1) makes the arrival safe over lava seas or voids.
        lvl.setBlock(x + 1, y, z, obsidian.clone(), true, false);
        lvl.setBlock(x + 2, y, z, obsidian.clone(), true, false);
        int frameZ = baseZ;
        lvl.setBlock(x, y, frameZ, obsidian.clone(), true, false);
        lvl.setBlock(x + 1, y, frameZ, obsidian.clone(), true, false);
        lvl.setBlock(x + 2, y, frameZ, obsidian.clone(), true, false);
        lvl.setBlock(x + 3, y, frameZ, obsidian.clone(), true, false);
        lvl.setBlock(x + 1, y, frameZ + 1, obsidian.clone(), true, false);
        lvl.setBlock(x + 2, y, frameZ + 1, obsidian.clone(), true, false);

        // Left & right obsidian pillars (y = baseY + 1 .. baseY + 3)
        for (int dy = 1; dy <= 3; dy++) {
            lvl.setBlock(x, baseY + dy, frameZ, obsidian.clone(), true, false);
            lvl.setBlock(x + 3, baseY + dy, frameZ, obsidian.clone(), true, false);
        }

        // Top obsidian bar (y = baseY + 4) — MUST be placed before interior portal blocks!
        lvl.setBlock(x, baseY + 4, frameZ, obsidian.clone(), true, false);
        lvl.setBlock(x + 1, baseY + 4, frameZ, obsidian.clone(), true, false);
        lvl.setBlock(x + 2, baseY + 4, frameZ, obsidian.clone(), true, false);
        lvl.setBlock(x + 3, baseY + 4, frameZ, obsidian.clone(), true, false);

        // 3. Fill all 6 interior portal blocks with update=false so BlockPortal.onUpdate() cannot
        //    destroy the plane mid-loop before neighboring portal blocks are placed.
        for (int dy = 1; dy <= 3; dy++) {
            lvl.setBlock(x + 1, baseY + dy, frameZ, netherPortal.clone(), true, false);
            lvl.setBlock(x + 2, baseY + dy, frameZ, netherPortal.clone(), true, false);
        }

        if (lvl.getPortalManager() != null) {
            lvl.getPortalManager().registerPortal(
                    lvl,
                    new BlockVector3(baseX, baseY + 1, baseZ),
                    2, 3, 1, 0
            );
        }
    }

    /**
     * Finds the nearest valid portal block within a dimension-appropriate search radius around the given position.
     *
     * @param currentPos The position from which to search.
     * @return An Optional containing the nearest portal block position, or empty if none found.
     */
    public static Optional<Position> getNearestValidPortal(Position currentPos) {
        if (currentPos == null || currentPos.level == null) {
            log.warn("Cannot search for portal: position or level is null");
            return Optional.empty();
        }
        Level level = currentPos.level;
        int radius = searchRadiusFor(level);
        var portalManager = level.getPortalManager();
        if (portalManager != null) {
            BlockVector3 portal = portalManager.findNearestValid(
                    level,
                    currentPos.asBlockVector3(),
                    radius
            );
            if (portal != null) {
                return Optional.of(new Position(portal.x, portal.y, portal.z, level));
            }
        }

        // Fallback scan for any valid portal blocks not registered in PortalManager
        int scanRadius = level.getDimension() == DIMENSION_NETHER
                ? NETHER_PORTAL_SEARCH_RADIUS
                : FALLBACK_OVERWORLD_SCAN_RADIUS;
        AxisAlignedBB searchBox = new SimpleAxisAlignedBB(
                new Vector3(currentPos.getFloorX() - scanRadius, level.getDimensionData().getMinHeight(), currentPos.getFloorZ() - scanRadius),
                new Vector3(currentPos.getFloorX() + scanRadius, level.getDimensionData().getMaxHeight(), currentPos.getFloorZ() + scanRadius));
        BiPredicate<BlockVector3, BlockState> isPortal = (pos, state) -> Objects.equals(state.getIdentifier(), BlockID.PORTAL);
        List<Block> blocks = level.scanBlocks(searchBox, isPortal);
        if (blocks.isEmpty()) {
            return Optional.empty();
        }
        final Vector2 currentPosV2 = new Vector2(currentPos.getFloorX(), currentPos.getFloorZ());
        final double baseY = currentPos.getFloorY();
        Comparator<Block> byDistance = Comparator.comparingDouble(block -> currentPosV2.distanceSquared(block.getFloorX(), block.getFloorZ()));
        Comparator<Block> byHeight = Comparator.comparingDouble(block -> Math.pow(baseY - block.y, 2));
        return blocks.stream()
                .filter(block -> !Objects.equals(block.down().getId(), BlockID.PORTAL))
                .min(byDistance.thenComparing(byHeight))
                .map(block -> new Position(block.x, block.y, block.z, block.level));
    }

    /**
     * Converts a position between the Nether and the Overworld, preserving relative coordinates.
     *
     * @param current The current position (in Nether or Overworld).
     * @return The converted position in the other dimension, or null if conversion is not possible.
     * @throws IllegalArgumentException if the position is not in Nether or Overworld.
     */
    public static Position convertPosBetweenNetherAndOverworld(Position current) {
        Level destination = current == null || current.level == null ? null : current.getLevel().getNetherPortalDestination();
        return convertPosBetweenNetherAndOverworld(current, destination);
    }

    /**
     * Converts a position between the Nether and Overworld using an explicit destination level.
     *
     * @param current source position
     * @param destination destination level
     * @return converted position, or {@code null} when conversion is unavailable
     */
    public static Position convertPosBetweenNetherAndOverworld(Position current, Level destination) {
        if (current == null || current.level == null) {
            log.warn("Cannot convert position: position or level is null");
            return null;
        }
        int scale = Math.max(1, current.level.getNetherScale());

        if (current.level.getDimension() == DIMENSION_OVERWORLD) {
            Level netherLevel = destination;
            if (netherLevel == null || netherLevel.getProvider() == null || netherLevel.getDimension() != DIMENSION_NETHER)
                return null;

            int x = Math.floorDiv(current.getFloorX(), scale);
            int z = Math.floorDiv(current.getFloorZ(), scale);
            if (scale == 1) {
                x += 2;
                z += 2;
            }
            int hintY = NukkitMath.clamp(current.getFloorY(), 32, 108);

            // First check for an existing valid portal within vanilla Nether radius (16 blocks)
            Optional<Position> existing = getNearestValidPortal(new Position(x, hintY, z, netherLevel));
            if (existing.isPresent()) {
                return existing.get();
            }

            netherLevel.syncGenerateChunkFully(x >> 4, z >> 4);
            Position safeSpot = findSafeNetherPortalSpot(netherLevel, x, hintY, z);
            if (safeSpot != null) {
                return safeSpot;
            }
            // Fallback over open lava sea or solid netherrack: place safely at y=70 with obsidian apron
            return new Position(x, 70, z, netherLevel);
        } else if (current.level.getDimension() == Level.DIMENSION_NETHER) {
            Level overworldLevel = destination;
            if (overworldLevel == null || overworldLevel.getProvider() == null || overworldLevel.getDimension() != DIMENSION_OVERWORLD)
                return null;
            int x = current.getFloorX() * scale;
            int z = current.getFloorZ() * scale;
            int hintY = NukkitMath.clamp(current.getFloorY(), 64, 240);

            Optional<Position> existing = getNearestValidPortal(new Position(x, hintY, z, overworldLevel));
            if (existing.isPresent()) {
                return existing.get();
            }

            overworldLevel.syncGenerateChunkFully(x >> 4, z >> 4);
            Position safeSpot = findSafeOverworldPortalSpot(overworldLevel, x, z);
            if (safeSpot != null) {
                return safeSpot;
            }
            int fallbackY = Math.max(64, Math.min(overworldLevel.getMaxHeight() - 8, overworldLevel.getHighestBlockAt(x, z)));
            return new Position(x, fallbackY, z, overworldLevel);
        } else {
            throw new IllegalArgumentException("Position must be in Nether or Overworld!");
        }
    }

    private static Position findSafeNetherPortalSpot(Level level, int centerX, int preferredY, int centerZ) {
        Position best = null;
        double bestScore = Double.MAX_VALUE;
        for (int radius = 0; radius <= 16; radius += 2) {
            for (int dx = -radius; dx <= radius; dx += 2) {
                for (int dz = -radius; dz <= radius; dz += 2) {
                    if (radius > 0 && Math.abs(dx) != radius && Math.abs(dz) != radius) continue;
                    int x = centerX + dx;
                    int z = centerZ + dz;
                    level.syncGenerateChunk(x >> 4, z >> 4);
                    for (int y = 112; y >= 32; y--) {
                        if (isValidPortalBase(level, x, y, z, true)) {
                            double score = dx * dx + dz * dz + Math.abs(y - preferredY) * 0.5;
                            if (score < bestScore) {
                                bestScore = score;
                                best = new Position(x, y, z, level);
                            }
                            if (radius == 0 && Math.abs(y - preferredY) <= 12) {
                                return best;
                            }
                            break;
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    private static Position findSafeOverworldPortalSpot(Level level, int centerX, int centerZ) {
        for (int radius = 0; radius <= 16; radius += 2) {
            for (int dx = -radius; dx <= radius; dx += 2) {
                for (int dz = -radius; dz <= radius; dz += 2) {
                    if (radius > 0 && Math.abs(dx) != radius && Math.abs(dz) != radius) continue;
                    int x = centerX + dx;
                    int z = centerZ + dz;
                    level.syncGenerateChunk(x >> 4, z >> 4);
                    int topY = Math.min(level.getMaxHeight() - 8, level.getHighestBlockAt(x, z));
                    for (int y = Math.max(62, topY); y >= Math.max(level.getMinHeight() + 4, 56); y--) {
                        if (isValidPortalBase(level, x, y, z, false)) {
                            return new Position(x, y, z, level);
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean isValidPortalBase(Level level, int x, int y, int z, boolean isNether) {
        Block ground0 = level.getBlock(x, y, z);
        Block ground1 = level.getBlock(x + 1, y, z);
        if (!isSafeFloor(ground0, isNether) || !isSafeFloor(ground1, isNether)) {
            return false;
        }
        for (int dx = 0; dx <= 1; dx++) {
            for (int dy = 1; dy <= 4; dy++) {
                Block above = level.getBlock(x + dx, y + dy, z);
                if (!above.isAir()) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isSafeFloor(Block block, boolean isNether) {
        if (block == null || !block.isSolid()) return false;
        String id = block.getId();
        if (BlockID.LAVA.equals(id) || BlockID.FLOWING_LAVA.equals(id)
                || BlockID.WATER.equals(id) || BlockID.FLOWING_WATER.equals(id)
                || BlockID.BEDROCK.equals(id)) {
            return false;
        }
        return !isNether || !BlockID.MAGMA.equals(id);
    }

    /**
     * Converts a position between the End and the Overworld.
     *
     * @param current The current position (in End or Overworld).
     * @return The converted position in the other dimension, or null if conversion is not possible.
     * @throws IllegalArgumentException if the position is not in End or Overworld.
     */
    public static Position convertPosBetweenEndAndOverworld(Position current) {
        Level destination = current == null || current.level == null ? null : current.getLevel().getEndPortalDestination();
        return convertPosBetweenEndAndOverworld(current, destination);
    }

    /**
     * Converts a position between the End and Overworld using an explicit destination level.
     *
     * @param current source position
     * @param destination destination level
     * @return converted position, or {@code null} when conversion is unavailable
     */
    public static Position convertPosBetweenEndAndOverworld(Position current, Level destination) {
        if (current == null || current.level == null) {
            log.warn("Cannot convert position: position or level is null");
            return null;
        }
        if (current.level.getDimension() == DIMENSION_OVERWORLD) {
            Level endLevel = destination;
            if (endLevel == null || endLevel.getProvider() == null || endLevel.getDimension() != DIMENSION_THE_END) return null;
            return new Location(100, 50, 0, endLevel);
        } else if (current.level.getDimension() == DIMENSION_THE_END) {
            Level overworldLevel = destination;
            if (overworldLevel == null || overworldLevel.getProvider() == null || overworldLevel.getDimension() != DIMENSION_OVERWORLD) return null;
            return overworldLevel.getSafeSpawn();
        } else {
            throw new IllegalArgumentException("Position must be in End or Overworld!");
        }
    }
}
