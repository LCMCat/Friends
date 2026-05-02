package com.friends.database;

import com.friends.config.FriendsConfig;
import com.friends.database.model.FriendDocument;
import com.friends.database.model.RequestDocument;
import com.mongodb.MongoClientSettings;
import com.mongodb.MongoException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.*;
import org.bson.Document;
import org.bson.UuidRepresentation;
import org.bson.codecs.configuration.CodecRegistries;
import org.bson.codecs.configuration.CodecProvider;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.codecs.pojo.PojoCodecProvider;
import org.bson.types.ObjectId;
import org.slf4j.Logger;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static com.mongodb.client.model.Filters.*;

public class MongoDBManager {

    private final Logger logger;
    private final FriendsConfig config;
    private MongoClient mongoClient;
    private MongoDatabase database;
    private MongoCollection<FriendDocument> friendsCollection;
    private MongoCollection<RequestDocument> requestsCollection;

    private final Map<UUID, FriendDocument> friendCache = new ConcurrentHashMap<>();
    private final Map<UUID, FriendDocument.PrivacyLevel> privacyCache = new ConcurrentHashMap<>();

    public MongoDBManager(FriendsConfig config, Logger logger) {
        this.config = config;
        this.logger = logger;
    }

    public void connect() {
        try {
            CodecProvider pojoCodecProvider = PojoCodecProvider.builder()
                    .register("com.friends.database.model")
                    .automatic(true)
                    .build();

            CodecRegistry pojoCodecRegistry = CodecRegistries.fromProviders(
                    MongoClientSettings.getDefaultCodecRegistry(),
                    CodecRegistries.fromProviders(pojoCodecProvider)
            );

            MongoClientSettings settings = MongoClientSettings.builder()
                    .applyConnectionString(new com.mongodb.ConnectionString(config.getMongoUri()))
                    .codecRegistry(pojoCodecRegistry)
                    .uuidRepresentation(UuidRepresentation.STANDARD)
                    .build();

            mongoClient = MongoClients.create(settings);
            database = mongoClient.getDatabase(config.getMongoDatabase());

            friendsCollection = database.getCollection("friends", FriendDocument.class);
            requestsCollection = database.getCollection("requests", RequestDocument.class);

            createIndexes();

            logger.info("MongoDB 连接成功！");
        } catch (MongoException e) {
            logger.error("MongoDB 连接失败！", e);
        }
    }

    private void createIndexes() {
        try {
            for (Document indexDoc : friendsCollection.listIndexes()) {
                String name = indexDoc.getString("name");
                if (name != null && name.startsWith("uuid_")) {
                    friendsCollection.dropIndex(name);
                    logger.info("已移除冗余的 uuid 唯一索引: {}", name);
                }
            }
        } catch (MongoException e) {
            logger.warn("清理旧索引时发生异常（可忽略）", e);
        }

        requestsCollection.createIndex(Indexes.compoundIndex(
                Indexes.ascending("fromUuid"),
                Indexes.ascending("toUuid"),
                Indexes.ascending("status")
        ));
        requestsCollection.createIndex(Indexes.ascending("expiresAt"));
        requestsCollection.createIndex(Indexes.ascending("toUuid", "status"));
        requestsCollection.createIndex(Indexes.ascending("fromUuid", "status"));
    }

    public void disconnect() {
        if (mongoClient != null) {
            mongoClient.close();
            logger.info("MongoDB 连接已关闭。");
        }
    }

    public FriendDocument getOrCreateFriendData(UUID uuid) {
        FriendDocument cached = friendCache.get(uuid);
        if (cached != null) {
            return cached;
        }

        FriendDocument doc = friendsCollection.find(eq("_id", uuid)).first();
        if (doc == null) {
            FriendDocument newDoc = new FriendDocument(uuid);
            try {
                friendsCollection.insertOne(newDoc);
                doc = newDoc;
            } catch (MongoException e) {
                if (e.getCode() == 11000) {
                    doc = friendsCollection.find(eq("_id", uuid)).first();
                    if (doc == null) {
                        logger.error("无法获取好友数据: {}", uuid, e);
                        throw e;
                    }
                } else {
                    throw e;
                }
            }
        }
        friendCache.put(uuid, doc);
        privacyCache.put(uuid, doc.getSettings().getPrivacyLevel());
        return doc;
    }

