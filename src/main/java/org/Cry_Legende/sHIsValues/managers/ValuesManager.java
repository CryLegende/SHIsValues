package org.Cry_Legende.sHIsValues.managers;

import org.Cry_Legende.sHIsValues.NomsJeu;
import org.Cry_Legende.sHIsValues.SHIsValues;
import org.Cry_Legende.sHIsValues.utils.BlockValue;
import org.bukkit.Material;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class ValuesManager {

    /** Valeurs triées (la plus haute d'abord) et rang de chaque bloc : remplacés d'un seul coup à chaque lecture. */
    private record Valeurs(List<BlockValue> liste, Map<Material, Integer> rang) {
    }

    private final SHIsValues plugin;
    private volatile Valeurs valeurs = new Valeurs(List.of(), Map.of());

    public ValuesManager(SHIsValues plugin) {
        this.plugin = plugin;
    }

    /**
     * Détermine si un matériau peut être affiché dans un inventaire en tant qu'item (têtes et bannières murales,
     * feu, eau... n'ont pas d'item).
     */
    private boolean isMaterialRenderable(Material material) {
        return material != null && !material.isAir() && material.isItem();
    }

    /**
     * Relit les valeurs de blocs de SuperiorSkyblock2. Les valeurs déjà chargées ne sont remplacées qu'en cas de
     * succès : un fichier absent ne vide pas le menu.
     */
    public boolean loadBlockValues() {
        List<BlockValue> loaded = new ArrayList<>();

        File serverRootFolder = plugin.getDataFolder().getParentFile().getParentFile();
        File ssb2ValuesFile = new File(serverRootFolder, plugin.getConfigManager().ssb2ValuesPath);

        if (!ssb2ValuesFile.exists()) {
            plugin.getLogger().severe("Le fichier " + ssb2ValuesFile.getAbsolutePath() + " n'a pas été trouvé !");
            return false;
        }

        YamlConfiguration ssb2Config = new YamlConfiguration();
        try {
            ssb2Config.load(ssb2ValuesFile);
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().severe("Le fichier " + ssb2ValuesFile.getAbsolutePath() + " est illisible : " + e.getMessage());
            return false;
        }

        int hidden = 0;
        int custom = 0;
        for (String key : ssb2Config.getKeys(false)) {
            // Blocs d'une autre extension (« BDC:... », « SPAWNER:... ») : pas des matériaux, rien à afficher
            if (key.indexOf(':') > 0 && !key.regionMatches(true, 0, "minecraft:", 0, 10)) {
                custom++;
                continue;
            }
            Material material = NomsJeu.materiau(key, null, null);
            if (material == null) {
                plugin.getLogger().warning("Matériau inconnu dans " + ssb2ValuesFile.getName() + ": " + key);
                continue;
            }

            // Blocs sans item (têtes et bannières murales, bougies sur gâteau...) : rien à afficher dans le menu
            if (!isMaterialRenderable(material)) {
                hidden++;
                continue;
            }

            double value = ssb2Config.getDouble(key, 0.0);

            if (value > 0) {
                loaded.add(new BlockValue(material, value));
            }
        }

        if (loaded.isEmpty() && !ssb2Config.getKeys(false).isEmpty()) {
            plugin.getLogger().warning("Aucune valeur de bloc affichable (valeur > 0 et item valide) n'a été chargée depuis " + ssb2ValuesFile.getName() +
                ", mais le fichier contient des entrées. Vérifiez les valeurs et les types de matériaux.");
        } else if (ssb2Config.getKeys(false).isEmpty()) {
            plugin.getLogger().warning("Le fichier " + ssb2ValuesFile.getName() + " est vide ou ne contient aucune clé de bloc.");
        }

        Collections.sort(loaded);
        Map<Material, Integer> rang = new EnumMap<>(Material.class);
        for (int i = 0; i < loaded.size(); i++) {
            rang.putIfAbsent(loaded.get(i).getMaterial(), i);
        }
        valeurs = new Valeurs(List.copyOf(loaded), Collections.unmodifiableMap(rang));
        List<String> ignored = new ArrayList<>();
        if (hidden > 0) {
            ignored.add(hidden + " bloc(s) sans item");
        }
        if (custom > 0) {
            ignored.add(custom + " bloc(s) d'autres extensions");
        }
        plugin.getLogger().info(loaded.size() + " valeur(s) de bloc affichable(s) chargée(s) depuis " + ssb2ValuesFile.getName()
            + (ignored.isEmpty() ? "." : " (" + String.join(", ", ignored) + " ignoré(s))."));
        return true;
    }

    public List<BlockValue> getBlockValues() {
        return valeurs.liste();
    }

    /** Page (à partir de 1) où le bloc apparaît quand une page montre {@code itemsPerPage} valeurs, -1 s'il n'en a pas. */
    public int getPageForItem(Material material, int itemsPerPage) {
        if (itemsPerPage <= 0) return -1;
        Integer rang = valeurs.rang().get(material);
        return rang == null ? -1 : rang / itemsPerPage + 1;
    }
}
