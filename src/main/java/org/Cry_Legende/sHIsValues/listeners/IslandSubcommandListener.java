package org.Cry_Legende.sHIsValues.listeners;

import org.Cry_Legende.sHIsValues.SHIsValues;
import org.Cry_Legende.sHIsValues.ValuesGUI;
import org.Cry_Legende.sHIsValues.managers.ConfigManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

/**
 * Prend en charge {@code /is values} et {@code /is value} avant SuperiorSkyblock2, pour qui a le
 * droit de la sous-commande ; les autres joueurs et les autres sous-commandes de {@code /is} ne sont pas touchés.
 */
public class IslandSubcommandListener implements Listener {

    private static final String PREFIX = "/is ";

    private final SHIsValues plugin;
    private final ConfigManager configManager;
    private final ValuesGUI valuesGUI;

    public IslandSubcommandListener(SHIsValues plugin) {
        this.plugin = plugin;
        this.configManager = plugin.getConfigManager();
        this.valuesGUI = plugin.getValuesGUI();
    }

    // Priorité haute pour intercepter avant les autres
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        // Sortie rapide : cet événement passe pour chaque commande de chaque joueur
        String rawMessage = event.getMessage();
        if (!rawMessage.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            return;
        }
        int end = rawMessage.indexOf(' ', PREFIX.length());
        String subCommand = rawMessage.substring(PREFIX.length(), end < 0 ? rawMessage.length() : end).toLowerCase(Locale.ROOT);
        Player player = event.getPlayer();

        switch (subCommand) {
            case "values" -> {
                if (!player.hasPermission("shisvalues.is.values")) {
                    return; // SuperiorSkyblock2 ou un autre plugin gère la commande
                }
                event.setCancelled(true);
                // « /is values pierre taillée » : les blocs qui y répondent
                String text = end < 0 ? "" : rawMessage.substring(end).strip();
                if (text.isEmpty()) {
                    valuesGUI.openValuesInventory(player, 1);
                } else {
                    valuesGUI.openSearch(player, text);
                }
                player.sendMessage(configManager.guiOpenedMsg);
            }
            case "value" -> {
                if (!player.hasPermission("shisvalues.is.value")) {
                    return;
                }
                event.setCancelled(true);
                ItemStack itemInHand = player.getInventory().getItemInMainHand();
                if (itemInHand.getType() == Material.AIR) {
                    player.sendMessage(configManager.itemNotFoundMsg);
                    return;
                }
                int page = valuesGUI.getPageForItem(itemInHand.getType());
                if (page != -1) {
                    valuesGUI.openValuesInventory(player, page);
                    player.sendMessage(configManager.guiOpenedMsg);
                } else {
                    player.sendMessage(configManager.itemNotFoundMsg);
                }
            }
            default -> {
                // autre sous-commande : SuperiorSkyblock2 la traite
            }
        }
    }
}
