package org.powernukkitx.entity.projectile;

import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.effect.Effect;
import org.powernukkitx.entity.effect.PotionApplicationMode;
import org.powernukkitx.entity.effect.PotionType;
import org.powernukkitx.entity.item.EntityAreaEffectCloud;
import org.powernukkitx.entity.mob.EntityEnderDragon;
import org.powernukkitx.level.Position;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.DoubleTag;
import org.powernukkitx.nbt.tag.FloatTag;
import org.powernukkitx.nbt.tag.ListTag;
import org.jetbrains.annotations.NotNull;

import java.util.List;


public class EntityDragonFireball extends EntityProjectile {

    @Override
    @NotNull
    public String getIdentifier() {
        return DRAGON_FIREBALL;
    }

    public EntityDragonFireball(IChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }


    @Override
    public float getHeight() {
        return 0.3125f;
    }

    @Override
    public float getWidth() {
        return 0.3125f;
    }

    @Override
    public float getLength() {
        return 0.3125f;
    }

    @Override
    public boolean onUpdate(int currentTick) {
        if (this.closed) {
            return false;
        }

        boolean hasUpdate = super.onUpdate(currentTick);

        if (this.age > 1200 || this.isCollided) {
            this.kill();
            hasUpdate = true;
        }

        return hasUpdate;
    }

    @Override
    public void onCollideWithEntity(Entity entity) {
        if (!(entity instanceof EntityEnderDragon)) onCollide();
    }

    @Override
    protected void onCollideWithBlock(Position position, Vector3 motion) {
        onCollide();
    }

    protected void onCollide() {
        this.close();
        EntityAreaEffectCloud entity = (EntityAreaEffectCloud) Entity.createEntity(Entity.AREA_EFFECT_CLOUD, getChunk(),
                new CompoundTag().putList("Pos", new ListTag<>()
                                .add(new FloatTag(x))
                                .add(new FloatTag(y))
                                .add(new FloatTag(z))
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
                        .putInt("Duration", 200)
                        .putInt("ReapplicationDelay", 10)
                        .putFloat("InitialRadius", 3.5f)
                        .putFloat("Radius", 3.5f)
                        .putFloat("RadiusChangeOnPickup", 0)
                        .putFloat("RadiusPerTick", -0.01f)
        );

        if (entity != null) {
            List<Effect> effects = PotionType.get(PotionType.HARMING.id()).getEffects(PotionApplicationMode.DRINK);
            for (Effect effect : effects) {
                if (effect != null) {
                    entity.cloudEffects.add(effect.setVisible(true).setAmbient(false));
                }
            }
            entity.spawnToAll();
        }
    }

    @Override
    public String getOriginalName() {
        return "Dragon FireBall";
    }
}
