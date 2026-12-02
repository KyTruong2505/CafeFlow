package com.cafeflow.common.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class MenuOptionGroup implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String name;
    private boolean multiSelect;
    private boolean required;
    private List<MenuOption> options;

    public MenuOptionGroup(
            String id,
            String name,
            boolean multiSelect,
            boolean required,
            List<MenuOption> options) {
        this.id = id;
        this.name = name;
        this.multiSelect = multiSelect;
        this.required = required;
        this.options = options == null ? new ArrayList<>() : new ArrayList<>(options);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public boolean isMultiSelect() {
        return multiSelect;
    }

    public boolean isRequired() {
        return required;
    }

    public List<MenuOption> getOptions() {
        return new ArrayList<>(options);
    }

    public MenuOptionGroup deepCopy() {
        List<MenuOption> copied = new ArrayList<>();
        for (MenuOption opt : options) {
            copied.add(opt.deepCopy());
        }
        return new MenuOptionGroup(id, name, multiSelect, required, copied);
    }
}
