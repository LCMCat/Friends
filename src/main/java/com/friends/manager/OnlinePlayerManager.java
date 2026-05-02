package com.friends.manager;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class OnlinePlayerManager {

    private final ProxyServer server;
    private final Map<UUID, OnlineInfo> onlinePlayers = new ConcurrentHashMap<>();

    public OnlinePlayerManager(ProxyServer server) {
        this.server = server;
    }

    public static class OnlineInfo {
        private final UUID uuid;
        private final String username;
        private volatile String currentServer;

        public OnlineInfo(UUID uuid, String username, String currentServer) {
            this.uuid = uuid;
            this.username = username;
            this.currentServer = currentServer;
        }

        public UUID getUuid() { return uuid; }
        public String getUsername() { return username; }
        public String getCurrentServer() { return currentServer; }
        public void setCurrentServer(String currentServer) { this.currentServer = currentServer; }
    }

    public void playerJoined(Player player) {
        String serverName = player.getCurrentServer()
                .map(s -> s.getServerInfo().getName())
                .orElse("未知");
        onlinePlayers.put(player.getUniqueId(), new OnlineInfo(
                player.getUniqueId(), player.getUsername(), serverName
        ));
    }

    public void playerLeft(UUID uuid) {
        onlinePlayers.remove(uuid);
    }

    public void serverSwitched(UUID uuid, String serverName) {
        OnlineInfo info = onlinePlayers.get(uuid);
        if (info != null) {
            info.setCurrentServer(serverName);
        }
    }

    public boolean isOnline(UUID uuid) {
        return onlinePlayers.containsKey(uuid);
    }

    public OnlineInfo getOnlineInfo(UUID uuid) {
        return onlinePlayers.get(uuid);
    }

    public String getUsername(UUID uuid) {
        OnlineInfo info = onlinePlayers.get(uuid);
        if (info != null) {
            return info.getUsername();
        }
        Optional<Player> player = server.getPlayer(uuid);
        return player.map(Player::getUsername).orElse(null);
    }

    public Optional<UUID> getUuid(String username) {
        for (OnlineInfo info : onlinePlayers.values()) {
            if (info.getUsername().equalsIgnoreCase(username)) {
                return Optional.of(info.getUuid());
            }
        }
        Optional<Player> player = server.getPlayer(username);
        return player.map(Player::getUniqueId);
    }

    public String getServerName(UUID uuid) {
        OnlineInfo info = onlinePlayers.get(uuid);
        if (info != null) {
            return info.getCurrentServer();
        }
        return null;
    }

    public int getOnlineCount() {
        return onlinePlayers.size();
    }

    public Collection<OnlineInfo> getAllOnline() {
        return Collections.unmodifiableCollection(onlinePlayers.values());
    }
}
