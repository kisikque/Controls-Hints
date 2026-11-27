package dev.controlsandhints;

import static dev.controlsandhints.api.Hint.Group.*;
import static dev.controlsandhints.api.Hint.Priority.*;
import static dev.controlsandhints.api.Hint.Input.key;
import static dev.controlsandhints.Text.*;

import dev.controlsandhints.api.ControlsAndHints;
import dev.controlsandhints.api.Hint;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.HitResult;

final class VanillaHints {
    static void register() {
        Predicate<Minecraft> walking = mc -> !mc.player.isPassenger();
        Predicate<Minecraft> ready = mc -> !mc.player.isUsingItem();
        List<Hint.Input> directions = List.of(key("key.forward"), key("key.left"), key("key.back"), key("key.right"));
        add("move", "move", Hint.Kind.BASIC, MAIN, BASIC, 0, directions, walking, null);
        basic("jump", MAIN, "key.jump", walking);
        basic("sneak", MAIN, "key.sneak", walking);
        basic("sprint", TRAVEL, "key.sprint", walking.and(mc -> !mc.player.isUnderWater()));
        basic("inventory", INVENTORY, "key.inventory", mc -> !mc.player.isPassenger());
        basic("attack", COMBAT, "key.attack", ready.and(mc -> hit(mc, HitResult.Type.ENTITY)));
        add("break", "break", Hint.Kind.BASIC, INTERACTION, BASIC, 0, List.of(key("key.attack")),
            ready.and(mc -> hit(mc, HitResult.Type.BLOCK) && !mc.player.isSpectator()), Items.IRON_PICKAXE);
        add("use", "use", Hint.Kind.BASIC, INTERACTION, BASIC, 0, List.of(key("key.use")),
            ready.and(mc -> hit(mc, HitResult.Type.BLOCK) &&
                (mc.player.getMainHandItem().getItem() instanceof BlockItem ||
                 mc.player.getOffhandItem().getItem() instanceof BlockItem)), null);
        context("shield", COMBAT, HIGH, "key.use", mc -> hand(mc, Items.SHIELD), Items.SHIELD);
        context("bow", COMBAT, HIGH, "key.use", mc -> (hand(mc, Items.BOW) || hand(mc, Items.CROSSBOW)) &&
            (mc.player.getAbilities().instabuild || mc.player.getProjectile(
                mc.player.getMainHandItem().getItem() instanceof ProjectileWeaponItem
                    ? mc.player.getMainHandItem() : mc.player.getOffhandItem()).isEmpty() == false ||
             charged(mc.player.getMainHandItem()) || charged(mc.player.getOffhandItem())), Items.BOW);
        context("spyglass", INTERACTION, HIGH, "key.use", mc -> hand(mc, Items.SPYGLASS), Items.SPYGLASS);
        context("eat", INTERACTION, MEDIUM, "key.use", mc ->
            (edible(mc, mc.player.getMainHandItem()) || edible(mc, mc.player.getOffhandItem())), Items.BREAD);
        context("swap", INVENTORY, LOW, "key.swapOffhand", mc -> !mc.player.getOffhandItem().isEmpty(), null);
        context("dismount", TRAVEL, MEDIUM, "key.sneak", mc -> mc.player.isPassenger(), null);
        context("horse_jump", TRAVEL, HIGH, "key.jump", mc -> mc.player.getVehicle() instanceof AbstractHorse horse &&
            horse.getControllingPassenger() == mc.player && horse.isSaddled(), Items.SADDLE);
        add("boat", "move", Hint.Kind.CONTEXTUAL, TRAVEL, MEDIUM, 1, directions,
            mc -> mc.player.getVehicle() instanceof Boat boat && boat.getControllingPassenger() == mc.player, Items.OAK_BOAT);
        add("horse", "move", Hint.Kind.CONTEXTUAL, TRAVEL, MEDIUM, 1, directions,
            mc -> mc.player.getVehicle() instanceof AbstractHorse horse && horse.getControllingPassenger() == mc.player, Items.SADDLE);
        context("rocket", TRAVEL, HIGH, "key.use", mc -> mc.player.isFallFlying() && hand(mc, Items.FIREWORK_ROCKET), Items.FIREWORK_ROCKET);
        context("edit_sign", INTERACTION, HIGH, "key.use", mc -> hit(mc, HitResult.Type.BLOCK)
            && mc.level.getBlockEntity(((net.minecraft.world.phys.BlockHitResult) mc.hitResult).getBlockPos())
            instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign && !sign.isWaxed()
            && !mc.player.isShiftKeyDown() && !sign.canExecuteClickCommands(sign.isFacingFrontText(mc.player), mc.player), Items.OAK_SIGN);
        add("guide", "guide", Hint.Kind.SYSTEM, OTHER, LOW, 0, List.of(key("key.controlsandhints.guide")), mc -> false, null);
        add("show", "show", Hint.Kind.SYSTEM, OTHER, LOW, 0, List.of(key("key.controlsandhints.show")), mc -> false, null);
    }

    private static boolean charged(ItemStack stack) {
        return stack.is(Items.CROSSBOW) && CrossbowItem.isCharged(stack);
    }

    private static boolean edible(Minecraft mc, ItemStack stack) {
        var food = stack.getFoodProperties(mc.player);
        return food != null && mc.player.canEat(food.canAlwaysEat());
    }

    private static boolean hit(Minecraft mc, HitResult.Type type) {
        return mc.hitResult != null && mc.hitResult.getType() == type;
    }

    private static boolean hand(Minecraft mc, Item item) {
        return mc.player.getMainHandItem().is(item) || mc.player.getOffhandItem().is(item);
    }

    private static void basic(String id, Hint.Group group, String mapping, Predicate<Minecraft> available) {
        add(id, id, Hint.Kind.BASIC, group, BASIC, 0, List.of(key(mapping)), available, null);
    }

    private static void context(String id, Hint.Group group, Hint.Priority priority, String mapping,
                                Predicate<Minecraft> available, Item icon) {
        add(id, id, Hint.Kind.CONTEXTUAL, group, priority, 0, List.of(key(mapping)), available, icon);
    }

    static void add(String id, String action, Hint.Kind kind, Hint.Group group, Hint.Priority priority,
                    int specificity, List<Hint.Input> inputs, Predicate<Minecraft> available, Item icon) {
        ControlsAndHints.register(new Hint(id(id), id(action), t("hint." + id), t("hint." + id + ".desc"),
            kind, group, priority, specificity, inputs, available, icon == null ? ItemStack.EMPTY : new ItemStack(icon),
            action.equals("move") ? Hint.InputMode.ALTERNATIVES : Hint.InputMode.COMBINATION));
    }
}
