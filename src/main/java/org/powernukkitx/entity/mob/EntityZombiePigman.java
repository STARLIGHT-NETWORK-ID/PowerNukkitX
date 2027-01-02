package org.powernukkitx.entity.mob;

import org.powernukkitx.Player;
import org.powernukkitx.block.BlockTurtleEgg;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntitySmite;
import org.powernukkitx.entity.EntityWalkable;
import org.powernukkitx.entity.ai.EntityAI;
import org.powernukkitx.entity.ai.behaviorgroup.IBehaviorGroup;
import org.powernukkitx.entity.ai.controller.LookController;
import org.powernukkitx.entity.ai.controller.WalkController;
import org.powernukkitx.entity.ai.evaluator.EntityCheckEvaluator;
import org.powernukkitx.entity.ai.evaluator.MemoryCheckNotEmptyEvaluator;
import org.powernukkitx.entity.ai.evaluator.RandomSoundEvaluator;
import org.powernukkitx.entity.ai.executor.FlatRandomRoamExecutor;
import org.powernukkitx.entity.ai.executor.JumpExecutor;
import org.powernukkitx.entity.ai.executor.MeleeAttackExecutor;
import org.powernukkitx.entity.ai.executor.MoveToTargetExecutor;
import org.powernukkitx.entity.ai.executor.NearestBlockIncementExecutor;
import org.powernukkitx.entity.ai.executor.PlaySoundExecutor;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.entity.ai.route.finder.impl.SimpleFlatAStarRouteFinder;
import org.powernukkitx.entity.ai.route.posevaluator.WalkingPosEvaluator;
import org.powernukkitx.entity.ai.sensor.MemorizedBlockSensor;
import org.powernukkitx.entity.components.HealthComponent;
import org.powernukkitx.entity.components.MovementComponent;
import org.powernukkitx.entity.projectile.EntityProjectile;
import org.powernukkitx.event.entity.EntityDamageByEntityEvent;
import org.powernukkitx.event.entity.EntityDamageEvent;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemID;
import org.powernukkitx.item.enchantment.Enchantment;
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
import java.util.concurrent.ThreadLocalRandom;

/**
 * @author PikyCZ, Buddelbubi
 */
public class EntityZombiePigman extends EntityMob implements EntityWalkable, EntitySmite { //Mojang seems to have kept the old name?
    private static final double PACK_AGGRO_RADIUS_SQ = 32.0 * 32.0;
    private int angerTicks = 0;

    @Override
    @NotNull
    public String getIdentifier() {
        return ZOMBIE_PIGMAN;
    }


    public EntityZombiePigman(IChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }


