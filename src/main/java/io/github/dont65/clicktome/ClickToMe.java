package io.github.dont65.clicktome;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.clip.placeholderapi.PlaceholderAPI;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;

public class ClickToMe extends JavaPlugin implements Listener {

    private static final Pattern HEX_PATTERN = Pattern.compile(
        "<#([A-Fa-f0-9]{6})>"
    );

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("ClickToMe от dont65.github.io успешно включен!");
    }

    // Обработка команды /clicktome reload
    @Override
    public boolean onCommand(
        CommandSender sender,
        Command command,
        String label,
        String[] args
    ) {
        if (command.getName().equalsIgnoreCase("clicktome")) {
            if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
                if (!sender.hasPermission("clicktome.admin")) {
                    sender.sendMessage(
                        colorize(
                            "&cУ вас нет прав для выполнения этой команды!"
                        )
                    );
                    return true;
                }

                // Перезагрузка конфигурации
                reloadConfig();
                sender.sendMessage(
                    colorize(
                        "<#00ffaa>✔ &fКонфигурация плагина &lClickToMe &fуспешно перезагружена!"
                    )
                );
                return true;
            }

            // Если команда введена неверно
            sender.sendMessage(
                colorize("<#ffaa00>▸ &fИспользование: &e/clicktome reload")
            );
            return true;
        }
        return false;
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (!(e.getRightClicked() instanceof Player)) return;

        Player p = e.getPlayer();
        Player clicked = (Player) e.getRightClicked();

        if (
            getConfig().getBoolean("settings.require-shift") && !p.isSneaking()
        ) {
            return;
        }

        // Проверяем включен ли ActionBar
        if (getConfig().getBoolean("actionbar.use")) {
            sendActionBar(p, clicked);
        }

        // Проверяем включено ли Menu
        if (getConfig().getBoolean("menu.use")) {
            openMenu(p, clicked);
        }
    }

    private void sendActionBar(Player p, Player clicked) {
        String msg = getConfig().getString("actionbar.message", "");
        if (msg == null || msg.isEmpty()) return;

        msg = msg.replace("{clicked_player}", clicked.getName());
        msg = setPlaceholdersAndColorize(p, msg);
        p.spigot().sendMessage(
            ChatMessageType.ACTION_BAR,
            TextComponent.fromLegacyText(msg)
        );
    }

    private void openMenu(Player p, Player clicked) {
        String title = getConfig().getString("menu.title", "Menu");
        title = title.replace("{clicked_player}", clicked.getName());
        title = setPlaceholdersAndColorize(p, title);

        int size = getConfig().getInt("menu.size", 27);
        CustomMenuHolder holder = new CustomMenuHolder(clicked);
        Inventory inv = Bukkit.createInventory(holder, size, title);

        ConfigurationSection items = getConfig().getConfigurationSection(
            "menu.items"
        );
        if (items != null) {
            for (String key : items.getKeys(false)) {
                int slot = items.getInt(key + ".slot");
                String matName = items
                    .getString(key + ".material", "DIRT")
                    .toUpperCase();
                Material mat = Material.getMaterial(matName);
                if (mat == null) mat = Material.STONE;

                ItemStack item = new ItemStack(mat);
                ItemMeta meta = item.getItemMeta();

                if (meta != null) {
                    String name = items.getString(key + ".name", "");
                    name = name.replace("{clicked_player}", clicked.getName());
                    meta.setDisplayName(setPlaceholdersAndColorize(p, name));

                    List<String> lore = items.getStringList(key + ".lore");
                    List<String> formattedLore = new ArrayList<>();
                    for (String line : lore) {
                        line = line.replace(
                            "{clicked_player}",
                            clicked.getName()
                        );
                        formattedLore.add(setPlaceholdersAndColorize(p, line));
                    }
                    meta.setLore(formattedLore);

                    if (
                        mat == Material.PLAYER_HEAD && meta instanceof SkullMeta
                    ) {
                        ((SkullMeta) meta).setOwningPlayer(clicked);
                    }

                    item.setItemMeta(meta);
                }
                inv.setItem(slot, item);
            }
        }
        p.openInventory(inv);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (e.getClickedInventory() == null) return;

        if (e.getInventory().getHolder() instanceof CustomMenuHolder) {
            e.setCancelled(true);

            Player p = (Player) e.getWhoClicked();
            CustomMenuHolder holder = (CustomMenuHolder) e
                .getInventory()
                .getHolder();
            Player clicked = holder.getClickedPlayer();
            int slot = e.getSlot();

            ConfigurationSection items = getConfig().getConfigurationSection(
                "menu.items"
            );
            if (items != null) {
                for (String key : items.getKeys(false)) {
                    if (items.getInt(key + ".slot") == slot) {
                        List<String> commands = items.getStringList(
                            key + ".commands"
                        );
                        for (String cmd : commands) {
                            cmd = cmd.replace(
                                "{clicked_player}",
                                clicked.getName()
                            );
                            cmd = PlaceholderAPI.setPlaceholders(p, cmd);

                            if (cmd.startsWith("[CLOSE]")) {
                                p.closeInventory();
                            } else if (cmd.startsWith("[PLAYER] ")) {
                                p.performCommand(cmd.replace("[PLAYER] ", ""));
                            } else if (cmd.startsWith("[CONSOLE] ")) {
                                Bukkit.dispatchCommand(
                                    Bukkit.getConsoleSender(),
                                    cmd.replace("[CONSOLE] ", "")
                                );
                            }
                        }
                        break;
                    }
                }
            }
        }
    }

    // Базовый метод для покраски текста
    private String colorize(String text) {
        Matcher matcher = HEX_PATTERN.matcher(text);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(
                buffer,
                net.md_5.bungee.api.ChatColor.of(
                    "#" + matcher.group(1)
                ).toString()
            );
        }
        return net.md_5.bungee.api.ChatColor.translateAlternateColorCodes(
            '&',
            matcher.appendTail(buffer).toString()
        );
    }

    // Метод для покраски текста + поддержка PlaceholderAPI
    private String setPlaceholdersAndColorize(Player p, String text) {
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            text = PlaceholderAPI.setPlaceholders(p, text);
        }
        return colorize(text);
    }

    private static class CustomMenuHolder implements InventoryHolder {

        private final Player clickedPlayer;

        public CustomMenuHolder(Player clickedPlayer) {
            this.clickedPlayer = clickedPlayer;
        }

        public Player getClickedPlayer() {
            return clickedPlayer;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
