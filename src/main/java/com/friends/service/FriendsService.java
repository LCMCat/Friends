package com.friends.service;

import com.friends.config.FriendsConfig;
import com.friends.database.MongoDBManager;
import com.friends.database.model.FriendDocument;
import com.friends.database.model.RequestDocument;
import com.friends.manager.OnlinePlayerManager;
import com.friends.util.MessageUtil;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import org.slf4j.Logger;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

public class FriendsService {

    private final MongoDBManager db;
    private final FriendsConfig config;
    private final OnlinePlayerManager onlineManager;
    private final ProxyServer server;
    private final Logger logger;

    private final Map<UUID, ReentrantLock> playerLocks = new ConcurrentHashMap<>();

    public FriendsService(MongoDBManager db, FriendsConfig config,
                          OnlinePlayerManager onlineManager, ProxyServer server, Logger logger) {
        this.db = db;
        this.config = config;
        this.onlineManager = onlineManager;
        this.server = server;
        this.logger = logger;
    }

    private ReentrantLock getLock(UUID uuid) {
        return playerLocks.computeIfAbsent(uuid, k -> new ReentrantLock());
    }

    public enum FriendResult {
        SUCCESS,
        ALREADY_FRIENDS,
        ALREADY_SENT,
        SELF,
        PLAYER_NOT_FOUND,
        PRIVACY_BLOCKED,
        TARGET_OFFLINE,
        LIMIT_REACHED,
        TARGET_LIMIT_REACHED,
        REQUEST_NOT_FOUND,
        NOT_FRIENDS,
        BEST_LIMIT_REACHED,
        NICKNAME_TOO_LONG,
        NO_FRIENDS,
        ERROR
    }

    public FriendResult sendFriendRequest(UUID fromUuid, String fromName, UUID toUuid, String toName) {
        if (fromUuid.equals(toUuid)) {
            return FriendResult.SELF;
        }

        ReentrantLock lock1 = fromUuid.compareTo(toUuid) < 0 ? getLock(fromUuid) : getLock(toUuid);
        ReentrantLock lock2 = fromUuid.compareTo(toUuid) < 0 ? getLock(toUuid) : getLock(fromUuid);

        lock1.lock();
        try {
            lock2.lock();
            try {
                FriendDocument fromDoc = db.getOrCreateFriendData(fromUuid);
                FriendDocument toDoc = db.getOrCreateFriendData(toUuid);

                if (fromDoc.isFriend(toUuid)) {
                    return FriendResult.ALREADY_FRIENDS;
                }

                if (db.hasPendingRequestBetween(fromUuid, toUuid)) {
                    return FriendResult.ALREADY_SENT;
                }

                boolean bypassPrivacy = server.getPlayer(fromUuid)
                        .map(p -> p.hasPermission(config.getPermission("bypass-privacy")))
                        .orElse(false);

                if (!bypassPrivacy) {
                    FriendDocument.PrivacyLevel targetPrivacy = toDoc.getSettings().getPrivacyLevel();
                    if (!toDoc.getSettings().isReceiveRequests()) {
                        return FriendResult.PRIVACY_BLOCKED;
                    }

                    switch (targetPrivacy) {
                        case NONE:
                            return FriendResult.PRIVACY_BLOCKED;
                        case LOW:
                            if (!hasMutualFriend(fromUuid, toUuid) && !isBestFriendOf(toUuid, fromUuid)) {
                                return FriendResult.PRIVACY_BLOCKED;
                            }
                            break;
                        case HIGH:
                            break;
                        case MAX:
                            break;
                    }
                }

                boolean bypassLimit = server.getPlayer(fromUuid)
                        .map(p -> p.hasPermission(config.getPermission("bypass-limit")))
                        .orElse(false);

                if (!bypassLimit && fromDoc.getFriendCount() >= config.getMaxFriends()) {
                    return FriendResult.LIMIT_REACHED;
                }
                if (!bypassLimit && toDoc.getFriendCount() >= config.getMaxFriends()) {
                    return FriendResult.TARGET_LIMIT_REACHED;
                }

                if (toDoc.getSettings().getPrivacyLevel() == FriendDocument.PrivacyLevel.MAX) {
                    db.addFriend(fromUuid, fromName, toUuid, toName);
                    return FriendResult.SUCCESS;
                }

                db.createRequest(fromUuid, fromName, toUuid, toName);
                return FriendResult.SUCCESS;
            } finally {
                lock2.unlock();
            }
        } catch (Exception e) {
            logger.error("发送好友请求时发生错误", e);
            return FriendResult.ERROR;
        } finally {
            lock1.unlock();
        }
    }

