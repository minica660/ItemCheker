package MiniCash;

import MiniCash.api.ItemChekerAPI;
import com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Event implements Listener {

    @EventHandler
    public void craft(InventoryClickEvent event) {


        if (event.getClickedInventory() == null) {
            return;
        }

        Inventory topInventory = event.getView().getTopInventory();
        Inventory bottomInventory = event.getView().getBottomInventory();
        Inventory clickedInventory = event.getClickedInventory();

        InventoryType type = topInventory.getType();

        // 保護を行うInventoryTypeかどうかを判定
        if (!isRestrictedInventory(type)) {
            return;
        }


        ItemStack item = event.getCurrentItem();
        ItemStack cursorItem = event.getCursor();


        // シフトクリック時の判定
        if (clickedInventory == bottomInventory) {
            if (event.isShiftClick() && ItemChekerAPI.isInventoryBlocked(item, type)) {

                event.setCancelled(true);

                return;

            }
            return;
        }


        if (clickedInventory == topInventory && isProcessingSlot(type, event.getSlot())) {

            // マウスカーソルに制限アイテムを持った状態で、作業枠をクリックしたとき
            if (ItemChekerAPI.isInventoryBlocked(cursorItem, type)) {
                event.setCancelled(true);
                return;

            }

            // スロットに元々ある制限アイテムを、作業枠の中で動かそうとしたとき
            if (ItemChekerAPI.isInventoryBlocked(item, type)) {
                event.setCancelled(true);
                return;

            }
        }

        //  数字キー（ホットバー）による上側へのすり抜け対策
        if (event.getClick() == ClickType.NUMBER_KEY) {

            ItemStack hotbarItem = event.getWhoClicked().getInventory().getItem(event.getHotbarButton());

            // アイテムを送り込もうとしたターゲット（スロット）が上側かつ素材スロットの場合のみブロック
            if (ItemChekerAPI.isInventoryBlocked(hotbarItem, type)) {
                event.setCancelled(true);
                return;
            }

        }


        // オフハンド入れ替え対策
        if (event.getClick() == ClickType.SWAP_OFFHAND) {


            ItemStack offHandItem = event.getWhoClicked().getInventory().getItemInOffHand();

            if (ItemChekerAPI.isInventoryBlocked(offHandItem, type)) {

                event.setCancelled(true);

                return;
            }

        }


    }


    @EventHandler
    public void onRecipeBookClick(PlayerRecipeBookClickEvent event) {
        Player player = event.getPlayer();

        Recipe recipe = Bukkit.getRecipe(event.getRecipe());

        if (recipe == null) {
            return;
        }

        // レシピの種類に応じて、チェックするアクションを切り替え
        AllowedAction targetAction = (recipe instanceof CookingRecipe<?>)
                ? AllowedAction.FURNACE
                : AllowedAction.WORKBENCH;

        Set<Material> requiredMaterials = new HashSet<>();

        if (recipe instanceof ShapedRecipe shaped) {

            for (RecipeChoice choice : shaped.getChoiceMap().values()) {

                collectMaterialsFromChoice(choice, requiredMaterials);

            }

        }else if (recipe instanceof ShapelessRecipe shapeless) {

            for (RecipeChoice choice : shapeless.getChoiceList()) {

                collectMaterialsFromChoice(choice, requiredMaterials);

            }

        } else if (recipe instanceof CookingRecipe<?> cooking) {

            collectMaterialsFromChoice(cooking.getInputChoice(), requiredMaterials);

        }

        if (requiredMaterials.isEmpty()) {
            return;
        }

        for (ItemStack item : player.getInventory().getContents()) {

            if (item == null || item.getType() == Material.AIR){
                continue;
            }

            // 必要な素材と一致し、かつ「作業台(またはかまど)」が許可されていないアイテムならキャンセル
            if (requiredMaterials.contains(item.getType()) && ItemChekerAPI.isActionBlocked(item, targetAction)) {
                event.setCancelled(true);
                return;
            }

        }
    }


    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {

        Inventory topInventory = event.getView().getTopInventory();
        InventoryType type = topInventory.getType();

        if (!isRestrictedInventory(type)) {
            return;
        }

        // ドラッグしようとしているアイテムのチェック
        ItemStack draggedItem = event.getOldCursor();

        if (draggedItem.getType() == Material.AIR) {
            return;
        }


        if (ItemChekerAPI.isInventoryBlocked(draggedItem,type)) {

            for (int rawSlot : event.getRawSlots()) {


                if (rawSlot < topInventory.getSize() && isProcessingSlot(type, rawSlot)) {
                    event.setCancelled(true);
                    return;
                }
            }
        }

    }

    @EventHandler
    public void inventoryPickup(InventoryPickupItemEvent event) {

        if (event.isCancelled()) {
            return;
        }

        ItemStack item = event.getItem().getItemStack();

        if (event.getInventory().getType() == InventoryType.HOPPER && ItemChekerAPI.isProtectionLocked(item)) {
            event.setCancelled(true);
        }
    }


//    @EventHandler
//    public void onBlockPlace(BlockPlaceEvent event) {
//
//        if (ItemChekerAPI.isProtectionLocked(event.getItemInHand())) {
//            event.setCancelled(true);
//        }
//
//    }


    private void collectMaterialsFromChoice(RecipeChoice recipeChoice, Set<Material> target) {

        if (recipeChoice instanceof RecipeChoice.MaterialChoice matChoice) {
            target.addAll(matChoice.getChoices());
        } else if (recipeChoice instanceof RecipeChoice.ExactChoice exactChoice) {
            for (ItemStack stack : exactChoice.getChoices()) {
                if (stack != null) {
                    target.add(stack.getType());
                }
            }
        }

    }


    private boolean isRestrictedInventory(InventoryType type) {
        return switch (type) {
            case CRAFTING, WORKBENCH, FURNACE, BLAST_FURNACE, SMOKER,
                 BREWING, SMITHING, STONECUTTER, CARTOGRAPHY, LOOM, GRINDSTONE, ANVIL -> true;
            default -> false;
        };
    }



    private boolean isProcessingSlot(InventoryType type, int slot) {
        return switch (type) {
            case CRAFTING, WORKBENCH -> slot != 0; // 完成品(0)以外はすべて素材
            case FURNACE, BLAST_FURNACE, SMOKER -> slot == 0 || slot == 1; // 0=素材, 1=燃料
            case BREWING -> slot == 3 || slot == 4; // 3=素材, 4=燃料
            case SMITHING -> slot == 0 || slot == 1 || slot == 2; // 0=ベース, 1=素材, 2=型
            case STONECUTTER, CARTOGRAPHY -> slot == 0 || slot == 1;
            case LOOM, GRINDSTONE, ANVIL -> slot == 0 || slot == 1 || slot == 2;
            default -> false;
        };
    }




}
