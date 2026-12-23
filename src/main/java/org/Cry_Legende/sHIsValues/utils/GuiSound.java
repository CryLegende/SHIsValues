package org.Cry_Legende.sHIsValues.utils;

import org.Cry_Legende.sHIsValues.NomsJeu;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Son d'un bouton du menu, entendu par le joueur seul : « NOM volume hauteur » dans config.yml ; vide, aucun son. */
public record GuiSound(Sound sound, float volume, float pitch) {

    public static GuiSound read(JavaPlugin plugin, String path, String text) {
        String[] parts = text == null ? new String[0] : text.strip().split(" +");
        if (parts.length == 0 || parts[0].isEmpty()) {
            return new GuiSound(null, 0, 1);
        }
        Sound sound = NomsJeu.son(parts[0], null, null);
        try {
            float volume = parts.length > 1 ? Float.parseFloat(parts[1]) : 1f;
            float pitch = parts.length > 2 ? Float.parseFloat(parts[2]) : 1f;
            if (sound != null) {
                return new GuiSound(sound, Math.max(0f, volume), Math.clamp(pitch, 0.5f, 2f));
            }
        } catch (NumberFormatException e) {
            // même avertissement qu'un nom inconnu
        }
        plugin.getLogger().warning("config.yml, " + path + " : « " + text + " » n'est pas un son (NOM volume hauteur), aucun son.");
        return new GuiSound(null, 0, 1);
    }

    public void play(Player player) {
        if (sound != null) {
            player.playSound(player, sound, volume, pitch);
        }
    }
}
