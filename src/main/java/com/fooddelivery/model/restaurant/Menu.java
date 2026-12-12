package com.fooddelivery.model.restaurant;

import com.fooddelivery.exception.ItemNotFoundException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Menu {
    private final String menuId;
    private final List<MenuItem> items = new ArrayList<>();

    Menu(String menuId) {
        this.menuId = menuId;
    }

    public String getMenuId() { return this.menuId; }

    public List<MenuItem> getItems() { return Collections.unmodifiableList(this.items); }

    public void addItem(MenuItem item) {
        if (item == null) {
            throw new IllegalArgumentException("Item must not be null");
        }
        if (indexOf(item.getItemId()) >= 0) {
            throw new IllegalArgumentException("Item " + item.getItemId() + " already exists in menu");
        }
        this.items.add(item);
    }

    public void removeItem(String itemId) throws ItemNotFoundException {
        this.items.remove(requireIndex(itemId));
    }

    public void updateItem(MenuItem item) throws ItemNotFoundException {
        if (item == null) {
            throw new IllegalArgumentException("Item must not be null");
        }
        this.items.set(requireIndex(item.getItemId()), item);
    }

    public MenuItem findItem(String itemId) throws ItemNotFoundException {
        return this.items.get(requireIndex(itemId));
    }

    private int indexOf(String itemId) {
        for (int i = 0; i < this.items.size(); i++) {
            if (this.items.get(i).getItemId().equals(itemId)) {
                return i;
            }
        }
        return -1;
    }

    private int requireIndex(String itemId) throws ItemNotFoundException {
        int index = indexOf(itemId);
        if (index < 0) {
            throw new ItemNotFoundException("Item " + itemId + " not found in menu " + this.menuId);
        }
        return index;
    }
}
