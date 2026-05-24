package com.example.mealmate;

import androidx.lifecycle.ViewModel;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GroceryViewModel extends ViewModel {

    private Map<String, List<GroceryItem>> categorizedItems = new HashMap<>();

    public Map<String, List<GroceryItem>> getCategorizedItems() {
        return categorizedItems;
    }

    public void setCategorizedItems(Map<String, List<GroceryItem>> categorizedItems) {
        this.categorizedItems.clear();
        this.categorizedItems.putAll(categorizedItems);
    }
}