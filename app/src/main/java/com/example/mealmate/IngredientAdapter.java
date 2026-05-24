package com.example.mealmate;

import android.animation.ObjectAnimator;
import android.graphics.Paint;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class IngredientAdapter extends RecyclerView.Adapter<IngredientAdapter.IngredientViewHolder> {

    private static final String TAG = "IngredientAdapter";
    private List<GroceryItem> items;
    private String category;
    private GroceryAdapter.OnItemUpdateListener updateListener;
    private GroceryAdapter.OnItemDeleteListener deleteListener;
    private boolean[] itemPurchasedStates;

    public IngredientAdapter(List<GroceryItem> items, String category,
                             GroceryAdapter.OnItemUpdateListener updateListener,
                             GroceryAdapter.OnItemDeleteListener deleteListener) {
        this.items = items != null ? items : new ArrayList<>();
        this.category = category;
        this.updateListener = updateListener;
        this.deleteListener = deleteListener;
        this.itemPurchasedStates = new boolean[this.items.size()];
        
        // Initialize purchased states
        for (int i = 0; i < this.items.size(); i++) {
            this.itemPurchasedStates[i] = this.items.get(i).isPurchased();
        }
        
        Log.d(TAG, "IngredientAdapter initialized with " + this.items.size() + " items for category: " + category);
    }

    @Override
    public IngredientViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_grocery, parent, false);
        Log.d(TAG, "Creating view holder for ingredient");
        return new IngredientViewHolder(view);
    }

    @Override
    public void onBindViewHolder(IngredientViewHolder holder, int position) {
        GroceryItem item = items.get(position);
        Log.d(TAG, "Binding item: " + item.getName() + " at position: " + position);
        
        // Set text without triggering focus change listeners
        holder.nameEditText.setOnFocusChangeListener(null);
        holder.quantityEditText.setOnFocusChangeListener(null);
        holder.unitEditText.setOnFocusChangeListener(null);
        
        holder.nameEditText.setText(item.getName());
        holder.quantityEditText.setText(item.getQuantity());
        holder.unitEditText.setText(item.getUnit());
        holder.selectCheckBox.setChecked(item.isSelected());

        // Apply fading and strikethrough for purchased items
        if (item.isPurchased()) {
            animateToPurchasedState(holder, true);
        } else {
            animateToPurchasedState(holder, false);
        }

        // Set up listeners after setting text
        holder.selectCheckBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            item.setSelected(isChecked);
        });

        holder.deleteButton.setOnClickListener(v -> {
            // Animate the item removal
            animateItemRemoval(holder, () -> {
                deleteListener.onItemDelete(category, item.getId());
            });
        });

        holder.nameEditText.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                item.setName(holder.nameEditText.getText().toString());
                updateListener.onItemUpdate(category, item.getId(), item);
            }
        });

        holder.quantityEditText.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                item.setQuantity(holder.quantityEditText.getText().toString());
                updateListener.onItemUpdate(category, item.getId(), item);
            }
        });

        holder.unitEditText.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                item.setUnit(holder.unitEditText.getText().toString());
                updateListener.onItemUpdate(category, item.getId(), item);
            }
        });
        
        // Add long press to toggle purchased state
        holder.itemView.setOnLongClickListener(v -> {
            boolean newPurchasedState = !item.isPurchased();
            item.setPurchased(newPurchasedState);
            itemPurchasedStates[position] = newPurchasedState;
            animateToPurchasedState(holder, newPurchasedState);
            updateListener.onItemUpdate(category, item.getId(), item);
            return true;
        });
    }
    
    private void animateToPurchasedState(IngredientViewHolder holder, boolean purchased) {
        float targetAlpha = purchased ? 0.5f : 1.0f;
        
        // Animate alpha change
        ObjectAnimator alphaAnimator = ObjectAnimator.ofFloat(holder.itemView, "alpha", 
                holder.itemView.getAlpha(), targetAlpha);
        alphaAnimator.setDuration(300);
        alphaAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        alphaAnimator.start();
        
        // Apply or remove strikethrough
        if (purchased) {
            holder.nameEditText.setPaintFlags(holder.nameEditText.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            holder.nameEditText.setPaintFlags(holder.nameEditText.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
        }
    }
    
    private void animateItemRemoval(IngredientViewHolder holder, Runnable onAnimationComplete) {
        // Animate the item shrinking and fading out
        ObjectAnimator scaleXAnimator = ObjectAnimator.ofFloat(holder.itemView, "scaleX", 1.0f, 0.0f);
        ObjectAnimator scaleYAnimator = ObjectAnimator.ofFloat(holder.itemView, "scaleY", 1.0f, 0.0f);
        ObjectAnimator alphaAnimator = ObjectAnimator.ofFloat(holder.itemView, "alpha", 1.0f, 0.0f);
        
        scaleXAnimator.setDuration(300);
        scaleYAnimator.setDuration(300);
        alphaAnimator.setDuration(300);
        
        scaleXAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        scaleYAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        alphaAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        
        scaleXAnimator.start();
        scaleYAnimator.start();
        alphaAnimator.start();
        
        // Execute the callback after animation completes
        holder.itemView.postDelayed(onAnimationComplete, 300);
    }

    @Override
    public int getItemCount() {
        int count = items.size();
        Log.d(TAG, "getItemCount: " + count);
        return count;
    }

    static class IngredientViewHolder extends RecyclerView.ViewHolder {
        EditText nameEditText, quantityEditText, unitEditText;
        CheckBox selectCheckBox;
        ImageButton deleteButton;

        IngredientViewHolder(View itemView) {
            super(itemView);
            nameEditText = itemView.findViewById(R.id.nameEditText);
            quantityEditText = itemView.findViewById(R.id.quantityEditText);
            unitEditText = itemView.findViewById(R.id.unitEditText);
            selectCheckBox = itemView.findViewById(R.id.selectCheckBox);
            deleteButton = itemView.findViewById(R.id.deleteButton);
            Log.d(TAG, "IngredientViewHolder initialized");
        }
    }
}