    public FriendResult acceptFriendRequest(UUID acceptorUuid, String acceptorName, UUID requesterUuid) {
        ReentrantLock lock1 = acceptorUuid.compareTo(requesterUuid) < 0 ? getLock(acceptorUuid) : getLock(requesterUuid);
        ReentrantLock lock2 = acceptorUuid.compareTo(requesterUuid) < 0 ? getLock(requesterUuid) : getLock(acceptorUuid);

        lock1.lock();
        try {
            lock2.lock();
            try {
                RequestDocument request = db.findPendingRequestTo(acceptorUuid, requesterUuid);
                if (request == null || request.isExpired()) {
                    return FriendResult.REQUEST_NOT_FOUND;
                }

                db.updateRequestStatus(request.getId(), RequestDocument.RequestStatus.ACCEPTED);

                String requesterName = request.getFromName();
                db.addFriend(acceptorUuid, acceptorName, requesterUuid, requesterName);

                return FriendResult.SUCCESS;
            } finally {
                lock2.unlock();
            }
        } catch (Exception e) {
            logger.error("接受好友请求时发生错误", e);
            return FriendResult.ERROR;
        } finally {
            lock1.unlock();
        }
    }

    public FriendResult denyFriendRequest(UUID denierUuid, UUID requesterUuid) {
        try {
            RequestDocument request = db.findPendingRequestTo(denierUuid, requesterUuid);
            if (request == null) {
                return FriendResult.REQUEST_NOT_FOUND;
            }

            db.updateRequestStatus(request.getId(), RequestDocument.RequestStatus.DENIED);
            return FriendResult.SUCCESS;
        } catch (Exception e) {
            logger.error("拒绝好友请求时发生错误", e);
            return FriendResult.ERROR;
        }
    }

    public AcceptResult acceptFriendRequestByName(UUID acceptorUuid, String acceptorName, String requesterName) {
        RequestDocument request = db.findIncomingRequestByName(acceptorUuid, requesterName);
        if (request == null || request.isExpired()) {
            return new AcceptResult(FriendResult.REQUEST_NOT_FOUND, null);
        }

        UUID requesterUuid = request.getFromUuid();

        ReentrantLock lock1 = acceptorUuid.compareTo(requesterUuid) < 0 ? getLock(acceptorUuid) : getLock(requesterUuid);
        ReentrantLock lock2 = acceptorUuid.compareTo(requesterUuid) < 0 ? getLock(requesterUuid) : getLock(acceptorUuid);

        lock1.lock();
        try {
            lock2.lock();
            try {
                RequestDocument freshRequest = db.findIncomingRequestByName(acceptorUuid, requesterName);
                if (freshRequest == null || freshRequest.isExpired()) {
                    return new AcceptResult(FriendResult.REQUEST_NOT_FOUND, null);
                }

                db.updateRequestStatus(freshRequest.getId(), RequestDocument.RequestStatus.ACCEPTED);
                db.addFriend(acceptorUuid, acceptorName, requesterUuid, requesterName);

                return new AcceptResult(FriendResult.SUCCESS, requesterUuid);
            } finally {
                lock2.unlock();
            }
        } catch (Exception e) {
            logger.error("接受好友请求时发生错误", e);
            return new AcceptResult(FriendResult.ERROR, null);
        } finally {
            lock1.unlock();
        }
    }

