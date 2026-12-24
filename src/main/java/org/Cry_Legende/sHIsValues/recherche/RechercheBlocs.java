package org.Cry_Legende.sHIsValues.recherche;

import org.Cry_Legende.sHIsValues.utils.BlockValue;
import org.Cry_Legende.socle.noms.FichiersDuJeu;
import org.Cry_Legende.socle.noms.NomsObjets;
import org.Cry_Legende.socle.noms.RechercheFloue;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Trouve un bloc du menu par son nom, même mal écrit : le texte tapé est comparé par {@link RechercheFloue} (réglée par
 * recherche.yml) au nom français du bloc, à son nom anglais et à son identifiant. Donne aussi le nom qui range les blocs
 * par ordre alphabétique. Utilisable de tout fil.
 */
public final class RechercheBlocs {

    /** Le moteur, les noms du jeu, et ce qui en est tiré pour chaque bloc, fait une fois à la première demande. */
    private record Reglage(RechercheFloue moteur, NomsObjets francais, NomsObjets anglais,
                           Map<Material, RechercheFloue.Document> documents, Map<Material, String> rangs) {
    }

    private final JavaPlugin plugin;
    private volatile Reglage reglage;

    public RechercheBlocs(JavaPlugin plugin, YamlConfiguration recherche) {
        this.plugin = plugin;
        try {
            FichiersDuJeu.preparer(plugin);
        } catch (IOException e) {
            plugin.getLogger().warning("Fichiers du jeu (assets/) non préparés : " + e.getMessage());
        }
        regler(recherche);
    }

    /** Met en place recherche.yml et relit les noms du jeu. */
    public void regler(YamlConfiguration recherche) {
        mettre(RechercheFloue.lire(recherche));
    }

    private void mettre(RechercheFloue moteur) {
        reglage = new Reglage(moteur, FichiersDuJeu.lire(plugin, FichiersDuJeu.FRANCAIS), FichiersDuJeu.lire(plugin, FichiersDuJeu.ANGLAIS), new ConcurrentHashMap<>(), new ConcurrentHashMap<>());
    }

    /**
     * Le serveur a changé de version du jeu : noms de assets/ refaits puis relus. Hors du fil principal (téléchargement).
     *
     * @return vrai si les noms viennent de changer
     */
    public boolean mettreAJour() {
        if (!FichiersDuJeu.mettreAJour(plugin)) {
            return false;
        }
        mettre(reglage.moteur());
        return true;
    }

    /** Fait d'avance ce que demanderaient la première recherche et le premier tri par nom. Hors du fil principal. */
    public void preparer(List<BlockValue> blocs) {
        for (BlockValue bloc : blocs) {
            rang(bloc.getMaterial());
        }
        if (!blocs.isEmpty()) {
            chercher(rang(blocs.getFirst().getMaterial()), blocs);
        }
    }

    /** Les blocs qui répondent au texte, du plus proche au moins proche ; à égalité, dans l'ordre de la liste donnée. */
    public List<BlockValue> chercher(String texte, List<BlockValue> blocs) {
        Reglage r = reglage;
        return r.moteur().classer(texte, blocs, bloc -> r.documents().computeIfAbsent(bloc.getMaterial(), m -> document(r, m)), 0).trouves();
    }

    private static RechercheFloue.Document document(Reglage r, Material bloc) {
        String id = bloc.getKey().getKey();
        String francais = r.francais().objet(id);
        String anglais = r.anglais().objet(id);
        List<String> autres = new ArrayList<>(2);
        autres.add(id);
        if (anglais != null) {
            autres.add(anglais);
        }
        return r.moteur().document(francais != null ? francais : id, autres, List.of());
    }

    /** Ce qui range un bloc par ordre alphabétique : son nom français, sans accents ni majuscules. */
    public String rang(Material bloc) {
        Reglage r = reglage;
        return r.rangs().computeIfAbsent(bloc, m -> {
            String id = m.getKey().getKey();
            String francais = r.francais().objet(id);
            return RechercheFloue.plier(francais != null ? francais : id);
        });
    }
}
