package org.powernukkitx.block;

import org.powernukkitx.block.definition.BlockDefinition;

import org.powernukkitx.Player;
import org.powernukkitx.block.property.CommonBlockProperties;
import org.powernukkitx.block.property.enums.PortalAxis;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemBlock;
import org.powernukkitx.level.Level;
import org.powernukkitx.math.AxisAlignedBB;
import org.powernukkitx.math.BlockFace;
import org.powernukkitx.math.BlockVector3;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.utils.Faceable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

/**
 * The alias is NetherPortal.
 */
public class BlockPortal extends BlockFlowable implements Faceable {
    public static final BlockProperties PROPERTIES = new BlockProperties(PORTAL, CommonBlockProperties.PORTAL_AXIS);
    public static final BlockDefinition DEFINITION = FLOWABLE.toBuilder()
            .hardness(-1)
            .lightEmission(11)
            .canBePushed(false)
            .canBePulled(false)
            .canHarvestWithHand(false)
            .hasEntityCollision(true)
            .canBeFlowedInto(false)
            .build();

    @Override
    @NotNull public BlockProperties getProperties() {
        return PROPERTIES;
    }

    public BlockPortal() {
        this(PROPERTIES.getDefaultState());
    }

    public BlockPortal(BlockState blockstate) {
        super(blockstate, DEFINITION);
    }

    @Override
    public String getName() {
        return "Nether Portal Block";
    }

    
    @Override
    public boolean isBreakable(@NotNull Vector3 vector, int layer, @Nullable BlockFace face, @Nullable Item item, @Nullable Player player) {
        return player != null && player.isCreative();
    }

    @Override
    public Item toItem() {
        return new ItemBlock(Block.get(BlockID.AIR));
    }

    @Override
    public boolean onBreak(Item item) {
        boolean result = super.onBreak(item);
        for (BlockFace face : BlockFace.values()) {
            Block b = this.getSide(face);
            if (b != null) {
                if (b instanceof BlockPortal) {
                    result &= b.onBreak(item);
                }
            }
        }
        return result;
    }

    @Override
    public int onUpdate(int type) {
        if (type != Level.BLOCK_UPDATE_NORMAL || this.level == null) {
            return 0;
        }
        if (!hasValidFrameSupport()) {
            destroyConnectedPortalPlane();
            return Level.BLOCK_UPDATE_NORMAL;
        }
        return 0;
    }

    private boolean hasValidFrameSupport() {
        PortalAxis axis = this.getPropertyValue(CommonBlockProperties.PORTAL_AXIS);
        if (!isPortalOrObsidian(this.getSide(BlockFace.UP)) || !isPortalOrObsidian(this.getSide(BlockFace.DOWN))) {
            return false;
        }
        boolean xValid = isPortalOrObsidian(this.getSide(BlockFace.EAST)) && isPortalOrObsidian(this.getSide(BlockFace.WEST));
        boolean zValid = isPortalOrObsidian(this.getSide(BlockFace.NORTH)) && isPortalOrObsidian(this.getSide(BlockFace.SOUTH));
        return switch (axis) {
            case X -> xValid;
            case Z -> zValid;
            default -> xValid || zValid;
        };
    }

    private static boolean isPortalOrObsidian(@Nullable Block block) {
        if (block == null) {
            return false;
        }
        String id = block.getId();
        return PORTAL.equals(id) || OBSIDIAN.equals(id);
    }

    private void destroyConnectedPortalPlane() {
        Deque<BlockVector3> queue = new ArrayDeque<>();
        Set<BlockVector3> visited = new HashSet<>();
        BlockVector3 start = this.asBlockVector3();
        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty() && visited.size() <= 512) {
            BlockVector3 pos = queue.poll();
            Block current = this.level.getBlock(pos.getX(), pos.getY(), pos.getZ());
            if (!PORTAL.equals(current.getId())) {
                continue;
            }
            this.level.setBlock(pos.getX(), pos.getY(), pos.getZ(), BlockAir.STATE.toBlock(), true, false);
            if (this.level.getPortalManager() != null) {
                this.level.getPortalManager().remove(this.level.getDimension(), pos);
            }
            for (BlockFace face : BlockFace.values()) {
                BlockVector3 next = pos.getSide(face);
                if (visited.add(next) && PORTAL.equals(this.level.getBlock(next.getX(), next.getY(), next.getZ()).getId())) {
                    queue.add(next);
                }
            }
        }
    }

    @Override
    public void afterRemoval(Block newBlock, boolean update) {
        if (!newBlock.getId().equals(PORTAL) && this.level != null && this.level.getPortalManager() != null) {
            this.level.getPortalManager().remove(this.level.getDimension(), this.asBlockVector3());
        }
    }

    @Override
    protected AxisAlignedBB recalculateBoundingBox() {
        return this;
    }

    @Override
    public BlockFace getBlockFace() {
        return BlockFace.fromHorizontalIndex(this.blockstate.specialValue() & 0x07);
    }
}