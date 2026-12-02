package com.cafeflow.common.model;

import java.io.Serializable;

public class MenuCategory implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String name;
    private int sortOrder;

    public MenuCategory(String id, String name, int sortOrder) {
        this.id = id;
        this.name = name;
        this.sortOrder = sortOrder;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public MenuCategory deepCopy() {
        return new MenuCategory(id, name, sortOrder);
    }

    @Override
    public String toString() {
        return name;
    }
}
