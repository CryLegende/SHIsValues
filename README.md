<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHIsValues

*Affiche les valeurs des blocs de SuperiorSkyblock2 dans un menu, avec ce que l'île en a déjà posé.*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale-3aa655?style=for-the-badge" alt="SkyHand Opale">

</div>

---

## Présentation

Un menu montre ce que vaut chaque bloc pour le niveau d'île, combien l'île du joueur en a posé, les niveaux qu'ils lui
donnent et leur part dans le total. Les nombres sont ceux que SuperiorSkyblock2 tient déjà : blocs et spawners empilés
compris, rien n'est recompté.

- **Rechercher** : un bouton ouvre une fenêtre où écrire le nom d'un bloc, même mal écrit, en français, en anglais ou par
  son identifiant. `/is values <bloc>` fait la même recherche, pour les clients trop vieux pour cette fenêtre.
- **Trier** : un bouton passe du plus cher au moins cher, aux blocs les plus posés sur l'île, puis à l'ordre alphabétique.

La recherche et le tri restent d'une page à l'autre et s'oublient à la fermeture du menu.

Utilisé sur : **Opale**.

## Dépendances

- Obligatoires : `SuperiorSkyblock2`
- Optionnelles : `PlaceholderAPI`, `ViaVersion` (reconnaît les clients trop vieux pour la fenêtre de recherche)

## Commandes

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/shisvalues values [bloc]` | `/shiv` | Ouvre le menu des valeurs de blocs, ou les blocs qui répondent à ce nom (joueurs seulement). | `shisvalues.values` |
| `/shisvalues value` | `/shiv` | Ouvre le menu à la page de l'objet tenu en main (joueurs seulement). | `shisvalues.value` |
| `/shisvalues reload` | `/shiv` | Recharge `config.yml`, `messages.yml`, `recherche.yml`, les valeurs de SuperiorSkyblock2 et les noms des permissions d'île ; un fichier invalide annule le rechargement. Marche aussi depuis la console. | `shisvalues.admin.reload` |

Le plugin prend aussi en charge deux sous-commandes de `/is` (SuperiorSkyblock2 traite `/is` normalement pour qui n'a pas le droit) :

| Commande | Description | Permission |
|---|---|---|
| `/is values [bloc]` | Même menu que `/shisvalues values` | `shisvalues.is.values` |
| `/is value` | Même menu que `/shisvalues value` | `shisvalues.is.value` |

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shisvalues.values` | `/shisvalues values` | `op` |
| `shisvalues.value` | `/shisvalues value` | `op` |
| `shisvalues.is.values` | `/is values` gérée par le plugin | `op` |
| `shisvalues.is.value` | `/is value` gérée par le plugin | `op` |
| `shisvalues.admin` | Toutes les commandes d'administration (parent de la suivante) | `op` |
| `shisvalues.admin.reload` | `/shisvalues reload` | `op` |

## Placeholders

Avec PlaceholderAPI, accès du joueur du contexte à l'île de `<chef>` (un membre de l'île visée), utilisés par `/infos <joueur>` avec `%viewer%` :

| Placeholder | Valeur |
|---|---|
| `%shisvalues_acces_status_<chef>%` | Chef, Membre (rôle), Ami, Coop, Banni ou Visiteur |
| `%shisvalues_acces_allowed_<chef>%` | Permissions particulières accordées (au plus `acces.noms-max` noms, puis +N) |
| `%shisvalues_acces_denied_<chef>%` | Permissions particulières retirées |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHIsValues/
├── <a href="src/main/resources/config.yml">config.yml</a>
├── <a href="src/main/resources/messages.yml">messages.yml</a>
├── <a href="src/main/resources/recherche.yml">recherche.yml</a>
└── assets/
</pre>

- `config.yml` : cases, boutons, tris, sons et description des blocs du menu.
- `recherche.yml` : fautes acceptées, petits mots ignorés et mots des joueurs (« cage à mobs », « lanterne de mer »).
- `assets/` : noms français et anglais du jeu, que la recherche compare à ce qui est tapé. Le plugin les refait seul quand
  le serveur change de version du jeu.

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
