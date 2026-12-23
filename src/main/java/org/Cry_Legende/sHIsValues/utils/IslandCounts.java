package org.Cry_Legende.sHIsValues.utils;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.key.Key;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Ce que l'île d'un joueur a déjà posé, lu dans les comptes que SuperiorSkyblock2 tient pour le niveau de l'île : blocs
 * empilés et spawners empilés y comptent chacun pour leur nombre. Une lecture par bloc demandé, rien n'est recompté.
 */
public final class IslandCounts {

    private final Island island;
    private final double level;

    private IslandCounts(Island island) {
        this.island = island;
        this.level = island.getRawLevel().doubleValue();
    }

    /** Les comptes de l'île du joueur, null s'il n'en a pas. */
    public static IslandCounts of(Player player) {
        Island island = SuperiorSkyblockAPI.getPlayer(player).getIsland();
        return island == null ? null : new IslandCounts(island);
    }

    /** Nombre de ces blocs posés sur l'île. */
    public long count(Material block) {
        return island.getBlockCountAsBigInteger(Key.of(block)).longValue();
    }

    /** Niveau de l'île donné par ses blocs. */
    public double level() {
        return level;
    }
}
