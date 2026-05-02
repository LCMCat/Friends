package com.friends.listener;

import com.friends.config.FriendsConfig;
import com.friends.database.MongoDBManager;
import com.friends.manager.OnlinePlayerManager;
import com.friends.service.FriendsService;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.proxy.Player;

public class PlayerListener {

    private final FriendsService service;
    private final OnlinePlayerManager onlineManager;
    private final MongoDBManager db;

    public PlayerListener(FriendsService service, FriendsConfig config,
                          OnlinePlayerManager onlineManager, MongoDBManager db) {
        this.service = service;
        this.onlineManager = onlineManager;
        this.db = db;
    }

    @Subscribe
    public void onPlayerConnect(ServerPostConnectEvent event) {
        Player player = event.getPlayer();
        String serverName = player.getCurrentServer()
                .map(s -> s.getServerInfo().getName())
                .orElse("未知");

        if (event.getPreviousServer() == null) {
            onlineManager.playerJoined(player);
            service.updatePlayerName(player.getUniqueId(), player.getUsername());
            service.notifyFriendJoin(player.getUniqueId(), player.getUsername());
        } else {
            String previousServer = event.getPreviousServer().getServerInfo().getName();
            onlineManager.serverSwitched(player.getUniqueId(), serverName);
            if (!previousServer.equals(serverName)) {
                service.notifyFriendServerSwitch(player.getUniqueId(), player.getUsername(), serverName);
            }
        }
    }

    @Subscribe
    public void onPlayerDisconnect(DisconnectEvent event) {
        Player player = event.getPlayer();
        service.notifyFriendLeave(player.getUniqueId(), player.getUsername());
        onlineManager.playerLeft(player.getUniqueId());
        db.invalidateCache(player.getUniqueId());
    }
}
