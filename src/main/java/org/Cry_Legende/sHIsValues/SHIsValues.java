package org.Cry_Legende.sHIsValues;

import org.Cry_Legende.sHIsValues.commands.ValuesCommand;
import org.Cry_Legende.sHIsValues.listeners.IslandSubcommandListener;
import org.Cry_Legende.sHIsValues.managers.ConfigManager;
import org.Cry_Legende.sHIsValues.managers.ValuesManager;
import org.Cry_Legende.sHIsValues.recherche.RechercheBlocs;
import org.Cry_Legende.sHIsValues.utils.BlockValue;
import org.Cry_Legende.socle.FichierConfig;
import org.bukkit.Bukkit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.permissions.Permission;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class SHIsValues extends JavaPlugin {

    private static SHIsValues instance;
    private ConfigManager configManager;
    private ValuesManager valuesManager;
    private ValuesGUI valuesGUI;
    private RechercheBlocs search;
    private org.Cry_Legende.sHIsValues.access.NomsPermissions nomsPermissions;
    // Lus par les fils de région et par PlaceholderAPI, remplacés d'un bloc par le rechargement
    private volatile FileConfiguration settings;
    private volatile FileConfiguration messages;
    private volatile YamlConfiguration searchSettings;
    /** Retire l'expansion PlaceholderAPI à l'arrêt (rechargement à chaud : sinon l'ancienne instance resterait servie). */
    private Runnable unhookPlaceholders;

    /** Erreur de lecture d'un fichier de configuration : nom du fichier et cause. */
    public static final class ConfigException extends Exception {
        private final String file;

        ConfigException(String file, String message) {
            super(message);
            this.file = file;
        }

        public String getFile() {
            return file;
        }
    }

    public org.Cry_Legende.sHIsValues.access.NomsPermissions getNomsPermissions() {
        return nomsPermissions;
    }
    private boolean placeholderApiHooked = false;

    @Override
    public void onEnable() {
        instance = this;

        // Permissions du plugin.yml : un chargement à chaud ne les enregistre pas toujours
        PluginManager pm = getServer().getPluginManager();
        for (Permission permission : getPluginMeta().getPermissions()) {
            if (pm.getPermission(permission.getName()) == null) {
                pm.addPermission(permission);
            }
        }

        // Vérifier PlaceholderAPI
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            placeholderApiHooked = true;
        }

        // Configuration
        saveDefaultConfig(); // Crée config.yml s'il n'existe pas
        saveMessagesIfAbsent();
        configManager = new ConfigManager(this);
        try {
            configManager.loadConfig();
        } catch (ConfigException e) {
            getLogger().severe("Fichier " + e.getFile() + " illisible, valeurs du jar utilisées : " + e.getMessage());
            settings = bundled("config.yml");
            messages = bundled("messages.yml");
            searchSettings = bundled(SEARCH_FILE);
            configManager.parse();
        }
        search = new RechercheBlocs(this, searchSettings);

        // Gestionnaire des valeurs des blocs
        valuesManager = new ValuesManager(this);
        if (!valuesManager.loadBlockValues()) {
            // Le message d'erreur est déjà loggué dans ValuesManager
            getLogger().severe("Échec du chargement des valeurs de blocs. Le plugin pourrait ne pas fonctionner comme prévu.");
        }
        // Hors du fil principal : la recherche est prête avant la première demande, et les noms du jeu sont refaits
        // (téléchargement chez Mojang) si le serveur a changé de version
        List<BlockValue> blocks = valuesManager.getBlockValues();
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            search.preparer(blocks);
            if (search.mettreAJour()) {
                search.preparer(blocks);
            }
        });

        // Initialisation du gestionnaire de GUI
        valuesGUI = new ValuesGUI(this);
        // Noms affichés des permissions d'île (placeholders %shisvalues_acces_allowed|denied_<chef>%)
        nomsPermissions = new org.Cry_Legende.sHIsValues.access.NomsPermissions(this);
        if (placeholderApiHooked) {
            // %shisvalues_acces_<status|allowed|denied>_<chef>% (utilisé par /infos <joueur>)
            org.Cry_Legende.sHIsValues.access.AccessExpansion expansion = new org.Cry_Legende.sHIsValues.access.AccessExpansion(this, nomsPermissions);
            expansion.register();
            unhookPlaceholders = expansion::unregister;
        }

        // Enregistrement de la commande /shisvalues (alias /shiv)
        ValuesCommand executor = new ValuesCommand(this);
        if (getCommand("shisvalues") != null) {
            getCommand("shisvalues").setExecutor(executor);
            getCommand("shisvalues").setTabCompleter(executor);
        } else {
            getLogger().severe("La commande 'shisvalues' n'a pas pu être trouvée/enregistrée. Vérifiez plugin.yml.");
        }

        // Enregistrement des Listeners
        getServer().getPluginManager().registerEvents(valuesGUI, this); // Pour les clics dans le GUI
        getServer().getPluginManager().registerEvents(new IslandSubcommandListener(this), this); // Pour intercepter /is values et /is value

    }

    @Override
    public void onDisable() {
        if (valuesGUI != null) {
            valuesGUI.closeAll();
        }
        if (unhookPlaceholders != null) {
            unhookPlaceholders.run();
            unhookPlaceholders = null;
        }
    }

    // Getters pour que d'autres classes puissent accéder à ces instances
    public static SHIsValues getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public ValuesManager getValuesManager() {
        return valuesManager;
    }

    public ValuesGUI getValuesGUI() {
        return valuesGUI;
    }

    /** Recherche d'un bloc par son nom (recherche.yml). */
    public RechercheBlocs getSearch() {
        return search;
    }

    public boolean isPlaceholderApiHooked() {
        return placeholderApiHooked;
    }

    /** config.yml (réglages du menu), tel que lu par le dernier chargement réussi. */
    @Override
    public FileConfiguration getConfig() {
        return settings != null ? settings : super.getConfig();
    }

    /** messages.yml, tel que lu par le dernier chargement réussi. */
    public FileConfiguration getMessages() {
        return messages;
    }

    private static final String SEARCH_FILE = "recherche.yml";

    /**
     * Lit config.yml, messages.yml et recherche.yml sans rien remplacer : si l'un d'eux est invalide, l'ancienne
     * configuration reste en place. Les fichiers lus sont appliqués par {@link #applyFiles}.
     */
    public YamlConfiguration[] readFiles() throws ConfigException {
        return new YamlConfiguration[]{readYaml("config.yml", "gui.items"), readYaml("messages.yml"), readYaml(SEARCH_FILE, "synonymes")};
    }

    public void applyFiles(YamlConfiguration[] files) {
        settings = files[0];
        messages = files[1];
        searchSettings = files[2];
        if (search != null) {
            search.regler(searchSettings);
        }
    }

    /**
     * Lit un fichier du dossier du plugin et y ajoute les options nouvelles du jar (texte et commentaires recopiés, rien
     * d'autre ne change) ; une option encore absente prend la valeur du jar.
     *
     * @param contents sections de contenu : les entrées d'exemple du jar n'y sont jamais recopiées
     */
    private YamlConfiguration readYaml(String name, String... contents) throws ConfigException {
        try {
            return FichierConfig.charger(this, name, contents);
        } catch (IOException | InvalidConfigurationException e) {
            // FichierConfig nomme déjà le fichier : la raison vient de l'analyseur
            Throwable cause = e instanceof InvalidConfigurationException && e.getCause() != null ? e.getCause() : e;
            String reason = cause.getMessage() == null ? cause.toString() : cause.getMessage().lines().findFirst().orElse("");
            throw new ConfigException(name, reason);
        }
    }

    private YamlConfiguration bundled(String name) {
        try (InputStream in = getResource(name)) {
            return in == null ? new YamlConfiguration()
                : YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            return new YamlConfiguration();
        }
    }

    /** Crée messages.yml à partir du jar s'il n'existe pas. */
    private void saveMessagesIfAbsent() {
        if (!new File(getDataFolder(), "messages.yml").exists()) {
            saveResource("messages.yml", false);
        }
    }

    /** Texte de config en codes « &amp; » rendu en codes « § ». */
    public String color(String message) {
        return Couleurs.sections(message);
    }
}
