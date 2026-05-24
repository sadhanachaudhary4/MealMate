package com.example.mealmate;

import java.util.ArrayList;
import java.util.List;

public class DayMealPlan {
    private String date; // Format: yyyy-MM-dd
    private List<Recipe> recipes;
    private boolean isExpanded;

    public DayMealPlan(String date) {
        this.date = date;
        this.recipes = new ArrayList<>();
        this.isExpanded = false;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public List<Recipe> getRecipes() {
        return recipes;
    }

    public void setRecipes(List<Recipe> recipes) {
        this.recipes = recipes;
    }

    public boolean isExpanded() {
        return isExpanded;
    }

    public void setExpanded(boolean expanded) {
        isExpanded = expanded;
    }
}