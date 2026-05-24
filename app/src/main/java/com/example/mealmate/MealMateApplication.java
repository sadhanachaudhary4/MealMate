package com.example.mealmate;

import android.app.Application;
import com.google.firebase.database.FirebaseDatabase;

public class MealMateApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // Enable Firebase persistence before any other Firebase operations
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);
    }
} 