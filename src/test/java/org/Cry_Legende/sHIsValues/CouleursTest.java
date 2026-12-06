package org.Cry_Legende.sHIsValues;

import org.bukkit.ChatColor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CouleursTest {

    private static final String[] TEXTES = {
        "&7&l« &c&lSH &8&l» &7Vous n'avez pas la permission.",
        "&aMajuscule &A et minuscule, &r reset, &k&l&m&n&o styles",
        "pas de code, 100 % et & seul, fin &",
        "&&a doublé, &z inconnu, &x hex",
        "",
    };

    @Test
    void sectionsSuitLaRegleDeTranslateAlternateColorCodes() {
        for (String texte : TEXTES) {
            assertEquals(ChatColor.translateAlternateColorCodes('&', texte), Couleurs.sections(texte), texte);
        }
    }

    @Test
    void sectionsNeFaitPasPlanterUnTexteAbsent() {
        assertEquals("", Couleurs.sections(null));
    }

    @Test
    void brutEnleveLesCodes() {
        assertEquals("Build (visiteurs)", Couleurs.brut("&a&lBuild &7(visiteurs)"));
        assertEquals("Build", Couleurs.brut("§aBuild"));
    }
}
