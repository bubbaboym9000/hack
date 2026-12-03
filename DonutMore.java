package com.nightfall.modules;

import com.nightfall.core.Category;
import com.nightfall.core.Module;
import com.nightfall.core.ModuleManager;
import com.nightfall.core.Setting;
import com.nightfall.util.InvUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractBoat;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Extra Donut SMP modules. Shown only on the Donut screen. */
public final class DonutMore {
    private DonutMore() {
    }

    public static void register(ModuleManager m) {
        m.add(new SmartOffhand());
        m.add(new AutoLog());
        m.add(new DeathCoords());
        m.add(new ArmorWarn());
        m.add(new PvpHud());
        m.add(new JunkDrop());
        m.add(new CropFarm());
        m.add(new ItemGlow());
        m.add(new VillagerGlow());
        m.add(new BoatFly());
        m.add(new SpawnerMiner());
        m.add(new CrystalBreak());
        m.add(new Surround());
        m.add(new WebTrap());
        m.add(new AutoMlg());
        m.add(new XpThrow());
        m.add(new TimeHud());
        m.add(new Waypoint());
    }

    private static void say(LocalPlayer player, String text) {
        player.displayClientMessage(Component.literal("[Donut] " + text), false);
    }

    private static int count(LocalPlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static boolean place(LocalPlayer player, BlockPos target, int hotbarSlot) {
        Minecraft client = Minecraft.getInstance();
        if (client.gameMode == null || client.level == null) {
            return false;
        }
        if (!client.level.getBlockState(target).canBeReplaced()) {
            return false;
        }
        for (Direction side : Direction.values()) {
            BlockPos neighbour = target.relative(side);
            if (client.level.getBlockState(neighbour).canBeReplaced()) {
                continue;
            }
            Direction face = side.getOpposite();
            Vec3 hit = Vec3.atCenterOf(neighbour).relative(face, 0.5);
            int previous = InvUtil.selectedSlot();
            InvUtil.select(hotbarSlot);
            client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(hit, face, neighbour, false));
            player.swing(InteractionHand.MAIN_HAND);
            InvUtil.select(previous);
            return true;
        }
        return false;
    }

    private static double durabilityLeft(ItemStack stack) {
        if (stack.isEmpty() || stack.getMaxDamage() <= 0) {
            return 1.0;
        }
        return 1.0 - (stack.getDamageValue() / (double) stack.getMaxDamage());
    }

    // ------------------------------------------------------------------

    public static final class SmartOffhand extends Module {
        private final Setting.Num health = num("Health", 12, 1, 20, 1);
        private int cooldown;

        public SmartOffhand() {
            super("SmartOffhand", "Totem in offhand when health is low, golden apple otherwise.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.gameMode == null || mc.screen != null) {
                return;
            }
            if (cooldown > 0) {
                cooldown--;
                return;
            }
            boolean totem = p.getHealth() <= health.i();
            ItemStack off = p.getOffhandItem();
            if (totem && off.is(Items.TOTEM_OF_UNDYING)) {
                return;
            }
            if (!totem && (off.is(Items.GOLDEN_APPLE) || off.is(Items.ENCHANTED_GOLDEN_APPLE))) {
                return;
            }
            int slot = InvUtil.findInventory(stack -> totem
                    ? stack.is(Items.TOTEM_OF_UNDYING)
                    : stack.is(Items.ENCHANTED_GOLDEN_APPLE) || stack.is(Items.GOLDEN_APPLE));
            if (slot < 0) {
                return;
            }
            mc.gameMode.handleInventoryMouseClick(
                    p.inventoryMenu.containerId, InvUtil.menuSlot(slot), 40, ClickType.SWAP, p);
            cooldown = 3;
        }
    }

    // ------------------------------------------------------------------

    public static final class AutoLog extends Module {
        private final Setting.Num health = num("Health", 6, 1, 16, 1);
        private boolean logged;

        public AutoLog() {
            super("AutoLog", "Disconnects when your health drops. Useful before a hardcore death.", Category.DONUT);
        }

        @Override
        protected void onEnable() {
            logged = false;
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (logged || p == null || p.isCreative() || p.getHealth() > health.i()) {
                return;
            }
            logged = true;
            p.connection.getConnection().disconnect(Component.literal("Nightfall AutoLog"));
        }
    }

    // ------------------------------------------------------------------

    public static final class DeathCoords extends Module {
        private static String last = "";
        private boolean saved;

        public DeathCoords() {
            super("DeathCoords", "Saves the coordinates of your last death.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null) {
                return;
            }
            if (mc.screen instanceof DeathScreen) {
                if (!saved) {
                    last = p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ();
                    say(p, "Died at " + last);
                    saved = true;
                }
            } else {
                saved = false;
            }
        }

