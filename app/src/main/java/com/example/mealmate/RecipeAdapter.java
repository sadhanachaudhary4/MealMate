package com.example.mealmate;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.List;

public class RecipeAdapter extends RecyclerView.Adapter<RecipeAdapter.RecipeViewHolder> {

    private List<Recipe> recipes;
    private boolean showFavoriteButton;
    private OnRecipeClickListener clickListener;
    private OnRecipeSwipeListener swipeListener;
    private OnRecipeLongClickListener longClickListener;
    private DatabaseReference favoritesRef;
    private String date; // For swipe-to-delete in MealPlanFragment
    private boolean isMealPlanLayout; // Flag to determine layout

    public interface OnRecipeClickListener {
        void onRecipeClick(Recipe recipe);
    }

    public interface OnRecipeSwipeListener {
        void onRecipeSwiped(String date, String recipeId);
    }

    public interface OnRecipeLongClickListener {
        void onRecipeLongClick(Recipe recipe, View view);
    }

    // Constructor for MealPlanFragment (with swipe-to-delete)
    public RecipeAdapter(List<Recipe> recipes, boolean showFavoriteButton, OnRecipeClickListener clickListener, OnRecipeSwipeListener swipeListener, String date) {
        this.recipes = recipes;
        this.showFavoriteButton = showFavoriteButton;
        this.clickListener = clickListener;
        this.swipeListener = swipeListener;
        this.date = date;
        this.isMealPlanLayout = true; // Use meal plan layout
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();
            favoritesRef = FirebaseDatabase.getInstance().getReference("mealmate1/users/" + userId + "/favoriteRecipes");
        }
    }

    // Constructor for AllRecipesFragment (with click listener only)
    public RecipeAdapter(List<Recipe> recipes, boolean showFavoriteButton, OnRecipeClickListener clickListener) {
        this(recipes, showFavoriteButton, clickListener, null, null);
        this.isMealPlanLayout = false; // Use regular layout
    }

    // Constructor for contexts with no click or swipe listeners
    public RecipeAdapter(List<Recipe> recipes, boolean showFavoriteButton) {
        this(recipes, showFavoriteButton, null, null, null);
        this.isMealPlanLayout = false; // Use regular layout
    }

    public void setOnRecipeLongClickListener(OnRecipeLongClickListener listener) {
        this.longClickListener = listener;
    }

    @Override
    public RecipeViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        // Choose the layout based on the context
        int layoutRes = isMealPlanLayout ? R.layout.item_meal_plan_recipe : R.layout.item_recipe;
        View view = LayoutInflater.from(parent.getContext()).inflate(layoutRes, parent, false);
        return new RecipeViewHolder(view, isMealPlanLayout);
    }

    @Override
    public void onBindViewHolder(RecipeViewHolder holder, int position) {
        Recipe recipe = recipes.get(position);
        if (isMealPlanLayout) {
            holder.mealPlanTitleTextView.setText(recipe.getTitle());
            holder.mealPlanTimeTextView.setText(recipe.getTime());
            Glide.with(holder.itemView.getContext())
                    .load(recipe.getImageUrl())
                    .thumbnail(0.25f)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .placeholder(R.drawable.placeholder_image)
                    .error(R.drawable.error_image)
                    .into(holder.mealPlanRecipeImageView);

            // Set up click listener for meal plan layout
            holder.itemView.setOnClickListener(v -> {
                if (clickListener != null) {
                    clickListener.onRecipeClick(recipe);
                }
            });
        } else {
            holder.titleTextView.setText(recipe.getTitle());
            holder.timeTextView.setText(recipe.getTime());
            Glide.with(holder.itemView.getContext())
                    .load(recipe.getImageUrl())
                    .thumbnail(0.25f)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .placeholder(R.drawable.placeholder_image)
                    .error(R.drawable.error_image)
                    .into(holder.recipeImageView);

            if (showFavoriteButton) {
                holder.favoriteImageView.setVisibility(View.VISIBLE);
                // Use a unique key for the recipe
                String recipeId = recipe.getFirebaseKey() != null ? recipe.getFirebaseKey() : recipe.getTitle();
                // Listen for changes to the favorite status in real-time
                if (favoritesRef != null) {
                    favoritesRef.child(recipeId).addValueEventListener(new ValueEventListener() {
                        @Override
                        public void onDataChange(DataSnapshot snapshot) {
                            if (snapshot.exists()) {
                                holder.favoriteImageView.setImageResource(R.drawable.favorite_filled);
                            } else {
                                holder.favoriteImageView.setImageResource(R.drawable.outline_favorite_border_24);
                            }
                        }

                        @Override
                        public void onCancelled(DatabaseError error) {}
                    });
                }
                holder.favoriteImageView.setOnClickListener(v -> toggleFavorite(recipe, holder.favoriteImageView));
            } else {
                holder.favoriteImageView.setVisibility(View.GONE);
            }

            // Set up click listeners
            holder.itemView.setOnClickListener(v -> {
                if (clickListener != null) {
                    clickListener.onRecipeClick(recipe);
                }
            });

            // Set up long press listener
            holder.itemView.setOnLongClickListener(v -> {
                if (longClickListener != null) {
                    longClickListener.onRecipeLongClick(recipe, v);
                    return true;
                }
                return false;
            });
        }
    }

    private void toggleFavorite(Recipe recipe, ImageView favoriteImageView) {
        if (favoritesRef == null) return;
        // Use a unique key for the recipe
        String recipeId = recipe.getFirebaseKey() != null ? recipe.getFirebaseKey() : recipe.getTitle();
        favoritesRef.child(recipeId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    favoritesRef.child(recipeId).removeValue((error, ref) -> {
                        if (error != null) {
                            // Handle error if needed
                        }
                    });
                } else {
                    favoritesRef.child(recipeId).setValue(recipe, (error, ref) -> {
                        if (error != null) {
                            // Handle error if needed
                        }
                    });
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {}
        });
    }

    @Override
    public int getItemCount() {
        return recipes.size();
    }

    public void updateList(List<Recipe> newRecipes) {
        recipes.clear();
        recipes.addAll(newRecipes);
        notifyDataSetChanged();
    }

    public void removeItem(int position) {
        // Add safety check to prevent IndexOutOfBoundsException
        if (recipes.isEmpty() || position < 0 || position >= recipes.size()) {
            return;
        }
        if (swipeListener != null && date != null) {
            Recipe recipe = recipes.get(position);
            String recipeId = recipe.getFirebaseKey() != null ? recipe.getFirebaseKey() : recipe.getTitle();
            swipeListener.onRecipeSwiped(date, recipeId);
            recipes.remove(position);
            notifyItemRemoved(position);
            
            // If this was the last recipe, notify the parent adapter
            if (recipes.isEmpty()) {
                // This will be handled by the MealPlanAdapter
                // The MealPlanAdapter will collapse the day and reset the arrow
            }
        }
    }

    static class RecipeViewHolder extends RecyclerView.ViewHolder {
        // For item_recipe.xml (AllRecipesFragment)
        ImageView recipeImageView, favoriteImageView;
        TextView titleTextView, timeTextView;

        // For item_meal_plan_recipe.xml (MealPlanFragment)
        ImageView mealPlanRecipeImageView;
        TextView mealPlanTitleTextView, mealPlanTimeTextView;

        RecipeViewHolder(View itemView, boolean isMealPlanLayout) {
            super(itemView);
            if (isMealPlanLayout) {
                mealPlanRecipeImageView = itemView.findViewById(R.id.mealPlanRecipeImageView);
                mealPlanTitleTextView = itemView.findViewById(R.id.mealPlanTitleTextView);
                mealPlanTimeTextView = itemView.findViewById(R.id.mealPlanTimeTextView);
            } else {
                recipeImageView = itemView.findViewById(R.id.recipeImageView);
                favoriteImageView = itemView.findViewById(R.id.favoriteImageView);
                titleTextView = itemView.findViewById(R.id.titleTextView);
                timeTextView = itemView.findViewById(R.id.timeTextView);
            }
        }
    }
}