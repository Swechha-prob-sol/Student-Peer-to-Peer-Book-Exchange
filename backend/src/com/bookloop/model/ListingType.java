package com.bookloop.model;

// book sale pe hai ya exchange ke liye, ya dono
public enum ListingType {
    FOR_SALE("For Sale"),
    FOR_EXCHANGE("For Exchange"),
    BOTH("Both (Sale / Exchange)");

    private final String displayName;

    ListingType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static ListingType fromString(String text) {
        if (text == null) return BOTH;
        for (ListingType type : ListingType.values()) {
            if (type.name().equalsIgnoreCase(text.replace(" ", "_")) ||
                type.displayName.equalsIgnoreCase(text)) {
                return type;
            }
        }
        return BOTH;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
