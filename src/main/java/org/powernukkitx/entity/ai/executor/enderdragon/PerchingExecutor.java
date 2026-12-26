package org.powernukkitx.entity.ai.executor.enderdragon;

import org.powernukkitx.Player;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.ai.executor.EntityControl;
import org.powernukkitx.entity.ai.executor.IBehaviorExecutor;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.entity.effect.Effect;
import org.powernukkitx.entity.effect.PotionApplicationMode;
import org.powernukkitx.entity.effect.PotionType;
import org.powernukkitx.entity.item.EntityAreaEffectCloud;
import org.powernukkitx.level.Location;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.FloatTag;
import org.powernukkitx.nbt.tag.ListTag;

import java.util.List;


public class PerchingExecutor implements EntityControl, IBehaviorExecutor {

    private int stayTick = -1;
    private int approachTicks = 0;

    public PerchingExecutor() {
    }

    private Vector3 resolvePerchTarget(EntityIntelligent entity) {
        var level = entity.getLevel();
        if (level != null && level.getEndDragonFight() != null && level.getEndDragonFight().hasExitPortalLocation()) {
            var portal = level.getEndDragonFight().getExitPortalLocation();
            return new Vector3(portal.x + 0.5, portal.y + 4.0, portal.z + 0.5);
        }
        int highest = level != null ? level.getHighestBlockAt(0, 0) : 64;
        return new Vector3(0.5, Math.max(64, highest) + 4.0, 0.5);
    }

    @Override
    public boolean execute(EntityIntelligent entity) {
        Vector3 target = resolvePerchTarget(entity);
        if (stayTick >= 0) {
            stayTick++;
        } else {
            approachTicks++;
            if (approachTicks > 240) {
                return false;
            }
        }
        double horizontalDist = entity.toHorizontal().distance(target.toHorizontal());
        if (stayTick >= 0 || (horizontalDist <= 5.0 && Math.abs(entity.y - target.y) <= 8.0)) {
            if (stayTick == -1) stayTick = 0;
            removeRouteTarget(entity);
            entity.setMotion(Vector3.ZERO);
            entity.setPosition(target);
            if (stayTick == 25) {
                entity.getViewers().values().stream().filter(player -> player.distance(new Vector3(0, 64, 0)) <= 20).findAny().ifPresent(player -> {
                    setLookTarget(entity, player);
                    Vector3 toPlayerVector = new Vector3(player.x - entity.x, player.y - entity.y, player.z - entity.z);
                    if (toPlayerVector.lengthSquared() < 1e-6) {
                        toPlayerVector = new Vector3(0, 0, 1);
                    } else {
                        toPlayerVector = toPlayerVector.normalize();
                    }
                    Location location = entity.getLocation().add(toPlayerVector.multiply(8));
                    location.y = location.level.getHighestBlockAt(location.toHorizontal()) + 1;
                    EntityAreaEffectCloud areaEffectCloud = (EntityAreaEffectCloud) Entity.createEntity(Entity.AREA_EFFECT_CLOUD, location.getChunk(),
                            new CompoundTag().putList("Pos", new ListTag<>()
                                            .add(new FloatTag(location.x))
                                            .add(new FloatTag(location.y))
                                            .add(new FloatTag(location.z))
                                    )
                                    .putList("Rotation", new ListTag<>()
                                            .add(new FloatTag(0))
                                            .add(new FloatTag(0))
                                    )
                                    .putList("Motion", new ListTag<>()
                                            .add(new FloatTag(0))
                                            .add(new FloatTag(0))
                                            .add(new FloatTag(0))
                                    )
                                    .putInt("Duration", 120)
                                    .putInt("ReapplicationDelay", 10)
                                    .putFloat("InitialRadius", 3.5f)
                                    .putFloat("Radius", 3.5f)
                                    .putFloat("Height", 1)
                                    .putFloat("RadiusChangeOnPickup", 0)
                                    .putFloat("RadiusPerTick", -0.01f)
                    );

                    if (areaEffectCloud != null) {
                        List<Effect> effects = PotionType.get(PotionType.HARMING.id()).getEffects(PotionApplicationMode.DRINK);
                        for (Effect effect : effects) {
                            if (effect != null) {
                                areaEffectCloud.cloudEffects.add(effect.setVisible(true).setAmbient(false));
                            }
                        }
                        areaEffectCloud.spawnToAll();
                    }
                });
            }
        } else {
            setRouteTarget(entity, target);
            setLookTarget(entity, target);
        }
        return stayTick <= 100;
    }


    @Override
    public void onStart(EntityIntelligent entity) {
        Vector3 target = resolvePerchTarget(entity);
        setLookTarget(entity, target);
        setRouteTarget(entity, target);
        stayTick = -1;
        approachTicks = 0;
    }

    @Override
    public void onStop(EntityIntelligent entity) {
        entity.getMemoryStorage().put(CoreMemoryTypes.FORCE_PERCHING, false);
        entity.setEnablePitch(false);
    }

    @Override
    public void onInterrupt(EntityIntelligent entity) {
        onStop(entity);
    }

}
