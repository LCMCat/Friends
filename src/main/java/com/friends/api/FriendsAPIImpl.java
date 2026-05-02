package com.friends.api;

import com.friends.database.model.FriendDocument;
import com.friends.database.model.RequestDocument;
import com.friends.manager.OnlinePlayerManager;
import com.friends.service.FriendsService;

import java.util.List;
import java.util.UUID;

public class FriendsAPIImpl implements FriendsAPI {

    private final FriendsService service;
    private final OnlinePlayerManager onlineManager;

    public FriendsAPIImpl(FriendsService service, OnlinePlayerManager onlineManager) {
        this.service = service;
        this.onlineManager = onlineManager;
    }

    @Override
    public boolean areFriends(UUID uuid1, UUID uuid2) {
        return service.areFriends(uuid1, uuid2);
    }

    @Override
    public boolean isBestFriend(UUID uuid1, UUID uuid2) {
        return service.isBestFriend(uuid1, uuid2);
    }

    @Override
    public int getFriendCount(UUID uuid) {
        return service.getFriendCount(uuid);
    }

    @Override
    public int getBestFriendCount(UUID uuid) {
        return service.getBestFriendCount(uuid);
    }

    @Override
    public List<FriendDocument.FriendEntry> getFriendList(UUID uuid) {
        return service.getFriendList(uuid);
    }

    @Override
    public List<FriendDocument.FriendEntry> getBestFriendList(UUID uuid) {
        return service.getBestFriendList(uuid);
    }

    @Override
    public List<RequestDocument> getIncomingRequests(UUID uuid) {
        return service.getIncomingRequests(uuid);
    }

    @Override
    public List<RequestDocument> getOutgoingRequests(UUID uuid) {
        return service.getOutgoingRequests(uuid);
    }

    @Override
    public boolean canSendRequest(UUID fromUuid, UUID toUuid) {
        return service.canSendRequest(fromUuid, toUuid);
    }

    @Override
    public FriendDocument.PrivacyLevel getPrivacyLevel(UUID uuid) {
        return service.getPrivacyLevel(uuid);
    }

    @Override
    public FriendDocument getFriendData(UUID uuid) {
        return service.getFriendData(uuid);
    }

    @Override
    public String getFriendNickname(UUID ownerUuid, UUID friendUuid) {
        FriendDocument doc = service.getFriendData(ownerUuid);
        if (doc == null) return null;
        FriendDocument.FriendEntry entry = doc.findFriend(friendUuid);
        return entry != null ? entry.getNickname() : null;
    }

    @Override
    public boolean isNotificationsEnabled(UUID uuid) {
        FriendDocument doc = service.getFriendData(uuid);
        return doc != null && doc.getSettings().isNotifications();
    }

    @Override
    public boolean isReceiveRequestsEnabled(UUID uuid) {
        FriendDocument doc = service.getFriendData(uuid);
        return doc != null && doc.getSettings().isReceiveRequests();
    }

    @Override
    public boolean isPlayerOnline(UUID uuid) {
        return onlineManager.isOnline(uuid);
    }

    @Override
    public String getPlayerServer(UUID uuid) {
        return onlineManager.getServerName(uuid);
    }
}