        @Override
        public void onHud(GuiGraphics graphics) {
            if (mc.font == null || last.isEmpty()) {
                return;
            }
            graphics.drawString(mc.font, "Death " + last, 4, 28, 0xFFFF8888);
        }
    }

    // ------------------------------------------------------------------

    public static final class ArmorWarn extends Module {
        private final Setting.Num percent = num("Percent", 15, 5, 50, 5);
        private final Set<EquipmentSlot> warned = new HashSet<>();

        public ArmorWarn() {
            super("ArmorWarn", "Warns when a piece of armor is almost broken.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null) {
                return;
            }
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack stack = p.getItemBySlot(slot);
                if (stack.isEmpty() || stack.getMaxDamage() <= 0) {
                    warned.remove(slot);
                    continue;
                }
                if (durabilityLeft(stack) * 100.0 <= percent.i()) {
                    if (warned.add(slot)) {
                        say(p, slot.getName() + " is low");
                    }
                } else {
                    warned.remove(slot);
                }
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class PvpHud extends Module {
        public PvpHud() {
            super("PvpHud", "Counts totems, gaps, pearls, crystals, obsidian and XP.", Category.DONUT);
        }

        @Override
        public void onHud(GuiGraphics graphics) {
            LocalPlayer p = mc.player;
            if (p == null || mc.font == null) {
                return;
            }
            String line = String.format(Locale.ROOT, "Totem %d  Gap %d  Pearl %d  Crystal %d  Obs %d  XP %d",
                    count(p, Items.TOTEM_OF_UNDYING),
                    count(p, Items.GOLDEN_APPLE) + count(p, Items.ENCHANTED_GOLDEN_APPLE),
                    count(p, Items.ENDER_PEARL),
                    count(p, Items.END_CRYSTAL),
                    count(p, Items.OBSIDIAN),
                    count(p, Items.EXPERIENCE_BOTTLE));
            int x = mc.getWindow().getGuiScaledWidth() - mc.font.width(line) - 4;
            graphics.drawString(mc.font, line, x, 4, 0xFFFFF1C2);
        }
    }

    // ------------------------------------------------------------------

    public static final class JunkDrop extends Module {
        private final Setting.Num delay = num("Delay", 2, 0, 10, 1);
        private int cooldown;

        public JunkDrop() {
            super("JunkDrop", "Throws cobble, dirt, gravel, netherrack and deepslate out of your inventory.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.gameMode == null || mc.screen != null) {
                return;
            }
            if (cooldown > 0) {
                cooldown--;
                return;
            }
            for (int i = 9; i < 36; i++) {
                ItemStack stack = p.getInventory().getItem(i);
                if (!isJunk(stack)) {
                    continue;
                }
                mc.gameMode.handleInventoryMouseClick(
                        p.inventoryMenu.containerId, InvUtil.menuSlot(i), 1, ClickType.THROW, p);
                cooldown = delay.i();
                return;
            }
        }

        private static boolean isJunk(ItemStack stack) {
            return stack.is(Items.COBBLESTONE) || stack.is(Items.COBBLED_DEEPSLATE)
                    || stack.is(Items.DIRT) || stack.is(Items.GRAVEL)
                    || stack.is(Items.NETHERRACK) || stack.is(Items.ANDESITE)
                    || stack.is(Items.DIORITE) || stack.is(Items.GRANITE);
        }
    }

    // ------------------------------------------------------------------

    public static final class CropFarm extends Module {
        private final Setting.Num range = num("Range", 4.0, 2.0, 5.0, 0.5);
        private BlockPos current;

        public CropFarm() {
            super("CropFarm", "Breaks fully grown crops and nether wart in range.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.level == null || mc.gameMode == null || mc.screen != null) {
                return;
            }
            if (current != null && !ready(mc.level.getBlockState(current))) {
                current = null;
            }
            BlockPos origin = p.blockPosition();
            int reach = (int) Math.ceil(range.d());
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            Vec3 eye = p.getEyePosition();
            for (int x = -reach; x <= reach; x++) {
                for (int y = -2; y <= 2; y++) {
                    for (int z = -reach; z <= reach; z++) {
                        BlockPos pos = origin.offset(x, y, z);
                        if (!ready(mc.level.getBlockState(pos))) {
                            continue;
                        }
                        double d = Vec3.atCenterOf(pos).distanceTo(eye);
                        if (d > range.d() || d >= bestDistance) {
                            continue;
                        }
                        best = pos;
                        bestDistance = d;
                    }
                }
            }
            if (best == null) {
                current = null;
                return;
            }
            if (!best.equals(current)) {
                mc.gameMode.startDestroyBlock(best, Direction.UP);
                current = best;
            } else {
                mc.gameMode.continueDestroyBlock(best, Direction.UP);
            }
            p.swing(InteractionHand.MAIN_HAND);
        }

        @Override
        protected void onDisable() {
            current = null;
            if (mc.gameMode != null) {
                mc.gameMode.stopDestroyBlock();
            }
        }

        private static boolean ready(BlockState state) {
            if (state.getBlock() instanceof CropBlock crop) {
                return crop.isMaxAge(state);
            }
            return state.is(Blocks.NETHER_WART) && state.getValue(NetherWartBlock.AGE) >= 3;
        }
    }

    // ------------------------------------------------------------------

    public static final class ItemGlow extends Module {
        public ItemGlow() {
            super("ItemGlow", "Outlines dropped items.", Category.DONUT);
        }

        @Override
        public void onTick() {
            if (mc.level == null) {
                return;
            }
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof ItemEntity item) {
                    item.setGlowingTag(true);
                }
            }
        }

