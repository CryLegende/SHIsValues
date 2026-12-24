package org.Cry_Legende.sHIsValues;

import org.Cry_Legende.sHIsValues.managers.ConfigManager;
import org.Cry_Legende.sHIsValues.utils.BlockValue;
import org.Cry_Legende.sHIsValues.utils.SortMode;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValuesGUITest {

    @Test
    void nombreAccepteLesNombresEtRefuseLeResteSansException() {
        assertEquals(12.0, ValuesGUI.nombre("12"));
        assertEquals(12.5, ValuesGUI.nombre(" 12.5 "));
        assertEquals(-3.0, ValuesGUI.nombre("-3"));
        assertEquals(1000.0, ValuesGUI.nombre("1e3"));
        assertEquals(0.5, ValuesGUI.nombre(".5"));
        for (String texte : new String[]{null, "", "  ", "Aucune île", "N/A", "NaN", "Infinity", "12abc", "§712", "-"}) {
            assertTrue(Double.isNaN(ValuesGUI.nombre(texte)), String.valueOf(texte));
        }
    }

    @Test
    void maxPagesCompteAuMoinsUnePage() {
        ConfigManager.Layout layout = new ConfigManager.Layout(54, new int[15], List.of(), Map.of(), List.of(), false);
        assertEquals(1, layout.maxPages(0));
        assertEquals(1, layout.maxPages(15));
        assertEquals(2, layout.maxPages(16));
        assertEquals(73, layout.maxPages(1081));
        assertEquals(72, layout.maxPages(1080));
        ConfigManager.Layout vide = new ConfigManager.Layout(54, new int[0], List.of(), Map.of(), List.of(), false);
        assertEquals(1, vide.maxPages(1000));
    }

    @Test
    void nombresEcritsEnFrancais() {
        assertEquals("0,25", ValuesGUI.formatValue(0.25));
        assertEquals("1 240", ValuesGUI.formatValue(1240));
        assertEquals("1 234 567,5", ValuesGUI.formatValue(1234567.5));
        assertEquals("0", ValuesGUI.formatValue(0));
        assertFalse(ValuesGUI.plural(1.5));
        assertTrue(ValuesGUI.plural(2));
        assertTrue(ValuesGUI.plural(-400));
    }

    @Test
    void partDuNiveau() {
        String tiny = "moins de 1 %";
        assertEquals("25 %", ValuesGUI.share(25, 100, tiny));
        assertEquals(tiny, ValuesGUI.share(0.3, 100, tiny));
        assertEquals("0 %", ValuesGUI.share(0, 100, tiny));
        // Île sans niveau, ou niveau arrondi sous la somme de ses blocs
        assertEquals("0 %", ValuesGUI.share(3, 0, tiny));
        assertEquals("100 %", ValuesGUI.share(3.4, 3, tiny));
    }

    @Test
    void leTriPasseAuSuivantQuiAUnSens() {
        // Liste entière, avec une île : valeur, posés, nom, valeur
        assertEquals(SortMode.PLACED, SortMode.VALUE.next(false, true));
        assertEquals(SortMode.NAME, SortMode.PLACED.next(false, true));
        assertEquals(SortMode.VALUE, SortMode.NAME.next(false, true));
        // Sans île, « les plus posés » est sauté ; pendant une recherche, « les plus proches » revient en tête
        assertEquals(SortMode.NAME, SortMode.VALUE.next(false, false));
        assertEquals(SortMode.CLOSEST, SortMode.NAME.next(true, false));
        assertEquals(SortMode.VALUE, SortMode.CLOSEST.next(true, true));
    }

    @Test
    void lesPlusPosesDAbordPuisParValeur() {
        BlockValue balise = new BlockValue(Material.BEACON, 250);
        BlockValue or = new BlockValue(Material.GOLD_BLOCK, 5);
        BlockValue pierre = new BlockValue(Material.COBBLESTONE, 0.05);
        BlockValue terre = new BlockValue(Material.DIRT, 0.05);
        Map<BlockValue, Long> poses = Map.of(balise, 0L, or, 3L, pierre, 12_000L, terre, 0L);
        assertEquals(List.of(pierre, or, balise, terre), ValuesGUI.byCount(List.of(balise, or, pierre, terre), poses::get));
    }
}
