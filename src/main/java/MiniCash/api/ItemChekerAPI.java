package MiniCash.api;

import MiniCash.AllowedAction;
import MiniCash.ConfigManager;
import MiniCash.ItemCheker;
import org.bukkit.NamespacedKey;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

public class ItemChekerAPI {
    private static ItemCheker plugin;

    private static ConfigManager configManager;

    // 完全保護削除
    private static NamespacedKey oldUnprotectedKey;

    // 細かく
    private static NamespacedKey allowedActionsKey;




    public ItemChekerAPI(ItemCheker plugin, ConfigManager configManager) {
        ItemChekerAPI.init(plugin,configManager);

    }

    public static void init(ItemCheker pluginInstance, ConfigManager configManager) {
        plugin = pluginInstance;
        ItemChekerAPI.configManager = configManager;
        oldUnprotectedKey = new NamespacedKey(plugin, "item_cheker_unprotected");
        allowedActionsKey = new NamespacedKey(plugin, "item_cheker_allowed_actions");

    }


    /*

    public static ApplyProtectionResult applyUnProtection(ItemStack item ) {

        if (item == null || item.getType().isAir()) {
            return new ApplyProtectionResult(item , false , "指定されたアイテムがなかったため保護キーを指定できませんでした");
        }




        if(configManager.blockMaterials().contains(item.getType())){
            return new ApplyProtectionResult(item, false , "404 Not Found");
        }


        if (isSpecialItem(item)){
            return new ApplyProtectionResult(item, false , "404 Not Found");
        }

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {

            meta.getPersistentDataContainer().set(oldUnprotectedKey, PersistentDataType.BOOLEAN ,  true);

            item.setItemMeta(meta);

        }

        return new ApplyProtectionResult(item , true , "保護対象外キーを指定することが出来ました");
    }
    */


    /**
     * 特定のInventoryTypeだけ許可するもの(特定のものだけ保護削除)
     * @param item
     * @param action
     * @return
     */
    public static ApplyProtectionResult allowAction(ItemStack item, AllowedAction action) {

        if (item == null || item.getType().isAir()) {
            return new ApplyProtectionResult(item, false, "指定されたアイテムがありません");
        }
        if (configManager.blockMaterials().contains(item.getType())) {
            return new ApplyProtectionResult(item, false, "404 Not Found");
        }

        ItemMeta itemMeta = item.getItemMeta();

        if (itemMeta != null) {

            PersistentDataContainer pdc = itemMeta.getPersistentDataContainer();

            pdc.remove(oldUnprotectedKey);

            Set<AllowedAction> current = getAllowedActions(item);
            current.add(action);

            String serialized = current.stream().map(Enum::name).collect(Collectors.joining(","));
            pdc.set(allowedActionsKey, PersistentDataType.STRING, serialized);
            item.setItemMeta(itemMeta);
        }

        return new ApplyProtectionResult(item, true, action.name() + " の使用を許可しました");
    }


