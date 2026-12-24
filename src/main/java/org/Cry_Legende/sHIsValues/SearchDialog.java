package org.Cry_Legende.sHIsValues;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickCallback;
import org.Cry_Legende.sHIsValues.managers.ConfigManager;
import org.Cry_Legende.socle.DialogBlindness;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Fenêtre native où le joueur écrit le nom du bloc qu'il cherche (clients 1.21.6 et plus). Chaque bouton ne sert qu'une fois
 * et sa suite se fait sur le fil principal.
 */
public final class SearchDialog {

    private static final String FIELD = "bloc";
    private static final int WIDTH = 300;
    private static final int BUTTON_WIDTH = 150;

    private final SHIsValues plugin;
    private final DialogBlindness blindness;

    SearchDialog(SHIsValues plugin) {
        this.plugin = plugin;
        this.blindness = new DialogBlindness(plugin, true);
    }

    /** Le client du joueur sait-il afficher une fenêtre native ? */
    private boolean supports(Player player) {
        if (!Bukkit.getPluginManager().isPluginEnabled("ViaVersion")) {
            return true;
        }
        try {
            int protocol = LienVia.protocole(player);
            return protocol == 0 || protocol >= plugin.getConfigManager().dialogMinProtocol;
        } catch (LinkageError e) {
            return true;
        }
    }

    /**
     * Ouvre la fenêtre à la place du menu.
     *
     * @param initial texte déjà cherché, vide sinon
     * @param search  reçoit ce que le joueur a écrit, sans espaces autour ; vide s'il n'a rien écrit
     * @param cancel  suite du bouton Retour et d'Échap
     * @return faux si ce joueur ne peut pas la recevoir : rien n'a changé à l'écran
     */
    boolean open(Player player, String initial, Consumer<String> search, Runnable cancel) {
        if (!supports(player)) {
            return false;
        }
        ConfigManager config = plugin.getConfigManager();
        try {
            int length = config.searchMaxLength;
            DialogInput field = DialogInput.text(FIELD, Couleurs.composant(config.message("search_dialog.field"))).width(WIDTH)
                .maxLength(length).initial(initial.substring(0, Math.min(initial.length(), length))).build();
            List<DialogBody> body = new ArrayList<>(2);
            for (String part : List.of("search_dialog.title", "search_dialog.body")) {
                List<Component> lines = config.messageLines(part);
                if (!lines.isEmpty()) {
                    body.add(DialogBody.plainMessage(Component.join(JoinConfiguration.newlines(), lines), WIDTH));
                }
            }
            UUID id = player.getUniqueId();
            ActionButton submit = button(id, "search_dialog.submit", answer -> {
                String typed = answer.getText(FIELD);
                search.accept(typed == null ? "" : typed.strip());
            });
            ActionButton back = button(id, "search_dialog.cancel", answer -> cancel.run());
            DialogBase base = DialogBlindness.stayOpen(DialogBase.builder(Component.empty())).canCloseWithEscape(true).body(body)
                .inputs(List.of(field)).build();
            Dialog dialog = Dialog.create(factory -> factory.empty().base(base).type(DialogType.confirmation(submit, back)));
            player.closeInventory();
            blindness.show(player, dialog);
            return true;
        } catch (RuntimeException | LinkageError e) {
            plugin.getLogger().log(Level.WARNING, "Fenêtre de recherche impossible pour " + player.getName(), e);
            return false;
        }
    }

    private ActionButton button(UUID id, String label, Consumer<DialogResponseView> action) {
        ClickCallback.Options once = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build();
        return ActionButton.builder(Couleurs.composant(plugin.getConfigManager().message(label))).width(BUTTON_WIDTH)
            .action(DialogAction.customClick((answer, audience) -> {
                if (plugin.isEnabled()) {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        Player player = Bukkit.getPlayer(id);
                        if (player != null) {
                            action.accept(answer);
                        }
                    });
                }
            }, once)).build();
    }

    /** À l'arrêt du plugin : aucune fenêtre ne reste ouverte sans personne pour lire sa réponse. */
    void shutdown() {
        blindness.shutdown();
    }
}