    public void saveFriendData(FriendDocument doc) {
        doc.setUpdatedAt(new Date());
        friendCache.put(doc.getUuid(), doc);
        privacyCache.put(doc.getUuid(), doc.getSettings().getPrivacyLevel());

        friendsCollection.replaceOne(
                eq("_id", doc.getUuid()),
                doc,
                new ReplaceOptions().upsert(true)
        );
    }

    public void saveFriendDataAsync(FriendDocument doc) {
        doc.setUpdatedAt(new Date());
        friendCache.put(doc.getUuid(), doc);
        privacyCache.put(doc.getUuid(), doc.getSettings().getPrivacyLevel());

        friendsCollection.replaceOne(
                eq("_id", doc.getUuid()),
                doc,
                new ReplaceOptions().upsert(true)
        );
    }

    public void invalidateCache(UUID uuid) {
        friendCache.remove(uuid);
        privacyCache.remove(uuid);
    }

    public void clearCache() {
        friendCache.clear();
        privacyCache.clear();
    }

    public FriendDocument.PrivacyLevel getPrivacyLevel(UUID uuid) {
        FriendDocument.PrivacyLevel cached = privacyCache.get(uuid);
        if (cached != null) {
            return cached;
        }
        FriendDocument doc = getOrCreateFriendData(uuid);
        return doc.getSettings().getPrivacyLevel();
    }

    public boolean areFriends(UUID uuid1, UUID uuid2) {
        FriendDocument doc = friendCache.get(uuid1);
        if (doc != null) {
            return doc.isFriend(uuid2);
        }
        doc = getOrCreateFriendData(uuid1);
        return doc.isFriend(uuid2);
    }

    public boolean isBestFriend(UUID uuid1, UUID uuid2) {
        FriendDocument doc = friendCache.get(uuid1);
        if (doc != null) {
            FriendDocument.FriendEntry entry = doc.findFriend(uuid2);
            return entry != null && entry.isBestFriend();
        }
        doc = getOrCreateFriendData(uuid1);
        FriendDocument.FriendEntry entry = doc.findFriend(uuid2);
        return entry != null && entry.isBestFriend();
    }

    public RequestDocument createRequest(UUID fromUuid, String fromName, UUID toUuid, String toName) {
        RequestDocument request = new RequestDocument();
        request.setFromUuid(fromUuid);
        request.setFromName(fromName);
        request.setToUuid(toUuid);
        request.setToName(toName);
        request.setSentAt(new Date());
        request.setExpiresAt(new Date(System.currentTimeMillis() + config.getRequestExpiryMinutes() * 60_000L));
        request.setStatus(RequestDocument.RequestStatus.PENDING);

        requestsCollection.insertOne(request);
        return request;
    }

    public RequestDocument findPendingRequest(UUID fromUuid, UUID toUuid) {
        return requestsCollection.find(
                and(
                        eq("fromUuid", fromUuid),
                        eq("toUuid", toUuid),
                        eq("status", RequestDocument.RequestStatus.PENDING)
                )
        ).first();
    }

    public RequestDocument findPendingRequestTo(UUID toUuid, UUID fromUuid) {
        return requestsCollection.find(
                and(
                        eq("fromUuid", fromUuid),
                        eq("toUuid", toUuid),
                        eq("status", RequestDocument.RequestStatus.PENDING)
                )
        ).first();
    }

    public List<RequestDocument> findIncomingRequests(UUID toUuid) {
        return requestsCollection.find(
                and(
                        eq("toUuid", toUuid),
                        eq("status", RequestDocument.RequestStatus.PENDING)
                )
        ).into(new ArrayList<>());
    }

    public RequestDocument findIncomingRequestByName(UUID toUuid, String fromName) {
        return requestsCollection.find(
                and(
                        eq("toUuid", toUuid),
                        eq("fromName", fromName),
                        eq("status", RequestDocument.RequestStatus.PENDING)
                )
        ).first();
    }

    public List<RequestDocument> findOutgoingRequests(UUID fromUuid) {
        return requestsCollection.find(
                and(
                        eq("fromUuid", fromUuid),
                        eq("status", RequestDocument.RequestStatus.PENDING)
                )
        ).into(new ArrayList<>());
    }

    public void updateRequestStatus(ObjectId requestId, RequestDocument.RequestStatus status) {
        requestsCollection.updateOne(
                eq("_id", requestId),
                Updates.set("status", status)
        );
    }

