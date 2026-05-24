package com.example.mealmate;

import java.io.Serializable;
import java.util.HashMap;

public class Recipe implements Serializable {
    private String title, imageUrl, time, category, instructions, firebaseKey;
    private HashMap<String, Ingredient> ingredients;

    public Recipe() {}

    public Recipe(String title, String imageUrl, String time, String category, HashMap<String, Ingredient> ingredients, String instructions) {
        this.title = title;
        this.imageUrl = imageUrl;
        this.time = time;
        this.category = category;
        this.ingredients = ingredients;
        this.instructions = instructions;
    }

    // Getters and setters
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public HashMap<String, Ingredient> getIngredients() { return ingredients; }
    public void setIngredients(HashMap<String, Ingredient> ingredients) { this.ingredients = ingredients; }
    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }
    public String getFirebaseKey() { return firebaseKey; }
    public void setFirebaseKey(String firebaseKey) { this.firebaseKey = firebaseKey; }
}