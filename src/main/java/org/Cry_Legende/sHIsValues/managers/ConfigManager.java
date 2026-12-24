package org.Cry_Legende.sHIsValues.managers;

import org.Cry_Legende.sHIsValues.Couleurs;
import org.Cry_Legende.socle.NomsJeu;
import org.Cry_Legende.sHIsValues.SHIsValues;
import org.Cry_Legende.sHIsValues.utils.GuiItemConfig;
import org.Cry_Legende.sHIsValues.utils.GuiSound;
import org.Cry_Legende.sHIsValues.utils.SortMode;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import net.kyori.adventure.text.Component;

/**
 * Réglages lus dans config.yml et messages.yml. Un rechargement construit des valeurs neuves et les met en place d'un
 * coup : le menu, qui s'ouvre sur les fils de région, ne voit jamais une liste à moitié remplie.
 */
public class ConfigManager {

    /**
     * Disposition du menu, calculée une fois par chargement : {@code size} cases, {@code valueSlots} = cases des
     * valeurs de blocs dans l'ordre de remplissage, {@code statics} = objets fixes activés dans l'ordre du fichier
     * (le suivant écrase le précédent sur une case commune), {@code actions} = action du bouton de chaque case,
     * {@code searching} = objets montrés seulement pendant une recherche, à la place de ce qu'il y a dessous.
     */
    public record Layout(int size, int[] valueSlots, List<GuiItemConfig> statics, Map<Integer, String> actions,
                         List<GuiItemConfig> searching, boolean hasConfiguredStatics) {

        public int perPage() {
            return valueSlots.length;
        }

        /** Nombre de pages pour {@code total} valeurs (au moins une, même sans valeur ni case libre). */
        public int maxPages(int total) {
            int perPage = perPage();
            return perPage > 0 && total > 0 ? (total + perPage - 1) / perPage : 1;
        }
    }

    /** Action d'un bouton : ouvrir la recherche, l'effacer (bouton montré seulement pendant une recherche), changer le tri. */
    public static final String SEARCH = "SEARCH";
    public static final String CLEAR_SEARCH = "CLEAR_SEARCH";
    public static final String SORT = "SORT";

    private final SHIsValues plugin;

    // GUI Settings
    public volatile String guiTitle;
    /** Titre pendant une recherche. */
    public volatile String guiTitleSearch;
    /** Nom de chaque tri, et sa ligne dans le bouton : celle du tri en cours, celle des autres. */
    public volatile Map<SortMode, String> sortNames = Map.of();
    public volatile String sortLineCurrent, sortLineOther;
    /** Lignes d'un bloc en plus de {@link #blockValueItemLore} pour qui a une île : bloc posé, puis bloc jamais posé. */
    public volatile List<String> islandLore, islandLoreNone;
    /** Objet montré quand une recherche ne trouve rien, et sa case. */
    public volatile GuiItemConfig noResultItem;
    /** Son d'un changement de page, et d'un clic sur un bouton. */
    public volatile GuiSound pageSound, clickSound;
    public volatile int searchMaxLength;
    /** Première version de client qui sait afficher une fenêtre native (771 : 1.21.6). */
    public volatile int dialogMinProtocol;
    public volatile int guiRows;
    public volatile List<String> blockValueItemLore;
    public volatile String blockValueItemAmount; // Chaîne pour la quantité, peut être un placeholder
    private volatile Layout layout;

    // Messages
    public volatile String noPermissionMsg, playerOnlyMsg, guiOpenedMsg, itemNotFoundMsg, configReloadedMsg,
        noValueSlotsConfiguredMsg, noValuesToDisplayMsg;
    /** Mots des lignes d'un bloc : « niveau », « niveaux », et une part plus petite que 1 %. */
    public volatile String levelWord, levelsWord, tinyShare;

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
        guiTitleSearch = plugin.color(config.getString("gui.title_search"));
        Map<SortMode, String> names = new EnumMap<>(SortMode.class);
        for (SortMode mode : SortMode.values()) {
            names.put(mode, plugin.color(config.getString("gui.sorts." + mode.key())));
        }
        sortNames = Collections.unmodifiableMap(names);
        sortLineCurrent = plugin.color(config.getString("gui.sorts.line_current"));
        sortLineOther = plugin.color(config.getString("gui.sorts.line_other"));
        pageSound = GuiSound.read(plugin, "gui.sounds.page", config.getString("gui.sounds.page"));
        clickSound = GuiSound.read(plugin, "gui.sounds.click", config.getString("gui.sounds.click"));
        searchMaxLength = Math.clamp(config.getInt("search.max_length", 40), 3, 100);
        dialogMinProtocol = config.getInt("search.dialog_min_protocol", 771);
        guiRows = Math.max(1, Math.min(6, config.getInt("gui.rows", 6)));

