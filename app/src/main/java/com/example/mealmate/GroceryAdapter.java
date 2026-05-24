package com.example.mealmate;

import android.animation.ObjectAnimator;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GroceryAdapter extends RecyclerView.Adapter<GroceryAdapter.CategoryViewHolder> {

    private static final String TAG = "GroceryAdapter";
    private Map<String, List<GroceryItem>> categoryItems;
    private boolean[] expandedCategories;
    private OnItemUpdateListener updateListener;
    private OnItemDeleteListener deleteListener;

    public interface OnItemUpdateListener {
        void onItemUpdate(String category, String itemId, GroceryItem item);
    }

    public interface OnItemDeleteListener {
        void onItemDelete(String category, String itemId);
    }

    public GroceryAdapter(Map<String, List<GroceryItem>> categoryItems,
                          OnItemUpdateListener updateListener,
                          OnItemDeleteListener deleteListener) {
        this.categoryItems = categoryItems != null ? categoryItems : new HashMap<>();
        this.updateListener = updateListener;
        this.deleteListener = deleteListener;
        this.expandedCategories = new boolean[this.categoryItems.size()];
        Log.d(TAG, "GroceryAdapter initialized with " + this.categoryItems.size() + " categories");
    }

    @Override
    public CategoryViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_grocery_category, parent, false);
        Log.d(TAG, "Creating view holder for category");
        return new CategoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(CategoryViewHolder holder, int position) {
        String category = new ArrayList<>(categoryItems.keySet()).get(position);
        List<GroceryItem> items = categoryItems.get(category);
        
        Log.d(TAG, "Binding category: " + category + " with " + items.size() + " items");
        
        holder.categoryTextView.setText(category);
        
        // Set up the RecyclerView for items
        holder.itemsRecyclerView.setLayoutManager(new LinearLayoutManager(holder.itemView.getContext()));
        IngredientAdapter ingredientAdapter = new IngredientAdapter(items, category, updateListener, deleteListener);
        holder.itemsRecyclerView.setAdapter(ingredientAdapter);
        
        // Set initial expanded state
        boolean isExpanded = expandedCategories[position];
        holder.itemsRecyclerView.setVisibility(isExpanded ? View.VISIBLE : View.GONE);
        holder.expandIcon.setRotation(isExpanded ? 180 : 0);
        
        // Set up click listener for category header
        holder.categoryHeader.setOnClickListener(v -> {
            boolean newExpandedState = !expandedCategories[position];
            expandedCategories[position] = newExpandedState;
            animateCategoryExpansion(holder, newExpandedState);
        });
    }
    
    private void animateCategoryExpansion(CategoryViewHolder holder, boolean expand) {
        // Animate rotation of expand icon
        ObjectAnimator rotationAnimator = ObjectAnimator.ofFloat(holder.expandIcon, "rotation",
                holder.expandIcon.getRotation(), expand ? 180 : 0);
        rotationAnimator.setDuration(300);
        rotationAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        rotationAnimator.start();
        
        // Animate height change of RecyclerView
        if (expand) {
            holder.itemsRecyclerView.setVisibility(View.VISIBLE);
            ObjectAnimator alphaAnimator = ObjectAnimator.ofFloat(holder.itemsRecyclerView, "alpha", 0f, 1f);
            alphaAnimator.setDuration(300);
            alphaAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
            alphaAnimator.start();
        } else {
            ObjectAnimator alphaAnimator = ObjectAnimator.ofFloat(holder.itemsRecyclerView, "alpha", 1f, 0f);
            alphaAnimator.setDuration(300);
            alphaAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
            alphaAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    holder.itemsRecyclerView.setVisibility(View.GONE);
                }
            });
            alphaAnimator.start();
        }
    }

    @Override
    public int getItemCount() {
        int count = categoryItems.size();
        Log.d(TAG, "getItemCount: " + count);
        return count;
    }

    public void updateData(Map<String, List<GroceryItem>> newCategoryItems) {
        this.categoryItems = newCategoryItems != null ? newCategoryItems : new HashMap<>();
        // Preserve expanded states for existing categories
        boolean[] newExpandedStates = new boolean[this.categoryItems.size()];
        System.arraycopy(expandedCategories, 0, newExpandedStates, 0, 
                Math.min(expandedCategories.length, newExpandedStates.length));
        this.expandedCategories = newExpandedStates;
        notifyDataSetChanged();
        Log.d(TAG, "Data updated with " + this.categoryItems.size() + " categories");
    }

    static class CategoryViewHolder extends RecyclerView.ViewHolder {
        TextView categoryTextView;
        RecyclerView itemsRecyclerView;
        View categoryHeader;
        ImageView expandIcon;

        CategoryViewHolder(View itemView) {
            super(itemView);
            categoryTextView = itemView.findViewById(R.id.categoryTextView);
            itemsRecyclerView = itemView.findViewById(R.id.itemsRecyclerView);
            categoryHeader = itemView.findViewById(R.id.categoryHeader);
            expandIcon = itemView.findViewById(R.id.expandIcon);
            Log.d(TAG, "CategoryViewHolder initialized");
        }
    }
}