package org.powernukkitx.entity.ai.executor.enderdragon;

import org.powernukkitx.Player;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityID;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.ai.executor.EntityControl;
import org.powernukkitx.entity.ai.executor.IBehaviorExecutor;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.level.Location;
import org.powernukkitx.math.BVector3;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.FloatTag;
import org.powernukkitx.nbt.tag.ListTag;

public class StrafeExecutor implements EntityControl, IBehaviorExecutor {

    private static final double MAX_ISLAND_RADIUS = 64.0;
    private boolean fired = false;
    private int ticks = 0;

    public StrafeExecutor() {
    }

    private Vector3 clampToIsland(EntityIntelligent entity, Player player) {
        Vector3 origin = entity.getMemoryStorage().get(CoreMemoryTypes.STAY_NEARBY);
        if (origin == null) {
            origin = new Vector3(0, 84, 0);
        }
        double dx = player.x - origin.x;
        double dz = player.z - origin.z;
        double horizDist = Math.hypot(dx, dz);
        if (horizDist <= MAX_ISLAND_RADIUS) {
            return new Vector3(player.x, Math.max(76.0, Math.min(104.0, player.y + 8.0)), player.z);
        }
        double scale = MAX_ISLAND_RADIUS / horizDist;
        return new Vector3(origin.x + dx * scale, Math.max(76.0, origin.y), origin.z + dz * scale);
    }

    @Override
    public boolean execute(EntityIntelligent entity) {
        if (fired || ++ticks > 80) return false;

        Player player = entity.getMemoryStorage().get(CoreMemoryTypes.NEAREST_PLAYER);
        if (player == null) return false;
        setLookTarget(entity, player);
        setRouteTarget(entity, clampToIsland(entity, player));

        if (entity.distance(player) <= 64) {

            Vector3 toPlayerVector = new Vector3(player.x - entity.x, player.y - entity.y, player.z - entity.z);
            if (toPlayerVector.lengthSquared() < 1e-6) {
                return false;
            }
            toPlayerVector = toPlayerVector.normalize();

            Location fireballLocation = entity.getLocation().add(toPlayerVector.multiply(5));
            double yaw = BVector3.getYawFromVector(toPlayerVector);
            double pitch = BVector3.getPitchFromVector(toPlayerVector);
            CompoundTag nbt = new CompoundTag()
                    .putList("Pos", new ListTag<FloatTag>()
                            .add(new FloatTag(fireballLocation.x))
                            .add(new FloatTag(fireballLocation.y))
                            .add(new FloatTag(fireballLocation.z)))
                    .putList("Motion", new ListTag<FloatTag>()
                            .add(new FloatTag(-Math.sin(yaw / 180 * Math.PI) * Math.cos(pitch / 180 * Math.PI)))
                            .add(new FloatTag(-Math.sin(pitch / 180 * Math.PI)))
                            .add(new FloatTag(Math.cos(yaw / 180 * Math.PI) * Math.cos(pitch / 180 * Math.PI))))
                    .putList("Rotation", new ListTag<FloatTag>()
                            .add(new FloatTag(0))
                            .add(new FloatTag(0)));

            Entity projectile = Entity.createEntity(EntityID.DRAGON_FIREBALL, entity.level.getChunk(entity.getChunkX(), entity.getChunkZ()), nbt);
            if (projectile != null) {
                projectile.spawnToAll();
            }
            this.fired = true;
            return false;
        }
        return true;
    }


    @Override
    public void onStart(EntityIntelligent entity) {
        this.fired = false;
        this.ticks = 0;
        Player player = entity.getMemoryStorage().get(CoreMemoryTypes.NEAREST_PLAYER);
        if (player == null) return;
        setLookTarget(entity, player);
        setRouteTarget(entity, clampToIsland(entity, player));
    }

    @Override
    public void onStop(EntityIntelligent entity) {
        entity.setEnablePitch(false);
        entity.getMemoryStorage().clear(CoreMemoryTypes.LAST_ENDER_CRYSTAL_DESTROY);
    }

    @Override
    public void onInterrupt(EntityIntelligent entity) {
        onStop(entity);
    }

}