    @Override
    public IBehaviorGroup requireBehaviorGroup() {
        float chaseSpeed = isBaby() ? 0.30f : 0.27f;
        float roamSpeed = isBaby() ? 0.22f : 0.18f;
        return EntityAI.of(this)
                .coreBehavior(new NearestBlockIncementExecutor())
                        .when(entity -> !getMemoryStorage().isEmpty(CoreMemoryTypes.NEAREST_BLOCK) && getMemoryStorage().get(CoreMemoryTypes.NEAREST_BLOCK) instanceof BlockTurtleEgg)
                .behavior(new PlaySoundExecutor(Sound.MOB_ZOMBIEPIG_ZPIG, isBaby() ? 1.3f : 0.8f, isBaby() ? 1.7f : 1.2f, 1, 1))
                        .when(new RandomSoundEvaluator())
                .behavior(new JumpExecutor())
                        .when(all(entity -> !getMemoryStorage().isEmpty(CoreMemoryTypes.NEAREST_BLOCK), entity -> entity.getCollisionBlocks().stream().anyMatch(block -> block instanceof BlockTurtleEgg)))
                        .period(10)
                .behavior(new MoveToTargetExecutor(CoreMemoryTypes.NEAREST_BLOCK, roamSpeed, true))
                        .when(new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.NEAREST_BLOCK))
                .behavior(new MeleeAttackExecutor(CoreMemoryTypes.ATTACK_TARGET, chaseSpeed, 40, true, 30))
                        .when(all(
                                new EntityCheckEvaluator(CoreMemoryTypes.ATTACK_TARGET),
                                entity -> angerTicks > 0
                        ))
                .behavior(new FlatRandomRoamExecutor(roamSpeed, 12, 100, false, -1, true, 10))
                .sensors(
                        new MemorizedBlockSensor(11, 5, 20)
                )
                .controllers(new WalkController(), new LookController(true, true))
                .routeFinder(new SimpleFlatAStarRouteFinder(new WalkingPosEvaluator(), this))
                .build();
    }

    public void becomeAngryAt(Entity attacker) {
        if (attacker == null || attacker == this || !attacker.isAlive() || attacker instanceof EntityZombiePigman) {
            return;
        }
        if (attacker instanceof Player p && (!p.isOnline() || (!p.isSurvival() && !p.isAdventure()))) {
            return;
        }
        boolean wasAngry = this.angerTicks > 0;
        this.angerTicks = ThreadLocalRandom.current().nextInt(400, 801);
        getMemoryStorage().put(CoreMemoryTypes.ATTACK_TARGET, attacker);
        if (!getDataFlag(ActorFlags.ANGRY)) {
            setDataFlag(ActorFlags.ANGRY, true);
        }
        if (!wasAngry && this.level != null) {
            this.level.addSound(this, Sound.MOB_ZOMBIEPIG_ZPIGANGRY);
        }
    }

    @Override
    public double getFloatingForceFactor() {
        return 0;
    }

    @Override
    protected void initEntity() {
        this.diffHandDamage = new float[]{2.5f, 3f, 4.5f};
        super.initEntity();
        getMemoryStorage().put(CoreMemoryTypes.LOOKING_BLOCK, BlockTurtleEgg.class);
        if (getEquipmentInventory().getItemInHand().isNull()) {
            setItemInHand(Item.get(Utils.rand(0, 99) < 5 ? Item.GOLDEN_SPEAR : Item.GOLDEN_SWORD));
        }
    }

    @Override
    protected void equipOnSpawn() {
        Item weapon = Item.get(Utils.rand(0, 19) == 0 ? ItemID.GOLDEN_SPEAR : ItemID.GOLDEN_SWORD);
        getEquipmentInventory().setItemInHand(enchantGear(weapon, 0.25f));
    }

    @Override
    public float getWidth() {
        return 0.6f;
    }

    @Override
    public float getHeight() {
        return 1.9f;
    }

    @Override
    public HealthComponent getComponentHealth() {
        return HealthComponent.value(20);
    }

    @Override
    protected @Nullable MovementComponent getComponentMovement() {
        return MovementComponent.value(0.23f);
    }

    @Override
    public String getOriginalName() {
        return "Zombified Piglin";
    }

    @Override
    public Set<String> typeFamily() {
        return Set.of("zombie_pigman", "undead", "monster", "mob");
    }

    @Override
    public boolean isUndead() {
        return true;
    }

    @Override
    public boolean isFireImmune() {
        return true;
    }

    @Override
    public boolean isPreventingSleep(Player player) {
        return this.getDataFlag(ActorFlags.ANGRY);
    }

    @Override
    public boolean onUpdate(int currentTick) {
        burn(this);
        if (angerTicks > 0) {
            angerTicks--;
            Entity target = getMemoryStorage().get(CoreMemoryTypes.ATTACK_TARGET);
            boolean invalidTarget = target == null || !target.isAlive() || target.isClosed()
                    || (target instanceof Player p && (!p.isOnline() || (!p.isSurvival() && !p.isAdventure())));
            if (angerTicks <= 0 || invalidTarget) {
                angerTicks = 0;
                getMemoryStorage().clear(CoreMemoryTypes.ATTACK_TARGET);
                if (getDataFlag(ActorFlags.ANGRY)) {
                    setDataFlag(ActorFlags.ANGRY, false);
                }
            }
        }
        if (currentTick % 20 == 0) {
            EntityZombie.pickupItems(this);
        }
        return super.onUpdate(currentTick);
    }

    @Override
    public Integer getExperienceDrops() {
        return isBaby() ? 7 : 5;
    }

    @Override
    public Item[] getDrops(@NotNull Item weapon) {
        int looting = weapon.getEnchantmentLevel(Enchantment.ID_LOOTING);
        List<Item> drops = new ArrayList<>();

        int flesh = Utils.rand(0, 1 + looting);
        if (flesh > 0) {
            drops.add(Item.get(Item.ROTTEN_FLESH, 0, flesh));
        }

        int nuggets = Utils.rand(0, 1 + looting);
        if (nuggets > 0) {
            drops.add(Item.get(Item.GOLD_NUGGET, 0, nuggets));
        }

        Item hand = getEquipmentInventory().getItemInHand();
        if (!hand.isNull() && hand.getId() == Item.WARPED_FUNGUS_ON_A_STICK) {
            drops.add(hand.clone());
        }

        if (weapon != Item.AIR) {
            if (!hand.isNull() && hand.getId() != Item.WARPED_FUNGUS_ON_A_STICK
                    && Utils.rand(0, 99) < (25 + looting * 5)) {
                drops.add(hand.clone());
            }

            if (Utils.rand(0, 999) < (25 + looting * 10)) {
                drops.add(Item.get(Item.GOLD_INGOT, 0, 1));
            }
        }

        return drops.toArray(Item.EMPTY_ARRAY);
    }

    @Override
    public boolean attack(EntityDamageEvent source) {
        if (source.getCause() == EntityDamageEvent.DamageCause.DROWNING) {
            return false;
        }
        boolean result = super.attack(source);
        if (result && source instanceof EntityDamageByEntityEvent ev) {
            Entity attacker = ev.getDamager();
            if (attacker instanceof EntityProjectile proj && proj.shootingEntity != null) {
                attacker = proj.shootingEntity;
            }
            if (attacker != null && attacker != this && !(attacker instanceof EntityZombiePigman)) {
                becomeAngryAt(attacker);
                if (this.level != null) {
                    for (Entity nearby : this.level.getEntities()) {
                        if (nearby instanceof EntityZombiePigman other && other != this
                                && other.isAlive() && other.distanceSquared(this) <= PACK_AGGRO_RADIUS_SQ) {
                            other.becomeAngryAt(attacker);
                        }
                    }
                }
            } else {
                getMemoryStorage().clear(CoreMemoryTypes.ATTACK_TARGET);
            }
        }
        return result;
    }
}
