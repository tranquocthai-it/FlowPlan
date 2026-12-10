package com.flowplan.auth.domain;

import java.util.LinkedHashMap;
import java.util.Map;

public class UserAccount {

    private String id;
    private String email;
    private String fullName;
    private String passwordHash;
    private String avatarColor;
    private String createdAt;
    private String personalPhoto;
    private String photoCaption;
    /** Tăng khi "đăng xuất mọi nơi"; token mang số khác bị từ chối (SEC-07). */
    private int tokenVersion;
    /** Múi giờ IANA của người dùng, vd "Asia/Ho_Chi_Minh"; null là theo máy chủ (ARCH-08). */
    private String timeZone;

    public UserAccount() {}

    public UserAccount(
            String id, String email, String fullName, String passwordHash, String avatarColor, String createdAt) {
        this.id = id;
        this.email = email;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.avatarColor = avatarColor;
        this.createdAt = createdAt;
    }

    public UserAccount copy() {
        UserAccount cloned = new UserAccount(id, email, fullName, passwordHash, avatarColor, createdAt);
        cloned.setPersonalPhoto(personalPhoto);
        cloned.setPhotoCaption(photoCaption);
        cloned.setTokenVersion(tokenVersion);
        cloned.setTimeZone(timeZone);
        return cloned;
    }

    public Map<String, Object> toPublicView() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("email", email);
        map.put("fullName", fullName);
        map.put("avatarColor", avatarColor);
        map.put("createdAt", createdAt);
        map.put("personalPhoto", personalPhoto);
        map.put("photoCaption", photoCaption);
        map.put("timeZone", timeZone);
        return map;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getAvatarColor() {
        return avatarColor;
    }

    public void setAvatarColor(String avatarColor) {
        this.avatarColor = avatarColor;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getPersonalPhoto() {
        return personalPhoto;
    }

    public void setPersonalPhoto(String personalPhoto) {
        this.personalPhoto = personalPhoto;
    }

    public String getPhotoCaption() {
        return photoCaption;
    }

    public void setPhotoCaption(String photoCaption) {
        this.photoCaption = photoCaption;
    }

    public int getTokenVersion() {
        return tokenVersion;
    }

    public void setTokenVersion(int tokenVersion) {
        this.tokenVersion = tokenVersion;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }
}
