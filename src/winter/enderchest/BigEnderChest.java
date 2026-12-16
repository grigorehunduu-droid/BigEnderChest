package winter.enderchest;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Ender chest = 54 slots.
 * Slots 0-26 ARE the normal ender chest (so nothing is lost and it still works if the plugin is removed).
 * Slots 27-53 are extra and saved in plugins/BigEnderChest/data/<uuid>.yml.
 */
public final class BigEnderChest extends JavaPlugin implements Listener {

    private static final int VANILLA = 27, SIZE = 54;
    private final Map<UUID, Inventory> open = new HashMap<>();
    private File dataDir;

    private static final class Holder implements InventoryHolder {
        final UUID owner;
        Inventory inv;
        Holder(UUID owner) { this.owner = owner; }
        @Override public Inventory getInventory() { return inv; }
    }

    @Override
    public void onEnable() {
        dataDir = new File(getDataFolder(), "data");
        dataDir.mkdirs();
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public void onDisable() {
        for (Map.Entry<UUID, Inventory> e : new ArrayList<>(open.entrySet())) {
            for (HumanEntity v : new ArrayList<>(e.getValue().getViewers())) v.closeInventory();
            save(e.getKey(), e.getValue());
        }
        open.clear();
    }

    private File file(UUID id) { return new File(dataDir, id + ".yml"); }

    private ItemStack[] loadExtra(UUID id) {
        ItemStack[] out = new ItemStack[SIZE - VANILLA];
        File f = file(id);
        if (!f.exists()) return out;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        for (int i = 0; i < out.length; i++) out[i] = y.getItemStack("slot." + i);
        return out;
    }

    /** Write slots 0-26 back into the real ender chest and 27-53 to the file. */
    private void save(UUID id, Inventory big) {
        Player p = Bukkit.getPlayer(id);
        if (p != null) {
            Inventory ec = p.getEnderChest();
            for (int i = 0; i < VANILLA; i++) ec.setItem(i, big.getItem(i));
        }
        YamlConfiguration y = new YamlConfiguration();
        for (int i = VANILLA; i < SIZE; i++) {
            ItemStack it = big.getItem(i);
            if (it != null && !it.isEmpty()) y.set("slot." + (i - VANILLA), it);
        }
        try { y.save(file(id)); } catch (IOException ex) { getLogger().severe("Could not save ender chest of " + id + ": " + ex.getMessage()); }
    }

    private Inventory build(Player owner) {
        Inventory existing = open.get(owner.getUniqueId());
        if (existing != null) return existing; // everyone looking shares the same one (no duping)
        Holder h = new Holder(owner.getUniqueId());
        Inventory big = Bukkit.createInventory(h, SIZE, Component.text("Ender Chest", NamedTextColor.DARK_PURPLE));
        h.inv = big;
        ItemStack[] vanilla = owner.getEnderChest().getContents();
        for (int i = 0; i < VANILLA && i < vanilla.length; i++) big.setItem(i, vanilla[i]);
        ItemStack[] extra = loadExtra(owner.getUniqueId());
        for (int i = 0; i < extra.length; i++) big.setItem(VANILLA + i, extra[i]);
        open.put(owner.getUniqueId(), big);
        return big;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        if (e.getInventory().getType() != InventoryType.ENDER_CHEST) return;
        if (!(e.getPlayer() instanceof Player viewer)) return;
        // whose ender chest is it? (normally the viewer, but admins can look at others)
        Player owner = null;
        for (Player p : Bukkit.getOnlinePlayers()) if (p.getEnderChest().equals(e.getInventory())) { owner = p; break; }
        if (owner == null) return; // offline player's chest: leave it vanilla
        e.setCancelled(true);
        final Player o = owner;
        Bukkit.getScheduler().runTask(this, () -> {
            if (!viewer.isOnline() || !o.isOnline()) return;
            viewer.openInventory(build(o));
            if (viewer.equals(o)) viewer.playSound(viewer.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 0.5f, 1f);
        });
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder h)) return;
        Inventory big = e.getInventory();
        save(h.owner, big);
        // last viewer gone? forget it (next open re-reads the saved state)
        Bukkit.getScheduler().runTask(this, () -> {
            if (big.getViewers().isEmpty()) open.remove(h.owner, big);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Inventory big = open.get(e.getPlayer().getUniqueId());
        if (big != null) {
            for (HumanEntity v : new ArrayList<>(big.getViewers())) v.closeInventory();
            save(e.getPlayer().getUniqueId(), big);
            open.remove(e.getPlayer().getUniqueId());
        }
    }
}
