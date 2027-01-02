package org.powernukkitx.entity.mob;

import org.powernukkitx.Player;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.EntityWalkable;
import org.powernukkitx.entity.ai.EntityAI;
import org.powernukkitx.entity.ai.behaviorgroup.IBehaviorGroup;
import org.powernukkitx.entity.ai.controller.LookController;
import org.powernukkitx.entity.ai.controller.WalkController;
import org.powernukkitx.entity.ai.evaluator.EntityCheckEvaluator;
import org.powernukkitx.entity.ai.evaluator.PassByTimeEvaluator;
import org.powernukkitx.entity.ai.evaluator.ProbabilityEvaluator;
import org.powernukkitx.entity.ai.evaluator.RandomSoundEvaluator;
import org.powernukkitx.entity.ai.executor.EndermanBlockExecutor;
import org.powernukkitx.entity.ai.executor.FlatRandomRoamExecutor;
import org.powernukkitx.entity.ai.executor.MeleeAttackExecutor;
import org.powernukkitx.entity.ai.executor.PlaySoundExecutor;
import org.powernukkitx.entity.ai.executor.StaringAttackTargetExecutor;
import org.powernukkitx.entity.ai.executor.TeleportExecutor;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.entity.ai.route.finder.impl.SimpleFlatAStarRouteFinder;
import org.powernukkitx.entity.ai.route.posevaluator.WalkingPosEvaluator;
import org.powernukkitx.entity.ai.sensor.ISensor;
import org.powernukkitx.entity.ai.sensor.NearestEntitySensor;
import org.powernukkitx.entity.ai.sensor.PlayerStaringSensor;
import org.powernukkitx.entity.components.HealthComponent;
import org.powernukkitx.entity.components.MovementComponent;
import org.powernukkitx.entity.item.EntityAreaEffectCloud;
import org.powernukkitx.entity.projectile.EntityDragonFireball;
import org.powernukkitx.entity.projectile.EntityProjectile;
import org.powernukkitx.event.entity.EntityDamageByEntityEvent;
import org.powernukkitx.event.entity.EntityDamageEvent;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.enchantment.Enchantment;
import org.powernukkitx.level.GameRule;
import org.powernukkitx.level.Sound;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.utils.Utils;

