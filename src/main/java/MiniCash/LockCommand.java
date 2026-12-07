package MiniCash;

import MiniCash.api.ApplyProtectionResult;
import MiniCash.api.ItemChekerAPI;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class LockCommand implements BasicCommand {

    private Component main = Component.text("[").color(NamedTextColor.DARK_GRAY).append(Component.text("ItemCheker").color(NamedTextColor.AQUA).append(Component.text("]").color(NamedTextColor.DARK_GRAY)));

    private final Cache<UUID, ItemStack> pendingItems = CacheBuilder.newBuilder()
            .expireAfterWrite(10, TimeUnit.SECONDS)
            .maximumSize(10)
            .build();

    @Override
    public void execute(CommandSourceStack commandSourceStack, String[] args) {

        if (commandSourceStack.getExecutor() instanceof Player player) {

            if (args.length == 0){

                sendHelpMessage(player);

                return;
            }

            ItemStack item = player.getInventory().getItemInMainHand();

            if (item.getType().isAir()) {
                player.sendMessage(main.append(Component.text("メインハンドにアイテムを持ってください").color(NamedTextColor.RED)));
                return;
            }

            String sub = args[0];


            switch (sub) {
                case "allow" -> {

                    if (args.length < 2) {

                        player.sendMessage(main.append(
                                Component.text("許可するアクションを指定してください", NamedTextColor.RED)
                        ));

                        return;
                    }




                    AllowedAction action = parseAction(args[1]);

                    if (action == null) {
                        player.sendMessage(main.append(
                                Component.text("無効なアクション名です: " + args[1], NamedTextColor.RED)
                        ));
                        return;
                    }


                    ItemStack cachedItem = pendingItems.getIfPresent(player.getUniqueId());

                    if (cachedItem == null || !cachedItem.equals(item)) {

                        player.sendMessage(main.append(
                                Component.text("本当に保護対象から解除しますか？ その場合は再度同じコマンドを実行してください", NamedTextColor.RED)
                        ));

                        pendingItems.put(player.getUniqueId(), item.clone());
                        return;
                    }

                    pendingItems.invalidate(player.getUniqueId());


                    ApplyProtectionResult result = ItemChekerAPI.allowAction(item, action);

                    sendResultMessage(player, result);
                }

                case "disallow" -> {
                    if (args.length < 2) {

                        player.sendMessage(main.append(
                                Component.text("保護に戻すアクションを指定してください", NamedTextColor.RED)
                        ));
                        return;
                    }

                    AllowedAction action = parseAction(args[1]);

                    if (action == null) {

                        player.sendMessage(main.append(
                                Component.text("無効なアクション名です: " + args[1], NamedTextColor.RED)
                        ));
                        return;
                    }

                    ApplyProtectionResult result = ItemChekerAPI.disallowAction(item, action);

                    sendResultMessage(player, result);
                }

                case "check" -> {

                    player.sendMessage(main.append(
                            Component.text("========== アイテム保護ステータス ==========", NamedTextColor.GOLD)
                    ));
                    player.sendMessage(main.append(
                            Component.text("材料名: " + item.getType().name(), NamedTextColor.GRAY)
                    ));

                    if (ItemChekerAPI.isUnProtectedItem(item)) {

                        player.sendMessage(main.append(
                                Component.text("状態: 完全保護解除済み（旧キー）", NamedTextColor.GREEN)
                        ));

                        return;

                    }

                    if (!ItemChekerAPI.isProtectionLocked(item)) {

                        player.sendMessage(main.append(
                                Component.text("状態: 保護対象外", NamedTextColor.AQUA)
                        ));

                        return;

                    }

                    Set<AllowedAction> allowed = ItemChekerAPI.getAllowedActions(item);

                    if (allowed.isEmpty()) {

                        player.sendMessage(main.append(
                                Component.text("状態: 完全保護", NamedTextColor.RED)
                        ));

                    } else {

                        String listStr = allowed.stream()
                                .map(Enum::name)
                                .collect(Collectors.joining(", "));

                        player.sendMessage(main.append(
                                Component.text("状態: 一部保護なし", NamedTextColor.YELLOW)
                        ));

                        player.sendMessage(main.append(
                                Component.text("許可されている操作: " + listStr, NamedTextColor.GREEN)
                        ));

                    }
                }
                case "reset" -> {
                    ApplyProtectionResult result = ItemChekerAPI.resetToFullProtection(item);
                    sendResultMessage(player, result);
                }

                default -> sendHelpMessage(player);
            }


        } else {
            commandSourceStack.getSender().sendMessage(Component.text("このコマンドはプレイヤーのみ実行可能です").color(NamedTextColor.RED));
        }

    }

    private void sendHelpMessage(CommandSender sender){

        sender.sendMessage(main.append(
                Component.text("保護対象から外す： /icheck allow")
        ));
        sender.sendMessage(main.append(
                Component.text("保護対象に戻す： /icheck disallow")
        ));
        sender.sendMessage(main.append(
                Component.text("保護無効化をリセット： /icheck reset")
        ));
        sender.sendMessage(main.append(
                Component.text("保護状態のチェック： /icheck check")
        ));

    }


    private void sendResultMessage(Player player, ApplyProtectionResult result) {
        NamedTextColor color = result.isSuccess() ? NamedTextColor.GREEN : NamedTextColor.RED;
        player.sendMessage(main.append(
                Component.text(result.getMessage(), color)
        ));
    }



    private @Nullable AllowedAction parseAction(String input) {
        try {
            return AllowedAction.valueOf(input.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }


    @Override
    public Collection<String> suggest(CommandSourceStack commandSourceStack, String[] args) {

        if (args.length >= 1) {

            Collection<String> candidates = switch (args.length) {
                case 1 -> List.of("allow", "disallow", "reset", "check");
                case 2 -> switch (args[0].toLowerCase()) {

                    case "allow" -> Arrays.stream(AllowedAction.values())
                            .map(Enum::name)
                            .toList();

                    case "disallow" -> (commandSourceStack.getExecutor() instanceof Player player)
                            ? ItemChekerAPI.getAllowedActions(player.getInventory().getItemInMainHand()).stream()
                            .map(Enum::name)
                            .toList()
                            : List.of();

                    default -> List.of();

                };

                default -> List.of();
            };

            String input = args[args.length - 1].toLowerCase();
            return candidates.stream()
                    .filter(c -> c.toLowerCase().startsWith(input))
                    .toList();

        }else {

            return List.of("allow", "disallow", "reset" , "check");

        }

    }

    @Override
    public @Nullable String permission() {
        return "itemcheker.command.lock";
    }
}
