package com.example.mealmate;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class MealPlanFragment extends Fragment {

    private static final String TAG = "MealPlanFragment";
    private RecyclerView mealPlanRecyclerView;
    private DatabaseReference mealPlanRef;
    private MealPlanViewModel viewModel;
    private MealPlanAdapter adapter;
    private String userId;
    private ValueEventListener mealPlanListener;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.d(TAG, "onCreate called");
        viewModel = new ViewModelProvider(this).get(MealPlanViewModel.class);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        Log.d(TAG, "onCreateView called");
        View view = inflater.inflate(R.layout.fragment_meal_plan, container, false);

        mealPlanRecyclerView = view.findViewById(R.id.mealPlanRecyclerView);
        mealPlanRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new MealPlanAdapter(viewModel.getWeeklyMealPlan());
        mealPlanRecyclerView.setAdapter(adapter);
        Log.d(TAG, "RecyclerView and adapter initialized");

        userId = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
        if (userId == null) {
            Log.e(TAG, "User is not authenticated");
            Toast.makeText(getContext(), "Please sign in to access the meal plan", Toast.LENGTH_LONG).show();
            return view;
        }
        mealPlanRef = FirebaseDatabase.getInstance().getReference("mealmate1/users/" + userId + "/mealPlan");
        Log.d(TAG, "Firebase reference set for user: " + userId);

        return view;
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Log.d(TAG, "onViewCreated called");
        loadMealPlan();
    }

    @Override
    public void onResume() {
        super.onResume();
        Log.d(TAG, "onResume called");
        loadMealPlan();
    }

    @Override
    public void onStop() {
        super.onStop();
        Log.d(TAG, "onStop called");
        if (mealPlanListener != null && mealPlanRef != null) {
            mealPlanRef.removeEventListener(mealPlanListener);
            Log.d(TAG, "Removed meal plan listener");
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        Log.d(TAG, "onDestroyView called");
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "onDestroy called");
    }

    private void loadMealPlan() {
        Log.d(TAG, "loadMealPlan called");
        if (mealPlanListener != null && mealPlanRef != null) {
            mealPlanRef.removeEventListener(mealPlanListener);
            Log.d(TAG, "Removed existing meal plan listener before re-adding");
        }

        // Get the current week's dates (Monday to Sunday)
        List<DayMealPlan> weeklyMealPlan = new ArrayList<>();
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY); // Start from Monday
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

        for (int i = 0; i < 7; i++) {
            String date = dateFormat.format(calendar.getTime());
            weeklyMealPlan.add(new DayMealPlan(date));
            calendar.add(Calendar.DAY_OF_MONTH, 1);
        }

        mealPlanListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                Log.d(TAG, "onDataChange triggered");
                if (!snapshot.exists()) {
                    Log.d(TAG, "No data found in meal plan");
                    viewModel.setWeeklyMealPlan(weeklyMealPlan);
                    adapter = new MealPlanAdapter(weeklyMealPlan);
                    mealPlanRecyclerView.setAdapter(adapter);
                    return;
                }

                for (DayMealPlan dayMealPlan : weeklyMealPlan) {
                    DataSnapshot dateSnapshot = snapshot.child(dayMealPlan.getDate()).child("recipes");
                    List<Recipe> recipes = new ArrayList<>();
                    if (dateSnapshot.exists()) {
                        for (DataSnapshot recipeSnapshot : dateSnapshot.getChildren()) {
                            Recipe recipe = recipeSnapshot.getValue(Recipe.class);
                            if (recipe != null) {
                                recipe.setFirebaseKey(recipeSnapshot.getKey());
                                recipes.add(recipe);
                                Log.d(TAG, "Loaded recipe: " + recipe.getTitle() + " for date: " + dayMealPlan.getDate());
                            }
                        }
                    }
                    dayMealPlan.setRecipes(recipes);
                }

                viewModel.setWeeklyMealPlan(weeklyMealPlan);
                adapter = new MealPlanAdapter(weeklyMealPlan);
                mealPlanRecyclerView.setAdapter(adapter);
                Log.d(TAG, "Adapter updated with new data");
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Log.e(TAG, "Failed to load meal plan: " + error.getMessage());
                Toast.makeText(getContext(), "Failed to load meal plan: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        mealPlanRef.addValueEventListener(mealPlanListener);
        Log.d(TAG, "Added meal plan listener");
    }

    public static void addRecipeToMealPlan(Recipe recipe, String day, String userId, DatabaseReference.CompletionListener listener) {
        // Map the day to the corresponding date in the current week
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY); // Start from Monday
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

        // Map the selected day to the corresponding date
        String[] daysOfWeek = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        int dayIndex = -1;
        for (int i = 0; i < daysOfWeek.length; i++) {
            if (daysOfWeek[i].equals(day)) {
                dayIndex = i;
                break;
            }
        }

        if (dayIndex == -1) {
            Log.e(TAG, "Invalid day selected: " + day);
            // Use DatabaseError.fromException to create a DatabaseError instance
            listener.onComplete(DatabaseError.fromException(new Exception("Invalid day selected")), null);
            return;
        }

        // Calculate the date for the selected day
        calendar.add(Calendar.DAY_OF_MONTH, dayIndex);
        String date = dateFormat.format(calendar.getTime());

        DatabaseReference mealPlanRef = FirebaseDatabase.getInstance().getReference("mealmate1/users/" + userId + "/mealPlan");
        String recipeId = recipe.getFirebaseKey() != null ? recipe.getFirebaseKey() : recipe.getTitle();
        mealPlanRef.child(date).child("recipes").child(recipeId).setValue(recipe, (error, ref) -> {
            if (error != null) {
                Log.e(TAG, "Failed to add recipe to meal plan: " + error.getMessage());
                listener.onComplete(error, ref);
            } else {
                Log.d(TAG, "Recipe added to meal plan: " + recipeId + " on " + date);
                listener.onComplete(null, ref);
            }
        });
    }

    public static void removeRecipeFromMealPlan(String date, String recipeId, String userId) {
        DatabaseReference mealPlanRef = FirebaseDatabase.getInstance().getReference("mealmate1/users/" + userId + "/mealPlan");
        mealPlanRef.child(date).child("recipes").child(recipeId).removeValue((error, ref) -> {
            if (error != null) {
                Log.e(TAG, "Failed to remove recipe: " + error.getMessage());
            } else {
                Log.d(TAG, "Recipe removed from meal plan: " + recipeId + " on " + date);
                
                // Check if there are any recipes left for this day
                mealPlanRef.child(date).child("recipes").addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot snapshot) {
                        // If no recipes left, we don't need to do anything else
                        // The MealPlanAdapter will handle collapsing the day
                        Log.d(TAG, "Recipes remaining for " + date + ": " + snapshot.getChildrenCount());
                    }

                    @Override
                    public void onCancelled(DatabaseError error) {
                        Log.e(TAG, "Failed to check remaining recipes: " + error.getMessage());
                    }
                });
            }
        });
    }
}