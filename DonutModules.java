package com.nightfall.modules;

import com.nightfall.core.Category;
import com.nightfall.core.Module;
import com.nightfall.core.ModuleManager;
import com.nightfall.core.Setting;
import com.nightfall.util.InvUtil;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Modules that only appear on the Donut SMP screen. */
public final class DonutModules {
    private DonutModules() {
    }

    public static void register(ModuleManager m) {
        m.add(new StashFinder());
        m.add(new OreMiner());
        m.add(new PlayerGlow());
        m.add(new VisualRange());
        m.add(new Nearby());
        m.add(new CoordHud());
        m.add(new HealthWarn());
        m.add(new AutoArmor());
        m.add(new Replenish());
        m.add(new AutoGap());
        m.add(new AutoFish());
        m.add(new DonutSell());
        m.add(new RtpInfo());
        m.add(new SafeWalk());
        m.add(new Parkour());
        m.add(new AntiVoid());
    }

    private static void say(LocalPlayer player, String text) {
        player.displayClientMessage(Component.literal("[Donut] " + text), false);
    }

    // ------------------------------------------------------------------

    public static final class StashFinder extends Module {
        private static final List<String> LOG = new ArrayList<>();
        private final Setting.Num radius = num("Radius", 16, 8, 32, 4);
        private final Setting.Mode filter = mode("Filter", "All", "All", "Storage", "Spawners");
        private final Setting.Bool chat = bool("Chat", true);
        private int ticks;

        public StashFinder() {
            super("StashFinder", "Finds chests, barrels, shulkers, ender chests and spawners around you.", Category.DONUT);
        }

        public static List<String> log() {
            return Collections.unmodifiableList(LOG);
        }

        public static void clearLog() {
            LOG.clear();
        }

        @Override
        public void onTick() {
            if (++ticks < 40 || mc.player == null || mc.level == null) {
                return;
            }
            ticks = 0;
            int r = radius.i();
            BlockPos origin = mc.player.blockPosition();
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            String want = filter.get();
            for (int x = -r; x <= r; x++) {
                for (int y = -r; y <= r; y++) {
                    for (int z = -r; z <= r; z++) {
                        cursor.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                        String kind = kindOf(mc.level.getBlockState(cursor));
                        if (kind == null) {
                            continue;
                        }
                        if (want.equals("Storage") && kind.equals("Spawner")) {
                            continue;
                        }
                        if (want.equals("Spawners") && !kind.equals("Spawner")) {
                            continue;
                        }
                        String line = kind + " " + cursor.getX() + " " + cursor.getY() + " " + cursor.getZ();
                        if (LOG.contains(line)) {
                            continue;
                        }
                        LOG.add(0, line);
                        while (LOG.size() > 24) {
                            LOG.remove(LOG.size() - 1);
                        }
                        if (chat.on()) {
                            say(mc.player, line);
                        }
                    }
                }
            }
        }