    public void expireRequests() {
        Date now = new Date();
        List<RequestDocument> expired = requestsCollection.find(
                and(
                        eq("status", RequestDocument.RequestStatus.PENDING),
                        lt("expiresAt", now)
                )
        ).into(new ArrayList<>());

        for (RequestDocument req : expired) {
            requestsCollection.updateOne(
                    eq("_id", req.getId()),
                    Updates.set("status", RequestDocument.RequestStatus.EXPIRED)
            );
        }
    }

    public List<RequestDocument> getExpiredRequests() {
        Date now = new Date();
        return requestsCollection.find(
                and(
                        eq("status", RequestDocument.RequestStatus.PENDING),
                        lt("expiresAt", now)
                )
        ).into(new ArrayList<>());
    }

    public boolean hasPendingRequestBetween(UUID uuid1, UUID uuid2) {
        return requestsCollection.find(
                and(
                        or(
                                and(eq("fromUuid", uuid1), eq("toUuid", uuid2)),
                                and(eq("fromUuid", uuid2), eq("toUuid", uuid1))
                        ),
                        eq("status", RequestDocument.RequestStatus.PENDING)
                )
        ).first() != null;
    }

    public List<RequestDocument> findPendingRequestsBetween(UUID uuid1, UUID uuid2) {
        return requestsCollection.find(
                and(
                        or(
                                and(eq("fromUuid", uuid1), eq("toUuid", uuid2)),
                                and(eq("fromUuid", uuid2), eq("toUuid", uuid1))
                        ),
                        eq("status", RequestDocument.RequestStatus.PENDING)
                )
        ).into(new ArrayList<>());
    }

    public void addFriend(UUID uuid1, String name1, UUID uuid2, String name2) {
        FriendDocument doc1 = getOrCreateFriendData(uuid1);
        FriendDocument doc2 = getOrCreateFriendData(uuid2);

        if (!doc1.isFriend(uuid2)) {
            FriendDocument.FriendEntry entry1 = new FriendDocument.FriendEntry(uuid2, name2);
            doc1.getFriends().add(entry1);
            saveFriendData(doc1);
        }

        if (!doc2.isFriend(uuid1)) {
            FriendDocument.FriendEntry entry2 = new FriendDocument.FriendEntry(uuid1, name1);
            doc2.getFriends().add(entry2);
            saveFriendData(doc2);
        }
    }

    public void removeFriend(UUID uuid1, UUID uuid2) {
        FriendDocument doc1 = getOrCreateFriendData(uuid1);
        FriendDocument doc2 = getOrCreateFriendData(uuid2);

        doc1.getFriends().removeIf(f -> f.getFriendUuid().equals(uuid2));
        doc2.getFriends().removeIf(f -> f.getFriendUuid().equals(uuid1));

        saveFriendData(doc1);
        saveFriendData(doc2);
    }

    public void removeAllNonBestFriends(UUID uuid) {
        FriendDocument doc = getOrCreateFriendData(uuid);
        List<FriendDocument.FriendEntry> toRemove = doc.getFriends().stream()
                .filter(f -> !f.isBestFriend())
                .toList();

        for (FriendDocument.FriendEntry entry : toRemove) {
            FriendDocument otherDoc = getOrCreateFriendData(entry.getFriendUuid());
            otherDoc.getFriends().removeIf(f -> f.getFriendUuid().equals(uuid));
            saveFriendData(otherDoc);
        }

        doc.getFriends().removeIf(f -> !f.isBestFriend());
        saveFriendData(doc);
    }

    public void updateFriendName(UUID ownerUuid, UUID friendUuid, String newName) {
        FriendDocument doc = getOrCreateFriendData(ownerUuid);
        FriendDocument.FriendEntry entry = doc.findFriend(friendUuid);
        if (entry != null) {
            entry.setFriendName(newName);
            saveFriendData(doc);
        }
    }

    public FriendDocument getFriendData(UUID uuid) {
        return getOrCreateFriendData(uuid);
    }

    public int getFriendCount(UUID uuid) {
        FriendDocument doc = friendCache.get(uuid);
        if (doc != null) {
            return doc.getFriendCount();
        }
        doc = getOrCreateFriendData(uuid);
        return doc.getFriendCount();
    }

    public int getBestFriendCount(UUID uuid) {
        FriendDocument doc = friendCache.get(uuid);
        if (doc != null) {
            return doc.getBestFriendCount();
        }
        doc = getOrCreateFriendData(uuid);
        return doc.getBestFriendCount();
    }
}
