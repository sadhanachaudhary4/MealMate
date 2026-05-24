package com.example.mealmate;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.cardview.widget.CardView;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class MealPlanAdapter extends RecyclerView.Adapter<MealPlanAdapter.DayViewHolder> {

    private List<DayMealPlan> dayMealPlans;

    public MealPlanAdapter(List<DayMealPlan> dayMealPlans) {
        this.dayMealPlans = dayMealPlans;
    }

    @Override
    public DayViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_meal_plan_day, parent, false);
        return new DayViewHolder(view);
    }

    @Override
    public void onBindViewHolder(DayViewHolder holder, int position) {
        DayMealPlan dayMealPlan = dayMealPlans.get(position);

        // Format the date to "EEEE, MMM dd" (e.g., "Monday, Mar 26")
        try {
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            SimpleDateFormat outputFormat = new SimpleDateFormat("EEEE, MMM dd", Locale.getDefault());
            String formattedDate = outputFormat.format(inputFormat.parse(dayMealPlan.getDate()));
            holder.dayTextView.setText(formattedDate);
        } catch (Exception e) {
            holder.dayTextView.setText(dayMealPlan.getDate());
        }

        // Only show recipes if there are recipes and the day is expanded
        boolean hasRecipes = dayMealPlan.getRecipes() != null && !dayMealPlan.getRecipes().isEmpty();
        
        // If there are no recipes, force the expanded state to false
        if (!hasRecipes) {
            dayMealPlan.setExpanded(false);
        }
        
        holder.recipesRecyclerView.setVisibility(hasRecipes && dayMealPlan.isExpanded() ? View.VISIBLE : View.GONE);
        holder.expandIcon.setRotation(dayMealPlan.isExpanded() ? 90 : 0);
        
        // Always hide the no recipes message
        holder.noRecipesTextView.setVisibility(View.GONE);

        // Set up the recipes RecyclerView
        RecipeAdapter recipeAdapter = new RecipeAdapter(
                dayMealPlan.getRecipes(),
                false, // Hide favorite button
                recipe -> {
                    // Navigate to RecipeDetailFragment
                    Bundle bundle = new Bundle();
                    bundle.putSerializable("recipe", recipe);
                    try {
                        Navigation.findNavController(holder.itemView).navigate(R.id.action_mealPlanFragment_to_recipeDetailFragment, bundle);
                    } catch (IllegalArgumentException e) {
                        e.printStackTrace();
                    }
                },
                (date, recipeId) -> {
                    // Handle swipe-to-delete
                    MealPlanFragment.removeRecipeFromMealPlan(date, recipeId, FirebaseAuth.getInstance().getCurrentUser().getUid());
                    // After removing a recipe, check if there are any recipes left
                    if (dayMealPlan.getRecipes().isEmpty()) {
                        // If no recipes left, collapse the day
                        dayMealPlan.setExpanded(false);
                        notifyItemChanged(position);
                    }
                },
                dayMealPlan.getDate()
        );
        holder.recipesRecyclerView.setLayoutManager(new LinearLayoutManager(holder.itemView.getContext()));
        holder.recipesRecyclerView.setAdapter(recipeAdapter);

        // Attach ItemTouchHelper for swipe-to-delete
        ItemTouchHelper itemTouchHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder, RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                recipeAdapter.removeItem(position);
            }
        });
        itemTouchHelper.attachToRecyclerView(holder.recipesRecyclerView);

        // Expand/Collapse on click
        holder.dayHeaderLayout.setOnClickListener(v -> {
            // Only allow expansion if there are recipes
            if (hasRecipes) {
                dayMealPlan.setExpanded(!dayMealPlan.isExpanded());
                notifyItemChanged(position);
            }
        });
    }

    @Override
    public int getItemCount() {
        return dayMealPlans.size();
    }

    static class DayViewHolder extends RecyclerView.ViewHolder {
        TextView dayTextView;
        ImageView expandIcon;
        RecyclerView recipesRecyclerView;
        LinearLayout dayHeaderLayout;
        TextView noRecipesTextView;

        DayViewHolder(View itemView) {
            super(itemView);
            dayTextView = itemView.findViewById(R.id.dayTextView);
            expandIcon = itemView.findViewById(R.id.expandIcon);
            recipesRecyclerView = itemView.findViewById(R.id.recipesRecyclerView);
            dayHeaderLayout = itemView.findViewById(R.id.dayHeaderLayout);
            noRecipesTextView = itemView.findViewById(R.id.noRecipesTextView);
        }
    }
}