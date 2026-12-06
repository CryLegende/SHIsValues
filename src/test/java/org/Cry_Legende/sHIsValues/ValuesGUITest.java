package org.Cry_Legende.sHIsValues;

import org.Cry_Legende.sHIsValues.managers.ConfigManager;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        ConfigManager.Layout layout = new ConfigManager.Layout(54, new int[15], List.of(), Map.of(), false);
        assertEquals(1, layout.maxPages(0));
        assertEquals(1, layout.maxPages(15));
        assertEquals(2, layout.maxPages(16));
        assertEquals(73, layout.maxPages(1081));
        assertEquals(72, layout.maxPages(1080));
        ConfigManager.Layout vide = new ConfigManager.Layout(54, new int[0], List.of(), Map.of(), false);
        assertEquals(1, vide.maxPages(1000));
    }
}
