package org.Cry_Legende.sHIsValues.access;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.island.IslandPrivilege;
import com.bgsoftware.superiorskyblock.api.island.PermissionNode;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.Cry_Legende.sHIsValues.Couleurs;
import org.Cry_Legende.sHIsValues.SHIsValues;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code /is acces} : liste des joueurs qui ont des permissions particulières sur l'île du joueur (réglées
 * avec {@code /is permissions <joueur>}), avec les permissions accordées et retirées. Un clic sur une ligne
 * ouvre le menu de permissions de ce joueur. Les noms des permissions viennent du menu de SuperiorSkyblock2
 * ({@code menus/permissions.yml}), sinon de leur identifiant.
 */
public final class AccessList {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final SHIsValues plugin;
    // Lue par PlaceholderAPI (n'importe quel fil), remplacée d'un bloc par le rechargement
    private volatile Map<String, String> privilegeNames = Map.of();

    public AccessList(SHIsValues plugin) {
        this.plugin = plugin;
        loadPrivilegeNames();
    }

    /** Noms affichés des permissions, lus dans le menu de permissions de SuperiorSkyblock2. */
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

    /** Texte de messages.yml › access-messages ; une clé absente du fichier du serveur prend le texte du jar. */
    private String message(String key) {
        String text = plugin.getMessages().getString("access-messages." + key);
        return text == null ? "" : text;
    }

    /** Nom affiché d'une permission (menu de permissions de SSB2, sinon son identifiant). */
    public String privilegeName(IslandPrivilege privilege) {
        String id = privilege.getName().toLowerCase(Locale.ROOT);
        return privilegeNames.getOrDefault(id, id.replace('_', ' '));
    }

    public void show(Player player) {
        SuperiorPlayer superiorPlayer = SuperiorSkyblockAPI.getPlayer(player);
        Island island = superiorPlayer == null ? null : superiorPlayer.getIsland();
        if (island == null) {
            player.sendMessage(LEGACY.deserialize(message("no-island")));
            return;
        }

        List<Map.Entry<SuperiorPlayer, PermissionNode>> rows = new ArrayList<>();
        for (Map.Entry<SuperiorPlayer, PermissionNode> entry : island.getPlayerPermissions().entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null && !entry.getValue().getCustomPermissions().isEmpty()) {
                rows.add(entry);
            }
        }
        if (rows.isEmpty()) {
            player.sendMessage(LEGACY.deserialize(message("empty")));
            return;
        }
        rows.sort(Comparator.comparing(entry -> entry.getKey().getName(), String.CASE_INSENSITIVE_ORDER));

        player.sendMessage(LEGACY.deserialize(message("header")
                .replace("%count%", String.valueOf(rows.size()))));

        String allowedFormat = message("allowed");
        String deniedFormat = message("denied");
        String lineFormat = message("line");
        String hover = message("hover");
        String allowedSeparator = message("allowed-separator");
        String deniedSeparator = message("denied-separator");
        String partsSeparator = message("parts-separator");
        String clickCommand = plugin.getConfig().getString("acces.commande-clic", "/is permissions %player%");
        for (Map.Entry<SuperiorPlayer, PermissionNode> row : rows) {
            List<String> allowed = new ArrayList<>();
            List<String> denied = new ArrayList<>();
            row.getValue().getCustomPermissions().forEach((privilege, value) ->
                    (Boolean.TRUE.equals(value) ? allowed : denied).add(privilegeName(privilege)));
            allowed.sort(String.CASE_INSENSITIVE_ORDER);
            denied.sort(String.CASE_INSENSITIVE_ORDER);
            List<String> parts = new ArrayList<>();
            if (!allowed.isEmpty()) {
                parts.add(allowedFormat.replace("%list%", String.join(allowedSeparator, allowed)));
            }
            if (!denied.isEmpty()) {
                parts.add(deniedFormat.replace("%list%", String.join(deniedSeparator, denied)));
            }
            String name = row.getKey().getName();
            Component line = LEGACY.deserialize(lineFormat
                            .replace("%player%", name)
                            .replace("%permissions%", String.join(partsSeparator, parts)))
                    .clickEvent(ClickEvent.runCommand(clickCommand.replace("%player%", name)))
                    .hoverEvent(HoverEvent.showText(LEGACY.deserialize(hover.replace("%player%", name))));
            player.sendMessage(line);
        }
    }
}