import org.cloudburstmc.protocol.bedrock.data.actor.ActorFlags;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class EntityEnderman extends EntityMob implements EntityWalkable {

    @Override
    @NotNull
    public String getIdentifier() {
        return ENDERMAN;
    }

    public EntityEnderman(IChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }

    @Override
    public IBehaviorGroup requireBehaviorGroup() {
        return EntityAI.of(this)
                .coreBehavior(new StaringAttackTargetExecutor())
                .behavior(new PlaySoundExecutor(Sound.MOB_ENDERMEN_IDLE, 0.8f, 1.2f, 1, 1))
                        .when(all(not(new EntityCheckEvaluator(CoreMemoryTypes.ATTACK_TARGET)), new RandomSoundEvaluator()))
                .behavior(new PlaySoundExecutor(Sound.MOB_ENDERMEN_SCREAM, 0.8f, 1.2f, 1, 1))
                        .when(all(new EntityCheckEvaluator(CoreMemoryTypes.ATTACK_TARGET), new RandomSoundEvaluator(10, 7)))
                .behavior(new TeleportExecutor(16, 5, 16))
                        .when(any(
                                all(entity -> getLevel().isRaining(),
                                        entity -> !isUnderBlock(),
                                        entity -> getLevel().getTick()%10 == 0),
                                entity -> hasWaterAt(0),
                                all(
                                        entity -> getMemoryStorage().isEmpty(CoreMemoryTypes.ATTACK_TARGET),
                                        entity -> getLevel().getTick()%20==0,
                                        new ProbabilityEvaluator(2, 25)),
                                all(
                                        entity -> !getMemoryStorage().isEmpty(CoreMemoryTypes.ATTACK_TARGET),
                                        new ProbabilityEvaluator(1, 20),
                                        new PassByTimeEvaluator(CoreMemoryTypes.LAST_BE_ATTACKED_TIME, 0, 10)
                                )
                        ))
                .behavior(new MeleeAttackExecutor(CoreMemoryTypes.ATTACK_TARGET, 0.35f, 64, true, 30))
                        .when(all(
                                new EntityCheckEvaluator(CoreMemoryTypes.ATTACK_TARGET),
                                any(
                                        entity -> getMemoryStorage().get(CoreMemoryTypes.ATTACK_TARGET) instanceof Player p && (p.isSurvival() || p.isAdventure()),
                                        entity -> {
                                            Entity target = getMemoryStorage().get(CoreMemoryTypes.ATTACK_TARGET);
                                            return target instanceof EntityIntelligent && !(target instanceof EntityEnderDragon) && !(target instanceof EntityEnderman);
                                        }
                                )
                        ))
                .behavior(new EndermanBlockExecutor())
                        .when(all(
                                entity -> getLevel().getGameRules().getBoolean(GameRule.MOB_GRIEFING),
                                entity -> getLevel().getTick()%60 == 0,
                                new ProbabilityEvaluator(1,20)
                        ))
                .behavior(new FlatRandomRoamExecutor(0.23f, 12, 100, false, -1, true, 10))
                .sensors(
                        new PlayerStaringSensor(64, 5, true),
                        new NearestEntitySensor(EntityEndermite.class, CoreMemoryTypes.NEAREST_ENDERMITE, 64, 0, ISensor.DEFAULT_TARGETING_PERIOD)
                )
                .controllers(new WalkController(), new LookController(true, true))
                .routeFinder(new SimpleFlatAStarRouteFinder(new WalkingPosEvaluator(), this))
                .build();
    }

    @Override
    protected void initEntity() {
        this.diffHandDamage = new float[]{4f, 7f, 10f};
        super.initEntity();
    }

    @Override
    public float getWidth() {
        return 0.6f;
    }

    @Override
    public float getHeight() {
        return 2.9f;
    }

    @Override
    public HealthComponent getComponentHealth() {
        return HealthComponent.value(40);
    }

    @Override
    protected @Nullable MovementComponent getComponentMovement() {
        float behaviorMovement = this.isAngry() ? 0.35f : 0.23f;
        return MovementComponent.value(behaviorMovement);
    }

    @Override
    public String getOriginalName() {
        return "Enderman";
    }

    @Override
    public Set<String> typeFamily() {
        return Set.of("enderman", "monster", "mob");
    }

    @Override
    public boolean isPreventingSleep(Player player) {
        return this.getDataFlag(ActorFlags.ANGRY);
    }

    @Override
    public Item[] getDrops(@NotNull Item weapon) {
        int looting = weapon.getEnchantmentLevel(Enchantment.ID_LOOTING);
        List<Item> drops = new ArrayList<>();

        int pearls = Utils.rand(0, 1 + looting);
        if (pearls > 0) {
            drops.add(Item.get(Item.ENDER_PEARL, 0, pearls));
        }

        Item hand = getItemInHand();
        if (!hand.isNull()) {
            drops.add(hand);
        }

        return drops.toArray(Item.EMPTY_ARRAY);
    }


    private static boolean isDragonOrHazardDamager(Entity damager) {
        return damager instanceof EntityEnderDragon
                || damager instanceof EntityDragonFireball
                || damager instanceof EntityAreaEffectCloud
                || damager instanceof EntityEnderman;
    }

    @Override
    public boolean attack(EntityDamageEvent source) {
        if (source.getCause() == EntityDamageEvent.DamageCause.PROJECTILE) {
            if (source instanceof EntityDamageByEntityEvent event) {
                if (event.getDamager() instanceof EntityProjectile projectile) {
                    Entity shooter = projectile.shootingEntity;
                    if (shooter != null && !isDragonOrHazardDamager(shooter)
                            && (!(shooter instanceof Player p) || p.isSurvival() || p.isAdventure())) {
                        getMemoryStorage().put(CoreMemoryTypes.ATTACK_TARGET, shooter);
                    }
                }
            }
            new TeleportExecutor(16, 5, 16).execute(this);
            source.setCancelled();
            return false;
        }

        // Prevent Dragon hits / Dragon Fireball / Dragon Breath from aggroing Enderman onto the Dragon or nearby Players.
        if (source instanceof EntityDamageByEntityEvent event && isDragonOrHazardDamager(event.getDamager())) {
            Entity previousTarget = getMemoryStorage().get(CoreMemoryTypes.ATTACK_TARGET);
            boolean hit = super.attack(source);
            if (previousTarget != null && !isDragonOrHazardDamager(previousTarget)) {
                getMemoryStorage().put(CoreMemoryTypes.ATTACK_TARGET, previousTarget);
            } else {
                getMemoryStorage().clear(CoreMemoryTypes.ATTACK_TARGET);
                getMemoryStorage().clear(CoreMemoryTypes.STARING_PLAYER);
            }
            if (hit) {
                new TeleportExecutor(16, 5, 16).execute(this);
            }
            return hit;
        }

        if (source.getCause() == EntityDamageEvent.DamageCause.MAGIC) {
            boolean hit = super.attack(source);
            if (hit) {
                new TeleportExecutor(16, 5, 16).execute(this);
            }
            return hit;
        }

        return super.attack(source);
    }
}
