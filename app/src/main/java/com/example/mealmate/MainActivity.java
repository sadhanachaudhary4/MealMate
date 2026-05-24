package com.example.mealmate;

import android.os.Bundle;
import android.util.Log;
import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private NavController navController;
    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.d(TAG, "onCreate called");
        setContentView(R.layout.activity_main);

        // Find the BottomNavigationView
        bottomNav = findViewById(R.id.bottom_navigation);
        if (bottomNav == null) {
            Log.e(TAG, "BottomNavigationView not found. Check activity_main.xml layout.");
            return;
        }

        // Find the NavHostFragment
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment == null) {
            Log.e(TAG, "NavHostFragment not found. Check activity_main.xml layout.");
            return;
        }

        // Set up the NavController
        navController = navHostFragment.getNavController();
        try {
            NavigationUI.setupWithNavController(bottomNav, navController);
        } catch (Exception e) {
            Log.e(TAG, "Failed to set up NavController with BottomNavigationView: " + e.getMessage(), e);
            return;
        }

        // Define NavOptions with fast fade animations
        NavOptions navOptions = new NavOptions.Builder()
                .setEnterAnim(R.anim.fade_in)
                .setExitAnim(R.anim.fade_out)
                .setPopEnterAnim(R.anim.fade_in)
                .setPopExitAnim(R.anim.fade_out)
                .build();

        // Handle navigation item selection
        bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            Log.d(TAG, "Item selected: " + itemId);

            try {
                // Navigate to the selected destination with custom animations
                if (itemId == R.id.exploreFragment) {
                    Log.d(TAG, "Navigating to ExploreFragment");
                    navController.navigate(R.id.exploreFragment, null, navOptions);
                } else if (itemId == R.id.mealPlanFragment) {
                    Log.d(TAG, "Navigating to MealPlanFragment");
                    navController.navigate(R.id.mealPlanFragment, null, navOptions);
                } else if (itemId == R.id.groceryListFragment) {
                    Log.d(TAG, "Navigating to GroceryListFragment");
                    navController.navigate(R.id.groceryListFragment, null, navOptions);
                } else if (itemId == R.id.profileFragment) {
                    Log.d(TAG, "Navigating to ProfileFragment");
                    navController.navigate(R.id.profileFragment, null, navOptions);
                }
                return true;
            } catch (Exception e) {
                Log.e(TAG, "Error during navigation: " + e.getMessage(), e);
                return false;
            }
        });

        // Handle re-selection of the same item for all tabs
        bottomNav.setOnItemReselectedListener(item -> {
            int itemId = item.getItemId();
            Log.d(TAG, "Item reselected: " + itemId);
            try {
                if (itemId == R.id.exploreFragment) {
                    Log.d(TAG, "Popping back stack to ExploreFragment");
                    navController.popBackStack(R.id.exploreFragment, false);
                } else if (itemId == R.id.groceryListFragment) {
                    Log.d(TAG, "Popping back stack to GroceryListFragment");
                    navController.popBackStack(R.id.groceryListFragment, false);
                } else if (itemId == R.id.mealPlanFragment) {
                    Log.d(TAG, "Popping back stack to MealPlanFragment");
                    navController.popBackStack(R.id.mealPlanFragment, false);
                } else if (itemId == R.id.profileFragment) {
                    Log.d(TAG, "Popping back stack to ProfileFragment");
                    navController.popBackStack(R.id.profileFragment, false);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error during navigation on reselect: " + e.getMessage(), e);
            }
        });

        // Ensure the NavController starts at the correct destination
        if (savedInstanceState == null) {
            navController.navigate(R.id.exploreFragment, null, navOptions);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        Log.d(TAG, "onStart called");
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.d(TAG, "onResume called");
    }

    @Override
    protected void onPause() {
        super.onPause();
        Log.d(TAG, "onPause called");
    }

    @Override
    protected void onStop() {
        super.onStop();
        Log.d(TAG, "onStop called");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "onDestroy called");
    }
}