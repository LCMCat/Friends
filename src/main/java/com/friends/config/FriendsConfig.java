package com.friends.config;

import com.google.inject.Inject;
import com.velocitypowered.api.plugin.PluginContainer;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class FriendsConfig {

    private final Path configPath;
    private final Logger logger;
    private final Map<String, String> messages = new HashMap<>();
    private String mongoUri;
    private String mongoDatabase;
    private int requestExpiryMinutes;
    private int maxFriends;
    private int maxBestFriends;
    private int friendsPerPage;
    private int requestsPerPage;
    private final Map<String, String> permissions = new HashMap<>();

    @Inject
    public FriendsConfig(@DataDirectory Path dataDirectory, Logger logger) {
        this.configPath = dataDirectory.resolve("config.conf");
        this.logger = logger;
    }

    public void load() {
        try {
            if (!Files.exists(configPath)) {
                Files.createDirectories(configPath.getParent());
                try (InputStream is = getClass().getResourceAsStream("/config.conf")) {
                    if (is != null) {
                        Files.copy(is, configPath);
                    }
                }
            }

            String content = Files.readString(configPath);
            parseConfig(content);
            logger.info("好友系统配置已加载！");
        } catch (IOException e) {
            logger.error("加载配置文件失败！", e);
            loadDefaults();
        }
    }

    private void parseConfig(String content) {
        loadDefaults();

        String[] lines = content.split("\n");
        String section = "";
        String subSection = "";

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;

            if (trimmed.equals("mongodb {")) {
                section = "mongodb";
                continue;
            } else if (trimmed.equals("permissions {")) {
                section = "permissions";
                continue;
            } else if (trimmed.equals("messages {")) {
                section = "messages";
                continue;
            } else if (trimmed.equals("}")) {
                section = "";
                subSection = "";
                continue;
            }

            if (trimmed.contains("=")) {
                String[] parts = trimmed.split("=", 2);
                String key = parts[0].trim();
                String value = parts[1].trim();

                if (value.startsWith("\"") && value.endsWith("\"")) {
                    value = value.substring(1, value.length() - 1);
                }

                switch (section) {
                    case "mongodb" -> {
                        switch (key) {
                            case "uri" -> mongoUri = value;
                            case "database" -> mongoDatabase = value;
                        }
                    }
                    case "permissions" -> permissions.put(key, value);
                    case "messages" -> messages.put(key, value);
                    default -> {
                        switch (key) {
                            case "request-expiry-minutes" -> requestExpiryMinutes = parseInt(value, 5);
                            case "max-friends" -> maxFriends = parseInt(value, 200);
                            case "max-best-friends" -> maxBestFriends = parseInt(value, 10);
                            case "friends-per-page" -> friendsPerPage = parseInt(value, 8);
                            case "requests-per-page" -> requestsPerPage = parseInt(value, 8);
                        }
                    }
                }
            }
        }
    }

    private int parseInt(String value, int defaultVal) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    private void loadDefaults() {
        mongoUri = "mongodb://localhost:27017";
        mongoDatabase = "velocity_friends";
        requestExpiryMinutes = 5;
        maxFriends = 200;
        maxBestFriends = 10;
        friendsPerPage = 8;
        requestsPerPage = 8;

        permissions.clear();
        permissions.put("command-friend", "friends.command");
        permissions.put("command-friend-add", "friends.command.add");
        permissions.put("command-friend-accept", "friends.command.accept");
        permissions.put("command-friend-deny", "friends.command.deny");
        permissions.put("command-friend-remove", "friends.command.remove");
        permissions.put("command-friend-removeall", "friends.command.removeall");
        permissions.put("command-friend-list", "friends.command.list");
        permissions.put("command-friend-requests", "friends.command.requests");
        permissions.put("command-friend-best", "friends.command.best");
        permissions.put("command-friend-nickname", "friends.command.nickname");
        permissions.put("command-friend-notifications", "friends.command.notifications");
        permissions.put("command-friend-toggle", "friends.command.toggle");
        permissions.put("command-privacy", "friends.command.privacy");
        permissions.put("bypass-privacy", "friends.bypass.privacy");
        permissions.put("bypass-limit", "friends.bypass.limit");

        messages.clear();
        messages.put("prefix", "&a好友 &7» &r");
        messages.put("help-header", "&a&m----------------&a 好友帮助 &a&m----------------");
        messages.put("help-add", "&a/f add <玩家> &7- 发送好友请求");
        messages.put("help-accept", "&a/f accept <玩家> &7- 接受好友请求");
        messages.put("help-deny", "&a/f deny <玩家> &7- 拒绝好友请求");
        messages.put("help-remove", "&a/f remove <玩家> &7- 移除好友");
        messages.put("help-removeall", "&a/f removeall &7- 移除所有好友");
        messages.put("help-list", "&a/f list [页数/best] &7- 查看好友列表");
        messages.put("help-requests", "&a/f requests [页数] &7- 查看好友请求");
        messages.put("help-best", "&a/f best <玩家> &7- 切换特别关心");
        messages.put("help-nickname", "&a/f nickname <玩家> <昵称> &7- 设置好友昵称");
        messages.put("help-notifications", "&a/f notifications &7- 切换好友通知");
        messages.put("help-toggle", "&a/f toggle &7- 切换好友请求接收");
        messages.put("help-footer", "&a&m----------------------------------------");
        messages.put("request-sent", "&a你已向 &e{player} &a发送了好友请求！");
        messages.put("request-received", "&e{player} &a向你发送了好友请求！");
        messages.put("request-received-actions", "&a[接受] &7| &c[拒绝] &7| &8[忽略]");
        messages.put("request-accept-hover", "&a点击接受好友请求");
        messages.put("request-deny-hover", "&c点击拒绝好友请求");
        messages.put("request-ignore-hover", "&8点击忽略此请求");
        messages.put("request-accept-command", "/friend accept {player}");
        messages.put("request-deny-command", "/friend deny {player}");
        messages.put("request-already-sent", "&c你已经向 &e{player} &c发送过好友请求了！");
        messages.put("request-already-friends", "&c你和 &e{player} &c已经是好友了！");
        messages.put("request-self", "&c你不能添加自己为好友！");
        messages.put("request-player-not-found", "&c找不到玩家 &e{player}&c！");
        messages.put("request-privacy-blocked", "&c{player} 的隐私设置不允许接收好友请求！");
        messages.put("request-target-offline", "&c玩家 &e{player} &c当前不在线！");
        messages.put("request-limit-reached", "&c你的好友列表已满！");
        messages.put("request-target-limit-reached", "&c对方的好友列表已满！");
        messages.put("request-expired-sender", "&e{player} &c的好友请求已过期。");
        messages.put("request-expired-receiver", "&c来自 &e{player} &c的好友请求已过期。");
        messages.put("accept-success", "&a你现在是 &e{player} &a的好友了！");
        messages.put("accept-not-found", "&c没有来自 &e{player} &c的好友请求！");
        messages.put("accept-notify", "&e{player} &a接受了你的好友请求！");
        messages.put("deny-success", "&c你已拒绝 &e{player} &c的好友请求。");
        messages.put("deny-not-found", "&c没有来自 &e{player} &c的好友请求！");
        messages.put("remove-success", "&a你已将 &e{player} &a从好友列表中移除。");
        messages.put("remove-notify", "&e{player} &c已将你从好友列表中移除。");
        messages.put("remove-not-friend", "&c你和 &e{player} &c不是好友！");
        messages.put("removeall-confirm", "&c&l警告！ &c此操作将移除你所有好友（特别关心除外），且不可逆！");
        messages.put("removeall-confirm-actions", "&c[确认移除所有好友]");
        messages.put("removeall-confirm-command", "/friend removeall confirm");
        messages.put("removeall-success", "&a你已移除所有好友！");
        messages.put("removeall-no-friends", "&c你没有好友可以移除！");
        messages.put("list-header", "&a好友列表 &7(第 {page}/{total-pages} 页) &7- {online}/{total} 在线");
        messages.put("list-best-header", "&a特别关心列表 &7- {online}/{total} 在线");
        messages.put("list-friend-online", "&a● &f{player} &7- &a{server}");
        messages.put("list-friend-offline", "&c● &7{player} &7- &o离线");
        messages.put("list-best-online", "&6★ &f{player} &7- &a{server}");
        messages.put("list-best-offline", "&6★ &7{player} &7- &o离线");
        messages.put("list-nickname-display", "&7({nickname})");
        messages.put("list-empty", "&7你没有好友。快去添加一些吧！");
        messages.put("list-best-empty", "&7你没有特别关心的好友。");
        messages.put("list-footer", "&a上一页 &7| &a下一页");
        messages.put("list-page-hover", "&a点击翻页");
        messages.put("list-prev-command", "/friend list {page}");
        messages.put("list-next-command", "/friend list {page}");
        messages.put("requests-header", "&a好友请求 &7(第 {page}/{total-pages} 页)");
        messages.put("requests-incoming", "&a▶ &f{player} &7- &a[接受] &c[拒绝]");
        messages.put("requests-outgoing", "&7◀ &f{player} &7- 等待回复");
        messages.put("requests-empty", "&7没有待处理的好友请求。");
        messages.put("requests-accept-hover", "&a点击接受");
        messages.put("requests-deny-hover", "&c点击拒绝");
        messages.put("best-add", "&6你已将 &e{player} &6设为特别关心！");
        messages.put("best-remove", "&7你已取消 &e{player} &7的特别关心。");
        messages.put("best-not-friend", "&c你和 &e{player} &c不是好友！");
        messages.put("best-limit-reached", "&c你的特别关心名额已满！");
        messages.put("nickname-set", "&a你已将 &e{player} &a的昵称设为 &e{nickname}&a。");
        messages.put("nickname-remove", "&a你已移除 &e{player} &a的昵称。");
        messages.put("nickname-not-friend", "&c你和 &e{player} &c不是好友！");
        messages.put("nickname-too-long", "&c昵称最多 {max} 个字符！");
        messages.put("notifications-enabled", "&a好友通知已开启。");
        messages.put("notifications-disabled", "&c好友通知已关闭。");
        messages.put("toggle-enabled", "&a你现在可以接收好友请求了。");
        messages.put("toggle-disabled", "&c你现在不再接收好友请求了。");
        messages.put("friend-join", "&a你的好友 &e{player} &a上线了！");
        messages.put("friend-leave", "&c你的好友 &e{player} &c下线了。");
        messages.put("friend-switch", "&7你的好友 &e{player} &7切换到了 &a{server}&7。");
        messages.put("privacy-header", "&a隐私设置");
        messages.put("privacy-current", "&7当前等级: &e{level}");
        messages.put("privacy-none", "&c无 &7- 无人可发送好友请求");
        messages.put("privacy-low", "&e低 &7- 仅好友的好友可发送请求");
        messages.put("privacy-high", "&a高 &7- 所有人可发送好友请求");
        messages.put("privacy-max", "&6最高 &7- 所有人可发送请求并自动接受");
        messages.put("privacy-set", "&a隐私等级已设为: &e{level}");
        messages.put("privacy-invalid", "&c无效的隐私等级！可选: none, low, high, max");
        messages.put("no-permission", "&c你没有权限执行此命令！");
        messages.put("player-only", "&c此命令只能由玩家执行！");
        messages.put("usage", "&c用法: {usage}");
        messages.put("error", "&c发生错误，请稍后再试。");
    }

    public String getMessage(String key) {
        return messages.getOrDefault(key, "&c消息键缺失: " + key);
    }

    public String getMessage(String key, String... replacements) {
        String msg = getMessage(key);
        for (int i = 0; i < replacements.length - 1; i += 2) {
            msg = msg.replace("{" + replacements[i] + "}", replacements[i + 1]);
        }
        return msg;
    }

    public String getPermission(String key) {
        return permissions.getOrDefault(key, "friends.command");
    }

    public String getMongoUri() { return mongoUri; }
    public String getMongoDatabase() { return mongoDatabase; }
    public int getRequestExpiryMinutes() { return requestExpiryMinutes; }
    public int getMaxFriends() { return maxFriends; }
    public int getMaxBestFriends() { return maxBestFriends; }
    public int getFriendsPerPage() { return friendsPerPage; }
    public int getRequestsPerPage() { return requestsPerPage; }
}
