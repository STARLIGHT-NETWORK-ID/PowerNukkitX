package org.powernukkitx.level.generator.object;

import org.powernukkitx.inventory.Inventory;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.enchantment.Enchantment;
import org.powernukkitx.math.NukkitMath;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.ListTag;
import org.powernukkitx.nbt.tag.Tag;
import org.powernukkitx.utils.ItemHelper;
import org.powernukkitx.utils.random.RandomSourceProvider;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public abstract class RandomizableContainer {

    protected final Map<List<ItemEntry>, RollEntry> pools;

    public RandomizableContainer() {
        this.pools = Maps.newLinkedHashMap();
    }

    public void create(Inventory inventory, RandomSourceProvider random) {
        int size = inventory.getSize();
        if (size <= 0) {
            return;
        }
        Item[] slots = new Item[size];
        populateSlots(slots, random);
        for (int slot = 0; slot < size; slot++) {
            if (slots[slot] != null && !slots[slot].isNull()) {
                inventory.setItem(slot, slots[slot]);
            }
        }
    }

    public ListTag<CompoundTag> createItemsTag(int size, RandomSourceProvider random) {
        ListTag<CompoundTag> itemsTag = new ListTag<>(Tag.TAG_Compound);
        if (size <= 0) {
            return itemsTag;
        }
        Item[] slots = new Item[size];
        populateSlots(slots, random);
        for (int slot = 0; slot < size; slot++) {
            Item item = slots[slot];
            if (item != null && !item.isNull()) {
                itemsTag.add(ItemHelper.write(item, slot));
            }
        }
        return itemsTag;
    }

    protected void populateSlots(Item[] slots, RandomSourceProvider random) {
        int size = slots.length;
        if (size <= 0) {
            return;
        }
        try {
            this.pools.forEach((pool, roll) -> {
                int totalWeight = roll.getTotalWeight();
                if (totalWeight <= 0) {
                    return;
                }
                for (int i = roll.getMin() == -1 ? roll.getMax() : NukkitMath.randomRange(random, roll.getMin(), roll.getMax()); i > 0; --i) {
                    int result = random.nextExclusiveInt(totalWeight);
                    for (ItemEntry entry : pool) {
                        result -= entry.getWeight();
                        if (result < 0) {
                            int index = random.nextExclusiveInt(size);
                            Item item = Item.get(entry.getId(), entry.getMeta(), NukkitMath.randomRange(random, entry.getMinCount(), entry.getMaxCount()));
                            applyRandomEnchantment(item, entry.getEnchantments(), random);
                            slots[index] = item;
                            break;
                        }
                    }
                }
            });
        } catch (Exception ignored) {}
    }

    protected void applyRandomEnchantment(Item item, Enchantment[] enchantments, RandomSourceProvider random) {
        if (enchantments.length == 0) {
            return;
        }

        List<Enchantment> compatible = new ArrayList<>();
        for (Enchantment enchantment : enchantments) {
            if (enchantment != null && enchantment.canEnchant(item)) {
                compatible.add(enchantment);
            }
        }

        if (compatible.isEmpty()) {
            return;
        }

        Enchantment enchantment = Enchantment.getEnchantment(compatible.get(random.nextInt(compatible.size())).id);
        enchantment.setLevel(random.nextInt(enchantment.getMaxLevel()) + 1);
        item.addEnchantment(enchantment);
    }

    protected static class RollEntry {

        private final int max;
        private final int min;
        private final int totalWeight;

        public RollEntry(int max, int totalWeight) {
            this(max, -1, totalWeight);
        }

        public RollEntry(int max, int min, int totalWeight) {
            this.max = max;
            this.min = min;
            this.totalWeight = totalWeight;
        }

        public int getMax() {
            return this.max;
        }

        public int getMin() {
            return this.min;
        }

        public int getTotalWeight() {
            return this.totalWeight;
        }
    }

    protected static class ItemEntry {

        private final String id;
        private final int meta;
        private final int maxCount;
        private final int minCount;
        private final int weight;
        private final Enchantment[] enchantments;

        public ItemEntry(String id, int weight) {
            this(id, 0, weight);
        }

        public ItemEntry(String id, int meta, int weight) {
            this(id, meta, 1, weight);
        }

        public ItemEntry(String id, int meta, int maxCount, int weight) {
            this(id, meta, maxCount, 1, weight);
        }

        public ItemEntry(String id, int meta, int maxCount, int minCount, int weight) {
            this(id, meta, maxCount, minCount, weight, Enchantment.EMPTY_ARRAY);
        }

        public ItemEntry(String id, int meta, int maxCount, int minCount, int weight, Enchantment[] enchantments) {
            this.id = id;
            this.meta = meta;
            this.maxCount = maxCount;
            this.minCount = minCount;
            this.weight = weight;
            this.enchantments = enchantments;
        }

        public String getId() {
            return this.id;
        }

        public int getMeta() {
            return this.meta;
        }

        public int getMaxCount() {
            return this.maxCount;
        }

        public int getMinCount() {
            return this.minCount;
        }

        public int getWeight() {
            return this.weight;
        }

        public Enchantment[] getEnchantments() {
            return this.enchantments;
        }
    }

    public static class PoolBuilder {

        private final List<ItemEntry> pool = Lists.newArrayList();
        private int totalWeight = 0;

        public PoolBuilder register(ItemEntry entry) {
            this.pool.add(entry);
            this.totalWeight += entry.getWeight();
            return this;
        }

        public List<ItemEntry> build() {
            return this.pool;
        }

        public int getTotalWeight() {
            return this.totalWeight;
        }
    }

    private static final Enchantment[] DEFAULT_ENCHANTMENTS;

    protected Enchantment[] getDefaultEnchantments() {
        return DEFAULT_ENCHANTMENTS;
    }

    static {
        List<Enchantment> enchantments = new ArrayList<>();
        for(Enchantment enchantment : Enchantment.getEnchantments()) {
            switch (enchantment.getId()) {
                case Enchantment.ID_SOUL_SPEED,
                     Enchantment.ID_SWIFT_SNEAK,
                     Enchantment.ID_WIND_BURST -> {
                }
                default -> enchantments.add(enchantment);
            }
        }
        DEFAULT_ENCHANTMENTS = enchantments.toArray(Enchantment[]::new);
    }
}
