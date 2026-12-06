package org.Cry_Legende.sHIsValues.managers;

import org.Cry_Legende.sHIsValues.Couleurs;
import org.Cry_Legende.sHIsValues.NomsJeu;
import org.Cry_Legende.sHIsValues.SHIsValues;
import org.Cry_Legende.sHIsValues.utils.GuiItemConfig;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Réglages lus dans config.yml et messages.yml. Un rechargement construit des valeurs neuves et les met en place d'un
 * coup : le menu, qui s'ouvre sur les fils de région, ne voit jamais une liste à moitié remplie.
 */
public class ConfigManager {

    /**
     * Disposition du menu, calculée une fois par chargement : {@code size} cases, {@code valueSlots} = cases des
     * valeurs de blocs dans l'ordre de remplissage, {@code statics} = objets fixes activés dans l'ordre du fichier
     * (le suivant écrase le précédent sur une case commune), {@code actions} = action du bouton de chaque case.
     */
    public record Layout(int size, int[] valueSlots, List<GuiItemConfig> statics, Map<Integer, String> actions,
                         boolean hasConfiguredStatics) {

        public int perPage() {
            return valueSlots.length;
        }

        /** Nombre de pages pour {@code total} valeurs (au moins une, même sans valeur ni case libre). */
        public int maxPages(int total) {
            int perPage = perPage();
            return perPage > 0 && total > 0 ? (total + perPage - 1) / perPage : 1;
        }
    }

    private final SHIsValues plugin;

    // GUI Settings
    public volatile String guiTitle;
    public volatile int guiRows;
    public volatile List<String> blockValueItemLore;
    public volatile String blockValueItemAmount; // Chaîne pour la quantité, peut être un placeholder
    private volatile Layout layout;

    // Messages
    public volatile String noPermissionMsg, playerOnlyMsg, guiOpenedMsg, itemNotFoundMsg,
        ssb2ValuesNotFoundMsg, ssb2ValuesErrorMsg, configReloadedMsg,
        noValueSlotsConfiguredMsg, noValuesToDisplayMsg;

    public volatile String ssb2ValuesPath;
    /** Menu des permissions d'île de SuperiorSkyblock2 (noms affichés des permissions), relatif à la racine du serveur. */
    public volatile String ssb2PermissionsPath;

    public ConfigManager(SHIsValues plugin) {
        this.plugin = plugin;
    }

    /**
     * Relit config.yml et messages.yml. Rien n'est remplacé tant que les deux fichiers ne sont pas lus sans erreur :
     * sinon l'exception porte le fichier en cause et l'ancienne configuration reste en place.
     */
    public void loadConfig() throws SHIsValues.ConfigException {
        plugin.applyFiles(plugin.readFiles());
        parse();
    }

    /** Disposition du menu en vigueur. */
    public Layout layout() {
        return layout;
    }

    /** Lit les réglages dans les fichiers déjà chargés par le plugin. */
    public void parse() {
        FileConfiguration config = plugin.getConfig();
        FileConfiguration messages = plugin.getMessages();

        guiTitle = plugin.color(config.getString("gui.title", "&2Valeurs des Blocs (Page %page%/%max_pages%)"));
        guiRows = Math.max(1, Math.min(6, config.getInt("gui.rows", 6)));

        // Objets statiques du menu, dans l'ordre du fichier
        Map<String, GuiItemConfig> statics = new LinkedHashMap<>();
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
                String action = itemConfig.getString("action");

                statics.put(key, new GuiItemConfig(key, enabled, material, name, lore, slots, action));
            }
        }
        layout = buildLayout(config, statics);

        // Configuration pour block_value_item
        blockValueItemLore = config.getStringList("gui.block_value_item.lore").stream().map(plugin::color).collect(Collectors.toUnmodifiableList());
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

    /**
     * Place les objets statiques puis les cases des valeurs. Les cases en conflit ou hors du menu sont signalées ici,
     * une fois par chargement (et non à chaque ouverture du menu).
     */
    private Layout buildLayout(FileConfiguration config, Map<String, GuiItemConfig> allStatics) {
        int size = guiRows * 9;
        List<GuiItemConfig> enabled = new ArrayList<>();
        Map<Integer, Material> placed = new LinkedHashMap<>();
        Map<Integer, String> actions = new LinkedHashMap<>();
        for (GuiItemConfig item : allStatics.values()) {
            if (!item.isEnabled()) continue;
            enabled.add(item);
            String action = item.getAction() == null ? null : item.getAction().toUpperCase(Locale.ROOT);
            for (int slot : item.getSlots()) {
                if (slot < 0 || slot >= size) {
                    plugin.getLogger().warning("Slot " + slot + " pour item statique '" + item.getId() + "' est hors limites (0-" + (size - 1) + ").");
                    continue;
                }
                Material previous = placed.put(slot, item.getMaterial());
                if (previous != null) {
                    plugin.getLogger().warning("Conflit de slot pour item statique! Slot " + slot + " (pour " + item.getId() + ") est déjà occupé par '" + previous + "'. L'item '" + item.getMaterial() + "' va l'écraser.");
                }
                if (action != null) {
                    actions.put(slot, action);
                } else {
                    actions.remove(slot);
                }
            }
        }

        Set<Integer> valueSlots = new LinkedHashSet<>();
        List<Integer> configured = config.getIntegerList("gui.value_item_slots");
        if (!configured.isEmpty()) {
            for (int slot : configured) {
                if (slot >= 0 && slot < size && !placed.containsKey(slot)) {
                    valueSlots.add(slot);
                } else if (placed.containsKey(slot)) {
                    plugin.getLogger().info("Slot configuré " + slot + " dans 'value_item_slots' est déjà occupé par un item statique. Il sera ignoré pour les items de valeur.");
                } else {
                    plugin.getLogger().warning("Slot configuré " + slot + " dans 'value_item_slots' est hors limites (0-" + (size - 1) + "). Il sera ignoré.");
                }
            }
        } else {
            // Pas de liste : les valeurs remplissent toutes les cases que les objets statiques laissent libres
            for (int slot = 0; slot < size; slot++) {
                if (!placed.containsKey(slot)) {
                    valueSlots.add(slot);
                }
            }
        }
        int[] slots = valueSlots.stream().mapToInt(Integer::intValue).toArray();
        return new Layout(size, slots, List.copyOf(enabled), Collections.unmodifiableMap(actions), !allStatics.isEmpty());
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

    /** Rechargement complet (commande reload) : config.yml et messages.yml, sans rien appliquer en cas d'erreur. */
    public void reloadConfig() throws SHIsValues.ConfigException {
        loadConfig();
    }
}
