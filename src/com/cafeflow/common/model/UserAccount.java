package com.cafeflow.common.model;

import java.io.Serializable;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

public class UserAccount implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String username;
    private String fullName;
    private String passwordHash;
    private EnumSet<Role> roles;
    private boolean active;
    private transient long lastClientRenderAt;

    public UserAccount(
            String id,
            String username,
            String fullName,
            String passwordHash,
            Set<Role> roles,
            boolean active) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.roles = (roles == null || roles.isEmpty())
                ? EnumSet.noneOf(Role.class)
                : EnumSet.copyOf(roles);
        this.active = active;
    }

    public String getId() {
        return id;
    }

    public String getUsername() {
        return username;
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

    public EnumSet<Role> getRoles() {
        return roles.isEmpty() ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(roles);
    }

    public void setRoles(Set<Role> roles) {
        this.roles = (roles == null || roles.isEmpty())
                ? EnumSet.noneOf(Role.class)
                : EnumSet.copyOf(roles);
    }

    public boolean hasRole(Role role) {
        return roles != null && roles.contains(role);
    }

    public boolean hasAnyRole(Role... candidates) {
        if (roles == null || candidates == null) {
            return false;
        }
        for (Role candidate : candidates) {
            if (roles.contains(candidate)) {
                return true;
            }
        }
        return false;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public long getLastClientRenderAt() {
        return lastClientRenderAt;
    }

    public void setLastClientRenderAt(long lastClientRenderAt) {
        this.lastClientRenderAt = lastClientRenderAt;
    }

    public String getRolesLabel() {
        return roles.stream().map(Role::getDisplayName).collect(Collectors.joining(", "));
    }

    public UserAccount toSafeCopy() {
        return new UserAccount(id, username, fullName, null, roles, active);
    }

    public UserAccount deepCopy() {
        return new UserAccount(id, username, fullName, passwordHash, roles, active);
    }
}
