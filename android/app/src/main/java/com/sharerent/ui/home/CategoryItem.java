package com.sharerent.ui.home;

import com.sharerent.R;
import java.util.ArrayList;
import java.util.List;

public class CategoryItem {
    private String name;
    private int iconResId;

    public CategoryItem(String name, int iconResId) {
        this.name = name;
        this.iconResId = iconResId;
    }

    public String name() {
        return name;
    }

    public int getIconResId() {
        return iconResId;
    }

    public static List<CategoryItem> all() {
        List<CategoryItem> list = new ArrayList<>();
        list.add(new CategoryItem("Books", R.drawable.ic_book));
        list.add(new CategoryItem("Electronics", R.drawable.ic_electronics));
        list.add(new CategoryItem("Bikes", R.drawable.ic_bike));
        list.add(new CategoryItem("Tools", R.drawable.ic_tool));
        list.add(new CategoryItem("Event Items", R.drawable.ic_event));
        list.add(new CategoryItem("Room Essentials", R.drawable.ic_room));
        return list;
    }
}
