package com.example.mealmate;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AllRecipesFragment extends Fragment {

    private static final String TAG = "AllRecipesFragment";
    private static final int PAGE_SIZE = 10; // Number of items to load per page
    private RecyclerView allRecipesRecyclerView;
    private DatabaseReference recipesRef;
    private List<Recipe> allRecipes = new ArrayList<>();
    private List<Recipe> filteredRecipes = new ArrayList<>();
    private RecipeAdapter adapter;
    private String section;
    private String searchQuery;
    private String selectedCategory;
    private ValueEventListener recipesListener;
    private boolean isFirstLoad = true;
    private boolean isLoading = false;
    private String lastLoadedKey = null;
    private boolean hasMoreData = true;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            section = getArguments().getString("section");
            searchQuery = getArguments().getString("searchQuery", "");
            selectedCategory = getArguments().getString("selectedCategory", "All");
        }
        // Initialize Firebase reference
        recipesRef = FirebaseDatabase.getInstance().getReference("mealmate1/recipes");
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_all_recipes, container, false);

        allRecipesRecyclerView = view.findViewById(R.id.allRecipesRecyclerView);
        GridLayoutManager layoutManager = new GridLayoutManager(getContext(), 2);
        allRecipesRecyclerView.setLayoutManager(layoutManager);
        
        // Modern RecyclerView optimizations
        allRecipesRecyclerView.setItemViewCacheSize(20);
        allRecipesRecyclerView.setHasFixedSize(true);
        
        // Enable view recycling
        allRecipesRecyclerView.getRecycledViewPool().setMaxRecycledViews(0, 20);
        
        adapter = new RecipeAdapter(filteredRecipes, true, recipe -> {
            Bundle bundle = new Bundle();
            bundle.putSerializable("recipe", recipe);
            try {
                Navigation.findNavController(view).navigate(R.id.action_allRecipesFragment_to_recipeDetailFragment, bundle);
            } catch (IllegalArgumentException e) {
                Log.e(TAG, "Navigation error: " + e.getMessage());
                Toast.makeText(getContext(), "Navigation failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        // Add long press listener for delete and edit
        adapter.setOnRecipeLongClickListener((recipe, view1) -> {
            if ("recentlyAdded".equals(section)) {
                showRecipeOptionsDialog(recipe, view1);
            }
        });

        allRecipesRecyclerView.setAdapter(adapter);

        // Set up scroll listener for pagination
        allRecipesRecyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                GridLayoutManager layoutManager = (GridLayoutManager) recyclerView.getLayoutManager();
                int visibleItemCount = layoutManager.getChildCount();
                int totalItemCount = layoutManager.getItemCount();
                int firstVisibleItemPosition = layoutManager.findFirstVisibleItemPosition();

                if (!isLoading && hasMoreData) {
                    if ((visibleItemCount + firstVisibleItemPosition) >= totalItemCount
                            && firstVisibleItemPosition >= 0) {
                        loadMoreRecipes();
                        isLoading = true;
                    }
                }
            }
        });

        // Load initial data
        loadInitialData();

        // Set up real-time listener for new recipes
        setupRealtimeListener();

        return view;
    }

    private void loadInitialData() {
        if (isLoading) return;
        isLoading = true;

        Query query = recipesRef.child(section)
                .orderByKey()
                .limitToFirst(PAGE_SIZE);

        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                isFirstLoad = true;
                processDataSnapshot(snapshot);
                isFirstLoad = false;
                isLoading = false;
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Log.e(TAG, "Failed to load initial data: " + error.getMessage());
                isLoading = false;
            }
        });
    }

    private void processDataSnapshot(DataSnapshot snapshot) {
        if (isFirstLoad) {
            allRecipes.clear();
        }
        
        // Create a Map to track unique recipes by title
        Map<String, Recipe> uniqueRecipes = new HashMap<>();
        
        for (DataSnapshot data : snapshot.getChildren()) {
            Recipe recipe = data.getValue(Recipe.class);
            if (recipe != null) {
                String title = recipe.getTitle().toLowerCase().trim();
                if (!uniqueRecipes.containsKey(title)) {
                    recipe.setFirebaseKey(data.getKey());
                    uniqueRecipes.put(title, recipe);
                    lastLoadedKey = data.getKey();
                } else {
                    // If duplicate found, remove it from Firebase
                    data.getRef().removeValue();
                    Log.d(TAG, "Removed duplicate recipe: " + recipe.getTitle());
                }
            }
        }
        
        // Add unique recipes to the list
        allRecipes.addAll(uniqueRecipes.values());
        hasMoreData = snapshot.getChildrenCount() >= PAGE_SIZE;
        filterRecipes();
    }

    private void loadMoreRecipes() {
        if (!hasMoreData || isLoading) return;

        Query query = recipesRef.child(section)
                .orderByKey()
                .startAfter(lastLoadedKey)
                .limitToFirst(PAGE_SIZE);

        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (snapshot.getChildrenCount() > 0) {
                    // Create a Map to track unique recipes by title
                    Map<String, Recipe> uniqueRecipes = new HashMap<>();
                    
                    for (DataSnapshot data : snapshot.getChildren()) {
                        Recipe recipe = data.getValue(Recipe.class);
                        if (recipe != null) {
                            String title = recipe.getTitle().toLowerCase().trim();
                            if (!uniqueRecipes.containsKey(title)) {
                                recipe.setFirebaseKey(data.getKey());
                                uniqueRecipes.put(title, recipe);
                                lastLoadedKey = data.getKey();
                            } else {
                                // If duplicate found, remove it from Firebase
                                data.getRef().removeValue();
                                Log.d(TAG, "Removed duplicate recipe: " + recipe.getTitle());
                            }
                        }
                    }
                    
                    // Add unique recipes to the list
                    allRecipes.addAll(uniqueRecipes.values());
                    hasMoreData = snapshot.getChildrenCount() >= PAGE_SIZE;
                    filterRecipes();
                } else {
                    hasMoreData = false;
                }
                isLoading = false;
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Log.e(TAG, "Failed to load more recipes: " + error.getMessage());
                isLoading = false;
            }
        });
    }

    private void setupRealtimeListener() {
        // Remove any existing listener
        if (recipesListener != null) {
            recipesRef.child(section).removeEventListener(recipesListener);
        }

        // Set up new real-time listener
        recipesListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                // Process the new data
                processDataSnapshot(snapshot);
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Log.e(TAG, "Failed to load recipes: " + error.getMessage());
                Toast.makeText(getContext(), "Failed to load recipes: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        // Add the listener to the section reference
        recipesRef.child(section).addValueEventListener(recipesListener);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Remove the listener when the fragment is destroyed
        if (recipesListener != null) {
            recipesRef.child(section).removeEventListener(recipesListener);
        }
    }

    private void filterRecipes() {
        filteredRecipes.clear();
        searchQuery = searchQuery != null ? searchQuery.toLowerCase().trim() : "";
        selectedCategory = selectedCategory != null ? selectedCategory.trim() : "All";

        for (Recipe recipe : allRecipes) {
            String recipeTitle = recipe.getTitle() != null ? recipe.getTitle().toLowerCase() : "";
            String recipeCategory = recipe.getCategory() != null ? recipe.getCategory().trim() : "";

            boolean matchesQuery = searchQuery.isEmpty() || recipeTitle.contains(searchQuery);
            boolean matchesCategory = selectedCategory.equals("All") || recipeCategory.equalsIgnoreCase(selectedCategory);

            if (matchesQuery && matchesCategory) {
                filteredRecipes.add(recipe);
            }
        }

        adapter.notifyDataSetChanged();
    }

    private void showRecipeOptionsDialog(Recipe recipe, View view) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(getContext());
        builder.setTitle("Recipe Options")
                .setItems(new CharSequence[]{"Edit", "Delete"}, (dialog, which) -> {
                    if (which == 0) {
                        // Edit option
                        showEditRecipeDialog(recipe);
                    } else if (which == 1) {
                        // Delete option
                        showDeleteConfirmationDialog(recipe);
                    }
                })
                .show();
    }

    private void showDeleteConfirmationDialog(Recipe recipe) {
        new android.app.AlertDialog.Builder(getContext())
                .setTitle("Delete Recipe")
                .setMessage("Are you sure you want to delete this recipe?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    deleteRecipe(recipe);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteRecipe(Recipe recipe) {
        if (recipe.getFirebaseKey() != null) {
            // Remove from local list immediately for better UX
            allRecipes.removeIf(r -> r.getFirebaseKey().equals(recipe.getFirebaseKey()));
            filterRecipes();
            
            // Then remove from Firebase
            recipesRef.child(section).child(recipe.getFirebaseKey()).removeValue()
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(getContext(), "Recipe deleted successfully", Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> {
                        // If deletion fails, reload the data
                        Toast.makeText(getContext(), "Failed to delete recipe: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        loadInitialData();
                    });
        }
    }

    private void showEditRecipeDialog(Recipe recipe) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(getContext());
        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_create_recipe, null);
        
        // Make the dialog scrollable
        ScrollView scrollView = new ScrollView(getContext());
        scrollView.addView(dialogView);
        builder.setView(scrollView);

        EditText titleEditText = dialogView.findViewById(R.id.titleEditText);
        EditText imageUrlEditText = dialogView.findViewById(R.id.imageUrlEditText);
        EditText timeEditText = dialogView.findViewById(R.id.timeEditText);
        Spinner categorySpinner = dialogView.findViewById(R.id.categorySpinner);
        EditText ingredientsEditText = dialogView.findViewById(R.id.ingredientsEditText);
        EditText instructionsEditText = dialogView.findViewById(R.id.instructionsEditText);

        // Set current values
        titleEditText.setText(recipe.getTitle());
        imageUrlEditText.setText(recipe.getImageUrl());
        timeEditText.setText(recipe.getTime());
        instructionsEditText.setText(recipe.getInstructions());

        // Set up category spinner
        Set<String> categoryNames = new HashSet<>();
        categoryNames.add("All");
        categoryNames.add("Main Dish");
        categoryNames.add("Salad");
        categoryNames.add("Dessert");
        List<String> uniqueCategoryNames = new ArrayList<>(categoryNames);
        ArrayAdapter<String> categoryAdapter = new ArrayAdapter<>(getContext(), 
            android.R.layout.simple_spinner_item, uniqueCategoryNames);
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(categoryAdapter);
        
        // Set current category
        int categoryPosition = uniqueCategoryNames.indexOf(recipe.getCategory());
        if (categoryPosition >= 0) {
            categorySpinner.setSelection(categoryPosition);
        }

        // Set up ingredients
        StringBuilder ingredientsString = new StringBuilder();
        for (Ingredient ing : recipe.getIngredients().values()) {
            ingredientsString.append(ing.getName())
                    .append(",")
                    .append(ing.getQuantity())
                    .append(",")
                    .append(ing.getUnit())
                    .append("\n");
        }
        ingredientsEditText.setText(ingredientsString.toString().trim());

        builder.setTitle("Edit Recipe")
                .setPositiveButton("Save", (dialog, which) -> {
                    String title = titleEditText.getText().toString().trim();
                    String imageUrl = imageUrlEditText.getText().toString().trim();
                    String time = timeEditText.getText().toString().trim();
                    String selectedCategory = categorySpinner.getSelectedItem().toString();
                    String ingredientsText = ingredientsEditText.getText().toString().trim();
                    String instructions = instructionsEditText.getText().toString().trim();

                    if (title.isEmpty() || imageUrl.isEmpty() || time.isEmpty() || 
                        ingredientsText.isEmpty() || instructions.isEmpty()) {
                        Toast.makeText(getContext(), "All fields are required", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    HashMap<String, Ingredient> ingredients = new HashMap<>();
                    String[] lines = ingredientsText.split("\n");
                    for (int i = 0; i < lines.length; i++) {
                        String[] parts = lines[i].split(",");
                        if (parts.length == 3) {
                            ingredients.put("ing" + i, new Ingredient(
                                parts[0].trim(), 
                                parts[1].trim(), 
                                parts[2].trim()
                            ));
                        }
                    }

                    Recipe updatedRecipe = new Recipe(title, imageUrl, time, selectedCategory, ingredients, instructions);
                    updateRecipe(recipe.getFirebaseKey(), updatedRecipe);
                })
                .setNegativeButton("Cancel", null);

        builder.create().show();
    }

    private void updateRecipe(String recipeKey, Recipe updatedRecipe) {
        if (recipeKey != null) {
            recipesRef.child(section).child(recipeKey).setValue(updatedRecipe)
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(getContext(), "Recipe updated successfully", Toast.LENGTH_SHORT).show();
                        // Refresh the list
                        loadInitialData();
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(getContext(), "Failed to update recipe: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        }
    }
}