    public FriendResult denyFriendRequestByName(UUID denierUuid, String requesterName) {
        try {
            RequestDocument request = db.findIncomingRequestByName(denierUuid, requesterName);
            if (request == null) {
                return FriendResult.REQUEST_NOT_FOUND;
            }

            db.updateRequestStatus(request.getId(), RequestDocument.RequestStatus.DENIED);
            return FriendResult.SUCCESS;
        } catch (Exception e) {
            logger.error("拒绝好友请求时发生错误", e);
            return FriendResult.ERROR;
        }
    }

    public record AcceptResult(FriendResult result, UUID requesterUuid) {}

    public FriendResult removeFriend(UUID removerUuid, UUID friendUuid) {
        ReentrantLock lock1 = removerUuid.compareTo(friendUuid) < 0 ? getLock(removerUuid) : getLock(friendUuid);
        ReentrantLock lock2 = removerUuid.compareTo(friendUuid) < 0 ? getLock(friendUuid) : getLock(removerUuid);

        lock1.lock();
        try {
            lock2.lock();
            try {
                FriendDocument doc = db.getOrCreateFriendData(removerUuid);
                if (!doc.isFriend(friendUuid)) {
                    return FriendResult.NOT_FRIENDS;
                }

                db.removeFriend(removerUuid, friendUuid);
                return FriendResult.SUCCESS;
            } finally {
                lock2.unlock();
            }
        } catch (Exception e) {
            logger.error("移除好友时发生错误", e);
            return FriendResult.ERROR;
        } finally {
            lock1.unlock();
        }
    }

    public FriendResult removeAllNonBestFriends(UUID uuid) {
        try {
            FriendDocument doc = db.getOrCreateFriendData(uuid);
            if (doc.getFriendCount() == 0) {
                return FriendResult.NO_FRIENDS;
            }

            db.removeAllNonBestFriends(uuid);
            return FriendResult.SUCCESS;
        } catch (Exception e) {
            logger.error("移除所有好友时发生错误", e);
            return FriendResult.ERROR;
        }
    }

    public FriendResult toggleBestFriend(UUID ownerUuid, UUID friendUuid) {
        ReentrantLock lock1 = ownerUuid.compareTo(friendUuid) < 0 ? getLock(ownerUuid) : getLock(friendUuid);
        ReentrantLock lock2 = ownerUuid.compareTo(friendUuid) < 0 ? getLock(friendUuid) : getLock(ownerUuid);

        lock1.lock();
        try {
            lock2.lock();
            try {
                FriendDocument doc = db.getOrCreateFriendData(ownerUuid);
                FriendDocument.FriendEntry entry = doc.findFriend(friendUuid);
                if (entry == null) {
                    return FriendResult.NOT_FRIENDS;
                }

                if (!entry.isBestFriend()) {
                    boolean bypassLimit = server.getPlayer(ownerUuid)
                            .map(p -> p.hasPermission(config.getPermission("bypass-limit")))
                            .orElse(false);

                    if (!bypassLimit && doc.getBestFriendCount() >= config.getMaxBestFriends()) {
                        return FriendResult.BEST_LIMIT_REACHED;
                    }
                    entry.setBestFriend(true);
                } else {
                    entry.setBestFriend(false);
                }

                db.saveFriendData(doc);
                return FriendResult.SUCCESS;
            } finally {
                lock2.unlock();
            }
        } catch (Exception e) {
            logger.error("切换特别关心时发生错误", e);
            return FriendResult.ERROR;
        } finally {
            lock1.unlock();
        }
    }

    public FriendResult setNickname(UUID ownerUuid, UUID friendUuid, String nickname) {
        try {
            FriendDocument doc = db.getOrCreateFriendData(ownerUuid);
            FriendDocument.FriendEntry entry = doc.findFriend(friendUuid);
            if (entry == null) {
                return FriendResult.NOT_FRIENDS;
            }

            if (nickname != null && nickname.length() > 16) {
                return FriendResult.NICKNAME_TOO_LONG;
            }

            entry.setNickname(nickname);
            db.saveFriendData(doc);
            return FriendResult.SUCCESS;
        } catch (Exception e) {
            logger.error("设置昵称时发生错误", e);
            return FriendResult.ERROR;
        }
    }

