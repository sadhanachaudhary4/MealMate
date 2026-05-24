package com.example.mealmate;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class RecipeDetailFragment extends Fragment {

    private static final String TAG = "RecipeDetailFragment";
    private Recipe recipe;
    private DatabaseReference favoritesRef;
    private ImageView favoriteIcon;
    private String userId;
    private Button addToGroceryButton;
    private ValueEventListener favoriteListener; // To remove the listener on destroy
    private ImageButton moreOptionsButton;
    private DatabaseReference recipesRef;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            recipe = (Recipe) getArguments().getSerializable("recipe");
        }
        userId = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
        if (userId == null) {
            Log.e(TAG, "User is not authenticated");
            Toast.makeText(getContext(), "Please sign in to view recipe details", Toast.LENGTH_LONG).show();
            return;
        }
        favoritesRef = FirebaseDatabase.getInstance().getReference("mealmate1/users/" + userId + "/favoriteRecipes");
        recipesRef = FirebaseDatabase.getInstance().getReference("mealmate1/recipes");
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_recipe_detail, container, false);

        if (recipe == null) {
            Toast.makeText(getContext(), "Recipe not found", Toast.LENGTH_SHORT).show();
            return view;
        }

        ImageView recipeImageView = view.findViewById(R.id.recipeImageView);
        TextView recipeTitle = view.findViewById(R.id.recipeTitle);
        TextView recipeTime = view.findViewById(R.id.recipeTime);
        TextView recipeIngredients = view.findViewById(R.id.recipeIngredients);
        TextView recipeInstructions = view.findViewById(R.id.recipeInstructions);
        Button addToMealButton = view.findViewById(R.id.addToMealButton);
        addToGroceryButton = view.findViewById(R.id.addToGroceryButton);
        favoriteIcon = view.findViewById(R.id.favoriteIcon);
        moreOptionsButton = view.findViewById(R.id.moreOptionsButton);

        Glide.with(this)
                .load(recipe.getImageUrl())
                .thumbnail(0.25f)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .placeholder(R.drawable.placeholder_image)
                .error(R.drawable.error_image)
                .into(recipeImageView);

        recipeTitle.setText(recipe.getTitle() != null ? recipe.getTitle() : "Untitled Recipe");
        recipeTime.setText(recipe.getTime() != null ? recipe.getTime() : "N/A");

        StringBuilder ingredientsText = new StringBuilder();
        if (recipe.getIngredients() != null) {
            for (Ingredient ing : recipe.getIngredients().values()) {
                if (ing != null) {
                    String name = ing.getName() != null ? ing.getName() : "Unknown";
                    String quantity = ing.getQuantity() != null ? ing.getQuantity() : "0";
                    String unit = ing.getUnit() != null ? ing.getUnit() : "";
                    ingredientsText.append(name).append(" - ").append(quantity).append(" ").append(unit).append("\n");
                }
            }
        }
        recipeIngredients.setText(ingredientsText.length() > 0 ? ingredientsText.toString().trim() : "No ingredients available");

        recipeInstructions.setText(recipe.getInstructions() != null ? recipe.getInstructions() : "No instructions available");

        // Set up real-time listener for favorite status
        String recipeId = recipe.getFirebaseKey() != null ? recipe.getFirebaseKey() : recipe.getTitle();
        favoriteListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    favoriteIcon.setImageResource(R.drawable.favorite_filled);
                } else {
                    favoriteIcon.setImageResource(R.drawable.outline_favorite_border_24);
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(getContext(), "Failed to check favorite status: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };
        favoritesRef.child(recipeId).addValueEventListener(favoriteListener);

        favoriteIcon.setOnClickListener(v -> toggleFavorite());

        addToMealButton.setOnClickListener(v -> showAddToMealPlanDialog());

        addToGroceryButton.setOnClickListener(v -> {
            addToGroceryButton.setEnabled(false);
            GroceryListFragment.addRecipeToGroceryList(recipe, userId, (error, ref) -> {
                if (error != null) {
                    Log.e(TAG, "Failed to add to Grocery List: " + error.getMessage());
                    Toast.makeText(getContext(), "Failed to add to Grocery List: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                } else {
                    Log.d(TAG, "Successfully added to Grocery List");
                    Toast.makeText(getContext(), "Added to Grocery List", Toast.LENGTH_SHORT).show();
                    // Navigate to GroceryListFragment
                    NavController navController = Navigation.findNavController(v);
                    navController.navigate(R.id.action_recipeDetailFragment_to_groceryListFragment);
                }
                addToGroceryButton.setEnabled(true);
            });
        });

        setupMoreOptionsButton();

        return view;
    }

    private void setupMoreOptionsButton() {
        // Only show options for recently added recipes
        if (recipe != null && recipe.getFirebaseKey() != null) {
            moreOptionsButton.setVisibility(View.VISIBLE);
            moreOptionsButton.setOnClickListener(v -> showOptionsMenu());
        } else {
            moreOptionsButton.setVisibility(View.GONE);
        }
    }

    private void showOptionsMenu() {
        PopupMenu popup = new PopupMenu(requireContext(), moreOptionsButton);
        popup.getMenuInflater().inflate(R.menu.recipe_options_menu, popup.getMenu());

        popup.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.action_edit) {
                showEditDialog();
            } else if (itemId == R.id.action_delete) {
                showDeleteConfirmationDialog();
            }
            return true;
        });

        popup.show();
    }

    private void showEditDialog() {
        // Determine if this is an imported or created recipe
        boolean isImported = recipe.getFirebaseKey().startsWith("imported_");
        int layoutResId = isImported ? R.layout.dialog_import_recipe : R.layout.dialog_create_recipe;

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(requireContext());
        View dialogView = LayoutInflater.from(requireContext()).inflate(layoutResId, null);
        
        // Make the dialog scrollable
        ScrollView scrollView = new ScrollView(requireContext());
        scrollView.addView(dialogView);
        builder.setView(scrollView);

        // Initialize views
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
        categoryNames.add("Main Dish");
        categoryNames.add("Salad");
        categoryNames.add("Dessert");
        List<String> uniqueCategoryNames = new ArrayList<>(categoryNames);
        ArrayAdapter<String> categoryAdapter = new ArrayAdapter<>(requireContext(), 
            android.R.layout.simple_spinner_item, uniqueCategoryNames);
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(categoryAdapter);
        
        // Set current category
        int categoryPosition = uniqueCategoryNames.indexOf(recipe.getCategory());
        if (categoryPosition >= 0) {
            categorySpinner.setSelection(categoryPosition);
        }

        // Set up ingredients with null check
        StringBuilder ingredientsString = new StringBuilder();
        if (recipe.getIngredients() != null) {
            for (Ingredient ing : recipe.getIngredients().values()) {
                if (ing != null) {
                    ingredientsString.append(ing.getName())
                            .append(",")
                            .append(ing.getQuantity())
                            .append(",")
                            .append(ing.getUnit())
                            .append("\n");
                }
            }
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
                        Toast.makeText(requireContext(), "All fields are required", Toast.LENGTH_SHORT).show();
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
                    updateRecipe(updatedRecipe);
                })
                .setNegativeButton("Cancel", null);

        builder.create().show();
    }

    private void showDeleteConfirmationDialog() {
        new android.app.AlertDialog.Builder(requireContext())
                .setTitle("Delete Recipe")
                .setMessage("Are you sure you want to delete this recipe?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    deleteRecipe();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updateRecipe(Recipe updatedRecipe) {
        if (recipe.getFirebaseKey() != null) {
            recipesRef.child("recentlyAdded").child(recipe.getFirebaseKey()).setValue(updatedRecipe)
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(requireContext(), "Recipe updated successfully", Toast.LENGTH_SHORT).show();
                        // Update local recipe object
                        recipe = updatedRecipe;
                        // Refresh the view
                        requireView().post(() -> {
                            TextView titleTextView = requireView().findViewById(R.id.recipeTitle);
                            TextView timeTextView = requireView().findViewById(R.id.recipeTime);
                            ImageView recipeImageView = requireView().findViewById(R.id.recipeImageView);

                            titleTextView.setText(recipe.getTitle());
                            timeTextView.setText(recipe.getTime());

                            Glide.with(this)
                                    .load(recipe.getImageUrl())
                                    .placeholder(R.drawable.placeholder_image)
                                    .error(R.drawable.error_image)
                                    .into(recipeImageView);
                        });
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(requireContext(), "Failed to update recipe: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        }
    }

    private void deleteRecipe() {
        if (recipe.getFirebaseKey() != null) {
            recipesRef.child("recentlyAdded").child(recipe.getFirebaseKey()).removeValue()
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(requireContext(), "Recipe deleted successfully", Toast.LENGTH_SHORT).show();
                        // Navigate back
                        Navigation.findNavController(requireView()).navigateUp();
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(requireContext(), "Failed to delete recipe: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        }
    }

    private void showAddToMealPlanDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(getContext());
        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_add_to_meal_plan, null);
        builder.setView(dialogView);

        Spinner daySpinner = dialogView.findViewById(R.id.daySpinner);
        ArrayAdapter<CharSequence> dayAdapter = ArrayAdapter.createFromResource(getContext(),
                R.array.days_of_week, android.R.layout.simple_spinner_item);
        dayAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        daySpinner.setAdapter(dayAdapter);

        builder.setTitle("Add to Meal Plan")
                .setPositiveButton("Add", (dialog, which) -> {
                    String selectedDay = daySpinner.getSelectedItem().toString();
                    if (selectedDay.equals("Select Day")) {
                        Toast.makeText(getContext(), "Please select a day", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    MealPlanFragment.addRecipeToMealPlan(recipe, selectedDay, userId, (error, ref) -> {
                        if (error != null) {
                            Log.e(TAG, "Failed to add to Meal Plan: " + error.getMessage());
                            Toast.makeText(getContext(), "Failed to add to Meal Plan: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        } else {
                            Log.d(TAG, "Successfully added to " + selectedDay + "'s Meal Plan");
                            Toast.makeText(getContext(), "Added to " + selectedDay + "'s Meal Plan", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null);

        builder.create().show();
    }

    private void toggleFavorite() {
        String recipeId = recipe.getFirebaseKey() != null ? recipe.getFirebaseKey() : recipe.getTitle();
        favoriteIcon.setEnabled(false);
        favoritesRef.child(recipeId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    favoritesRef.child(recipeId).removeValue((error, ref) -> {
                        if (error != null) {
                            Toast.makeText(getContext(), "Failed to remove from favorites: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(getContext(), "Removed from favorites", Toast.LENGTH_SHORT).show();
                        }
                        favoriteIcon.setEnabled(true);
                    });
                } else {
                    favoritesRef.child(recipeId).setValue(recipe, (error, ref) -> {
                        if (error != null) {
                            Toast.makeText(getContext(), "Failed to add to favorites: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(getContext(), "Added to favorites", Toast.LENGTH_SHORT).show();
                        }
                        favoriteIcon.setEnabled(true);
                    });
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(getContext(), "Failed to toggle favorite: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                favoriteIcon.setEnabled(true);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Remove the ValueEventListener to prevent memory leaks
        if (favoriteListener != null) {
            String recipeId = recipe.getFirebaseKey() != null ? recipe.getFirebaseKey() : recipe.getTitle();
            favoritesRef.child(recipeId).removeEventListener(favoriteListener);
        }
    }
}