package org.Cry_Legende.sHIsValues;

import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHIsValues.managers.ConfigManager;
import org.Cry_Legende.sHIsValues.managers.ValuesManager;
import org.Cry_Legende.sHIsValues.recherche.RechercheBlocs;
import org.Cry_Legende.sHIsValues.utils.BlockValue;
import org.Cry_Legende.sHIsValues.utils.GuiItemConfig;
import org.Cry_Legende.sHIsValues.utils.IslandCounts;
import org.Cry_Legende.sHIsValues.utils.SortMode;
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
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToLongFunction;

/**
 * Menu des valeurs de blocs : ce que vaut chaque bloc, combien l'île du joueur en a posé, une recherche par nom et trois
 * tris. La recherche et le tri vivent dans le menu ouvert : ils restent d'une page à l'autre et s'oublient à la fermeture.
 */
public class ValuesGUI implements Listener {

    /** Nombre de ces blocs posés sur l'île du joueur, écrit comme le placeholder de SuperiorSkyblock2 (1 sans île, pour la quantité). */
    private static final String COUNT_TOKEN = "%superior_island_count_{material_id}%";

    private final SHIsValues plugin;
    private final ConfigManager configManager;
    private final ValuesManager valuesManager;
    private final RechercheBlocs search;
    private final SearchDialog dialog;

    /**
     * Ce que le joueur regarde.
     *
     * @param page     page du menu, à partir de 1
     * @param sort     tri choisi pour la liste entière
     * @param text     bloc cherché, null hors recherche
     * @param textSort tri choisi pendant cette recherche
     * @param blocks   les blocs dans cet ordre
     */
    private record State(int page, SortMode sort, String text, SortMode textSort, List<BlockValue> blocks) {

        SortMode current() {
            return text == null ? sort : textSort;
        }

        State page(int other) {
            return new State(other, sort, text, textSort, blocks);
        }
    }

    /**
     * Identifie le menu (et ce qu'il montre) sans dépendre du titre : rien à nettoyer à la fermeture.
     */
    private static final class ValuesHolder implements InventoryHolder {
        private final State state;
        private Inventory inventory;

