package MiniCash;

import org.bukkit.event.inventory.InventoryType;

public enum AllowedAction {

    WORKBENCH,      // 作業台（インベントリの2x2クラフトも含む）
    FURNACE,        // かまど・溶鉱炉・燻製器
    BREWING,        // 醸造台
    SMITHING,       // 鍛冶台
    ANVIL,          // 金床（名前変更・修繕）
    GRINDSTONE,     // 砥石（エンチャント削除）
    STONECUTTER,    // ストーンカッター
    CARTOGRAPHY,    // 製図台
    LOOM,           // 織機
    PLACE;          // ブロックとして設置

    // InventoryType から対応する AllowedAction へ変換
    public static AllowedAction fromInventoryType(InventoryType type) {
        return switch (type) {
            case WORKBENCH, CRAFTING -> WORKBENCH;
            case FURNACE, BLAST_FURNACE, SMOKER -> FURNACE;
            case BREWING -> BREWING;
            case SMITHING -> SMITHING;
            case ANVIL -> ANVIL;
            case GRINDSTONE -> GRINDSTONE;
            case STONECUTTER -> STONECUTTER;
            case CARTOGRAPHY -> CARTOGRAPHY;
            case LOOM -> LOOM;
            default -> null;
        };
    }

}
