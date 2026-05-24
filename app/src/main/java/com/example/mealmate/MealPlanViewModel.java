package com.example.mealmate;

import androidx.lifecycle.ViewModel;
import java.util.ArrayList;
import java.util.List;

public class MealPlanViewModel extends ViewModel {

    private List<DayMealPlan> weeklyMealPlan = new ArrayList<>();

    public List<DayMealPlan> getWeeklyMealPlan() {
        return weeklyMealPlan;
    }

    public void setWeeklyMealPlan(List<DayMealPlan> weeklyMealPlan) {
        this.weeklyMealPlan.clear();
        this.weeklyMealPlan.addAll(weeklyMealPlan);
    }
}