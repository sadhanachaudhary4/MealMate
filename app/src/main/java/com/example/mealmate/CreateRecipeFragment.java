package com.example.mealmate;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import java.util.HashMap;

public class CreateRecipeFragment extends Fragment {
    private EditText titleEditText;
    private EditText imageUrlEditText;
    private EditText timeEditText;
    private Spinner categorySpinner;
    private EditText ingredientsEditText;
    private EditText instructionsEditText;
    private static final int PICK_IMAGE_REQUEST = 1;
    private Uri selectedImageUri;
    private Button selectImageButton;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_create_recipe, container, false);
        
        // Initialize views
        titleEditText = view.findViewById(R.id.titleEditText);
        imageUrlEditText = view.findViewById(R.id.imageUrlEditText);
        timeEditText = view.findViewById(R.id.timeEditText);
        categorySpinner = view.findViewById(R.id.categorySpinner);
        ingredientsEditText = view.findViewById(R.id.ingredientsEditText);
        instructionsEditText = view.findViewById(R.id.instructionsEditText);
        selectImageButton = view.findViewById(R.id.selectImageButton);

        // Set up category spinner
        String[] categories = {"Main Dish", "Appetizer", "Salad", "Soup", "Dessert", "Beverage", "Other"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(getContext(), 
            android.R.layout.simple_spinner_item, categories);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(adapter);

        // Set up image selection button
        selectImageButton.setOnClickListener(v -> openImagePicker());

        // Set up save button
        view.findViewById(R.id.saveButton).setOnClickListener(v -> saveRecipe());

        return view;
    }

    private void openImagePicker() {
        Intent intent = new Intent();
        intent.setType("image/*");
        intent.setAction(Intent.ACTION_GET_CONTENT);
        startActivityForResult(Intent.createChooser(intent, "Select Picture"), PICK_IMAGE_REQUEST);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
            selectedImageUri = data.getData();
            imageUrlEditText.setText(selectedImageUri.toString());
        }
    }

    private void saveRecipe() {
        String title = titleEditText.getText().toString().trim();
        String time = timeEditText.getText().toString().trim();
        String selectedCategory = categorySpinner.getSelectedItem().toString();
        String ingredientsText = ingredientsEditText.getText().toString().trim();
        String instructions = instructionsEditText.getText().toString().trim();

        if (title.isEmpty() || time.isEmpty() || 
            ingredientsText.isEmpty() || instructions.isEmpty()) {
            Toast.makeText(getContext(), "All fields are required", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check for duplicate recipe before saving
        DatabaseReference recipesRef = FirebaseDatabase.getInstance().getReference("mealmate1/recipes/recentlyAdded");
        Query query = recipesRef.orderByChild("title").equalTo(title.toLowerCase().trim());
        
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    // Recipe with same title already exists
                    Toast.makeText(getContext(), "A recipe with this title already exists", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                // No duplicate found, proceed with saving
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

                // If an image was selected from gallery, upload it first
                if (selectedImageUri != null) {
                    uploadImageAndSaveRecipe(selectedImageUri, title, time, selectedCategory, ingredients, instructions);
                } else {
                    // Save recipe with the provided image URL
                    Recipe recipe = new Recipe(title, imageUrlEditText.getText().toString().trim(), time, selectedCategory, ingredients, instructions);
                    saveRecipeToFirebase(recipe);
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(getContext(), "Error checking for duplicates: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void uploadImageAndSaveRecipe(Uri imageUri, String title, String time, String category, HashMap<String, Ingredient> ingredients, String instructions) {
        // Create a storage reference
        StorageReference storageRef = FirebaseStorage.getInstance().getReference();
        String imageFileName = "recipe_images/" + System.currentTimeMillis() + ".jpg";
        StorageReference imageRef = storageRef.child(imageFileName);

        // Upload the image
        imageRef.putFile(imageUri)
                .addOnSuccessListener(taskSnapshot -> {
                    // Get the download URL
                    imageRef.getDownloadUrl()
                            .addOnSuccessListener(uri -> {
                                // Create and save recipe with the uploaded image URL
                                Recipe recipe = new Recipe(title, uri.toString(), time, category, ingredients, instructions);
                                saveRecipeToFirebase(recipe);
                            })
                            .addOnFailureListener(e -> {
                                Toast.makeText(getContext(), "Failed to get image URL: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(getContext(), "Failed to upload image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void saveRecipeToFirebase(Recipe recipe) {
        // Use transaction to ensure atomic operation
        DatabaseReference recipesRef = FirebaseDatabase.getInstance().getReference("mealmate1/recipes/recentlyAdded");
        String recipeKey = recipesRef.push().getKey();
        recipe.setFirebaseKey(recipeKey);

        recipesRef.child(recipeKey).setValue(recipe)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(getContext(), "Recipe saved successfully", Toast.LENGTH_SHORT).show();
                    Navigation.findNavController(requireView()).navigateUp();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(getContext(), "Failed to save recipe: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
} 