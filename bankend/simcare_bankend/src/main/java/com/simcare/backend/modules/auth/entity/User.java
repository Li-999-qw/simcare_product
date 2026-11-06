package com.simcare.backend.modules.auth.entity;
public class User {
    public long id;
    public String username;
    public String passwordHash;
    public String nickName;
    public int permissionId;
    public boolean deleted;
    public String reviewStatus;
    public boolean loginAllowed() {
        return permissionId != 200 || "EXEMPT".equals(reviewStatus) || "APPROVED".equals(reviewStatus);
    }
}
