package org.Cry_Legende.sHIsValues;

import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHIsValues.managers.ConfigManager;
import org.Cry_Legende.sHIsValues.managers.ValuesManager;
import org.Cry_Legende.sHIsValues.utils.BlockValue;
import org.Cry_Legende.sHIsValues.utils.GuiItemConfig;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public class ValuesGUI implements Listener {

    /** Placeholder de SuperiorSkyblock2 : nombre de blocs du type donné sur l'île du joueur. */
    private static final String COUNT_TOKEN = "%superior_island_count_{material_id}%";

    private final SHIsValues plugin;
    private final ConfigManager configManager;
    private final ValuesManager valuesManager;

    /**
     * Identifie le menu (et sa page) sans dépendre du titre : rien à nettoyer à la fermeture.
     */
    private static final class ValuesHolder implements InventoryHolder {
        private final int page;
        private Inventory inventory;

        private ValuesHolder(int page) {
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    /**
     * Objets statiques sans placeholder, construits une fois par disposition du menu : les mêmes pour tous les joueurs
     * (un inventaire en copie le contenu, ces objets ne sont jamais donnés).
     */
    private record Prepares(ConfigManager.Layout layout, Map<GuiItemConfig, ItemStack> fixes) {
    }

    private volatile Prepares prepares;

    public ValuesGUI(SHIsValues plugin) {
        this.plugin = plugin;
        this.configManager = plugin.getConfigManager();
        this.valuesManager = plugin.getValuesManager();
    }

    private static boolean hasPlaceholder(GuiItemConfig item) {
        if (item.getName().indexOf('%') >= 0) {
            return true;
        }
        for (String line : item.getLore()) {
            if (line.indexOf('%') >= 0) {
                return true;
            }
        }
        return false;
    }

    private Prepares prepares(ConfigManager.Layout layout) {
        Prepares current = prepares;
        if (current != null && current.layout() == layout) {
            return current;
        }
        Map<GuiItemConfig, ItemStack> fixes = new IdentityHashMap<>();
        for (GuiItemConfig item : layout.statics()) {
            if (!hasPlaceholder(item)) {
                fixes.put(item, createConfiguredItemStack(null, item));
            }
        }
        current = new Prepares(layout, fixes);
        prepares = current;
        return current;
    }

    /** Objet statique ; {@code player} sert aux placeholders (null quand le texte n'en a pas). */
    private ItemStack createConfiguredItemStack(Player player, GuiItemConfig itemConfig) {
        ItemStack itemStack = new ItemStack(itemConfig.getMaterial());
        if (itemConfig.getMaterial() == Material.AIR) return itemStack;

        ItemMeta meta = itemStack.getItemMeta();
        if (meta != null) {
            String name = itemConfig.getName();
            List<Component> lore = new ArrayList<>(itemConfig.getLore().size());

            if (player != null && plugin.isPlaceholderApiHooked()) {
                name = PlaceholderAPI.setPlaceholders(player, name);
                for (String originalLoreLine : itemConfig.getLore()) {
                    lore.add(Couleurs.objet(PlaceholderAPI.setPlaceholders(player, originalLoreLine)));
                }
            } else {
                for (String line : itemConfig.getLore()) {
                    lore.add(Couleurs.objet(line));
                }
            }
            meta.displayName(Couleurs.objet(name));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES); // Cacher les attributs
            itemStack.setItemMeta(meta);
        }
        return itemStack;
    }

    // DecimalFormat n'est pas thread-safe : un par fil (le menu s'ouvre sur les fils de région)
    private static final ThreadLocal<DecimalFormat> VALUE_FORMAT = ThreadLocal.withInitial(() -> new DecimalFormat("#0.####"));

    // Valeur affichée : entière sans décimale, sinon au plus 4 décimales
    private static String formatValue(double value) {
        if (value == (long) value) {
            return Long.toString((long) value);
        }
        return VALUE_FORMAT.get().format(value);
    }

    /** Nombre lu dans un texte, NaN si ce n'en est pas un (aucune exception pour les textes évidents : « Aucune île »...). */
    static double nombre(String texte) {
        if (texte == null) {
            return Double.NaN;
        }
        String t = texte.strip();
        if (t.isEmpty()) {
            return Double.NaN;
        }
        char premier = t.charAt(0);
        if (!(premier >= '0' && premier <= '9') && premier != '-' && premier != '+' && premier != '.') {
            return Double.NaN;
        }
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    private ItemStack createBlockValueItemStack(Player player, BlockValue blockValue) {
        Material material = blockValue.getMaterial();
        boolean papi = plugin.isPlaceholderApiHooked();
        // %superior_island_count_<bloc>% est demandé à PlaceholderAPI au plus une fois par bloc (quantité et description)
        String count = null;
        int amount = 1;

        String amountText = configManager.blockValueItemAmount;
        if (papi) {
            if (amountText.contains(COUNT_TOKEN)) {
                count = islandCount(player, material);
                amountText = amountText.replace(COUNT_TOKEN, count);
            }
            if (amountText.indexOf('%') >= 0) {
                amountText = PlaceholderAPI.setPlaceholders(player, amountText);
            }
            double raw = nombre(amountText);
            if (!Double.isNaN(raw)) {
                amount = (int) Math.round(raw);
            }
        } else {
            try {
                amount = Integer.parseInt(amountText);
            } catch (NumberFormatException e) {
                // quantité de 1
            }
        }
        amount = Math.max(1, Math.min(amount, 64));

        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            List<String> template = configManager.blockValueItemLore;
            List<Component> finalLore = new ArrayList<>(template.size());
            String itemValueFormatted = formatValue(blockValue.getValue());

            for (String loreLineTemplate : template) {
                String processedLine = loreLineTemplate
                    .replace("%value%", itemValueFormatted)
                    .replace("%material_id%", material.name());

                if (papi) {
                    if (processedLine.contains(COUNT_TOKEN)) {
                        if (count == null) {
                            count = islandCount(player, material);
                        }
                        processedLine = processedLine.replace(COUNT_TOKEN, count);
                    }
                    if (processedLine.contains("{value}") || processedLine.contains("{material_id}")) {
                        processedLine = processedLine
                            .replace("{value}", String.valueOf(blockValue.getValue()))
                            .replace("{material_id}", material.name());
                    }
                    if (processedLine.indexOf('%') >= 0) {
                        processedLine = PlaceholderAPI.setPlaceholders(player, processedLine);
                    }
                }
                finalLore.add(Couleurs.objet(processedLine));
            }
            meta.lore(finalLore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES); // Cacher les attributs
            item.setItemMeta(meta);
        }
        return item;
    }

    private static String islandCount(Player player, Material material) {
        return PlaceholderAPI.setPlaceholders(player, "%superior_island_count_" + material.name() + "%");
    }

    public void openValuesInventory(Player player, int page) {
        ConfigManager.Layout layout = configManager.layout();
        List<BlockValue> allBlockValues = valuesManager.getBlockValues();

        if (allBlockValues.isEmpty()) {
            player.sendMessage(configManager.noValuesToDisplayMsg);
            if (!layout.hasConfiguredStatics()) {
                return;
            }
        }

        int perPage = layout.perPage();
        if (perPage == 0 && !allBlockValues.isEmpty()) {
            player.sendMessage(configManager.noValueSlotsConfiguredMsg);
        }

        int totalBlockItems = allBlockValues.size();
        int maxPages = layout.maxPages(totalBlockItems);
        page = Math.max(1, Math.min(page, maxPages));

        // Contenu préparé dans un tableau : le titre (et donc l'inventaire) dépend du nombre de pages calculé ici
        ItemStack[] gui = new ItemStack[layout.size()];
        Prepares prepares = prepares(layout);
        for (GuiItemConfig staticItemConf : layout.statics()) {
            ItemStack itemStack = prepares.fixes().get(staticItemConf);
            if (itemStack == null) {
                itemStack = createConfiguredItemStack(player, staticItemConf);
            }
            for (int slot : staticItemConf.getSlots()) {
                if (slot >= 0 && slot < gui.length) {
                    gui[slot] = itemStack;
                }
            }
        }

        if (perPage > 0 && totalBlockItems > 0) {
            int startIndex = (page - 1) * perPage;
            int count = Math.min(perPage, totalBlockItems - startIndex);
            int[] slots = layout.valueSlots();
            for (int i = 0; i < count; i++) {
                gui[slots[i]] = createBlockValueItemStack(player, allBlockValues.get(startIndex + i));
            }
        }

        String title = configManager.guiTitle
            .replace("%page%", String.valueOf(page))
            .replace("%max_pages%", String.valueOf(maxPages));
        if (plugin.isPlaceholderApiHooked() && title.indexOf('%') >= 0) {
            title = PlaceholderAPI.setPlaceholders(player, title);
        }
        ValuesHolder holder = new ValuesHolder(page);
        Inventory finalGui = Bukkit.createInventory(holder, gui.length, Couleurs.composant(title));
        holder.inventory = finalGui;
        finalGui.setContents(gui);

        player.openInventory(finalGui);
    }


    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        // getHolder(false) : pas d'instantané du bloc pour les coffres, cet événement passe pour tous les clics du serveur
        if (!(event.getView().getTopInventory().getHolder(false) instanceof ValuesHolder holder)
            || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        event.setCancelled(true);
        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem == null || clickedItem.getType() == Material.AIR) return;

        int clickedSlot = event.getRawSlot();
        if (clickedSlot >= event.getInventory().getSize()) return;

        ConfigManager.Layout layout = configManager.layout();
        String action = layout.actions().get(clickedSlot);
        if (action == null) {
            return;
        }
        int currentPage = holder.page;
        if ("PREVIOUS_PAGE".equals(action)) {
            if (currentPage > 1) {
                openValuesInventory(player, currentPage - 1);
            }
        } else if ("NEXT_PAGE".equals(action)) {
            if (currentPage < layout.maxPages(valuesManager.getBlockValues().size())) {
                openValuesInventory(player, currentPage + 1);
            }
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        // Aucun dépôt d'item dans le menu, quelle que soit la façon de glisser
        if (event.getView().getTopInventory().getHolder(false) instanceof ValuesHolder) {
            event.setCancelled(true);
        }
    }

    /** Ferme les menus ouverts : à l'arrêt (rechargement à chaud), plus aucun gestionnaire ne bloquerait leurs clics. */
    public void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof ValuesHolder) {
                player.closeInventory();
            }
        }
    }

    /** Page du menu où se trouve le bloc, -1 s'il n'a pas de valeur. */
    public int getPageForItem(Material material) {
        return valuesManager.getPageForItem(material, configManager.layout().perPage());
    }
}
