package com.friends.command;

import com.friends.config.FriendsConfig;
import com.friends.database.model.FriendDocument;
import com.friends.service.FriendsService;
import com.friends.util.MessageUtil;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;

import java.util.List;
import java.util.stream.Collectors;

public class PrivacyCommand implements SimpleCommand {

    private final FriendsService service;
    private final FriendsConfig config;

    public PrivacyCommand(FriendsService service, FriendsConfig config) {
        this.service = service;
        this.config = config;
    }

    @Override
    public void execute(Invocation invocation) {
        CommandSource source = invocation.source();
        String[] args = invocation.arguments();

        if (!(source instanceof Player player)) {
            source.sendMessage(MessageUtil.colorize(config.getMessage("player-only")));
            return;
        }

        if (!player.hasPermission(config.getPermission("command-privacy"))) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("no-permission")));
            return;
        }

        if (args.length == 0) {
            showPrivacyInfo(player);
            return;
        }

        String levelStr = args[0].toUpperCase();
        FriendDocument.PrivacyLevel level;

        try {
            level = FriendDocument.PrivacyLevel.valueOf(levelStr);
        } catch (IllegalArgumentException e) {
            player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("privacy-invalid")));
            return;
        }

        FriendDocument.PrivacyLevel newLevel = service.setPrivacyLevel(player.getUniqueId(), level);

        String levelDisplay = switch (newLevel) {
            case NONE -> "无 (None)";
            case LOW -> "低 (Low)";
            case HIGH -> "高 (High)";
            case MAX -> "最高 (Max)";
        };

        player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("privacy-set", "level", levelDisplay)));
    }

    private void showPrivacyInfo(Player player) {
        player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("privacy-header")));

        FriendDocument.PrivacyLevel current = service.getPrivacyLevel(player.getUniqueId());
        String levelDisplay = switch (current) {
            case NONE -> "无 (None)";
            case LOW -> "低 (Low)";
            case HIGH -> "高 (High)";
            case MAX -> "最高 (Max)";
        };

        player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("privacy-current", "level", levelDisplay)));
        player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("privacy-none")));
        player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("privacy-low")));
        player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("privacy-high")));
        player.sendMessage(MessageUtil.format(config.getMessage("prefix") + config.getMessage("privacy-max")));
    }

    @Override
    public List<String> suggest(Invocation invocation) {
        String[] args = invocation.arguments();
        if (args.length <= 1) {
            String prefix = args.length == 1 ? args[0].toLowerCase() : "";
            return List.of("none", "low", "high", "max").stream()
                    .filter(s -> s.startsWith(prefix))
                    .collect(Collectors.toList());
        }
        return List.of();
    }
}