        private ValuesHolder(State state) {
            this.state = state;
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
        this.search = plugin.getSearch();
        this.dialog = new SearchDialog(plugin);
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
                fixes.put(item, createConfiguredItemStack(null, item, Map.of()));
            }
        }
        current = new Prepares(layout, fixes);
        prepares = current;
        return current;
    }

    /**
     * Objet statique ; {@code player} sert aux placeholders (null quand le texte n'en a pas), {@code values} remplace les
     * variables du menu (tri, recherche). Une valeur de plusieurs lignes en donne autant dans la description.
     */
    private ItemStack createConfiguredItemStack(Player player, GuiItemConfig itemConfig, Map<String, String> values) {
        ItemStack itemStack = new ItemStack(itemConfig.getMaterial());
        if (itemConfig.getMaterial() == Material.AIR) return itemStack;

        ItemMeta meta = itemStack.getItemMeta();
        if (meta != null) {
            boolean papi = player != null && plugin.isPlaceholderApiHooked();
            List<Component> lore = new ArrayList<>(itemConfig.getLore().size());
            for (String line : itemConfig.getLore()) {
                // PlaceholderAPI d'abord : ce que le joueur a tapé n'est jamais lu comme un placeholder
                String text = fill(papi && line.indexOf('%') >= 0 ? PlaceholderAPI.setPlaceholders(player, line) : line, values);
                for (String part : text.split("\n", -1)) {
                    lore.add(Couleurs.objet(part));
                }
            }
            String name = itemConfig.getName();
            meta.displayName(Couleurs.objet(fill(papi && name.indexOf('%') >= 0 ? PlaceholderAPI.setPlaceholders(player, name) : name, values)));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES); // Cacher les attributs
            itemStack.setItemMeta(meta);
        }
        return itemStack;
    }

    private static String fill(String text, Map<String, String> values) {
        for (Map.Entry<String, String> value : values.entrySet()) {
            text = text.replace(value.getKey(), value.getValue());
        }
        return text;
    }

    // DecimalFormat n'est pas thread-safe : un par fil (le menu s'ouvre sur les fils de région)
    private static final ThreadLocal<DecimalFormat> VALUE_FORMAT = ThreadLocal.withInitial(() -> {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setDecimalSeparator(',');
        symbols.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0.####", symbols);
    });

    /** Nombre écrit à la française : « 1 240 », « 0,25 », au plus 4 décimales. */
    static String formatValue(double value) {
        return VALUE_FORMAT.get().format(value);
    }

    /** Le pluriel commence à 2. */
    static boolean plural(double value) {
        return Math.abs(value) >= 2;
    }

    private String levelWord(double value) {
        return plural(value) ? configManager.levelsWord : configManager.levelWord;
    }

    /** Part d'un tout, en pourcentage entier ; {@code tiny} pour une part de moins de 1 %. */
    static String share(double part, double total, String tiny) {
        double percent = total <= 0 ? 0 : part * 100 / total;
        return percent > 0 && percent < 1 ? tiny : Math.round(Math.min(100, percent)) + " %";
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

    /** @param counts comptes de l'île du joueur, null s'il n'en a pas : il ne lit alors que la valeur du bloc */
    private ItemStack createBlockValueItemStack(Player player, BlockValue blockValue, IslandCounts counts) {
        Material material = blockValue.getMaterial();
        boolean papi = plugin.isPlaceholderApiHooked();
        long count = counts == null ? 0 : counts.count(material);
        int amount = 1;

        String amountText = configManager.blockValueItemAmount.replace(COUNT_TOKEN, Long.toString(count));
        if (papi && amountText.indexOf('%') >= 0) {
            amountText = PlaceholderAPI.setPlaceholders(player, amountText);
        }
        double raw = nombre(amountText);
        if (!Double.isNaN(raw)) {
            amount = (int) Math.round(Math.min(raw, 64));
        }
        amount = Math.max(1, Math.min(amount, 64));

        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            List<String> template = new ArrayList<>(configManager.blockValueItemLore);
            if (counts != null) {
                template.addAll(count > 0 ? configManager.islandLore : configManager.islandLoreNone);
            }
            List<Component> finalLore = new ArrayList<>(template.size());
            double value = blockValue.getValue();
            double levels = value * count;
            Map<String, String> values = new HashMap<>();
            values.put("%value%", formatValue(value));
            values.put("%value_word%", levelWord(value));
            values.put(COUNT_TOKEN, formatValue(count));
            values.put("%count%", formatValue(count));
            values.put("%levels%", formatValue(Math.round(levels * 100) / 100.0));
            values.put("%levels_word%", levelWord(levels));
            values.put("%share%", counts == null ? "" : share(levels, counts.level(), configManager.tinyShare));
            values.put("%material_id%", material.name());
            values.put("{value}", formatValue(value));
            values.put("{material_id}", material.name());

            for (String loreLineTemplate : template) {
                String processedLine = fill(loreLineTemplate, values);
                if (papi && processedLine.indexOf('%') >= 0) {
                    processedLine = PlaceholderAPI.setPlaceholders(player, processedLine);
                }
                finalLore.add(Couleurs.objet(processedLine));
            }
            meta.lore(finalLore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES); // Cacher les attributs
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Ouvre le menu à cette page, du bloc qui vaut le plus au moins. */
    public void openValuesInventory(Player player, int page) {
        open(player, new State(page, SortMode.VALUE, null, SortMode.CLOSEST, valuesManager.getBlockValues()));
    }

    /** Ouvre le menu sur les blocs qui répondent à ce texte. */
    public void openSearch(Player player, String text) {
        open(player, search(player, new State(1, SortMode.VALUE, null, SortMode.CLOSEST, List.of()), text));
    }

    /** La même vue, avec cette recherche (texte vide : aucune). Le tri de la liste entière est gardé pour le retour. */
    private State search(Player player, State from, String text) {
        String typed = text == null ? "" : text.strip();
        // la commande et un client modifié n'ont pas la limite de la fenêtre, et le calcul grandit avec le nombre de mots
        if (typed.length() > configManager.searchMaxLength) typed = typed.substring(0, configManager.searchMaxLength).strip();
        return sorted(player, new State(1, from.sort(), typed.isEmpty() ? null : typed, SortMode.CLOSEST, List.of()));
    }

    /** La même vue, ses blocs rangés selon son tri. */
    private State sorted(Player player, State state) {
        List<BlockValue> all = valuesManager.getBlockValues();
        List<BlockValue> blocks = state.text() == null ? all : search.chercher(state.text(), all);
        List<BlockValue> sorted = switch (state.current()) {
            case VALUE -> state.text() == null ? all : sort(blocks, Comparator.naturalOrder());
            case NAME -> sort(blocks, Comparator.comparing(block -> search.rang(block.getMaterial())));
            case PLACED -> {
                IslandCounts counts = IslandCounts.of(player);
                yield counts == null ? blocks : byCount(blocks, block -> counts.count(block.getMaterial()));
            }
            case CLOSEST -> blocks;
        };
        return new State(state.page(), state.sort(), state.text(), state.textSort(), sorted);
    }

    private static List<BlockValue> sort(List<BlockValue> blocks, Comparator<BlockValue> order) {
        List<BlockValue> copy = new ArrayList<>(blocks);
        copy.sort(order);
        return copy;
    }

    /** Du plus posé au moins posé ; à égalité (jamais posés), dans l'ordre reçu. Chaque compte n'est lu qu'une fois. */
    static List<BlockValue> byCount(List<BlockValue> blocks, ToLongFunction<BlockValue> count) {
        Map<BlockValue, Long> counts = new IdentityHashMap<>();
        for (BlockValue block : blocks) {
            counts.put(block, count.applyAsLong(block));
        }
        return sort(blocks, Comparator.comparing((BlockValue block) -> counts.get(block)).reversed());
    }

    private void open(Player player, State state) {
        ConfigManager.Layout layout = configManager.layout();
        List<BlockValue> allBlockValues = state.blocks();
        boolean searching = state.text() != null;

        if (allBlockValues.isEmpty() && !searching) {
            player.sendMessage(configManager.noValuesToDisplayMsg);
            if (!layout.hasConfiguredStatics()) {
                return;
            }
        }

        IslandCounts counts = IslandCounts.of(player);
        int perPage = layout.perPage();
        if (perPage == 0 && !allBlockValues.isEmpty()) {
            player.sendMessage(configManager.noValueSlotsConfiguredMsg);
        }

        int totalBlockItems = allBlockValues.size();
        int maxPages = layout.maxPages(totalBlockItems);
        int page = Math.max(1, Math.min(state.page(), maxPages));

        // Contenu préparé dans un tableau : le titre (et donc l'inventaire) dépend du nombre de pages calculé ici
        ItemStack[] gui = new ItemStack[layout.size()];
        Prepares prepares = prepares(layout);
        // Dans l'ordre : ce que le joueur a tapé vient en dernier et n'est jamais relu
        Map<String, String> values = new LinkedHashMap<>();
        values.put("%sort%", configManager.sortNames.getOrDefault(state.current(), ""));
        values.put("%sort_lines%", sortLines(state, counts != null));
        values.put("%results%", formatValue(totalBlockItems));
        values.put("%search%", searching ? state.text().replace('§', ' ') : "");
        for (GuiItemConfig staticItemConf : layout.statics()) {
            ItemStack itemStack = prepares.fixes().get(staticItemConf);
            if (itemStack == null) {
                itemStack = createConfiguredItemStack(player, staticItemConf, values);
            }
            place(gui, staticItemConf, itemStack);
        }
        if (searching) {
            for (GuiItemConfig item : layout.searching()) {
                place(gui, item, createConfiguredItemStack(player, item, values));
            }
            GuiItemConfig nothing = configManager.noResultItem;
            if (totalBlockItems == 0 && nothing != null && nothing.isEnabled()) {
                place(gui, nothing, createConfiguredItemStack(player, nothing, values));
            }
        }

        if (perPage > 0 && totalBlockItems > 0) {
            int startIndex = (page - 1) * perPage;
            int count = Math.min(perPage, totalBlockItems - startIndex);
            int[] slots = layout.valueSlots();
            for (int i = 0; i < count; i++) {
                gui[slots[i]] = createBlockValueItemStack(player, allBlockValues.get(startIndex + i), counts);
            }
        }

        String title = (searching ? configManager.guiTitleSearch : configManager.guiTitle)
            .replace("%page%", String.valueOf(page))
            .replace("%max_pages%", String.valueOf(maxPages));
        if (plugin.isPlaceholderApiHooked() && title.indexOf('%') >= 0) {
            title = PlaceholderAPI.setPlaceholders(player, title);
        }
        ValuesHolder holder = new ValuesHolder(state.page(page));
        Inventory finalGui = Bukkit.createInventory(holder, gui.length, Couleurs.composant(title));
        holder.inventory = finalGui;
        finalGui.setContents(gui);

        player.openInventory(finalGui);
    }

    private static void place(ItemStack[] gui, GuiItemConfig item, ItemStack stack) {
        for (int slot : item.getSlots()) {
            if (slot >= 0 && slot < gui.length) {
                gui[slot] = stack;
            }
        }
    }

    /** Les tris possibles, un par ligne, celui en cours d'une autre couleur. */
    private String sortLines(State state, boolean hasIsland) {
        StringBuilder lines = new StringBuilder();
        for (SortMode mode : SortMode.values()) {
            if (mode.possible(state.text() != null, hasIsland)) {
                lines.append(lines.isEmpty() ? "" : "\n").append((mode == state.current() ? configManager.sortLineCurrent
                    : configManager.sortLineOther).replace("%sort%", configManager.sortNames.getOrDefault(mode, "")));
            }
        }
        return lines.toString();
    }

    /** Fenêtre où écrire le nom d'un bloc ; Retour revient au menu tel qu'il était. */
    private void askSearch(Player player, State state) {
        boolean shown = dialog.open(player, state.text() == null ? "" : state.text(),
            text -> open(player, search(player, state, text)), () -> open(player, state));
        if (!shown) {
            // Client d'avant 1.21.6 : la même recherche par la commande
            player.closeInventory();
            player.sendMessage(configManager.message("search_command"));
        }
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
        if (holder.state.text() != null && layout.searching().stream().anyMatch(item -> item.getSlots().contains(clickedSlot))) {
            configManager.clickSound.play(player);
            open(player, search(player, holder.state, ""));
            return;
        }
        String action = layout.actions().get(clickedSlot);
        if (action == null) {
            return;
        }
        State state = holder.state;
        int currentPage = state.page();
        switch (action) {
            case "PREVIOUS_PAGE" -> {
                if (currentPage > 1) {
                    page(player, state.page(currentPage - 1));
                }
            }
            case "NEXT_PAGE" -> {
                if (currentPage < layout.maxPages(state.blocks().size())) {
                    page(player, state.page(currentPage + 1));
                }
            }
            case ConfigManager.SEARCH -> {
                configManager.clickSound.play(player);
                // Hors de l'évènement : la fenêtre ferme d'abord ce menu
                Bukkit.getScheduler().runTask(plugin, () -> askSearch(player, state));
            }
            case ConfigManager.SORT -> {
                configManager.clickSound.play(player);
                SortMode next = state.current().next(state.text() != null, IslandCounts.of(player) != null);
                open(player, sorted(player, state.text() == null
                    ? new State(1, next, null, state.textSort(), List.of())
                    : new State(1, state.sort(), state.text(), next, List.of())));
            }
            default -> {
            }
        }
    }

    private void page(Player player, State state) {
        configManager.pageSound.play(player);
        open(player, state);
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
        dialog.shutdown();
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
