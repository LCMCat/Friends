package com.friends.api;

import com.friends.database.model.FriendDocument;
import com.friends.database.model.RequestDocument;

import java.util.List;
import java.util.UUID;

public interface FriendsAPI {

    boolean areFriends(UUID uuid1, UUID uuid2);

    boolean isBestFriend(UUID uuid1, UUID uuid2);

    int getFriendCount(UUID uuid);

    int getBestFriendCount(UUID uuid);

    List<FriendDocument.FriendEntry> getFriendList(UUID uuid);

    List<FriendDocument.FriendEntry> getBestFriendList(UUID uuid);

    List<RequestDocument> getIncomingRequests(UUID uuid);

    List<RequestDocument> getOutgoingRequests(UUID uuid);

    boolean canSendRequest(UUID fromUuid, UUID toUuid);

    FriendDocument.PrivacyLevel getPrivacyLevel(UUID uuid);

    FriendDocument getFriendData(UUID uuid);

    String getFriendNickname(UUID ownerUuid, UUID friendUuid);

    boolean isNotificationsEnabled(UUID uuid);

    boolean isReceiveRequestsEnabled(UUID uuid);

    boolean isPlayerOnline(UUID uuid);

    String getPlayerServer(UUID uuid);
}
