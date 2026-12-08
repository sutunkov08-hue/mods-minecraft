package com.mobsouls.item;

import com.mobsouls.MobSouls;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.World;

import java.util.List;

public class SoulItem extends Item {
    public static final String MOB_ID_KEY = "MobId";

    public SoulItem(Settings settings) {
        super(settings);
    }

    public static Identifier getMobId(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        if (nbt != null && nbt.contains(MOB_ID_KEY)) {
            return Identifier.tryParse(nbt.getString(MOB_ID_KEY));
        }
        return null;
    }

    public static ItemStack forMob(EntityType<?> type) {
        ItemStack stack = new ItemStack(MobSouls.SOUL);
        stack.getOrCreateNbt().putString(MOB_ID_KEY, Registries.ENTITY_TYPE.getId(type).toString());
        return stack;
    }

    public static MutableText mobName(Identifier mobId) {
        return Text.translatable(Util.createTranslationKey("entity", mobId));
    }

    @Override
    public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        Identifier mobId = getMobId(stack);
        if (mobId != null) {
            tooltip.add(mobName(mobId).formatted(Formatting.AQUA));
        }
        super.appendTooltip(stack, world, tooltip, context);
    }

    @Override
    public Text getName(ItemStack stack) {
        Identifier mobId = getMobId(stack);
        if (mobId != null) {
            return Text.translatable("item.mobsouls.soul.named", mobName(mobId));
        }
        return super.getName(stack);
    }
}