        @Override
        protected void onDisable() {
            if (mc.level == null) {
                return;
            }
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof ItemEntity item) {
                    item.setGlowingTag(false);
                }
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class VillagerGlow extends Module {
        public VillagerGlow() {
            super("VillagerGlow", "Outlines villagers and wandering traders.", Category.DONUT);
        }

        @Override
        public void onTick() {
            if (mc.level == null) {
                return;
            }
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof Villager || entity instanceof WanderingTrader) {
                    entity.setGlowingTag(true);
                }
            }
        }

        @Override
        protected void onDisable() {
            if (mc.level == null) {
                return;
            }
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof Villager || entity instanceof WanderingTrader) {
                    entity.setGlowingTag(false);
                }
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class BoatFly extends Module {
        private final Setting.Num speed = num("Speed", 0.4, 0.1, 1.0, 0.1);

        public BoatFly() {
            super("BoatFly", "Fly up and down while riding a boat.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || !(p.getVehicle() instanceof AbstractBoat boat)) {
                return;
            }
            Vec3 motion = boat.getDeltaMovement();
            double y = 0;
            if (mc.options.keyJump.isDown()) {
                y = speed.d();
            } else if (mc.options.keyShift.isDown()) {
                y = -speed.d();
            }
            boat.setDeltaMovement(motion.x, y, motion.z);
        }
    }

    // ------------------------------------------------------------------

    public static final class SpawnerMiner extends Module {
        private final Setting.Num range = num("Range", 4.5, 2.0, 5.0, 0.5);
        private BlockPos current;

        public SpawnerMiner() {
            super("SpawnerMiner", "Breaks the closest spawner in range.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.level == null || mc.gameMode == null || mc.screen != null) {
                return;
            }
            if (current != null && !mc.level.getBlockState(current).is(Blocks.SPAWNER)) {
                current = null;
            }
            BlockPos origin = p.blockPosition();
            int reach = (int) Math.ceil(range.d());
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            Vec3 eye = p.getEyePosition();
            for (int x = -reach; x <= reach; x++) {
                for (int y = -reach; y <= reach; y++) {
                    for (int z = -reach; z <= reach; z++) {
                        BlockPos pos = origin.offset(x, y, z);
                        if (!mc.level.getBlockState(pos).is(Blocks.SPAWNER)) {
                            continue;
                        }
                        double d = Vec3.atCenterOf(pos).distanceTo(eye);
                        if (d > range.d() || d >= bestDistance) {
                            continue;
                        }
                        best = pos;
                        bestDistance = d;
                    }
                }
            }
            if (best == null) {
                current = null;
                return;
            }
            if (!best.equals(current)) {
                mc.gameMode.startDestroyBlock(best, Direction.UP);
                current = best;
            } else {
                mc.gameMode.continueDestroyBlock(best, Direction.UP);
            }
            p.swing(InteractionHand.MAIN_HAND);
        }

        @Override
        protected void onDisable() {
            current = null;
            if (mc.gameMode != null) {
                mc.gameMode.stopDestroyBlock();
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class CrystalBreak extends Module {
        private final Setting.Num range = num("Range", 4.5, 2.0, 6.0, 0.5);

        public CrystalBreak() {
            super("CrystalBreak", "Hits the nearest end crystal in range.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.level == null || mc.gameMode == null || p.getAttackStrengthScale(0.0f) < 0.9f) {
                return;
            }
            EndCrystal best = null;
            double bestDistance = range.d();
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof EndCrystal crystal) || !crystal.isAlive()) {
                    continue;
                }
                double d = p.distanceTo(crystal);
                if (d < bestDistance) {
                    best = crystal;
                    bestDistance = d;
                }
            }
            if (best == null) {
                return;
            }
            mc.gameMode.attack(p, best);
            p.swing(InteractionHand.MAIN_HAND);
        }
    }

