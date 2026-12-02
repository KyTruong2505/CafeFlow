package com.cafeflow.common.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class MenuItem implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String categoryId;
    private String name;
    private long price;
    private String description;
    private boolean available;
    private List<MenuOptionGroup> optionGroups;

    public MenuItem(
            String id,
            String categoryId,
            String name,
            long price,
            String description,
            boolean available,
            List<MenuOptionGroup> optionGroups) {
        this.id = id;
        this.categoryId = categoryId;
        this.name = name;
        this.price = price;
        this.description = description;
        this.available = available;
        this.optionGroups = optionGroups == null ? new ArrayList<>() : new ArrayList<>(optionGroups);
    }

    public String getId() {
        return id;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public long getPrice() {
        return price;
    }

    public void setPrice(long price) {
        this.price = price;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public List<MenuOptionGroup> getOptionGroups() {
        return new ArrayList<>(optionGroups);
    }

    public void setOptionGroups(List<MenuOptionGroup> optionGroups) {
        this.optionGroups = optionGroups == null ? new ArrayList<>() : new ArrayList<>(optionGroups);
    }

    public MenuItem deepCopy() {
        List<MenuOptionGroup> copied = new ArrayList<>();
        for (MenuOptionGroup g : optionGroups) {
            copied.add(g.deepCopy());
        }
        return new MenuItem(id, categoryId, name, price, description, available, copied);
    }
}