    public static ApplyProtectionResult disallowAction(ItemStack item, AllowedAction action) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return new ApplyProtectionResult(item, false, "指定されたアイテムがありません");
        }

        ItemMeta itemMeta = item.getItemMeta();
        PersistentDataContainer pdc = itemMeta.getPersistentDataContainer();
        Set<AllowedAction> current = getAllowedActions(item);

        if (!current.remove(action)) {
            return new ApplyProtectionResult(item, false, action.name() + " は許可されていません");
        }

        if (current.isEmpty()) {
            pdc.remove(allowedActionsKey);
        } else {
            String serialized = current.stream().map(Enum::name).collect(Collectors.joining(","));
            pdc.set(allowedActionsKey, PersistentDataType.STRING, serialized);
        }
        item.setItemMeta(itemMeta);
        return new ApplyProtectionResult(item, true, action.name() + " の許可を取り消しました");
    }


    /**
     * 保護無効化を完全にリセットして完全保護にする
     * @param item 対象アイテム
     * @return
     */
    public static ApplyProtectionResult resetToFullProtection(ItemStack item) {

        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return new ApplyProtectionResult(item, false, "対象外のアイテムです");
        }

        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        boolean hasOldKey = pdc.has(oldUnprotectedKey, PersistentDataType.BOOLEAN);
        boolean hasAllowedKey = pdc.has(allowedActionsKey, PersistentDataType.STRING);

        if (!hasOldKey && !hasAllowedKey) {
            return new ApplyProtectionResult(item, false, "解除キーが付与されていないアイテムです");
        }

        pdc.remove(oldUnprotectedKey);
        pdc.remove(allowedActionsKey);
        item.setItemMeta(meta);

        if (!meta.hasCustomModelDataComponent() && !meta.hasItemModel()) {
            return new ApplyProtectionResult(item, true, "解除キーを削除しました(完全バニラアイテム)");
        }

        return new ApplyProtectionResult(item, true, "アイテムを完全保護状態に戻しました");
    }



    /**
     * そのアイテムが指定された操作をブロックすべきか判定する
     */
    public static boolean isActionBlocked(ItemStack item, AllowedAction action) {

        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }

        ItemMeta itemMeta = item.getItemMeta();
        PersistentDataContainer pdc = itemMeta.getPersistentDataContainer();

        if (pdc.has(oldUnprotectedKey, PersistentDataType.BOOLEAN)) {
            return false;
        }

        if (!itemMeta.hasCustomModelDataComponent() && !itemMeta.hasItemModel()) {
            return false;
        }

        return action == null || !getAllowedActions(item).contains(action);
    }

    /**
     * InventoryType を直接渡してブロック判定する便利メソッド
     */
    public static boolean isInventoryBlocked(ItemStack item, InventoryType inventoryType) {

        AllowedAction action = AllowedAction.fromInventoryType(inventoryType);
        if (action == null) {
            return false;
        }

        return isActionBlocked(item, action);

    }

    /**
     * アイテムに現在許可されているアクションの一覧を取得
     */
    public static Set<AllowedAction> getAllowedActions(ItemStack item) {

        if (item == null || !item.hasItemMeta()) {
            return new HashSet<>();
        }

        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();

        String raw = pdc.get(allowedActionsKey, PersistentDataType.STRING);
        if (raw == null || raw.isEmpty()) {
            return new HashSet<>();
        }

        Set<AllowedAction> set = new HashSet<>();

        for (String s : raw.split(",")) {
            try {
                set.add(AllowedAction.valueOf(s));
            } catch (IllegalArgumentException ignored) {
            }
        }

        return set;
    }




    /*
    public static ApplyProtectionResult removeUnProtected(ItemStack item) {

        if (!isProtectionLocked(item)){
            return new ApplyProtectionResult(item,false, "保護が解除されていないアイテムです");
        }

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().remove(oldUnprotectedKey);
            item.setItemMeta(meta);
            return new ApplyProtectionResult(item, true, "保護を行いました");
        }
        return new ApplyProtectionResult(item, false, "処理が行われませんでした");
    }

     */

    private static boolean isSpecialItem(ItemStack item) {

        if (item == null || item.getType().isAir()) {
            return false;
        }

        if (!item.hasItemMeta()) {
            return true;
        }

        ItemMeta meta = item.getItemMeta();

        return meta.hasAttributeModifiers() || meta.hasEnchants() || meta.isUnbreakable();

    }


    /**
     * 保護対象からはずされているアイテムかどうかをチェックします
     * @param item 検証アイテム
     * @return true 保護対象からはずされている
     */
    public static boolean isUnProtectedItem(ItemStack item){

        if (item == null || item.getType().isAir()){
            return false;
        }

        ItemMeta itemMeta = item.getItemMeta();

        return itemMeta.getPersistentDataContainer().has(oldUnprotectedKey, PersistentDataType.BOOLEAN);

    }

    /**
     * 保護対象のアイテムかどうかを判別します
     * @param item
     * @return true 保護対象
     */
    public static boolean isProtectionLocked(ItemStack item) {

        return isActionBlocked(item, null);

//
//        if (item == null || item.getType().isAir()){
//            return false;
//        }
//
//        ItemMeta itemMeta = item.getItemMeta();
//
//        // 保護対象から外すものかの判定
//        if (isUnProtectedItem(item)) {
//            return false;
//        }
//
//
//        if (item.hasItemMeta()) {
//
//                if (itemMeta.hasCustomModelDataComponent()){
//                    return true;
//                }
//
//                if (itemMeta.hasItemModel()){
//                    return true;
//                }
//
//        }
//
//        return false;
    }



}
