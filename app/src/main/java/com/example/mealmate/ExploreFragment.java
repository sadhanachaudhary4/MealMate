package com.example.mealmate;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.squareup.picasso.Picasso;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

public class ExploreFragment extends Fragment implements CategoryAdapter.OnCategoryClickListener {

    private static final String TAG = "ExploreFragment";
    private RecyclerView categoryRecyclerView, recentlyAddedRecyclerView, exploreRecyclerView;
    private EditText searchBar;
    private TextView viewAllRecent, viewAllExplore;
    private FloatingActionButton fab;
    private ImageView favoriteButton;
    private DatabaseReference recipesRef;
    private ValueEventListener predefinedRecipesListener, recentRecipesListener; // Track listeners
    private List<Category> categories = new ArrayList<>();
    private List<Recipe> originalRecipes = new ArrayList<>(); // Store the unfiltered list for explore section
    private List<Recipe> allRecipes = new ArrayList<>(); // Filtered list for the explore section
    private List<Recipe> originalRecentRecipes = new ArrayList<>(); // Store the unfiltered list for recent section
    private List<Recipe> recentRecipes = new ArrayList<>(); // Filtered list for the recent section
    private RecipeAdapter recentAdapter, exploreAdapter;
    private CategoryAdapter categoryAdapter;
    private Uri selectedImageUri;
    private ActivityResultLauncher<Intent> imagePickerLauncher;
    private String selectedCategory = "All";
    private ExecutorService executorService;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.d(TAG, "onCreate called");
        imagePickerLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                selectedImageUri = result.getData().getData();
            }
        });
        // Initialize ExecutorService, ensuring it's not shut down from a previous instance
        if (executorService == null || executorService.isShutdown()) {
            executorService = Executors.newFixedThreadPool(2); // Thread pool for background tasks
            Log.d(TAG, "Initialized ExecutorService");
        }
        recipesRef = FirebaseDatabase.getInstance().getReference("mealmate1/recipes");
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        Log.d(TAG, "onCreateView called");
        View view = inflater.inflate(R.layout.fragment_explore, container, false);

        searchBar = view.findViewById(R.id.searchBar);
        categoryRecyclerView = view.findViewById(R.id.categoryRecyclerView);
        recentlyAddedRecyclerView = view.findViewById(R.id.recentlyAddedRecyclerView);
        exploreRecyclerView = view.findViewById(R.id.exploreRecyclerView);
        viewAllRecent = view.findViewById(R.id.viewAllRecent);
        viewAllExplore = view.findViewById(R.id.viewAllExplore);
        fab = view.findViewById(R.id.fab);
        favoriteButton = view.findViewById(R.id.favoriteButton);

        // Center the FAB icon
        fab.setScaleType(ImageView.ScaleType.CENTER);
        fab.setPadding(0, 0, 0, 0);

        // Setup RecyclerViews
        categoryRecyclerView.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        recentlyAddedRecyclerView.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        exploreRecyclerView.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));

        recentAdapter = new RecipeAdapter(recentRecipes, true, recipe -> {
            Bundle bundle = new Bundle();
            bundle.putSerializable("recipe", recipe);
            Navigation.findNavController(view).navigate(R.id.action_exploreFragment_to_recipeDetailFragment, bundle);
        });
        exploreAdapter = new RecipeAdapter(allRecipes, true, recipe -> {
            Bundle bundle = new Bundle();
            bundle.putSerializable("recipe", recipe);
            Navigation.findNavController(view).navigate(R.id.action_exploreFragment_to_recipeDetailFragment, bundle);
        });
        recentlyAddedRecyclerView.setAdapter(recentAdapter);
        exploreRecyclerView.setAdapter(exploreAdapter);

        // Setup categories (ensure no duplicates)
        Set<String> categoryNames = new LinkedHashSet<>();
        categoryNames.add("All");
        categoryNames.add("Main Dish");
        categoryNames.add("Salad");
        categoryNames.add("Dessert");

        categories.clear();
        for (String name : categoryNames) {
            String imageUrl;
            switch (name) {
                case "Main Dish":
                    imageUrl = "https://www.southernliving.com/thmb/8Kws1wK_HFLC9O7yIdXGOJCVoJQ=/750x0/filters:no_upscale():max_bytes(150000):strip_icc():format(webp)/2548301_QFSHe_646_0_0_0-fbd2a27e126942c8b33dbc3d696b0501.jpg";
                    break;
                case "Salad":
                    imageUrl = "https://images.unsplash.com/photo-1607532941433-304659e8198a";
                    break;
                case "Dessert":
                    imageUrl = "https://polarpuffs-cakes.com/page/wp-content/uploads/2023/05/restaurant-inspired-dessert-plating-ideas-to-try-at-home.jpg";
                    break;
                default:
                    imageUrl = "https://images.healtheries.beingbui.lt/NZ/wp-content/uploads/2020/02/22223658/what-a-healthy-meal-looks-like.jpg";
                    break;
            }
            categories.add(new Category(name, imageUrl));
        }
        categoryAdapter = new CategoryAdapter(categories, this);
        categoryRecyclerView.setAdapter(categoryAdapter);

        // Search bar functionality
        searchBar.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterRecipes(s.toString(), selectedCategory);
            }
            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });

        // Handle Enter key for search and hide keyboard
        searchBar.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH ||
                    (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                filterRecipes(searchBar.getText().toString(), selectedCategory);
                // Hide the keyboard
                InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
                }
                return true;
            }
            return false;
        });

        // View All click listeners
        viewAllRecent.setOnClickListener(v -> {
            Bundle bundle = new Bundle();
            bundle.putString("section", "recentlyAdded");
            bundle.putString("searchQuery", searchBar.getText().toString());
            bundle.putString("selectedCategory", selectedCategory);
            Navigation.findNavController(view).navigate(R.id.action_exploreFragment_to_allRecipesFragment, bundle);
        });

        viewAllExplore.setOnClickListener(v -> {
            Bundle bundle = new Bundle();
            bundle.putString("section", "predefined");
            bundle.putString("searchQuery", searchBar.getText().toString());
            bundle.putString("selectedCategory", selectedCategory);
            Navigation.findNavController(view).navigate(R.id.action_exploreFragment_to_allRecipesFragment, bundle);
        });

        fab.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(getContext(), fab);
            popup.inflate(R.menu.fab_menu);
            popup.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == R.id.import_recipe) {
                    showImportRecipeDialog();
                } else if (item.getItemId() == R.id.create_recipe) {
                    showCreateRecipeDialog();
                }
                return true;
            });
            popup.show();
        });

        favoriteButton.setOnClickListener(v -> {
            Navigation.findNavController(view).navigate(R.id.action_exploreFragment_to_favoriteFragment);
        });

        return view;
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Log.d(TAG, "onViewCreated called");
        loadRecipes();
    }

    @Override
    public void onResume() {
        super.onResume();
        Log.d(TAG, "onResume called");
        loadRecipes();
    }

    @Override
    public void onStop() {
        super.onStop();
        Log.d(TAG, "onStop called");
        // Remove listeners to prevent them from firing when the fragment is not attached
        if (predefinedRecipesListener != null) {
            recipesRef.child("predefined").removeEventListener(predefinedRecipesListener);
            Log.d(TAG, "Removed predefined recipes listener");
        }
        if (recentRecipesListener != null) {
            recipesRef.child("recentlyAdded").removeEventListener(recentRecipesListener);
            Log.d(TAG, "Removed recent recipes listener");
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
        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdown();
            Log.d(TAG, "Shut down ExecutorService");
        }
    }

    private void loadRecipes() {
        // Load predefined recipes
        executorService.execute(() -> {
            predefinedRecipesListener = new ValueEventListener() {
                @Override
                public void onDataChange(DataSnapshot snapshot) {
                    List<Recipe> tempRecipes = new ArrayList<>();
                    for (DataSnapshot data : snapshot.getChildren()) {
                        Recipe recipe = data.getValue(Recipe.class);
                        if (recipe != null) {
                            recipe.setFirebaseKey(data.getKey());
                            tempRecipes.add(recipe);
                        }
                    }
                    // Update UI only if the fragment is attached to an activity
                    if (getActivity() != null && isAdded()) {
                        getActivity().runOnUiThread(() -> {
                            originalRecipes.clear();
                            originalRecipes.addAll(tempRecipes); // Store the unfiltered list
                            // Apply the current filter after loading recipes
                            filterRecipes(searchBar.getText().toString(), selectedCategory);
                            Log.d(TAG, "Loaded " + originalRecipes.size() + " predefined recipes");
                        });
                    } else {
                        Log.w(TAG, "Fragment is not attached, skipping predefined recipes UI update");
                    }
                }

                @Override
                public void onCancelled(DatabaseError error) {
                    if (getActivity() != null && isAdded()) {
                        getActivity().runOnUiThread(() -> {
                            Toast.makeText(getContext(), "Failed to load recipes: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        });
                    } else {
                        Log.w(TAG, "Fragment is not attached, skipping predefined recipes error toast");
                    }
                }
            };
            recipesRef.child("predefined").addListenerForSingleValueEvent(predefinedRecipesListener);
        });

        // Load recently added recipes
        executorService.execute(() -> {
            recentRecipesListener = new ValueEventListener() {
                @Override
                public void onDataChange(DataSnapshot snapshot) {
                    List<Recipe> tempRecipes = new ArrayList<>();
                    for (DataSnapshot data : snapshot.getChildren()) {
                        Recipe recipe = data.getValue(Recipe.class);
                        if (recipe != null) {
                            recipe.setFirebaseKey(data.getKey());
                            tempRecipes.add(recipe);
                        }
                    }
                    // Update UI only if the fragment is attached to an activity
                    if (getActivity() != null && isAdded()) {
                        getActivity().runOnUiThread(() -> {
                            originalRecentRecipes.clear();
                            originalRecentRecipes.addAll(tempRecipes); // Store the unfiltered list
                            // Apply the current filter after loading recipes
                            filterRecipes(searchBar.getText().toString(), selectedCategory);
                            Log.d(TAG, "Loaded " + originalRecentRecipes.size() + " recently added recipes");
                        });
                    } else {
                        Log.w(TAG, "Fragment is not attached, skipping recent recipes UI update");
                    }
                }

                @Override
                public void onCancelled(DatabaseError error) {
                    if (getActivity() != null && isAdded()) {
                        getActivity().runOnUiThread(() -> {
                            Toast.makeText(getContext(), "Failed to load recent recipes: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        });
                    } else {
                        Log.w(TAG, "Fragment is not attached, skipping recent recipes error toast");
                    }
                }
            };
            recipesRef.child("recentlyAdded").addListenerForSingleValueEvent(recentRecipesListener);
        });
    }

    private void filterRecipes(String query, String category) {
        // Filter for explore section
        List<Recipe> filteredExplore = new ArrayList<>();
        query = query != null ? query.toLowerCase().trim() : ""; // Handle null query
        category = category != null ? category.trim() : "All"; // Handle null category

        Log.d(TAG, "Filtering recipes with query: " + query + ", category: " + category);

        for (Recipe recipe : originalRecipes) {
            // Handle null title
            String recipeTitle = recipe.getTitle() != null ? recipe.getTitle().toLowerCase() : "";
            String recipeCategory = recipe.getCategory() != null ? recipe.getCategory().trim() : "";

            boolean matchesQuery = query.isEmpty() || recipeTitle.contains(query);
            boolean matchesCategory = category.equals("All") || recipeCategory.equalsIgnoreCase(category);

            if (matchesQuery && matchesCategory) {
                filteredExplore.add(recipe);
            }
        }

        // Filter for recent section
        List<Recipe> filteredRecent = new ArrayList<>();
        for (Recipe recipe : originalRecentRecipes) {
            String recipeTitle = recipe.getTitle() != null ? recipe.getTitle().toLowerCase() : "";
            String recipeCategory = recipe.getCategory() != null ? recipe.getCategory().trim() : "";

            boolean matchesQuery = query.isEmpty() || recipeTitle.contains(query);
            boolean matchesCategory = category.equals("All") || recipeCategory.equalsIgnoreCase(category);

            if (matchesQuery && matchesCategory) {
                filteredRecent.add(recipe);
            }
        }

        Log.d(TAG, "Filtered " + filteredExplore.size() + " explore recipes and " + filteredRecent.size() + " recent recipes");

        // Update both adapters
        allRecipes.clear();
        allRecipes.addAll(filteredExplore);
        exploreAdapter.notifyDataSetChanged();

        recentRecipes.clear();
        recentRecipes.addAll(filteredRecent);
        recentAdapter.notifyDataSetChanged();
    }

    @Override
    public void onCategoryClick(String category) {
        selectedCategory = category;
        Log.d(TAG, "Category clicked: " + category);
        filterRecipes(searchBar.getText().toString(), category);
    }

    private void showImportRecipeDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(getContext());
        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_import_recipe, null);
        builder.setView(dialogView);

        EditText urlEditText = dialogView.findViewById(R.id.urlEditText);
        Spinner categorySpinner = dialogView.findViewById(R.id.categorySpinner);

        // Ensure unique category names
        Set<String> categoryNames = new LinkedHashSet<>();
        for (Category category : categories) {
            categoryNames.add(category.getName());
        }
        List<String> uniqueCategoryNames = new ArrayList<>(categoryNames);
        ArrayAdapter<String> categoryAdapter = new ArrayAdapter<>(getContext(), android.R.layout.simple_spinner_item, uniqueCategoryNames);
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(categoryAdapter);

        builder.setTitle("Import Recipe")
                .setPositiveButton("Import", (dialog, which) -> {
                    String url = urlEditText.getText().toString().trim();
                    String selectedCategory = categorySpinner.getSelectedItem().toString();
                    if (url.isEmpty()) {
                        Toast.makeText(getContext(), "Please enter a URL", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    executorService.execute(() -> {
                        try {
                            Recipe recipe = importRecipeFromUrl(url, selectedCategory);
                            if (getActivity() != null && isAdded()) {
                                getActivity().runOnUiThread(() -> showRecipePreview(recipe));
                            } else {
                                Log.w(TAG, "Fragment is not attached, cannot show recipe preview");
                            }
                        } catch (IOException e) {
                            if (getActivity() != null && isAdded()) {
                                getActivity().runOnUiThread(() -> Toast.makeText(getContext(), "Failed to import recipe: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                            } else {
                                Log.w(TAG, "Fragment is not attached, cannot show import error toast");
                            }
                        }
                    });
                })
                .setNegativeButton("Cancel", null);

        builder.create().show();
    }

    private Recipe importRecipeFromUrl(String url, String category) throws IOException {
        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder().url(url).build();
        Response response = client.newCall(request).execute();
        String html = response.body().string();
        Document doc = Jsoup.parse(html);

        String title = doc.select("h1").first() != null ? doc.select("h1").first().text() : "Imported Recipe";
        String imageUrl = doc.select("img").first() != null ? doc.select("img").first().attr("src") : "";
        String time = "30 mins";
        HashMap<String, Ingredient> ingredients = new HashMap<>();
        doc.select("li").forEach(element -> {
            String[] parts = element.text().split(" ");
            if (parts.length >= 3) {
                ingredients.put("ing" + ingredients.size(), new Ingredient(parts[0], parts[1], parts[2]));
            }
        });
        String instructions = doc.select("p").text();

        return new Recipe(title, imageUrl, time, category, ingredients, instructions);
    }

    private void showCreateRecipeDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(getContext());
        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_create_recipe, null);
        builder.setView(dialogView);

        EditText titleEditText = dialogView.findViewById(R.id.titleEditText);
        EditText imageUrlEditText = dialogView.findViewById(R.id.imageUrlEditText);
        Button selectImageButton = dialogView.findViewById(R.id.selectImageButton);
        EditText timeEditText = dialogView.findViewById(R.id.timeEditText);
        Spinner categorySpinner = dialogView.findViewById(R.id.categorySpinner);
        EditText ingredientsEditText = dialogView.findViewById(R.id.ingredientsEditText);
        EditText instructionsEditText = dialogView.findViewById(R.id.instructionsEditText);

        // Ensure unique category names
        Set<String> categoryNames = new LinkedHashSet<>();
        for (Category category : categories) {
            categoryNames.add(category.getName());
        }
        List<String> uniqueCategoryNames = new ArrayList<>(categoryNames);
        ArrayAdapter<String> categoryAdapter = new ArrayAdapter<>(getContext(), android.R.layout.simple_spinner_item, uniqueCategoryNames);
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(categoryAdapter);

        selectImageButton.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK);
            intent.setType("image/*");
            imagePickerLauncher.launch(intent);
        });

        builder.setTitle("Create Recipe")
                .setPositiveButton("Preview", (dialog, which) -> {
                    String title = titleEditText.getText().toString().trim();
                    String imageUrl = selectedImageUri != null ? selectedImageUri.toString() : imageUrlEditText.getText().toString().trim();
                    String time = timeEditText.getText().toString().trim();
                    String selectedCategory = categorySpinner.getSelectedItem().toString();
                    String ingredientsText = ingredientsEditText.getText().toString().trim();
                    String instructions = instructionsEditText.getText().toString().trim();

                    if (title.isEmpty() || imageUrl.isEmpty() || time.isEmpty() || ingredientsText.isEmpty() || instructions.isEmpty()) {
                        Toast.makeText(getContext(), "All fields are required", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    HashMap<String, Ingredient> ingredients = new HashMap<>();
                    String[] lines = ingredientsText.split("\n");
                    for (int i = 0; i < lines.length; i++) {
                        String[] parts = lines[i].split(",");
                        if (parts.length == 3) {
                            ingredients.put("ing" + i, new Ingredient(parts[0].trim(), parts[1].trim(), parts[2].trim()));
                        }
                    }

                    Recipe recipe = new Recipe(title, imageUrl, time, selectedCategory, ingredients, instructions);
                    showRecipePreview(recipe);
                })
                .setNegativeButton("Cancel", null);

        builder.create().show();
    }

    private void showRecipePreview(Recipe recipe) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(getContext());
        View previewView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_recipe_preview, null);
        builder.setView(previewView);

        ImageView previewImage = previewView.findViewById(R.id.previewImage);
        TextView previewTitle = previewView.findViewById(R.id.previewTitle);
        TextView previewTime = previewView.findViewById(R.id.previewTime);
        TextView previewIngredients = previewView.findViewById(R.id.previewIngredients);
        TextView previewInstructions = previewView.findViewById(R.id.previewInstructions);

        // Use Picasso to load the image
        Picasso.get()
                .load(recipe.getImageUrl())
                .resize(200, 200) // Resize for faster loading
                .centerCrop()
                .into(previewImage);

        previewTitle.setText(recipe.getTitle());
        previewTime.setText(recipe.getTime());
        StringBuilder ingredientsText = new StringBuilder();
        for (Ingredient ing : recipe.getIngredients().values()) {
            ingredientsText.append(ing.getName()).append(" - ").append(ing.getQuantity()).append(" ").append(ing.getUnit()).append("\n");
        }
        previewIngredients.setText(ingredientsText.toString().trim());
        previewInstructions.setText(recipe.getInstructions());

        builder.setPositiveButton("Save", (dialog, which) -> {
            recipesRef.child("recentlyAdded").push().setValue(recipe);
            Toast.makeText(getContext(), "Recipe saved", Toast.LENGTH_SHORT).show();
        }).setNegativeButton("Cancel", null);

        builder.create().show();
    }
}