        private static String kindOf(BlockState state) {
            if (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST)) {
                return "Chest";
            }
            if (state.is(Blocks.BARREL)) {
                return "Barrel";
            }
            if (state.is(Blocks.ENDER_CHEST)) {
                return "EnderChest";
            }
            if (state.is(Blocks.SPAWNER)) {
                return "Spawner";
            }
            if (state.getBlock() instanceof ShulkerBoxBlock) {
                return "Shulker";
            }
            return null;
        }
    }

    // ------------------------------------------------------------------

    public static final class OreMiner extends Module {
        private final Setting.Num range = num("Range", 4.0, 2.0, 5.0, 0.5);
        private BlockPos current;

        public OreMiner() {
            super("OreMiner", "Breaks the closest ore in range. Ignores stone and dirt.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.level == null || mc.gameMode == null || mc.screen != null) {
                return;
            }
            if (current != null && mc.level.getBlockState(current).isAir()) {
                current = null;
            }
            Vec3 eye = p.getEyePosition();
            BlockPos origin = p.blockPosition();
            int reach = (int) Math.ceil(range.d());
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int x = -reach; x <= reach; x++) {
                for (int y = -reach; y <= reach; y++) {
                    for (int z = -reach; z <= reach; z++) {
                        BlockPos pos = origin.offset(x, y, z);
                        BlockState state = mc.level.getBlockState(pos);
                        if (!isOre(state)) {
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

        private static boolean isOre(BlockState state) {
            return state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE)
                    || state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE)
                    || state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE)
                    || state.is(Blocks.GOLD_ORE) || state.is(Blocks.DEEPSLATE_GOLD_ORE)
                    || state.is(Blocks.NETHER_GOLD_ORE)
                    || state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.DEEPSLATE_REDSTONE_ORE)
                    || state.is(Blocks.LAPIS_ORE) || state.is(Blocks.DEEPSLATE_LAPIS_ORE)
                    || state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)
                    || state.is(Blocks.EMERALD_ORE) || state.is(Blocks.DEEPSLATE_EMERALD_ORE)
                    || state.is(Blocks.ANCIENT_DEBRIS) || state.is(Blocks.NETHER_QUARTZ_ORE);
        }
    }

    // ------------------------------------------------------------------

    public static final class PlayerGlow extends Module {
        public PlayerGlow() {
            super("PlayerGlow", "Outlines other players.", Category.DONUT);
        }

        @Override
        public void onTick() {
            if (mc.player == null || mc.level == null) {
                return;
            }
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof Player other && other != mc.player && other.isAlive()) {
                    other.setGlowingTag(true);
                }
            }
        }

        @Override
        protected void onDisable() {
            if (mc.level == null || mc.player == null) {
                return;
            }
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof Player other && other != mc.player) {
                    other.setGlowingTag(false);
                }
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class VisualRange extends Module {
        private final Setting.Num range = num("Range", 64, 16, 128, 8);
        private final Set<String> seen = new HashSet<>();

        public VisualRange() {
            super("VisualRange", "Says in chat when a player enters or leaves range.", Category.DONUT);
        }

        @Override
        public void onTick() {
            if (mc.player == null || mc.level == null) {
                return;
            }
            Set<String> now = new HashSet<>();
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof Player other) || other == mc.player) {
                    continue;
                }
                if (mc.player.distanceTo(other) > range.d()) {
                    continue;
                }
                String name = other.getName().getString();
                now.add(name);
                if (seen.add(name)) {
                    say(mc.player, name + " entered range");
                }
            }
            for (String name : new ArrayList<>(seen)) {
                if (!now.contains(name)) {
                    seen.remove(name);
                    say(mc.player, name + " left range");
                }
            }
        }

        @Override
        protected void onDisable() {
            seen.clear();
        }
    }

    // ------------------------------------------------------------------

    public static final class Nearby extends Module {
        private final Setting.Num range = num("Range", 48, 8, 128, 4);

        public Nearby() {
            super("Nearby", "Lists nearby players on the HUD.", Category.DONUT);
        }

        @Override
        public void onHud(GuiGraphics graphics) {
            if (mc.player == null || mc.level == null || mc.font == null) {
                return;
            }
            int y = 40;
            graphics.drawString(mc.font, "Nearby", 4, y, 0xFFFF8FCB);
            y += 10;
            int shown = 0;
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof Player other) || other == mc.player) {
                    continue;
                }
                double d = mc.player.distanceTo(other);
                if (d > range.d()) {
                    continue;
                }
                graphics.drawString(mc.font, other.getName().getString() + " " + (int) d + "m", 4, y, 0xFFFFFFFF);
                y += 10;
                if (++shown >= 8) {
                    break;
                }
            }
            if (shown == 0) {
                graphics.drawString(mc.font, "nobody", 4, y, 0xFFAA8899);
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class CoordHud extends Module {
        public CoordHud() {
            super("CoordHud", "Shows your coordinates, facing and dimension.", Category.DONUT);
        }

        @Override
        public void onHud(GuiGraphics graphics) {
            if (mc.player == null || mc.font == null) {
                return;
            }
            String dim = mc.player.level().dimension().identifier().toString();
            String line = String.format(Locale.ROOT, "%d %d %d  %s  %s",
                    mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(),
                    facing(mc.player.getYRot()), dim);
            graphics.drawString(mc.font, line, 4, 4, 0xFFFFF1C2);
        }

        private static String facing(float yaw) {
            float wrapped = (yaw % 360 + 360) % 360;
            if (wrapped < 45 || wrapped >= 315) {
                return "S";
            }
            if (wrapped < 135) {
                return "W";
            }
            if (wrapped < 225) {
                return "N";
            }
            return "E";
        }
    }

    // ------------------------------------------------------------------

    public static final class HealthWarn extends Module {
        private final Setting.Num health = num("Health", 8, 1, 18, 1);
        private boolean warned;

        public HealthWarn() {
            super("HealthWarn", "Flashes a warning when your health drops.", Category.DONUT);
        }

        @Override
        public void onTick() {
            if (mc.player == null) {
                return;
            }
            boolean low = mc.player.getHealth() <= health.i();
            if (low && !warned) {
                say(mc.player, "Health is low");
                warned = true;
            } else if (!low) {
                warned = false;
            }
        }

        @Override
        public void onHud(GuiGraphics graphics) {
            if (mc.player == null || mc.font == null || mc.player.getHealth() > health.i()) {
                return;
            }
            String text = "LOW HP";
            graphics.drawString(mc.font, text, (mc.getWindow().getGuiScaledWidth() - mc.font.width(text)) / 2, 24, 0xFFFF5555);
        }
    }

    // ------------------------------------------------------------------

    public static final class AutoArmor extends Module {
        private int cooldown;

        public AutoArmor() {
            super("AutoArmor", "Equips armor from your inventory into empty armor slots.", Category.DONUT);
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
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (EquipmentSlot slot : slots) {
                if (!p.getItemBySlot(slot).isEmpty()) {
                    continue;
                }
                int found = InvUtil.findInventory(stack -> fits(stack, slot));
                if (found == -1) {
                    continue;
                }
                mc.gameMode.handleInventoryMouseClick(
                        p.inventoryMenu.containerId, InvUtil.menuSlot(found), 0, ClickType.QUICK_MOVE, p);
                cooldown = 2;
                return;
            }
        }

        private static boolean fits(ItemStack stack, EquipmentSlot slot) {
            Equippable equippable = stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
            return equippable != null && equippable.slot() == slot;
        }
    }

    // ------------------------------------------------------------------

    public static final class Replenish extends Module {
        private final Setting.Num threshold = num("Below", 8, 1, 32, 1);

        public Replenish() {
            super("Replenish", "Refills the held hotbar stack from the rest of your inventory.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.gameMode == null || mc.screen != null) {
                return;
            }
            int selected = InvUtil.selectedSlot();
            ItemStack held = p.getInventory().getItem(selected);
            if (held.isEmpty() || held.getCount() > threshold.i()) {
                return;
            }
            Item item = held.getItem();
            for (int i = 9; i < 36; i++) {
                ItemStack stack = p.getInventory().getItem(i);
                if (stack.is(item) && !stack.isEmpty()) {
                    mc.gameMode.handleInventoryMouseClick(
                            p.inventoryMenu.containerId, InvUtil.menuSlot(i), selected, ClickType.SWAP, p);
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class AutoGap extends Module {
        private final Setting.Num health = num("Health", 12, 1, 19, 1);
        private boolean eating;
        private int previous = -1;

        public AutoGap() {
            super("AutoGap", "Eats a golden apple from the hotbar when health is low.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.screen != null) {
                return;
            }
            boolean low = p.getHealth() <= health.i() && !p.isCreative();
            if (low) {
                int slot = InvUtil.findHotbar(stack -> stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE));
                if (slot != -1) {
                    if (!eating) {
                        previous = InvUtil.selectedSlot();
                        eating = true;
                    }
                    InvUtil.select(slot);
                    mc.options.keyUse.setDown(true);
                    return;
                }
            }
            stop();
        }

        private void stop() {
            if (!eating) {
                return;
            }
            mc.options.keyUse.setDown(false);
            if (previous != -1) {
                InvUtil.select(previous);
            }
            previous = -1;
            eating = false;
        }

        @Override
        protected void onDisable() {
            if (mc.player != null) {
                stop();
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class AutoFish extends Module {
        public AutoFish() {
            super("AutoFish", "Keeps a fishing rod cast while you hold one.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.gameMode == null || mc.screen != null) {
                return;
            }
            if (!p.getMainHandItem().is(Items.FISHING_ROD)) {
                return;
            }
            if (!p.isUsingItem() && p.fishing == null) {
                mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class DonutSell extends Module {
        private final Setting.Num seconds = num("Seconds", 3, 1, 20, 1);
        private int ticks;

        public DonutSell() {
            super("DonutSell", "Runs /sell hand on a timer while you hold a block.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.screen != null) {
                return;
            }
            if (!(p.getMainHandItem().getItem() instanceof BlockItem)) {
                ticks = 0;
                return;
            }
            if (++ticks < seconds.i() * 20) {
                return;
            }
            ticks = 0;
            p.connection.sendCommand("sell hand");
        }
    }

    // ------------------------------------------------------------------

    public static final class RtpInfo extends Module {
        private static long lastRtp;
        private final Setting.Num cooldown = num("Seconds", 15, 5, 60, 1);

        public RtpInfo() {
            super("RtpInfo", "Shows how long until you can /rtp again. Starts when you send /rtp.", Category.DONUT);
            ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
                String trimmed = message.trim().toLowerCase(Locale.ROOT);
                if (trimmed.equals("/rtp") || trimmed.startsWith("/rtp ")) {
                    lastRtp = System.currentTimeMillis();
                }
                return true;
            });
        }

        @Override
        public void onHud(GuiGraphics graphics) {
            if (mc.font == null || lastRtp == 0) {
                return;
            }
            long left = cooldown.i() * 1000L - (System.currentTimeMillis() - lastRtp);
            String text = left <= 0 ? "/rtp ready" : "/rtp " + ((left + 999) / 1000) + "s";
            graphics.drawString(mc.font, text, 4, 16, left <= 0 ? 0xFF55FF55 : 0xFFFFCC66);
        }
    }

    // ------------------------------------------------------------------

    public static final class SafeWalk extends Module {
        public SafeWalk() {
            super("SafeWalk", "Stops you at the edge of a block.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.level == null || !p.onGround()) {
                return;
            }
            Vec3 motion = p.getDeltaMovement();
            BlockPos ahead = BlockPos.containing(p.getX() + motion.x, p.getY() - 0.5, p.getZ() + motion.z);
            if (mc.level.getBlockState(ahead).isAir()) {
                p.setShiftKeyDown(true);
                p.setDeltaMovement(0, motion.y, 0);
            }
        }

        @Override
        protected void onDisable() {
            if (mc.player != null) {
                mc.player.setShiftKeyDown(false);
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class Parkour extends Module {
        public Parkour() {
            super("Parkour", "Jumps when the next block under you is air.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || mc.level == null || !p.onGround() || p.isShiftKeyDown()) {
                return;
            }
            Vec3 look = p.getLookAngle();
            BlockPos ahead = BlockPos.containing(p.getX() + look.x * 0.6, p.getY() - 0.5, p.getZ() + look.z * 0.6);
            if (mc.level.getBlockState(ahead).isAir()) {
                p.jumpFromGround();
            }
        }
    }

    // ------------------------------------------------------------------

    public static final class AntiVoid extends Module {
        private final Setting.Num yLevel = num("Y", 0, -64, 64, 1);

        public AntiVoid() {
            super("AntiVoid", "Pushes you up if you fall below a Y level.", Category.DONUT);
        }

        @Override
        public void onTick() {
            LocalPlayer p = mc.player;
            if (p == null || p.getY() >= yLevel.i()) {
                return;
            }
            Vec3 motion = p.getDeltaMovement();
            p.setDeltaMovement(motion.x, 0.8, motion.z);
            p.fallDistance = 0;
        }
    }
}
