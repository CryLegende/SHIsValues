package org.Cry_Legende.sHIsValues.managers;

import org.Cry_Legende.sHIsValues.NomsJeu;
import org.Cry_Legende.sHIsValues.SHIsValues;
import org.Cry_Legende.sHIsValues.utils.GuiItemConfig;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class ConfigManager {

    private final SHIsValues plugin;
    private FileConfiguration config;

    // GUI Settings
    public String guiTitle;
    public int guiRows;
    public List<Integer> valueItemSlots;
    public int itemsPerPage; // Sera dérivé de valueItemSlots.size() ou du remplissage auto

    public Map<String, GuiItemConfig> staticGuiItems;
    public List<String> blockValueItemLore;
    public String blockValueItemAmount; // Chaîne pour la quantité, peut être un placeholder

    // Messages
    public String noPermissionMsg, playerOnlyMsg, guiOpenedMsg, itemNotFoundMsg,
        ssb2ValuesNotFoundMsg, ssb2ValuesErrorMsg, configReloadedMsg,
        noValueSlotsConfiguredMsg, noValuesToDisplayMsg;

    public String ssb2ValuesPath;
    /** Menu des permissions d'île de SuperiorSkyblock2 (noms affichés des permissions), relatif à la racine du serveur. */
    public String ssb2PermissionsPath;

    public ConfigManager(SHIsValues plugin) {
        this.plugin = plugin;
        this.staticGuiItems = new HashMap<>();
    }

    /**
     * Relit config.yml et messages.yml. Rien n'est remplacé tant que les deux fichiers ne sont pas lus sans erreur :
     * sinon l'exception porte le fichier en cause et l'ancienne configuration reste en place.
     */
    public void loadConfig() throws SHIsValues.ConfigException {
        plugin.applyFiles(plugin.readFiles());
        parse();
    }

    /** Lit les réglages dans les fichiers déjà chargés par le plugin. */
    public void parse() {
        config = plugin.getConfig();
        FileConfiguration messages = plugin.getMessages();
        staticGuiItems.clear(); // Nettoyer avant de recharger

        guiTitle = plugin.color(config.getString("gui.title", "&2Valeurs des Blocs (Page %page%/%max_pages%)"));
        guiRows = Math.max(1, Math.min(6, config.getInt("gui.rows", 6)));

        valueItemSlots = config.getIntegerList("gui.value_item_slots");
        if (valueItemSlots == null) {
            valueItemSlots = new ArrayList<>();
        }

        // Charger les items statiques du GUI
        ConfigurationSection itemsSection = config.getConfigurationSection("gui.items");
        if (itemsSection != null) {
            for (String key : itemsSection.getKeys(false)) {
                ConfigurationSection itemConfig = itemsSection.getConfigurationSection(key);
                if (itemConfig == null) continue;

                boolean enabled = itemConfig.getBoolean("enabled", true);
                Material material = NomsJeu.materiau(itemConfig.getString("material", "STONE"), null, null);
                if (material == null) {
                    plugin.getLogger().warning("Matériau invalide '" + itemConfig.getString("material") + "' pour l'item statique '" + key + "'. Utilisation de STONE par défaut.");
                    material = Material.STONE;
                }
                String name = plugin.color(itemConfig.getString("name", " "));
                List<String> lore = itemConfig.getStringList("lore").stream().map(plugin::color).collect(Collectors.toList());
                List<Integer> slots = itemConfig.getIntegerList("slots");
                if (slots == null) slots = new ArrayList<>();
                String action = itemConfig.getString("action");

                staticGuiItems.put(key, new GuiItemConfig(key, enabled, material, name, lore, slots, action));
            }
        }

        // itemsPerPage est calculé dynamiquement dans ValuesGUI basé sur valueItemSlots et les items statiques.
        // On ne le définit plus fixement ici à moins d'une logique spécifique.
        itemsPerPage = 0; // Sera recalculé dans ValuesGUI

        // Configuration pour block_value_item
        blockValueItemLore = config.getStringList("gui.block_value_item.lore").stream().map(plugin::color).collect(Collectors.toList());
        blockValueItemAmount = config.getString("gui.block_value_item.amount", "1");

        // Messages
        noPermissionMsg = plugin.color(messages.getString("no_permission"));
        playerOnlyMsg = plugin.color(messages.getString("player_only"));
        guiOpenedMsg = plugin.color(messages.getString("gui_opened"));
        itemNotFoundMsg = plugin.color(messages.getString("item_not_found_in_values"));
        ssb2ValuesNotFoundMsg = plugin.color(messages.getString("ssb2_values_not_found"));
        ssb2ValuesErrorMsg = plugin.color(messages.getString("ssb2_values_error"));
        configReloadedMsg = plugin.color(messages.getString("config_reloaded"));
        noValueSlotsConfiguredMsg = plugin.color(messages.getString("no_value_slots_configured"));
        noValuesToDisplayMsg = plugin.color(messages.getString("no_values_to_display"));

        ssb2ValuesPath = config.getString("superior_skyblock_values_path", "plugins/SuperiorSkyblock2/block-values/levels.yml");
        ssb2PermissionsPath = config.getString("superior_skyblock_permissions_path", "plugins/SuperiorSkyblock2/menus/permissions.yml");
    }

    /** Texte de messages.yml, couleurs appliquées ; les paires de remplacements sont (placeholder, valeur). */
    public String message(String key, String... replacements) {
        String text = plugin.getMessages().getString(key);
        if (text == null) {
            return plugin.color("&cMessage manquant : " + key);
        }
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        return plugin.color(text);
    }

    public GuiItemConfig getStaticItemConfig(String id) {
        return staticGuiItems.get(id);
    }

    /** Rechargement complet (commande reload) : config.yml et messages.yml, sans rien appliquer en cas d'erreur. */
    public void reloadConfig() throws SHIsValues.ConfigException {
        loadConfig();
    }
}