    public boolean toggleNotifications(UUID uuid) {
        FriendDocument doc = db.getOrCreateFriendData(uuid);
        doc.getSettings().setNotifications(!doc.getSettings().isNotifications());
        db.saveFriendData(doc);
        return doc.getSettings().isNotifications();
    }

    public boolean toggleReceiveRequests(UUID uuid) {
        FriendDocument doc = db.getOrCreateFriendData(uuid);
        doc.getSettings().setReceiveRequests(!doc.getSettings().isReceiveRequests());
        db.saveFriendData(doc);
        return doc.getSettings().isReceiveRequests();
    }

    public FriendDocument.PrivacyLevel setPrivacyLevel(UUID uuid, FriendDocument.PrivacyLevel level) {
        FriendDocument doc = db.getOrCreateFriendData(uuid);
        doc.getSettings().setPrivacyLevel(level);
        db.saveFriendData(doc);
        return level;
    }

    public FriendDocument.PrivacyLevel getPrivacyLevel(UUID uuid) {
        return db.getPrivacyLevel(uuid);
    }

    public List<FriendDocument.FriendEntry> getFriendList(UUID uuid) {
        FriendDocument doc = db.getOrCreateFriendData(uuid);
        List<FriendDocument.FriendEntry> friends = new ArrayList<>(doc.getFriends());

        friends.sort((a, b) -> {
            if (a.isBestFriend() != b.isBestFriend()) {
                return a.isBestFriend() ? -1 : 1;
            }
            boolean aOnline = onlineManager.isOnline(a.getFriendUuid());
            boolean bOnline = onlineManager.isOnline(b.getFriendUuid());
            if (aOnline != bOnline) {
                return aOnline ? -1 : 1;
            }
            return a.getFriendName().compareToIgnoreCase(b.getFriendName());
        });

        return friends;
    }

    public List<FriendDocument.FriendEntry> getBestFriendList(UUID uuid) {
        FriendDocument doc = db.getOrCreateFriendData(uuid);
        List<FriendDocument.FriendEntry> bestFriends = new ArrayList<>();

        for (FriendDocument.FriendEntry entry : doc.getFriends()) {
            if (entry.isBestFriend()) {
                bestFriends.add(entry);
            }
        }

        bestFriends.sort((a, b) -> {
            boolean aOnline = onlineManager.isOnline(a.getFriendUuid());
            boolean bOnline = onlineManager.isOnline(b.getFriendUuid());
            if (aOnline != bOnline) {
                return aOnline ? -1 : 1;
            }
            return a.getFriendName().compareToIgnoreCase(b.getFriendName());
        });

        return bestFriends;
    }

    public List<RequestDocument> getIncomingRequests(UUID uuid) {
        return db.findIncomingRequests(uuid);
    }

    public List<RequestDocument> getOutgoingRequests(UUID uuid) {
        return db.findOutgoingRequests(uuid);
    }

    public boolean areFriends(UUID uuid1, UUID uuid2) {
        return db.areFriends(uuid1, uuid2);
    }

    public boolean isBestFriend(UUID uuid1, UUID uuid2) {
        return db.isBestFriend(uuid1, uuid2);
    }

    public FriendDocument getFriendData(UUID uuid) {
        return db.getFriendData(uuid);
    }

    public int getFriendCount(UUID uuid) {
        return db.getFriendCount(uuid);
    }

    public int getBestFriendCount(UUID uuid) {
        return db.getBestFriendCount(uuid);
    }

    public void notifyFriendJoin(UUID playerUuid, String playerName) {
        FriendDocument doc = db.getOrCreateFriendData(playerUuid);
        List<FriendDocument.FriendEntry> friendsCopy = new ArrayList<>(doc.getFriends());
        for (FriendDocument.FriendEntry entry : friendsCopy) {
            if (entry.isBestFriend() || db.getOrCreateFriendData(entry.getFriendUuid()).getSettings().isNotifications()) {
                server.getPlayer(entry.getFriendUuid()).ifPresent(friend -> {
                    String msg = config.getMessage("friend-join", "player", playerName);
                    friend.sendMessage(MessageUtil.format(config.getMessage("prefix") + msg));
                });
            }
        }
    }

