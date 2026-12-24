package pl.boatspeed;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.registry.Registries;

import java.lang.reflect.Field;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Xmas Assist for the event. F8 toggles the event automation. */
public class XmasAssist {
    public static boolean enabled = false;
    public static boolean fullAuto = false;
    public static boolean fleeing = false;
    public static boolean showRole = true;
    public static boolean highlightGold = true;
    public static boolean npcSet = false;
    public static double npcX, npcY, npcZ;
    public static String npcName = "kto ukradl swieta";
    public static String role = "";
    public static int goldSeen = 0;
    public static int goldGoal = 10;
    public static String status = "WYŁĄCZONY";

    private static Field titleField, subtitleField;
    private static boolean fieldsTried = false;
    private static String lastTitleText = "";
    private static int interactCooldown = 0, menuCooldown = 0, bowTicks = 0, goldPickupCooldown = 0;
    private static boolean wasFullAuto = false;
    private static Entity activeNpc;
    private static PlayerEntity activeGrinch;

    private static String norm(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    public static void tick(MinecraftClient mc) {
        if (!enabled || mc.player == null || mc.world == null) return;
        if (showRole) readRoleFromTitle(mc);
        if (highlightGold) countGold(mc);
    }

    private static void readRoleFromTitle(MinecraftClient mc) {
        try {
            if (!fieldsTried) {
                fieldsTried = true;
                var mr = FabricLoader.getInstance().getMappingResolver();
                String tf = mr.mapFieldName("intermediary", "net.minecraft.class_329", "field_2016", "Lnet/minecraft/class_2561;");
                String sf = mr.mapFieldName("intermediary", "net.minecraft.class_329", "field_2039", "Lnet/minecraft/class_2561;");
                titleField = InGameHud.class.getDeclaredField(tf); titleField.setAccessible(true);
                subtitleField = InGameHud.class.getDeclaredField(sf); subtitleField.setAccessible(true);
            }
            Object t = titleField == null ? null : titleField.get(mc.inGameHud);
            Object st = subtitleField == null ? null : subtitleField.get(mc.inGameHud);
            String combined = norm((t instanceof Text tt ? tt.getString() : "") + " " + (st instanceof Text ts ? ts.getString() : ""));
            if (combined.isBlank() || combined.equals(lastTitleText)) return;
            lastTitleText = combined;
            if (combined.contains("jestes mieszkancem")) setRole("Mieszkaniec");
            else if (combined.contains("jestes grinchem")) setRole("Grinch");
            else if (combined.contains("jestes elfem detektywem") || combined.contains("elfem detektywem")) setRole("Elf detektyw");
        } catch (Throwable ignored) { }
    }

    private static void setRole(String r) {
        if (!r.equals(role)) {
            role = r; goldSeen = 0;
            BoatSpeedMod.log("Kto ukradł święta: Twoja rola - " + r);
        }
    }

    private static boolean isGold(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        String id = Registries.ITEM.getId(stack.getItem()).getPath();
        String n = norm(stack.getName().getString());
        return id.equals("gold_ingot") || id.equals("gold_nugget") || id.equals("gold_block")
                || n.contains("zlota") || n.contains("gold ingot") || n.contains("gold nugget") || n.contains("zloto");
    }

    private static void countGold(MinecraftClient mc) {
        int count = 0;
        for (Entity e : mc.world.getEntities())
            if (e instanceof ItemEntity ie && isGold(ie.getStack())) count += ie.getStack().getCount();
        goldSeen = count;
    }

    private static boolean isAxe(PlayerEntity p) {
        String a = norm(p.getMainHandStack().getName().getString());
        String b = norm(p.getOffHandStack().getName().getString());
        return a.contains("axe") || a.contains("siekier") || b.contains("axe") || b.contains("siekier");
    }

    private static PlayerEntity nearestGrinch(MinecraftClient mc, double range) {
        PlayerEntity best = null; double dBest = range * range;
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || !p.isAlive() || p.isSpectator() || !isAxe(p)) continue;
            double d = p.squaredDistanceTo(mc.player);
            if (d < dBest) { dBest = d; best = p; }
        }
        return best;
    }

    private static Entity findNpc(MinecraftClient mc) {
        Entity best = null; double bestD = 32 * 32;
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || e instanceof PlayerEntity) continue;
            String n = norm(e.getName().getString());
            if (e.getCustomName() != null) n += " " + norm(e.getCustomName().getString());
            if (!(n.contains("kto ukradl swieta") || n.contains("kto ukradl") || n.contains("ukradl swieta"))) continue;
            double d = e.squaredDistanceTo(mc.player);
            if (d < bestD) { bestD = d; best = e; }
        }
        return best;
    }

    private static void face(MinecraftClient mc, Vec3d target) {
        Vec3d eye = mc.player.getEyePos(); Vec3d v = target.subtract(eye);
        double h = Math.sqrt(v.x * v.x + v.z * v.z);
        mc.player.setYaw((float)(Math.toDegrees(Math.atan2(v.z, v.x)) - 90.0));
        mc.player.setPitch((float)-Math.toDegrees(Math.atan2(v.y, h)));
    }

    private static void moveTo(MinecraftClient mc, Vec3d target, boolean sprint) {
        Vec3d delta = target.subtract(mc.player.getPos());
        double dist = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (dist < 0.8) { stopMove(mc); return; }
        face(mc, new Vec3d(target.x, mc.player.getY(), target.z));
        mc.options.forwardKey.setPressed(true);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        mc.options.sprintKey.setPressed(sprint);
        mc.options.jumpKey.setPressed(mc.player.horizontalCollision || (mc.player.isOnGround() && dist < 1.8));
    }

    private static void stopMove(MinecraftClient mc) {
        mc.options.forwardKey.setPressed(false); mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false); mc.options.rightKey.setPressed(false);
        mc.options.sprintKey.setPressed(false); mc.options.jumpKey.setPressed(false);
    }

    private static String currentMenuTitle(MinecraftClient mc) {
        if (!(mc.currentScreen instanceof HandledScreen<?> hs)) return "";
        return norm(hs.getTitle().getString());
    }

    private static boolean eventMenu(MinecraftClient mc) {
        if (!(mc.currentScreen instanceof HandledScreen<?>)) return false;
        String title = currentMenuTitle(mc);
        if (title.contains("kto ukradl swieta") || title.contains("potwierdz wejscie")
                || title.contains("wejscie do gry")) return true;
        // Niektóre wersje serwera mają inny tytuł GUI, ale te same przedmioty wyboru.
        return hasMenuChoice(mc, true) || hasMenuChoice(mc, false);
    }

    private static boolean hasMenuChoice(MinecraftClient mc, boolean axe) {
        if (!(mc.currentScreen instanceof HandledScreen<?> hs)) return false;
        for (var slot : hs.getScreenHandler().slots) {
            if (slot.inventory instanceof PlayerInventory) continue;
            ItemStack st = slot.getStack();
            if (st.isEmpty()) continue;
            String id = Registries.ITEM.getId(st.getItem()).getPath();
            String n = norm(st.getName().getString());
            if (axe ? (id.equals("golden_axe") || n.contains("zlota siekiera") || n.contains("golden axe"))
                    : (id.equals("green_dye") || n.contains("zielony barwnik") || n.contains("green dye"))) return true;
        }
        return false;
    }

    private static boolean clickMenuItem(MinecraftClient mc, boolean axe) {
        if (!(mc.currentScreen instanceof HandledScreen<?> hs) || mc.player == null) return false;
        var handler = hs.getScreenHandler();
        for (var slot : handler.slots) {
            // Szukamy wyłącznie w górnym GUI serwera, nigdy w ekwipunku gracza.
            if (slot.inventory instanceof PlayerInventory) continue;
            ItemStack st = slot.getStack(); if (st.isEmpty()) continue;
            String id = Registries.ITEM.getId(st.getItem()).getPath();
            String n = norm(st.getName().getString());
            boolean match = axe
                    ? (id.equals("golden_axe") || n.contains("zlota siekiera") || n.contains("golden axe"))
                    : (id.equals("green_dye") || n.contains("zielony barwnik") || n.contains("green dye"));
            if (match) {
                mc.interactionManager.clickSlot(handler.syncId, slot.id, 0, SlotActionType.PICKUP, mc.player);
                return true;
            }
        }
        return false;
    }

    private static ItemEntity nearestGold(MinecraftClient mc, double range) {
        ItemEntity best = null; double dBest = range * range;
        for (Entity e : mc.world.getEntities()) if (e instanceof ItemEntity ie && isGold(ie.getStack())) {
            double d = ie.squaredDistanceTo(mc.player);
            if (d < dBest) { dBest = d; best = ie; }
        }
        return best;
    }

    private static int findHotbar(MinecraftClient mc, boolean bow) {
        for (int i = 0; i < 9; i++) {
            var item = mc.player.getInventory().getStack(i).getItem();
            if (bow ? (item == Items.BOW || item == Items.CROSSBOW) : isGold(mc.player.getInventory().getStack(i))) return i;
        }
        return -1;
    }

    private static void shootGrinch(MinecraftClient mc, PlayerEntity grinch) {
        int slot = findHotbar(mc, true);
        if (slot < 0) { status = "BRAK ŁUKU NA PASKU"; return; }
        mc.player.getInventory().selectedSlot = slot;
        face(mc, grinch.getEyePos().add(0, -0.12, 0));
        if (bowTicks < 22) { mc.options.useKey.setPressed(true); bowTicks++; status = "NACIĄGAM ŁUK"; }
        else { mc.options.useKey.setPressed(false); bowTicks = 0; status = "STRZELAM DO GRINCHA"; }
    }

    public static void fullAutoTick(MinecraftClient mc) {
        fleeing = false;
        if (!fullAuto || !enabled || mc.player == null || mc.world == null) {
            if (wasFullAuto && mc.player != null) { stopMove(mc); mc.options.useKey.setPressed(false); }
            wasFullAuto = false;
            return;
        }
        wasFullAuto = true;
        if (!mc.player.isAlive() || mc.player.isSpectator() || mc.currentScreen != null && !(mc.currentScreen instanceof HandledScreen<?>)) {
            stopMove(mc); mc.options.useKey.setPressed(false); status = "OCZEKUJĘ NA ŻYWĄ POSTAĆ"; return;
        }
        if (interactCooldown > 0) interactCooldown--;
        if (menuCooldown > 0) menuCooldown--;
        if (goldPickupCooldown > 0) goldPickupCooldown--;

        // The event's inventory menus are handled by item names/IDs, not fixed slot positions.
        if (eventMenu(mc)) {
            stopMove(mc);
            String title = currentMenuTitle(mc);
            boolean confirmationMenu = title.contains("potwierdz wejscie") || hasMenuChoice(mc, false);
            if (menuCooldown == 0) {
                if (confirmationMenu) {
                    if (clickMenuItem(mc, false)) { menuCooldown = 12; status = "POTWIERDZAM ZIELONYM BARWNIKIEM"; }
                    else status = "SZUKAM ZIELONEGO BARWNIKA";
                } else {
                    if (clickMenuItem(mc, true)) { menuCooldown = 12; status = "WYBIERAM ZŁOTĄ SIEKIERĘ"; }
                    else status = "SZUKAM ZŁOTEJ SIEKIERY";
                }
            }
            return;
        }

        // Auto-find and interact with the named event NPC.
        activeNpc = findNpc(mc);
        if (activeNpc != null && role.isEmpty()) {
            status = "IDĘ DO NPC";
            if (mc.player.squaredDistanceTo(activeNpc) > 3.2 * 3.2) moveTo(mc, activeNpc.getPos(), true);
            else {
                stopMove(mc);
                Vec3d hit = activeNpc.getBoundingBox().getCenter();
                face(mc, hit);
                if (interactCooldown == 0) {
                    // Prawy klik NPC główną ręką (MAIN_HAND), taki sam typ interakcji jak zwykłe użycie NPC.
                    EntityHitResult hitResult = new EntityHitResult(activeNpc, hit);
                    ActionResult result = mc.interactionManager.interactEntityAtLocation(
                            mc.player, activeNpc, hitResult, Hand.MAIN_HAND);
                    if (!result.isAccepted()) {
                        result = mc.interactionManager.interactEntity(mc.player, activeNpc, Hand.MAIN_HAND);
                    }
                    interactCooldown = result.isAccepted() ? 18 : 8;
                    status = result.isAccepted() ? "KLIKAM NPC PRAWĄ RĘKĄ" : "PRÓBUJĘ KLIKNĄĆ NPC";
                }
            }
            return;
        }

        activeGrinch = nearestGrinch(mc, 36);
        if ("Elf detektyw".equals(role)) {
            if (activeGrinch != null) { stopMove(mc); shootGrinch(mc, activeGrinch); }
            else { bowTicks = 0; mc.options.useKey.setPressed(false); status = "SZUKAM GRINCHA"; }
            return;
        }
        if ("Mieszkaniec".equals(role)) {
            if (activeGrinch != null) {
                Vec3d away = mc.player.getPos().subtract(activeGrinch.getPos());
                if (away.lengthSquared() < 0.01) away = new Vec3d(1, 0, 0);
                Vec3d dest = mc.player.getPos().add(away.normalize().multiply(14));
                moveTo(mc, dest, true); fleeing = true; status = "UCIEKAM PRZED GRINCHEM";
                return;
            }
            ItemEntity gold = nearestGold(mc, 32);
            if (gold != null && goldPickupCooldown == 0) {
                status = "ZBIERAM ZŁOTO";
                if (gold.squaredDistanceTo(mc.player) > 0.85 * 0.85) moveTo(mc, gold.getPos(), true);
                else { stopMove(mc); goldPickupCooldown = 8; }
                return;
            }
            stopMove(mc); status = "SZUKAM ZŁOTA";
            return;
        }
        if ("Grinch".equals(role)) { stopMove(mc); status = "ROLA GRINCH"; return; }
        status = "OCZEKUJĘ NA ROLĘ";
    }

    public static List<Box> goldBoxes(MinecraftClient mc) {
        List<Box> out = new ArrayList<>();
        if (!enabled || !highlightGold || mc.world == null) return out;
        for (Entity e : mc.world.getEntities()) if (e instanceof ItemEntity ie && isGold(ie.getStack())) out.add(ie.getBoundingBox().expand(0.25));
        return out;
    }

    public static List<Box> grinchBoxes(MinecraftClient mc) {
        List<Box> out = new ArrayList<>();
        if (!enabled || mc.world == null) return out;
        for (PlayerEntity p : mc.world.getPlayers()) if (p != mc.player && p.isAlive() && isAxe(p)) out.add(p.getBoundingBox().expand(0.18));
        return out;
    }

    public static List<Box> npcBoxes(MinecraftClient mc) {
        List<Box> out = new ArrayList<>();
        if (!enabled || mc.world == null) return out;
        Entity e = findNpc(mc); if (e != null) out.add(e.getBoundingBox().expand(0.3));
        return out;
    }

    public static void setNpc(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        Entity e = mc.targetedEntity;
        if (e == null || e == mc.player) e = findNpc(mc);
        if (e == null) { BoatSpeedMod.msg(mc, "Nie widzę NPC eventu"); return; }
        Vec3d p = e.getPos(); npcX = p.x; npcY = p.y; npcZ = p.z; npcSet = true;
        BoatSpeedMod.saveSettings(); BoatSpeedMod.msg(mc, "NPC zapisany");
    }

    public static String directionText(MinecraftClient mc) {
        if (!npcSet || mc.player == null) return "Automatyczne wykrywanie NPC";
        double dx = npcX - mc.player.getX(), dz = npcZ - mc.player.getZ();
        return String.format("%.0f bl.", Math.hypot(dx, dz));
    }
}