        // Objets statiques du menu, dans l'ordre du fichier
        Map<String, GuiItemConfig> statics = new LinkedHashMap<>();
        ConfigurationSection itemsSection = config.getConfigurationSection("gui.items");
        if (itemsSection != null) {
            for (String key : itemsSection.getKeys(false)) {
                ConfigurationSection itemConfig = itemsSection.getConfigurationSection(key);
                if (itemConfig == null) continue;
                statics.put(key, readItem(key, itemConfig));
            }
        }
        layout = buildLayout(config, statics);
        ConfigurationSection noResult = config.getConfigurationSection("gui.no_result_item");
        noResultItem = noResult == null ? null : readItem("no_result_item", noResult);

        // Configuration pour block_value_item
        blockValueItemLore = config.getStringList("gui.block_value_item.lore").stream().map(plugin::color).collect(Collectors.toUnmodifiableList());
        blockValueItemAmount = config.getString("gui.block_value_item.amount", "1");
        islandLore = config.getStringList("gui.block_value_item.island_lore").stream().map(plugin::color).collect(Collectors.toUnmodifiableList());
        islandLoreNone = config.getStringList("gui.block_value_item.island_lore_none").stream().map(plugin::color).collect(Collectors.toUnmodifiableList());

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
        levelWord = plugin.color(messages.getString("block_words.level"));
        levelsWord = plugin.color(messages.getString("block_words.levels"));
        tinyShare = plugin.color(messages.getString("block_words.tiny_share"));

        ssb2ValuesPath = config.getString("superior_skyblock_values_path", "plugins/SuperiorSkyblock2/block-values/levels.yml");
        ssb2PermissionsPath = config.getString("superior_skyblock_permissions_path", "plugins/SuperiorSkyblock2/menus/permissions.yml");
    }

    private GuiItemConfig readItem(String key, ConfigurationSection itemConfig) {
        boolean enabled = itemConfig.getBoolean("enabled", true);
        Material material = NomsJeu.materiau(itemConfig.getString("material", "STONE"), null, null);
        // un bloc sans objet (eau, culture posée) ferait échouer chaque ouverture du menu
        if (material == null || !material.isItem()) {
            plugin.getLogger().warning("config.yml, gui, " + key + " : « " + itemConfig.getString("material") + " » n'est pas un objet du jeu, STONE à la place.");
            material = Material.STONE;
        }
        String name = plugin.color(itemConfig.getString("name", " "));
        List<String> lore = itemConfig.getStringList("lore").stream().map(plugin::color).collect(Collectors.toList());
        List<Integer> slots = itemConfig.getIntegerList("slots");
        String action = itemConfig.getString("action");
        return new GuiItemConfig(key, enabled, material, name, lore, slots, action);
    }

    /**
     * Place les objets statiques puis les cases des valeurs. Les cases en conflit ou hors du menu sont signalées ici,
     * une fois par chargement (et non à chaque ouverture du menu).
     */
    private Layout buildLayout(FileConfiguration config, Map<String, GuiItemConfig> allStatics) {
        int size = guiRows * 9;
        List<GuiItemConfig> searching = new ArrayList<>();
        List<GuiItemConfig> enabled = new ArrayList<>();
        Map<Integer, Material> placed = new LinkedHashMap<>();
        Map<Integer, String> actions = new LinkedHashMap<>();
        for (GuiItemConfig item : allStatics.values()) {
            if (!item.isEnabled()) continue;
            if (CLEAR_SEARCH.equalsIgnoreCase(item.getAction())) {
                // Posé par-dessus les autres seulement pendant une recherche : sa case garde son décor le reste du temps
                searching.add(item);
                continue;
            }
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
        return new Layout(size, slots, List.copyOf(enabled), Collections.unmodifiableMap(actions), List.copyOf(searching), !allStatics.isEmpty());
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

    /** Lignes de messages.yml en composants ; vide si la liste est vide. */
    public List<Component> messageLines(String key) {
        return plugin.getMessages().getStringList(key).stream().map(line -> Couleurs.composant(plugin.color(line))).toList();
    }

    /** Rechargement complet (commande reload) : config.yml et messages.yml, sans rien appliquer en cas d'erreur. */
    public void reloadConfig() throws SHIsValues.ConfigException {
        loadConfig();
    }
}
