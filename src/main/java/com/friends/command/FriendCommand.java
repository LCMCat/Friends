package com.friends.command;

import com.friends.config.FriendsConfig;
import com.friends.database.MongoDBManager;
import com.friends.database.model.FriendDocument;
import com.friends.database.model.RequestDocument;
import com.friends.manager.OnlinePlayerManager;
import com.friends.service.FriendsService;
import com.friends.util.MessageUtil;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.Component;

import java.util.*;
import java.util.stream.Collectors;

public class FriendCommand implements SimpleCommand {

    private final FriendsService service;
    private final FriendsConfig config;
    private final OnlinePlayerManager onlineManager;
    private final ProxyServer server;
    private final MongoDBManager db;

    public FriendCommand(FriendsService service, FriendsConfig config,
                         OnlinePlayerManager onlineManager, ProxyServer server, MongoDBManager db) {
        this.service = service;
        this.config = config;
        this.onlineManager = onlineManager;
        this.server = server;
        this.db = db;
    }

    @Override
    public void execute(Invocation invocation) {
        CommandSource source = invocation.source();
        String[] args = invocation.arguments();

        if (!(source instanceof Player player)) {
            source.sendMessage(MessageUtil.colorize(config.getMessage("player-only")));
            return;
        }

        if (!player.hasPermission(config.getPermission("command-friend"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        if (args.length == 0) {
            sendHelp(player);
            return;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "help" -> sendHelp(player);
            case "add" -> handleAdd(player, args);
            case "accept" -> handleAccept(player, args);
            case "deny" -> handleDeny(player, args);
            case "remove" -> handleRemove(player, args);
            case "removeall" -> handleRemoveAll(player, args);
            case "list" -> handleList(player, args);
            case "requests" -> handleRequests(player, args);
            case "best" -> handleBest(player, args);
            case "nickname" -> handleNickname(player, args);
            case "notifications" -> handleNotifications(player);
            case "toggle" -> handleToggle(player);
            default -> {
                player.sendMessage(MessageUtil.format(config.getMessage("prefix") + "&c未知子命令！使用 /f help 查看帮助。"));
            }
        }
    }

    private void sendHelp(Player player) {
        player.sendMessage(MessageUtil.colorize(config.getMessage("help-header")));
        player.sendMessage(MessageUtil.clickable(config.getMessage("help-add"), null, "/f add "));
        player.sendMessage(MessageUtil.clickable(config.getMessage("help-accept"), null, "/f accept "));
        player.sendMessage(MessageUtil.clickable(config.getMessage("help-deny"), null, "/f deny "));
        player.sendMessage(MessageUtil.clickable(config.getMessage("help-remove"), null, "/f remove "));
        player.sendMessage(MessageUtil.clickable(config.getMessage("help-removeall"), null, "/f removeall"));
        player.sendMessage(MessageUtil.clickable(config.getMessage("help-list"), null, "/f list"));
        player.sendMessage(MessageUtil.clickable(config.getMessage("help-requests"), null, "/f requests"));
        player.sendMessage(MessageUtil.clickable(config.getMessage("help-best"), null, "/f best "));
        player.sendMessage(MessageUtil.clickable(config.getMessage("help-nickname"), null, "/f nickname "));
        player.sendMessage(MessageUtil.clickable(config.getMessage("help-notifications"), null, "/f notifications"));
        player.sendMessage(MessageUtil.clickable(config.getMessage("help-toggle"), null, "/f toggle"));
        player.sendMessage(MessageUtil.colorize(config.getMessage("help-footer")));
    }

    private void handleAdd(Player player, String[] args) {
        if (!player.hasPermission(config.getPermission("command-friend-add"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        if (args.length < 2) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("usage", "usage", "/f add <玩家>")));
            return;
        }

        String targetName = args[1];
        Optional<Player> targetOpt = server.getPlayer(targetName);

        if (targetOpt.isEmpty()) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("request-player-not-found", "player", targetName)));
            return;
        }

        Player target = targetOpt.get();
        FriendsService.FriendResult result = service.sendFriendRequest(
                player.getUniqueId(), player.getUsername(),
                target.getUniqueId(), target.getUsername()
        );

        switch (result) {
            case SUCCESS -> {
                player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("request-sent", "player", target.getUsername())));

                FriendDocument targetDoc = db.getOrCreateFriendData(target.getUniqueId());
                if (targetDoc.getSettings().getPrivacyLevel() == FriendDocument.PrivacyLevel.MAX) {
                    target.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("accept-success", "player", player.getUsername())));
                    player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("accept-success", "player", target.getUsername())));
                } else {
                    target.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("request-received", "player", player.getUsername())));

                    String acceptCmd = config.getMessage("request-accept-command", "player", player.getUsername());
                    String denyCmd = config.getMessage("request-deny-command", "player", player.getUsername());

                    Component actions = Component.empty();
                    actions = actions.append(MessageUtil.clickable(
                            "&a[接受]",
                            config.getMessage("request-accept-hover"),
                            acceptCmd
                    ));
                    actions = actions.append(Component.text(" &7| "));
                    actions = actions.append(MessageUtil.clickable(
                            "&c[拒绝]",
                            config.getMessage("request-deny-hover"),
                            denyCmd
                    ));
                    actions = actions.append(Component.text(" &7| "));
                    actions = actions.append(MessageUtil.clickable(
                            "&8[忽略]",
                            config.getMessage("request-ignore-hover"),
                            "/friend ignore " + player.getUsername()
                    ));

                    target.sendMessage(actions);
                }
            }
            case ALREADY_FRIENDS -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("request-already-friends", "player", targetName)));
            case ALREADY_SENT -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("request-already-sent", "player", targetName)));
            case SELF -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("request-self")));
            case PRIVACY_BLOCKED -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("request-privacy-blocked", "player", targetName)));
            case LIMIT_REACHED -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("request-limit-reached")));
            case TARGET_LIMIT_REACHED -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("request-target-limit-reached")));
            case ERROR -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
            default -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
        }
    }

    private void handleAccept(Player player, String[] args) {
        if (!player.hasPermission(config.getPermission("command-friend-accept"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        if (args.length < 2) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("usage", "usage", "/f accept <玩家>")));
            return;
        }

        String requesterName = args[1];

        FriendsService.AcceptResult result = service.acceptFriendRequestByName(
                player.getUniqueId(), player.getUsername(), requesterName
        );

        switch (result.result()) {
            case SUCCESS -> {
                player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("accept-success", "player", requesterName)));
                if (result.requesterUuid() != null) {
                    server.getPlayer(result.requesterUuid()).ifPresent(requester ->
                            requester.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("accept-notify", "player", player.getUsername())))
                    );
                }
            }
            case REQUEST_NOT_FOUND -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("accept-not-found", "player", requesterName)));
            case ERROR -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
            default -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
        }
    }

    private void handleDeny(Player player, String[] args) {
        if (!player.hasPermission(config.getPermission("command-friend-deny"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        if (args.length < 2) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("usage", "usage", "/f deny <玩家>")));
            return;
        }

        String requesterName = args[1];
        FriendsService.FriendResult result = service.denyFriendRequestByName(player.getUniqueId(), requesterName);

        switch (result) {
            case SUCCESS -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("deny-success", "player", requesterName)));
            case REQUEST_NOT_FOUND -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("deny-not-found", "player", requesterName)));
            case ERROR -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
            default -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
        }
    }

    private void handleRemove(Player player, String[] args) {
        if (!player.hasPermission(config.getPermission("command-friend-remove"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        if (args.length < 2) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("usage", "usage", "/f remove <玩家>")));
            return;
        }

        String friendName = args[1];
        Optional<UUID> friendUuidOpt = onlineManager.getUuid(friendName);

        if (friendUuidOpt.isEmpty()) {
            FriendDocument doc = db.getOrCreateFriendData(player.getUniqueId());
            FriendDocument.FriendEntry entry = doc.getFriends().stream()
                    .filter(f -> f.getFriendName().equalsIgnoreCase(friendName))
                    .findFirst()
                    .orElse(null);

            if (entry == null) {
                player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("remove-not-friend", "player", friendName)));
                return;
            }
            friendUuidOpt = Optional.of(entry.getFriendUuid());
        }

        UUID friendUuid = friendUuidOpt.get();
        FriendsService.FriendResult result = service.removeFriend(player.getUniqueId(), friendUuid);

        switch (result) {
            case SUCCESS -> {
                player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("remove-success", "player", friendName)));
                server.getPlayer(friendUuid).ifPresent(friend ->
                        friend.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("remove-notify", "player", player.getUsername())))
                );
            }
            case NOT_FRIENDS -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("remove-not-friend", "player", friendName)));
            case ERROR -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
            default -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
        }
    }

    private void handleRemoveAll(Player player, String[] args) {
        if (!player.hasPermission(config.getPermission("command-friend-removeall"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        if (args.length >= 2 && args[1].equalsIgnoreCase("confirm")) {
            FriendsService.FriendResult result = service.removeAllNonBestFriends(player.getUniqueId());
            switch (result) {
                case SUCCESS -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("removeall-success")));
                case NO_FRIENDS -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("removeall-no-friends")));
                case ERROR -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
                default -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
            }
            return;
        }

        player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("removeall-confirm")));
        String confirmCmd = config.getMessage("removeall-confirm-command");
        player.sendMessage(MessageUtil.clickable(
                config.getMessage("removeall-confirm-actions"),
                "&c点击确认移除所有好友",
                confirmCmd
        ));
    }

    private void handleList(Player player, String[] args) {
        if (!player.hasPermission(config.getPermission("command-friend-list"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        boolean bestOnly = args.length >= 2 && args[1].equalsIgnoreCase("best");

        if (bestOnly) {
            sendBestFriendList(player);
            return;
        }

        int page = 1;
        if (args.length >= 2) {
            try {
                page = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                page = 1;
            }
        }

        List<FriendDocument.FriendEntry> friends = service.getFriendList(player.getUniqueId());

        if (friends.isEmpty()) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("list-empty")));
            return;
        }

        int perPage = config.getFriendsPerPage();
        int totalPages = (int) Math.ceil((double) friends.size() / perPage);
        page = Math.max(1, Math.min(page, totalPages));

        int onlineCount = (int) friends.stream().filter(f -> onlineManager.isOnline(f.getFriendUuid())).count();

        String header = config.getMessage("list-header",
                "page", String.valueOf(page),
                "total-pages", String.valueOf(totalPages),
                "online", String.valueOf(onlineCount),
                "total", String.valueOf(friends.size())
        );
        player.sendMessage(MessageUtil.format(config.getMessage("prefix") + header));

        int start = (page - 1) * perPage;
        int end = Math.min(start + perPage, friends.size());

        for (int i = start; i < end; i++) {
            FriendDocument.FriendEntry entry = friends.get(i);
            boolean isOnline = onlineManager.isOnline(entry.getFriendUuid());
            String serverName = onlineManager.getServerName(entry.getFriendUuid());

            String displayName = entry.getNickname() != null
                    ? entry.getFriendName() + " " + config.getMessage("list-nickname-display", "nickname", entry.getNickname())
                    : entry.getFriendName();

            String lineKey;
            String line;

            if (entry.isBestFriend()) {
                lineKey = isOnline ? "list-best-online" : "list-best-offline";
            } else {
                lineKey = isOnline ? "list-friend-online" : "list-friend-offline";
            }

            if (isOnline) {
                line = config.getMessage(lineKey, "player", displayName, "server", serverName != null ? serverName : "未知");
            } else {
                line = config.getMessage(lineKey, "player", displayName);
            }

            player.sendMessage(MessageUtil.format(line));
        }

        if (totalPages > 1) {
            Component footer = Component.empty();
            if (page > 1) {
                String prevCmd = config.getMessage("list-prev-command", "page", String.valueOf(page - 1));
                footer = footer.append(MessageUtil.clickable("&a上一页", config.getMessage("list-page-hover"), prevCmd));
            }
            footer = footer.append(Component.text(" &7| "));
            if (page < totalPages) {
                String nextCmd = config.getMessage("list-next-command", "page", String.valueOf(page + 1));
                footer = footer.append(MessageUtil.clickable("&a下一页", config.getMessage("list-page-hover"), nextCmd));
            }
            player.sendMessage(footer);
        }
    }

    private void sendBestFriendList(Player player) {
        List<FriendDocument.FriendEntry> bestFriends = service.getBestFriendList(player.getUniqueId());

        if (bestFriends.isEmpty()) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("list-best-empty")));
            return;
        }

        int onlineCount = (int) bestFriends.stream().filter(f -> onlineManager.isOnline(f.getFriendUuid())).count();

        String header = config.getMessage("list-best-header",
                "online", String.valueOf(onlineCount),
                "total", String.valueOf(bestFriends.size())
        );
        player.sendMessage(MessageUtil.format(config.getMessage("prefix") + header));

        for (FriendDocument.FriendEntry entry : bestFriends) {
            boolean isOnline = onlineManager.isOnline(entry.getFriendUuid());
            String serverName = onlineManager.getServerName(entry.getFriendUuid());

            String displayName = entry.getNickname() != null
                    ? entry.getFriendName() + " " + config.getMessage("list-nickname-display", "nickname", entry.getNickname())
                    : entry.getFriendName();

            String lineKey = isOnline ? "list-best-online" : "list-best-offline";
            String line;

            if (isOnline) {
                line = config.getMessage(lineKey, "player", displayName, "server", serverName != null ? serverName : "未知");
            } else {
                line = config.getMessage(lineKey, "player", displayName);
            }

            player.sendMessage(MessageUtil.format(line));
        }
    }

    private void handleRequests(Player player, String[] args) {
        if (!player.hasPermission(config.getPermission("command-friend-requests"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        int page = 1;
        if (args.length >= 2) {
            try {
                page = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                page = 1;
            }
        }

        List<RequestDocument> incoming = service.getIncomingRequests(player.getUniqueId());
        List<RequestDocument> outgoing = service.getOutgoingRequests(player.getUniqueId());

        if (incoming.isEmpty() && outgoing.isEmpty()) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("requests-empty")));
            return;
        }

        List<Component> allEntries = new ArrayList<>();

        for (RequestDocument req : incoming) {
            Component entry = Component.empty();
            String text = config.getMessage("requests-incoming", "player", req.getFromName());
            entry = entry.append(MessageUtil.colorize(text.replace("&a[接受]", "").replace("&c[拒绝]", "")));

            String acceptCmd = config.getMessage("request-accept-command", "player", req.getFromName());
            String denyCmd = config.getMessage("request-deny-command", "player", req.getFromName());

            entry = entry.append(MessageUtil.clickable("&a[接受]", config.getMessage("requests-accept-hover"), acceptCmd));
            entry = entry.append(Component.text(" "));
            entry = entry.append(MessageUtil.clickable("&c[拒绝]", config.getMessage("requests-deny-hover"), denyCmd));

            allEntries.add(entry);
        }

        for (RequestDocument req : outgoing) {
            String text = config.getMessage("requests-outgoing", "player", req.getToName());
            allEntries.add(MessageUtil.colorize(text));
        }

        int perPage = config.getRequestsPerPage();
        int totalPages = (int) Math.ceil((double) allEntries.size() / perPage);
        page = Math.max(1, Math.min(page, totalPages));

        String header = config.getMessage("requests-header",
                "page", String.valueOf(page),
                "total-pages", String.valueOf(totalPages)
        );
        player.sendMessage(MessageUtil.format(config.getMessage("prefix") + header));

        int start = (page - 1) * perPage;
        int end = Math.min(start + perPage, allEntries.size());

        for (int i = start; i < end; i++) {
            player.sendMessage(allEntries.get(i));
        }
    }

    private void handleBest(Player player, String[] args) {
        if (!player.hasPermission(config.getPermission("command-friend-best"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        if (args.length < 2) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("usage", "usage", "/f best <玩家>")));
            return;
        }

        String friendName = args[1];
        Optional<UUID> friendUuidOpt = onlineManager.getUuid(friendName);

        if (friendUuidOpt.isEmpty()) {
            FriendDocument doc = db.getOrCreateFriendData(player.getUniqueId());
            FriendDocument.FriendEntry entry = doc.getFriends().stream()
                    .filter(f -> f.getFriendName().equalsIgnoreCase(friendName))
                    .findFirst()
                    .orElse(null);

            if (entry == null) {
                player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("best-not-friend", "player", friendName)));
                return;
            }
            friendUuidOpt = Optional.of(entry.getFriendUuid());
        }

        UUID friendUuid = friendUuidOpt.get();

        FriendDocument doc = db.getOrCreateFriendData(player.getUniqueId());
        FriendDocument.FriendEntry currentEntry = doc.findFriend(friendUuid);
        boolean wasBest = currentEntry != null && currentEntry.isBestFriend();

        FriendsService.FriendResult result = service.toggleBestFriend(player.getUniqueId(), friendUuid);

        switch (result) {
            case SUCCESS -> {
                if (wasBest) {
                    player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("best-remove", "player", friendName)));
                } else {
                    player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("best-add", "player", friendName)));
                }
            }
            case NOT_FRIENDS -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("best-not-friend", "player", friendName)));
            case BEST_LIMIT_REACHED -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("best-limit-reached")));
            case ERROR -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
            default -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
        }
    }

    private void handleNickname(Player player, String[] args) {
        if (!player.hasPermission(config.getPermission("command-friend-nickname"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        if (args.length < 2) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("usage", "usage", "/f nickname <玩家> [昵称]")));
            return;
        }

        String friendName = args[1];
        Optional<UUID> friendUuidOpt = onlineManager.getUuid(friendName);

        if (friendUuidOpt.isEmpty()) {
            FriendDocument doc = db.getOrCreateFriendData(player.getUniqueId());
            FriendDocument.FriendEntry entry = doc.getFriends().stream()
                    .filter(f -> f.getFriendName().equalsIgnoreCase(friendName))
                    .findFirst()
                    .orElse(null);

            if (entry == null) {
                player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("nickname-not-friend", "player", friendName)));
                return;
            }
            friendUuidOpt = Optional.of(entry.getFriendUuid());
        }

        UUID friendUuid = friendUuidOpt.get();

        String nickname = null;
        if (args.length >= 3) {
            nickname = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        }

        FriendsService.FriendResult result = service.setNickname(player.getUniqueId(), friendUuid, nickname);

        switch (result) {
            case SUCCESS -> {
                if (nickname != null) {
                    player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("nickname-set", "player", friendName, "nickname", nickname)));
                } else {
                    player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("nickname-remove", "player", friendName)));
                }
            }
            case NOT_FRIENDS -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("nickname-not-friend", "player", friendName)));
            case NICKNAME_TOO_LONG -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("nickname-too-long", "max", "16")));
            case ERROR -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
            default -> player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("error")));
        }
    }

    private void handleNotifications(Player player) {
        if (!player.hasPermission(config.getPermission("command-friend-notifications"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        boolean enabled = service.toggleNotifications(player.getUniqueId());
        if (enabled) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("notifications-enabled")));
        } else {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("notifications-disabled")));
        }
    }

    private void handleToggle(Player player) {
        if (!player.hasPermission(config.getPermission("command-friend-toggle"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        boolean enabled = service.toggleReceiveRequests(player.getUniqueId());
        if (enabled) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("toggle-enabled")));
        } else {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("toggle-disabled")));
        }
    }

    @Override
    public List<String> suggest(Invocation invocation) {
        String[] args = invocation.arguments();

        if (args.length == 0) {
            return List.of("help", "add", "accept", "deny", "remove", "removeall", "list", "requests", "best", "nickname", "notifications", "toggle");
        }

        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            return List.of("help", "add", "accept", "deny", "remove", "removeall", "list", "requests", "best", "nickname", "notifications", "toggle")
                    .stream()
                    .filter(s -> s.startsWith(prefix))
                    .collect(Collectors.toList());
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "add", "accept", "deny", "remove", "best", "nickname" -> {
                String prefix = args.length >= 2 ? args[1].toLowerCase() : "";
                return server.getAllPlayers().stream()
                        .map(Player::getUsername)
                        .filter(name -> name.toLowerCase().startsWith(prefix))
                        .collect(Collectors.toList());
            }
            case "list" -> {
                return List.of("best");
            }
            case "removeall" -> {
                return List.of("confirm");
            }
            default -> {
                return List.of();
            }
        }
    }
}
