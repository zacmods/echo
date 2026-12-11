package com.zacmods.echo.game;

import com.zacmods.echo.Echo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.function.UnaryOperator;

/**
 * Team-colored armor: leather dyed in the side's color, with the same protection
 * as iron armor (2, 6, 5 and 2 armor points), so it looks distinct but fights the same.
 * Worn by players and their ghosts.
 */
public final class TeamArmor {
    private TeamArmor() {
    }

    /** Dresses an entity in its side's armor; extra is applied to each piece (players add Protection). */
    public static void equip(LivingEntity entity, TeamColor color, UnaryOperator<ItemStack> extra) {
        entity.setItemSlot(EquipmentSlot.HEAD, extra.apply(piece(Items.LEATHER_HELMET, EquipmentSlotGroup.HEAD, 2.0, "helmet", color)));
        entity.setItemSlot(EquipmentSlot.CHEST, extra.apply(piece(Items.LEATHER_CHESTPLATE, EquipmentSlotGroup.CHEST, 6.0, "chestplate", color)));
        entity.setItemSlot(EquipmentSlot.LEGS, extra.apply(piece(Items.LEATHER_LEGGINGS, EquipmentSlotGroup.LEGS, 5.0, "leggings", color)));
        entity.setItemSlot(EquipmentSlot.FEET, extra.apply(piece(Items.LEATHER_BOOTS, EquipmentSlotGroup.FEET, 2.0, "boots", color)));
    }

    private static ItemStack piece(Item item, EquipmentSlotGroup slot, double armor, String name, TeamColor color) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color.armorRgb()));
        // Replaces leather's own armor value with iron's
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                .add(Attributes.ARMOR, new AttributeModifier(Echo.id("armor." + name), armor, AttributeModifier.Operation.ADD_VALUE), slot)
                .build());
        return stack;
    }
}
