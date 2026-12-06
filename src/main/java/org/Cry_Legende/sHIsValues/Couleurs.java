package org.Cry_Legende.sHIsValues;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * Textes de config en codes de couleur « &amp; » (couleurs, gras, italique...) : mise en forme et conversion en
 * composants, sans passer par les anciennes classes de couleurs de Bukkit.
 * <p>
 * Les textes circulent en codes « § » (comme les placeholders les rendent), puis deviennent des composants au dernier
 * moment.
 */
public final class Couleurs {

    private static final LegacyComponentSerializer SECTION = LegacyComponentSerializer.legacySection();
    private static final PlainTextComponentSerializer BRUT = PlainTextComponentSerializer.plainText();
    private static final String CODES = "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx";

    private Couleurs() {
    }

    /** « &amp; » suivi d'un code de couleur ou de style devient « § » (même règle qu'avant). */
    public static String sections(String texte) {
        if (texte == null) {
            return "";
        }
        char[] lettres = texte.toCharArray();
        for (int i = 0; i < lettres.length - 1; i++) {
            if (lettres[i] == '&' && CODES.indexOf(lettres[i + 1]) > -1) {
                lettres[i] = '§';
                lettres[i + 1] = Character.toLowerCase(lettres[i + 1]);
            }
        }
        return new String(lettres);
    }

    /** Composant d'un texte en codes « § » (titre de menu, message). */
    public static Component composant(String texteSections) {
        return SECTION.deserialize(texteSections == null ? "" : texteSections);
    }

    /**
     * Composant d'un nom ou d'une ligne de description d'objet : sans italique par défaut, comme les textes d'objet
     * écrits avec les anciennes méthodes (un « &amp;o » dans le texte le remet).
     */
    public static Component objet(String texteSections) {
        return composant(texteSections).decoration(TextDecoration.ITALIC, false);
    }

    /** Texte sans aucun code de couleur (« &amp; » ou « § »). */
    public static String brut(String texte) {
        return BRUT.serialize(composant(sections(texte)));
    }
}
