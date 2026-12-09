package org.Cry_Legende.sHIsValues.access;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.island.PermissionNode;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.Cry_Legende.sHIsValues.SHIsValues;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Placeholders d'accès d'un joueur (le joueur du contexte) à l'île d'un autre joueur ({@code <chef>} = un membre de
 * l'île visée, en pratique celui qui regarde : {@code %viewer%} dans /infos) :
 * <ul>
 *   <li>{@code %shisvalues_acces_status_<chef>%} : Chef, Membre (rôle), Ami, Coop, Banni ou Visiteur</li>
 *   <li>{@code %shisvalues_acces_allowed_<chef>%} : permissions particulières accordées (au plus 4 noms puis +N)</li>
 *   <li>{@code %shisvalues_acces_denied_<chef>%} : permissions particulières retirées</li>
 * </ul>
 * Textes dans messages.yml › access-placeholders.
 */
public final class AccessExpansion extends PlaceholderExpansion {

    private final SHIsValues plugin;
    private final NomsPermissions access;

    public AccessExpansion(SHIsValues plugin, NomsPermissions access) {
        this.plugin = plugin;
        this.access = access;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "shisvalues";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Cry_Legende";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    /** Texte de messages.yml › access-placeholders ; une clé absente du fichier du serveur prend le texte du jar. */
    private String text(String key) {
        String text = plugin.getMessages().getString("access-placeholders." + key);
        return text == null ? "" : text;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null || !params.startsWith("acces_")) {
            return null;
        }
        String rest = params.substring("acces_".length());
        int sep = rest.indexOf('_');
        if (sep <= 0 || sep == rest.length() - 1) {
            return null;
        }
        String kind = rest.substring(0, sep);
        String ownerName = rest.substring(sep + 1);

        SuperiorPlayer owner = SuperiorSkyblockAPI.getPlayer(ownerName);
        Island island = owner == null ? null : owner.getIsland();
        if (island == null) {
            return text("no-island");
        }
        SuperiorPlayer target = SuperiorSkyblockAPI.getPlayer(player.getUniqueId());
        if (target == null) {
            return "";
        }
        return switch (kind) {
            case "status" -> status(island, target);
            case "allowed" -> list(island, target, true);
            case "denied" -> list(island, target, false);
            default -> null;
        };
    }

    private String status(Island island, SuperiorPlayer target) {
        if (island.getOwner() != null && island.getOwner().getUniqueId().equals(target.getUniqueId())) {
            return text("owner");
        }
        if (island.isMember(target)) {
            return text("member").replace("%role%", target.getPlayerRole().getDisplayName());
        }
        if (island.isCoop(target)) {
            // isCoop vaut aussi pour les amis (accès permanent) ; getCoopPlayers ne liste que les coops temporaires
            return text(island.getCoopPlayers().contains(target) ? "coop" : "friend");
        }
        if (island.isBanned(target)) {
            return text("banned");
        }
        return text("visitor");
    }

    private String list(Island island, SuperiorPlayer target, boolean allowed) {
        PermissionNode node = island.getPlayerPermissions().get(target);
        List<String> names = new ArrayList<>();
        if (node != null) {
            node.getCustomPermissions().forEach((privilege, value) -> {
                if (Boolean.TRUE.equals(value) == allowed) {
                    names.add(access.privilegeName(privilege));
                }
            });
        }
        if (names.isEmpty()) {
            return text("none");
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        int max = Math.max(1, plugin.getConfig().getInt("acces.noms-max", 4));
        String format = text(allowed ? "allowed-list" : "denied-list");
        String shown = String.join(text(allowed ? "allowed-separator" : "denied-separator"), names.subList(0, Math.min(max, names.size())));
        String more = names.size() > max ? text("more").replace("%count%", String.valueOf(names.size() - max)) : "";
        return format.replace("%list%", shown) + more;
    }
}
