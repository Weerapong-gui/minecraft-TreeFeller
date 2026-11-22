package th.park.treefeller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Hold an axe and tap sneak quickly to fill a meter above the hotbar; when full, felling switches on
 * (and the same again switches it off), and every tree you cut comes down whole. Each log is broken as if the player broke it, so the axe loses durability per log
 * (Unbreaking applies) and stops when it breaks.
 */
public final class TreeFeller extends JavaPlugin implements Listener {
    private int taps;
    private long decayTicks;
    private int maxLogs;
    private boolean needLeaves;

    private static final Sound ON = Sound.sound(Key.key("block.beacon.activate"), Sound.Source.PLAYER, 0.9f, 1.4f);
    private static final Sound OFF = Sound.sound(Key.key("block.beacon.deactivate"), Sound.Source.PLAYER, 0.9f, 1.4f);

    private final Map<UUID, Charge> charges = new HashMap<>();
    /** Players with felling switched on; the same sneak-tap charge switches it off again. */
    private final java.util.Set<UUID> active = new java.util.HashSet<>();
    /** Players whose felling is in progress, so the breaks we cause are not handled again. */
    private final java.util.Set<UUID> felling = new java.util.HashSet<>();

    @Override public void onEnable() {
        saveDefaultConfig();
        taps = Math.max(2, getConfig().getInt("taps", 5));
        decayTicks = Math.max(2, getConfig().getLong("decay-ticks", 15));
        maxLogs = Math.max(8, getConfig().getInt("max-logs", 128));
        needLeaves = getConfig().getBoolean("require-leaves", true);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::showMeters, 5, 5);
    }

    private long now() {
        return getServer().getCurrentTick();
    }

    private static boolean isAxe(ItemStack it) {
        return it != null && Tag.ITEMS_AXES.isTagged(it.getType());
    }

    private static boolean isLog(Material m) {
        return Tag.LOGS.isTagged(m) || m == Material.MUSHROOM_STEM;
    }

    // ---- switching on and off ----

    @EventHandler public void onSneak(PlayerToggleSneakEvent e) {
        if (!e.isSneaking()) return;
        Player p = e.getPlayer();
        if (!isAxe(p.getInventory().getItemInMainHand())) return;
        UUID id = p.getUniqueId();
        Charge c = charges.computeIfAbsent(id, k -> new Charge(taps, decayTicks));
        if (c.tap(now())) {
            boolean on = active.add(id);
            if (!on) active.remove(id);
            p.playSound(on ? ON : OFF);
            p.sendActionBar(on
                ? Component.text("Tree Feller ", NamedTextColor.GREEN).append(Component.text("ON", NamedTextColor.GREEN, TextDecoration.BOLD))
                : Component.text("Tree Feller ", NamedTextColor.GRAY).append(Component.text("OFF", NamedTextColor.RED, TextDecoration.BOLD)));
            return;
        }
        p.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.25f, 0.6f + 0.2f * c.level(now())));
        showMeter(p);
    }

    private void showMeters() {
        for (Player p : getServer().getOnlinePlayers()) showMeter(p);
    }

    /** While charging: the meter. While on and holding an axe: a steady ON. Otherwise nothing. */
    private void showMeter(Player p) {
        UUID id = p.getUniqueId();
        boolean on = active.contains(id);
        Charge c = charges.get(id);
        int lvl = c == null ? 0 : c.level(now());
        if (lvl > 0) {
            p.sendActionBar(Component.text(on ? "Turn off " : "Tree Feller ", NamedTextColor.GRAY)
                .append(Component.text(Charge.bar(lvl, taps), on ? NamedTextColor.RED : NamedTextColor.GOLD)));
        } else if (on && isAxe(p.getInventory().getItemInMainHand())) {
            p.sendActionBar(Component.text("Tree Feller ", NamedTextColor.GREEN)
                .append(Component.text("ON", NamedTextColor.GREEN, TextDecoration.BOLD)));
        }
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) {
        charges.remove(e.getPlayer().getUniqueId());
        active.remove(e.getPlayer().getUniqueId());
        felling.remove(e.getPlayer().getUniqueId());
    }

    // ---- felling ----

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        if (felling.contains(id) || !active.contains(id)) return;
        Block start = e.getBlock();
        if (!isLog(start.getType()) || !isAxe(p.getInventory().getItemInMainHand())) return;
        World w = start.getWorld();
        Material kind = start.getType();
        List<int[]> logs = TreeScan.find(start.getX(), start.getY(), start.getZ(), maxLogs,
            (x, y, z) -> sameTree(w.getBlockAt(x, y, z).getType(), kind));
        if (needLeaves && !hasNaturalLeaves(w, logs)) return; // logs with no leaves: a build, not a tree
        // the first log is broken by this event; the rest a tick later, once it is gone
        getServer().getScheduler().runTask(this, () -> fell(p, logs.subList(1, logs.size()), w));
    }

    /** Logs of the same wood (log/wood and stripped variants count as one tree). */
    private static boolean sameTree(Material m, Material kind) {
        return isLog(m) && family(m).equals(family(kind));
    }

    private static String family(Material m) {
        return m.name().replace("STRIPPED_", "").replace("_LOG", "").replace("_WOOD", "")
            .replace("_STEM", "").replace("_HYPHAE", "");
    }

    private static boolean hasNaturalLeaves(World w, List<int[]> logs) {
        for (int[] b : logs) {
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                Block n = w.getBlockAt(b[0] + dx, b[1] + dy, b[2] + dz);
                if (n.getBlockData() instanceof Leaves l && !l.isPersistent()) return true;
                Material t = n.getType();
                if (t == Material.NETHER_WART_BLOCK || t == Material.WARPED_WART_BLOCK || t == Material.SHROOMLIGHT) return true;
            }
        }
        return false;
    }

    private void fell(Player p, List<int[]> rest, World w) {
        if (!p.isOnline() || p.getWorld() != w) return;
        UUID id = p.getUniqueId();
        felling.add(id);
        int cut = 1;
        try {
            for (int[] b : rest) {
                if (!isAxe(p.getInventory().getItemInMainHand())) break; // the axe broke or was swapped away
                Block block = w.getBlockAt(b[0], b[1], b[2]);
                if (!isLog(block.getType())) continue;
                if (p.breakBlock(block)) cut++; // fires events, drops loot, wears the tool like a normal break
            }
        } finally {
            felling.remove(id);
        }
        if (cut > 1) {
            p.sendActionBar(Component.text("Felled " + cut + " logs", NamedTextColor.GREEN));
            p.playSound(Sound.sound(Key.key("block.wood.break"), Sound.Source.BLOCK, 1f, 0.8f));
        }
    }
}
