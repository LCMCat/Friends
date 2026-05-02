package com.friends.manager;

import com.friends.service.FriendsService;
import org.slf4j.Logger;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class RequestExpiryManager {

    private final FriendsService service;
    private final Logger logger;
    private ScheduledExecutorService scheduler;

    public RequestExpiryManager(FriendsService service, Logger logger) {
        this.service = service;
        this.logger = logger;
    }

    public void start() {
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Friends-RequestExpiry");
            t.setDaemon(true);
            return t;
        });

        scheduler.scheduleAtFixedRate(() -> {
            try {
                service.expireRequests();
            } catch (Exception e) {
                logger.error("处理过期好友请求时发生错误", e);
            }
        }, 1, 1, TimeUnit.MINUTES);

        logger.info("好友请求过期检查器已启动。");
    }

    public void stop() {
        if (scheduler != null && !scheduler.isShutdown()) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
