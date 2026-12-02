package pl.event2026;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class EventCommand implements CommandExecutor, TabCompleter, Listener {

    private static final String PERM = "event2026.admin";

    private final EventPlugin plugin;

    private static final class MenuHolder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    public EventCommand(EventPlugin plugin) {
        this.plugin = plugin;
    }

    private void send(CommandSender s, String legacy) {
        s.sendMessage(ItemManager.LEGACY.deserialize(legacy));
    }

    private String title() {
        return plugin.getConfig().getString("menu-title", "Przedmioty z wydarzenia świątecznego 2026");
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String label, String[] args) {
        if (!sender.hasPermission(PERM)) {
            send(sender, "&cNie masz uprawnień.");
            return true;
        }
        if (args.length == 0) {
            send(sender, "&6&l" + title());
            send(sender, "&8» &7/" + label + " &flist &8- &7lista przedmiotów");
            send(sender, "&8» &7/" + label + " &fmenu &8- &7menu z przedmiotami");
            send(sender, "&8» &7/" + label + " &fgive <id> [gracz] [ilość]");
            send(sender, "&8» &7/" + label + " &fgiveall [gracz]");
            send(sender, "&8» &7/" + label + " &freload");
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> {
                send(sender, "&6&l" + title());
                for (String id : plugin.items().ids()) {
                    ItemStack item = plugin.items().create(id);
                    String name = item.getItemMeta().hasDisplayName()
                            ? net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                                .serialize(item.getItemMeta().displayName())
                            : id;
                    send(sender, "&8» &f" + id + " &8- &7" + name);
                }
            }
            case "menu" -> {
                if (!(sender instanceof Player p)) {
                    send(sender, "&cTa komenda jest tylko dla graczy.");
                    return true;
                }
                openMenu(p);
            }
            case "give" -> {
                if (args.length < 2) {
                    send(sender, "&cUżycie: /" + label + " give <id> [gracz] [ilość]");
                    return true;
                }
                ItemStack item = plugin.items().create(args[1].toLowerCase(Locale.ROOT));
                if (item == null) {
                    send(sender, "&cNie ma takiego przedmiotu: &f" + args[1]);
                    return true;
                }
                Player target = resolveTarget(sender, args.length > 2 ? args[2] : null);
                if (target == null) return true;
                if (args.length > 3) {
                    try {
                        item.setAmount(Math.max(1, Math.min(64, Integer.parseInt(args[3]))));
                    } catch (NumberFormatException ex) {
                        send(sender, "&cIlość musi być liczbą.");
                        return true;
                    }
                }
                target.getInventory().addItem(item).values()
                        .forEach(rest -> target.getWorld().dropItemNaturally(target.getLocation(), rest));
                send(sender, "&aDano &f" + args[1] + " &agraczowi &f" + target.getName());
            }
            case "giveall" -> {
                Player target = resolveTarget(sender, args.length > 1 ? args[1] : null);
                if (target == null) return true;
                for (String id : plugin.items().ids()) {
                    target.getInventory().addItem(plugin.items().create(id)).values()
                            .forEach(rest -> target.getWorld().dropItemNaturally(target.getLocation(), rest));
                }
                send(sender, "&aDano wszystkie przedmioty graczowi &f" + target.getName());
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.items().load();
                send(sender, "&aPrzeładowano. Przedmiotów: &f" + plugin.items().ids().size());
            }
            default -> send(sender, "&cNieznana podkomenda. Wpisz /" + label);
        }
        return true;
    }

    private Player resolveTarget(CommandSender sender, String name) {
        if (name == null) {
            if (sender instanceof Player p) return p;
            send(sender, "&cPodaj nick gracza.");
            return null;
        }
        Player target = Bukkit.getPlayerExact(name);
        if (target == null) send(sender, "&cGracz &f" + name + " &cjest offline.");
        return target;
    }

    private void openMenu(Player p) {
        MenuHolder holder = new MenuHolder();
        int size = Math.max(9, ((plugin.items().ids().size() + 8) / 9) * 9);
        Inventory inv = Bukkit.createInventory(holder, size, ItemManager.text(title()));
        holder.inventory = inv;
        for (String id : plugin.items().ids()) {
            inv.addItem(plugin.items().create(id));
        }
        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof MenuHolder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (!p.hasPermission(PERM)) return;
        if (e.getClickedInventory() != e.getInventory()) return;

        ItemStack clicked = e.getCurrentItem();
        String id = plugin.items().idOf(clicked);
        if (id == null) return;

        p.getInventory().addItem(plugin.items().create(id)).values()
                .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1f, 1f);
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission(PERM)) return out;
        if (args.length == 1) {
            out.addAll(List.of("list", "menu", "give", "giveall", "reload"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            out.addAll(plugin.items().ids());
        } else if ((args.length == 3 && args[0].equalsIgnoreCase("give"))
                || (args.length == 2 && args[0].equalsIgnoreCase("giveall"))) {
            Bukkit.getOnlinePlayers().forEach(pl -> out.add(pl.getName()));
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
