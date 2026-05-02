package com.friends;

import com.friends.api.FriendsAPI;
import com.friends.api.FriendsAPIImpl;
import com.friends.command.FriendCommand;
import com.friends.command.PrivacyCommand;
import com.friends.config.FriendsConfig;
import com.friends.database.MongoDBManager;
import com.friends.listener.PlayerListener;
import com.friends.manager.OnlinePlayerManager;
import com.friends.manager.RequestExpiryManager;
import com.friends.service.FriendsService;
import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import org.slf4j.Logger;

import java.nio.file.Path;

@Plugin(id = "friends", name = "Friends", version = "1.0.0",
        description = "Hypixel-style Friends System for Velocity", authors = {"Cation"})
public class FriendsPlugin {

    private final ProxyServer server;
    private final Logger logger;
    private final Path dataDirectory;

    private FriendsConfig config;
    private MongoDBManager dbManager;
    private OnlinePlayerManager onlineManager;
    private FriendsService friendsService;
    private FriendsAPI api;
    private RequestExpiryManager expiryManager;

    @Inject
    public FriendsPlugin(ProxyServer server, Logger logger, @DataDirectory Path dataDirectory) {
        this.server = server;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        config = new FriendsConfig(dataDirectory, logger);
        config.load();

        dbManager = new MongoDBManager(config, logger);
        dbManager.connect();

        onlineManager = new OnlinePlayerManager(server);

        friendsService = new FriendsService(dbManager, config, onlineManager, server, logger);

        api = new FriendsAPIImpl(friendsService, onlineManager);

        expiryManager = new RequestExpiryManager(friendsService, logger);
        expiryManager.start();

        server.getCommandManager().register("friend", new FriendCommand(friendsService, config, onlineManager, server, dbManager));
        server.getCommandManager().register("f", new FriendCommand(friendsService, config, onlineManager, server, dbManager));
        server.getCommandManager().register("privacy", new PrivacyCommand(friendsService, config));

        server.getEventManager().register(this, new PlayerListener(friendsService, config, onlineManager, dbManager));

        logger.info("好友系统已启动！");
        logger.info("API 已就绪 - 通过 FriendsPlugin.getAPI() 获取");
    }

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        if (expiryManager != null) {
            expiryManager.stop();
        }
        if (dbManager != null) {
            dbManager.disconnect();
        }
        logger.info("好友系统已关闭。");
    }

    public FriendsAPI getAPI() {
        return api;
    }

    public static FriendsAPI getAPI(ProxyServer server) {
        return server.getPluginManager().getPlugin("friends")
                .flatMap(container -> container.getInstance().map(instance -> ((FriendsPlugin) instance).getAPI()))
                .orElse(null);
    }

    public FriendsConfig getConfig() {
        return config;
    }

    public FriendsService getFriendsService() {
        return friendsService;
    }

    public MongoDBManager getDbManager() {
        return dbManager;
    }

    public OnlinePlayerManager getOnlineManager() {
        return onlineManager;
    }
}