    // ------------------------------------------------------------------

    public static final class Surround extends Module {
        public Surround() {
            super("Surround", "Places obsidian around your feet.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.level == null || mc.screen != null || !p.onGround()) {
                return;
            }
            int slot = InvUtil.findHotbar(stack -> stack.is(Items.OBSIDIAN));
            if (slot < 0) {
                return;
            }
            BlockPos feet = p.blockPosition();
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (place(p, feet.relative(direction), slot)) {
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class WebTrap extends Module {
        private final Setting.Num range = num("Range", 4.0, 2.0, 5.0, 0.5);

        public WebTrap() {
            super("WebTrap", "Places a cobweb at the feet of a nearby player.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.level == null || mc.screen != null) {
                return;
            }
            int slot = InvUtil.findHotbar(stack -> stack.is(Items.COBWEB));
            if (slot < 0) {
                return;
            }
            Player target = null;
            double best = range.d();
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof Player other) || other == p) {
                    continue;
                }
                double d = p.distanceTo(other);
                if (d < best) {
                    target = other;
                    best = d;
                }
            }
            if (target != null) {
                place(p, target.blockPosition(), slot);
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class AutoMlg extends Module {
        private final Setting.Num fall = num("Fall", 4, 3, 20, 1);
        private boolean used;

        public AutoMlg() {
            super("AutoMlg", "Uses a water bucket when you are falling.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.gameMode == null || mc.screen != null) {
                return;
            }
            if (p.onGround()) {
                used = false;
                return;
            }
            if (used || p.fallDistance < fall.i()) {
                return;
            }
            int slot = InvUtil.findHotbar(stack -> stack.is(Items.WATER_BUCKET));
            if (slot < 0) {
                return;
            }
            int previous = InvUtil.selectedSlot();
            InvUtil.select(slot);
            p.setXRot(90.0f);
            mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
            InvUtil.select(previous);
            used = true;
        }
    }

    // ------------------------------------------------------------------

    public static final class XpThrow extends Module {
        private final Setting.Num percent = num("Armor", 40, 5, 90, 5);
        private int ticks;

        public XpThrow() {
            super("XpThrow", "Throws experience bottles when your armor is worn down.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.gameMode == null || mc.screen != null) {
                return;
            }
            if (++ticks < 4) {
                return;
            }
            ticks = 0;
            boolean worn = false;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack stack = p.getItemBySlot(slot);
                if (!stack.isEmpty() && durabilityLeft(stack) * 100.0 <= percent.i()) {
                    worn = true;
                    break;
                }
            }
            if (!worn) {
                return;
            }
            int slot = InvUtil.findHotbar(stack -> stack.is(Items.EXPERIENCE_BOTTLE));
            if (slot < 0) {
                return;
            }
            int previous = InvUtil.selectedSlot();
            InvUtil.select(slot);
            mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
            InvUtil.select(previous);
        }
    }

    // ------------------------------------------------------------------

    public static final class TimeHud extends Module {
        public TimeHud() {
            super("TimeHud", "Shows the time of day.", Category.DONUT);
        }

        @Override
        public void onHud(GuiGraphics graphics) {
            if (mc.level == null || mc.font == null) {
                return;
            }
            long time = mc.level.getDayTime() % 24000L;
            int hours = (int) ((time / 1000L + 6) % 24);
            int minutes = (int) ((time % 1000L) * 60L / 1000L);
            String text = String.format(Locale.ROOT, "%02d:%02d", hours, minutes);
            graphics.drawString(mc.font, text, 4, mc.getWindow().getGuiScaledHeight() - 24, 0xFFFFE0F0);
        }
    }

    // ------------------------------------------------------------------

    public static final class Waypoint extends Module {
        private BlockPos saved;

        public Waypoint() {
            super("Waypoint", "Saves your position when enabled and shows the distance.", Category.DONUT);
        }

        @Override
        protected void onEnable() {
            if (mc.player != null) {
                saved = mc.player.blockPosition();
                say(mc.player, "Waypoint " + saved.getX() + " " + saved.getY() + " " + saved.getZ());
            }
        }

        @Override
        public void onHud(GuiGraphics graphics) {
            if (saved == null || mc.player == null || mc.font == null) {
                return;
            }
            int dist = (int) Math.sqrt(mc.player.blockPosition().distSqr(saved));
            String text = "WP " + saved.getX() + " " + saved.getY() + " " + saved.getZ() + "  " + dist + "m";
            graphics.drawString(mc.font, text, 4, mc.getWindow().getGuiScaledHeight() - 36, 0xFF8FCBFF);
        }
    }
}
