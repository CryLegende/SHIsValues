package org.Cry_Legende.sHIsValues.recherche;

import org.Cry_Legende.socle.noms.NomsObjets;
import org.Cry_Legende.socle.noms.RechercheFloue;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La recherche d'un bloc, avec les noms et le recherche.yml livrés dans le jar. */
class RechercheFloueTest {

    private static final RechercheFloue MOTEUR = RechercheFloue.lire(YamlConfiguration.loadConfiguration(lire("/recherche.yml")));
    private static final NomsObjets FR = NomsObjets.charger(lire("/assets/noms.yml"));
    private static final NomsObjets EN = NomsObjets.charger(lire("/assets/noms-anglais.yml"));
    private static final List<String> MENU = List.of("beacon", "netherite_block", "spawner", "diamond_block", "gold_block", "hopper",
            "obsidian", "crying_obsidian", "sea_lantern", "stone_bricks", "mossy_cobblestone", "cobblestone", "stone", "terracotta", "dirt",
            "coarse_dirt", "oak_log", "oak_planks", "melon", "deepslate_brick_stairs");

    private static InputStreamReader lire(String chemin) {
        return new InputStreamReader(RechercheFloueTest.class.getResourceAsStream(chemin), StandardCharsets.UTF_8);
    }

    private static RechercheFloue.Document document(String id) {
        List<String> autres = new ArrayList<>(List.of(id));
        if (EN.objet(id) != null) {
            autres.add(EN.objet(id));
        }
        return MOTEUR.document(FR.objet(id), autres, List.of());
    }

    private static List<String> chercher(String texte) {
        return MOTEUR.classer(texte, MENU, RechercheFloueTest::document, 0).trouves();
    }

    @Test
    void francaisAnglaisDebutsEtFautes() {
        for (String texte : List.of("pierre taillée", "PIERRE TAILLEE", "pierretaillee", "piere tailée", "stone bricks")) {
            assertEquals("stone_bricks", chercher(texte).getFirst(), texte);
        }
        for (String texte : List.of("cobblestone", "cobble", "cobble stone", "pierres")) {
            assertEquals("cobblestone", chercher(texte).getFirst(), texte);
        }
        assertEquals("diamond_block", chercher("diam").getFirst());
        assertEquals("dirt", chercher("tere").getFirst());
        assertEquals("melon", chercher("pasteque").getFirst());
        assertEquals("oak_log", chercher("buche chene").getFirst());
        assertTrue(chercher("escalier ardoise").contains("deepslate_brick_stairs"));
    }

    @Test
    void motsDesJoueurs() {
        assertEquals("spawner", chercher("spawneur").getFirst());
        assertEquals("spawner", chercher("spawner").getFirst());
        assertEquals("spawner", chercher("cage à mobs").getFirst());
        assertEquals("beacon", chercher("balise").getFirst());
        assertEquals("beacon", chercher("beacon").getFirst());
        assertEquals("hopper", chercher("hopper").getFirst());
        assertEquals("obsidian", chercher("obsi").getFirst());
        assertEquals("netherite_block", chercher("netherite").getFirst());
        assertEquals("sea_lantern", chercher("lanterne de mer").getFirst());
        assertEquals("cobblestone", chercher("pierre du générateur").getFirst());
    }

    @Test
    void rienQuiRessemble() {
        assertTrue(chercher("zzzzzz").isEmpty());
        assertTrue(chercher("   ").isEmpty());
    }
}
