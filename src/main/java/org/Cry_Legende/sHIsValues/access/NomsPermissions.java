package org.Cry_Legende.sHIsValues.access;

import com.bgsoftware.superiorskyblock.api.island.IslandPrivilege;
import org.Cry_Legende.sHIsValues.Couleurs;
import org.Cry_Legende.sHIsValues.SHIsValues;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Noms affichés des permissions d'île, lus dans le menu de permissions de SuperiorSkyblock2
 * ({@code menus/permissions.yml}), sinon leur identifiant. Utilisés par les placeholders
 * {@code %shisvalues_acces_allowed|denied_<chef>%}.
 */
public final class NomsPermissions {

    private final SHIsValues plugin;
    // Lue par PlaceholderAPI (n'importe quel fil), remplacée d'un bloc par le rechargement
    private volatile Map<String, String> privilegeNames = Map.of();

    public NomsPermissions(SHIsValues plugin) {
        this.plugin = plugin;
        loadPrivilegeNames();
    }

    /** Relit les noms dans le menu de permissions de SuperiorSkyblock2. */
    public void loadPrivilegeNames() {
        Map<String, String> names = new HashMap<>();
        File serverRoot = plugin.getDataFolder().getParentFile().getParentFile();
        File file = new File(serverRoot, plugin.getConfigManager().ssb2PermissionsPath);
        ConfigurationSection section = file.isFile()
                ? YamlConfiguration.loadConfiguration(file).getConfigurationSection("permissions") : null;
        if (section != null) {
            for (String key : section.getKeys(false)) {
                String name = section.getString(key + ".permission-enabled.name");
                if (name != null) {
                    String plain = Couleurs.brut(name).trim();
                    if (!plain.isEmpty()) {
                        names.put(key.toLowerCase(Locale.ROOT), plain);
                    }
                }
            }
        }
        privilegeNames = Map.copyOf(names);
    }

    /** Nom affiché d'une permission (menu de permissions de SSB2, sinon son identifiant). */
    public String privilegeName(IslandPrivilege privilege) {
        String id = privilege.getName().toLowerCase(Locale.ROOT);
        return privilegeNames.getOrDefault(id, id.replace('_', ' '));
    }
}
