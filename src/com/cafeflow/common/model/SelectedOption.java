package com.cafeflow.common.model;

import java.io.Serializable;

public class SelectedOption implements Serializable {
    private static final long serialVersionUID = 1L;

    private String groupName;
    private String optionName;
    private long extraPrice;

    public SelectedOption(String groupName, String optionName, long extraPrice) {
        this.groupName = groupName;
        this.optionName = optionName;
        this.extraPrice = extraPrice;
    }

    public String getGroupName() {
        return groupName;
    }

    public String getOptionName() {
        return optionName;
    }

    public long getExtraPrice() {
        return extraPrice;
    }

    public SelectedOption deepCopy() {
        return new SelectedOption(groupName, optionName, extraPrice);
    }

    @Override
    public String toString() {
        return groupName + ": " + optionName + (extraPrice > 0 ? " (+" + extraPrice + ")" : "");
    }
}
