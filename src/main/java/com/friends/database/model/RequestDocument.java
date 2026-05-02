package com.friends.database.model;

import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.types.ObjectId;

import java.util.Date;
import java.util.UUID;

public class RequestDocument {

    @BsonId
    private ObjectId id;
    private UUID fromUuid;
    private String fromName;
    private UUID toUuid;
    private String toName;
    private Date sentAt;
    private Date expiresAt;
    private RequestStatus status;

    public RequestDocument() {
        this.sentAt = new Date();
        this.status = RequestStatus.PENDING;
    }

    public ObjectId getId() { return id; }
    public void setId(ObjectId id) { this.id = id; }

    public UUID getFromUuid() { return fromUuid; }
    public void setFromUuid(UUID fromUuid) { this.fromUuid = fromUuid; }

    public String getFromName() { return fromName; }
    public void setFromName(String fromName) { this.fromName = fromName; }

    public UUID getToUuid() { return toUuid; }
    public void setToUuid(UUID toUuid) { this.toUuid = toUuid; }

    public String getToName() { return toName; }
    public void setToName(String toName) { this.toName = toName; }

    public Date getSentAt() { return sentAt; }
    public void setSentAt(Date sentAt) { this.sentAt = sentAt; }

    public Date getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Date expiresAt) { this.expiresAt = expiresAt; }

    public RequestStatus getStatus() { return status; }
    public void setStatus(RequestStatus status) { this.status = status; }

    public boolean isExpired() {
        return new Date().after(expiresAt);
    }

    public enum RequestStatus {
        PENDING, ACCEPTED, DENIED, EXPIRED, IGNORED
    }
}
