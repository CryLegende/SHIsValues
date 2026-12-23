package org.Cry_Legende.sHIsValues.utils;

/** Ordre des blocs dans le menu. */
public enum SortMode {

    /** Le mieux trouvé d'abord : seulement pendant une recherche. */
    CLOSEST("closest"),
    /** Le bloc qui vaut le plus d'abord. */
    VALUE("value"),
    /** Le bloc le plus posé sur l'île du joueur d'abord : seulement pour qui a une île. */
    PLACED("placed"),
    /** Ordre alphabétique du nom français. */
    NAME("name");

    private final String key;

    SortMode(String key) {
        this.key = key;
    }

    /** Clé de son nom affiché, sous gui.sorts dans config.yml. */
    public String key() {
        return key;
    }

    /** Le tri proposé par le clic suivant : ceux qui n'ont pas de sens ici sont sautés. */
    public SortMode next(boolean searching, boolean hasIsland) {
        SortMode next = this;
        do {
            next = values()[(next.ordinal() + 1) % values().length];
        } while (!next.possible(searching, hasIsland));
        return next;
    }

    public boolean possible(boolean searching, boolean hasIsland) {
        return switch (this) {
            case CLOSEST -> searching;
            case PLACED -> hasIsland;
            default -> true;
        };
    }
}
