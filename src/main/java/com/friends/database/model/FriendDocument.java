package com.friends.database.model;

import org.bson.codecs.pojo.annotations.BsonId;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public class FriendDocument {

    @BsonId
    private UUID uuid;
    private List<FriendEntry> friends;
    private PlayerSettings settings;
    private Date updatedAt;

    public FriendDocument() {
        this.friends = new ArrayList<>();
        this.settings = new PlayerSettings();
        this.updatedAt = new Date();
    }

    public FriendDocument(UUID uuid) {
        this.uuid = uuid;
        this.friends = new ArrayList<>();
        this.settings = new PlayerSettings();
        this.updatedAt = new Date();
    }

    public UUID getUuid() { return uuid; }
    public void setUuid(UUID uuid) { this.uuid = uuid; }

    public List<FriendEntry> getFriends() { return friends; }
    public void setFriends(List<FriendEntry> friends) { this.friends = friends; }

    public PlayerSettings getSettings() { return settings; }
    public void setSettings(PlayerSettings settings) { this.settings = settings; }

    public Date getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Date updatedAt) { this.updatedAt = updatedAt; }

    public FriendEntry findFriend(UUID friendUuid) {
        return friends.stream()
                .filter(f -> f.getFriendUuid().equals(friendUuid))
                .findFirst()
                .orElse(null);
    }

    public boolean isFriend(UUID friendUuid) {
        return friends.stream().anyMatch(f -> f.getFriendUuid().equals(friendUuid));
    }

    public int getFriendCount() {
        return friends.size();
    }

    public int getBestFriendCount() {
        return (int) friends.stream().filter(FriendEntry::isBestFriend).count();
    }

    public static class FriendEntry {
        private UUID friendUuid;
        private String friendName;
        private String nickname;
        private boolean bestFriend;
        private Date addedAt;

        public FriendEntry() {
            this.bestFriend = false;
            this.addedAt = new Date();
        }

        public FriendEntry(UUID friendUuid, String friendName) {
            this.friendUuid = friendUuid;
            this.friendName = friendName;
            this.bestFriend = false;
            this.addedAt = new Date();
        }

        public UUID getFriendUuid() { return friendUuid; }
        public void setFriendUuid(UUID friendUuid) { this.friendUuid = friendUuid; }

        public String getFriendName() { return friendName; }
        public void setFriendName(String friendName) { this.friendName = friendName; }

        public String getNickname() { return nickname; }
        public void setNickname(String nickname) { this.nickname = nickname; }

        public boolean isBestFriend() { return bestFriend; }
        public void setBestFriend(boolean bestFriend) { this.bestFriend = bestFriend; }

        public Date getAddedAt() { return addedAt; }
        public void setAddedAt(Date addedAt) { this.addedAt = addedAt; }
    }

    public static class PlayerSettings {
        private boolean notifications;
        private boolean receiveRequests;
        private PrivacyLevel privacyLevel;

        public PlayerSettings() {
            this.notifications = true;
            this.receiveRequests = true;
            this.privacyLevel = PrivacyLevel.HIGH;
        }

        public boolean isNotifications() { return notifications; }
        public void setNotifications(boolean notifications) { this.notifications = notifications; }

        public boolean isReceiveRequests() { return receiveRequests; }
        public void setReceiveRequests(boolean receiveRequests) { this.receiveRequests = receiveRequests; }

        public PrivacyLevel getPrivacyLevel() { return privacyLevel; }
        public void setPrivacyLevel(PrivacyLevel privacyLevel) { this.privacyLevel = privacyLevel; }
    }

    public enum PrivacyLevel {
        NONE, LOW, HIGH, MAX
    }
}