    public void notifyFriendLeave(UUID playerUuid, String playerName) {
        FriendDocument doc = db.getOrCreateFriendData(playerUuid);
        List<FriendDocument.FriendEntry> friendsCopy = new ArrayList<>(doc.getFriends());
        for (FriendDocument.FriendEntry entry : friendsCopy) {
            FriendDocument friendDoc = db.getOrCreateFriendData(entry.getFriendUuid());
            if (entry.isBestFriend() || friendDoc.getSettings().isNotifications()) {
                server.getPlayer(entry.getFriendUuid()).ifPresent(friend -> {
                    String msg = config.getMessage("friend-leave", "player", playerName);
                    friend.sendMessage(MessageUtil.format(config.getMessage("prefix") + msg));
                });
            }
        }
    }

    public void notifyFriendServerSwitch(UUID playerUuid, String playerName, String serverName) {
        FriendDocument doc = db.getOrCreateFriendData(playerUuid);
        List<FriendDocument.FriendEntry> friendsCopy = new ArrayList<>(doc.getFriends());
        for (FriendDocument.FriendEntry entry : friendsCopy) {
            FriendDocument friendDoc = db.getOrCreateFriendData(entry.getFriendUuid());
            if (entry.isBestFriend() || friendDoc.getSettings().isNotifications()) {
                server.getPlayer(entry.getFriendUuid()).ifPresent(friend -> {
                    String msg = config.getMessage("friend-switch", "player", playerName, "server", serverName);
                    friend.sendMessage(MessageUtil.format(config.getMessage("prefix") + msg));
                });
            }
        }
    }

    private boolean hasMutualFriend(UUID uuid1, UUID uuid2) {
        FriendDocument doc1 = db.getOrCreateFriendData(uuid1);
        List<FriendDocument.FriendEntry> friendsCopy = new ArrayList<>(doc1.getFriends());
        for (FriendDocument.FriendEntry entry : friendsCopy) {
            if (db.areFriends(entry.getFriendUuid(), uuid2)) {
                return true;
            }
        }
        return false;
    }

    private boolean isBestFriendOf(UUID ownerUuid, UUID targetUuid) {
        FriendDocument doc = db.getOrCreateFriendData(ownerUuid);
        FriendDocument.FriendEntry entry = doc.findFriend(targetUuid);
        return entry != null && entry.isBestFriend();
    }

    public void expireRequests() {
        try {
            List<RequestDocument> expired = db.getExpiredRequests();
            for (RequestDocument req : expired) {
                db.updateRequestStatus(req.getId(), RequestDocument.RequestStatus.EXPIRED);

                server.getPlayer(req.getFromUuid()).ifPresent(sender -> {
                    String msg = config.getMessage("request-expired-sender", "player", req.getToName());
                    sender.sendMessage(MessageUtil.format(config.getMessage("prefix") + msg));
                });

                server.getPlayer(req.getToUuid()).ifPresent(receiver -> {
                    String msg = config.getMessage("request-expired-receiver", "player", req.getFromName());
                    receiver.sendMessage(MessageUtil.format(config.getMessage("prefix") + msg));
                });
            }
            db.expireRequests();
        } catch (Exception e) {
            logger.error("过期好友请求处理时发生错误", e);
        }
    }

    public void updatePlayerName(UUID uuid, String name) {
        FriendDocument doc = db.getOrCreateFriendData(uuid);
        for (FriendDocument.FriendEntry entry : doc.getFriends()) {
            db.updateFriendName(entry.getFriendUuid(), uuid, name);
        }
    }

    public boolean canSendRequest(UUID fromUuid, UUID toUuid) {
        FriendDocument toDoc = db.getOrCreateFriendData(toUuid);
        if (!toDoc.getSettings().isReceiveRequests()) {
            return false;
        }

        FriendDocument.PrivacyLevel level = toDoc.getSettings().getPrivacyLevel();
        switch (level) {
            case NONE:
                return false;
            case LOW:
                return hasMutualFriend(fromUuid, toUuid) || isBestFriendOf(toUuid, fromUuid);
            case HIGH:
            case MAX:
                return true;
            default:
                return false;
        }
    }
}
