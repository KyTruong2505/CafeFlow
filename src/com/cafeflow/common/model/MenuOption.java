package com.cafeflow.common.model;

import java.io.Serializable;

public class MenuOption implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String name;
    private long extraPrice;

    public MenuOption(String id, String name, long extraPrice) {
        this.id = id;
        this.name = name;
        this.extraPrice = extraPrice;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public long getExtraPrice() {
        return extraPrice;
    }

    public MenuOption deepCopy() {
        return new MenuOption(id, name, extraPrice);
    }

    @Override
    public String toString() {
        return extraPrice > 0 ? name + " (+" + extraPrice + "đ)" : name;
    }
}
