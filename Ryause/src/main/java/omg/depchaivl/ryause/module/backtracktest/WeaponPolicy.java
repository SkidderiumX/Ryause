package omg.depchaivl.ryause.module.backtracktest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;

public final class WeaponPolicy {
    private final WeaponPolicy.Cache cache = new WeaponPolicy.Cache(0, false, 0);

    public static final WeaponPolicy SHARED = new WeaponPolicy();
    private final Map<String, Boolean> flags = new HashMap<String, Boolean>();
    private List<String> extraItems = Collections.emptyList();

    public WeaponPolicy() {
        this.flags.put("swords", true);
    }

    private boolean flag(String key) {
        Boolean value = this.flags.get(key);
        return value != null && value;
    }

    private List<String> names(String key) {
        return this.extraItems;
    }

    public void setAllowed(String key, boolean allowed) {
        this.flags.put(key, allowed);
    }

    public void setExtraItems(List<String> items) {
        this.extraItems = ItemPolicyService.canonicalize(items);
    }

    public boolean sticksEnabled() {
        return ItemPolicyService.contains(this.extraItems, 280);
    }

    public void setSticksEnabled(boolean enabled) {
        List<String> items = new ArrayList<String>(this.extraItems);
        for (int index = items.size() - 1; index >= 0; index--) {
            if (ItemPolicyService.identifier(items.get(index)) == 280) {
                items.remove(index);
            }
        }
        if (enabled) {
            items.add(ItemPolicyService.name(280));
        }
        this.setExtraItems(items);
    }

    public boolean isAllowed(ItemStack stack, int selectedSlot) {
        if (stack == null) {
            return this.flag("fist");
        }
        int groups = enchantmentGroups(stack);
        return this.selectedSetting(selectedSlot) || this.groupAllowed(groups) || this.itemAllowed(stack.getItem());
    }

    private boolean selectedSetting(int selected) {
        if (selected >= 0 && selected < 9) {
            return this.flag(Integer.toString(selected + 1));
        }
        switch (selected) {
            case -1:
                return this.flag("fist");
            case 9:
                return this.flag("enchant_sharpness");
            case 10:
                return this.flag("enchant_knockback");
            case 11:
                return this.flag("enchant_fire_aspect");
            case 12:
                return this.flag("axes");
            case 13:
                return this.flag("swords");
            default:
                throw new IllegalArgumentException("Slot outside setting records: " + selected);
        }
    }

    private boolean groupAllowed(int groups) {
        return (groups & 1) != 0 && this.flag("enchant_sharpness")
                || (groups & 2) != 0 && this.flag("enchant_knockback")
                || Integer.compareUnsigned(groups, 4) >= 0 && this.flag("enchant_fire_aspect");
    }

    private boolean itemAllowed(Item item) {
        return allowedIdentifier(item == null ? null : Item.getIdFromItem(item),
                this.flag("fist"), this.flag("swords"), this.flag("axes"), this.names("extra_items"));
    }

    public static boolean allowedIdentifier(Integer identifier, boolean fist, boolean swords, boolean axes,
                                            List<String> extraItems) {
        if (identifier == null) {
            return fist;
        }
        int id = identifier;
        int bit = id - 258;
        if (Integer.compareUnsigned(bit, 29) < 0) {
            if ((33834496 >>> bit & 1) != 0) {
                return swords;
            }
            if ((270671873 >>> bit & 1) != 0) {
                return axes;
            }
        }
        return id == 0 ? fist : ItemPolicyService.contains(extraItems, id);
    }

    public int firstAllowedSlot(InventoryPlayer inventory) {
        for (int slot = 0; slot < 9; slot++) {
            if (this.flag(Integer.toString(slot + 1))) {
                return slot;
            }
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack != null && (this.groupAllowed(enchantmentGroups(stack)) || this.itemAllowed(stack.getItem()))) {
                return slot;
            }
        }
        return -1;
    }

    public boolean isWeapon(EntityPlayer player) {
        if (player == null) {
            return false;
        }
        this.updateCache(player);
        return this.cache.allowed;
    }

    public int classificationFlags(EntityPlayer player) {
        if (player == null) {
            return 0;
        }
        this.updateCache(player);
        return this.cache.groups;
    }

    private void updateCache(final EntityPlayer player) {
        this.cache.update(player.ticksExisted, new WeaponPolicy.Classification() {
            private ItemStack stack;

            @Override
            public int groups() {
                this.stack = player.inventory.getStackInSlot(player.inventory.currentItem);
                return this.stack == null ? 0 : WeaponPolicy.enchantmentGroups(this.stack);
            }

            @Override
            public boolean allowed(int groups) {
                if (this.stack == null) {
                    return WeaponPolicy.this.flag("fist");
                }
                return WeaponPolicy.this.selectedSetting(player.inventory.currentItem)
                        || WeaponPolicy.this.groupAllowed(groups)
                        || WeaponPolicy.this.itemAllowed(this.stack.getItem());
            }
        });
    }

    public static int enchantmentGroups(ItemStack stack) {
        NBTTagList tags = stack.getEnchantmentTagList();
        if (tags == null) {
            return 0;
        }
        int groups = 0;
        for (int index = 0; index < tags.tagCount(); index++) {
            groups |= enchantmentGroup(tags.getCompoundTagAt(index).getShort("id") & '\uffff');
        }
        return groups;
    }

    public static int enchantmentGroup(int unsignedShort) {
        switch (unsignedShort & 65535) {
            case 16:
                return 1;
            case 19:
                return 2;
            case 20:
                return 4;
            default:
                return 0;
        }
    }

    public static final class Cache {
        public int key;
        public int groups;
        public boolean allowed;

        public Cache(int key, boolean allowed, int groups) {
            this.key = key;
            this.allowed = allowed;
            this.groups = groups;
        }

        public void update(int counter, WeaponPolicy.Classification classification) {
            if (counter != this.key) {
                this.key = counter;
                this.groups = 0;
                this.groups = classification.groups();
                this.allowed = classification.allowed(this.groups);
            }
        }
    }

    public interface Classification {
        int groups();

        boolean allowed(int groups);
    }
}
