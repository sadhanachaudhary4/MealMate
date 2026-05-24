package com.example.mealmate;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.content.Context;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.libraries.places.api.Places;
import com.google.android.libraries.places.api.model.Place;
import com.google.android.libraries.places.api.model.RectangularBounds;
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest;
import com.google.android.libraries.places.api.net.PlacesClient;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class GroceryListFragment extends Fragment {

    private static final String TAG = "GroceryListFragment";
    private RecyclerView groceryRecyclerView;
    private LinearLayout emptyStateView;
    private DatabaseReference groceryRef;
    private GroceryViewModel viewModel;
    private GroceryAdapter adapter;
    private String userId;
    private ValueEventListener groceryListener;
    private Button deleteButton;
    private Button markPurchasedButton;
    private Button shareButton;
    private Button selectLocationButton;
    private LatLng selectedLocation;
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private FusedLocationProviderClient fusedLocationClient;
    private PlacesClient placesClient;
    private SharedPreferences sharedPreferences;
    private static final String PREFS_NAME = "GroceryListPrefs";
    private static final String KEY_LATITUDE = "selectedLatitude";
    private static final String KEY_LONGITUDE = "selectedLongitude";
    private com.google.android.material.floatingactionbutton.FloatingActionButton addIngredientFab;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.d(TAG, "onCreate called");
        viewModel = new ViewModelProvider(this).get(GroceryViewModel.class);

        try {
            fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());
            Log.d(TAG, "FusedLocationProviderClient initialized");

            if (!Places.isInitialized()) {
                Places.initialize(requireContext(), "AIzaSyDGjBSvdGa8js1iwMTQdfUp2lZSaMIl_Uo");
                Log.d(TAG, "Places API initialized");
            }
            placesClient = Places.createClient(requireContext());
            Log.d(TAG, "PlacesClient created");

            sharedPreferences = requireContext().getSharedPreferences(PREFS_NAME, 0);
            Log.d(TAG, "SharedPreferences initialized");

            loadSelectedLocation();
        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate: " + e.getMessage(), e);
            Toast.makeText(getContext(), "Initialization error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void loadSelectedLocation() {
        try {
            float latitude = sharedPreferences.getFloat(KEY_LATITUDE, Float.NaN);
            float longitude = sharedPreferences.getFloat(KEY_LONGITUDE, Float.NaN);
            if (!Float.isNaN(latitude) && !Float.isNaN(longitude)) {
                selectedLocation = new LatLng(latitude, longitude);
                if (selectLocationButton != null) {
                    selectLocationButton.setText("Store Location Selected");
                }
                Log.d(TAG, "Loaded previous location: " + selectedLocation);
            } else {
                Log.d(TAG, "No previous location found in SharedPreferences");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading selected location: " + e.getMessage(), e);
        }
    }

    private void saveSelectedLocation() {
        try {
            if (selectedLocation != null) {
                SharedPreferences.Editor editor = sharedPreferences.edit();
                editor.putFloat(KEY_LATITUDE, (float) selectedLocation.latitude);
                editor.putFloat(KEY_LONGITUDE, (float) selectedLocation.longitude);
                editor.apply();
                Log.d(TAG, "Saved selected location: " + selectedLocation);
            } else {
                Log.w(TAG, "No selected location to save");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error saving selected location: " + e.getMessage(), e);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        Log.d(TAG, "onCreateView called");
        View view = inflater.inflate(R.layout.fragment_grocery_list, container, false);

        try {
            groceryRecyclerView = view.findViewById(R.id.groceryRecyclerView);
            emptyStateView = view.findViewById(R.id.emptyStateView);
            addIngredientFab = view.findViewById(R.id.addIngredientFab);
            groceryRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
            adapter = new GroceryAdapter(viewModel.getCategorizedItems(), this::updateGroceryItem, this::deleteGroceryItem);
            groceryRecyclerView.setAdapter(adapter);
            Log.d(TAG, "RecyclerView and adapter initialized");

            deleteButton = view.findViewById(R.id.deleteButton);
            markPurchasedButton = view.findViewById(R.id.markPurchasedButton);
            shareButton = view.findViewById(R.id.shareButton);
            selectLocationButton = view.findViewById(R.id.selectLocationButton);

            deleteButton.setOnClickListener(v -> deleteSelectedItems());
            markPurchasedButton.setOnClickListener(v -> markSelectedItemsAsPurchased());
            shareButton.setOnClickListener(v -> shareSelectedItems());
            selectLocationButton.setOnClickListener(v -> showLocationSelectionDialog());
            addIngredientFab.setOnClickListener(v -> showAddIngredientDialog());

            userId = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
            if (userId == null) {
                Log.e(TAG, "User is not authenticated");
                Toast.makeText(getContext(), "Please sign in to access the grocery list", Toast.LENGTH_LONG).show();
                return view;
            }
            groceryRef = FirebaseDatabase.getInstance().getReference("mealmate1/users/" + userId + "/groceryList");
            Log.d(TAG, "Firebase reference set for user: " + userId);
        } catch (Exception e) {
            Log.e(TAG, "Error in onCreateView: " + e.getMessage(), e);
            Toast.makeText(getContext(), "Error setting up view: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }

        return view;
    }

    private static String normalizeCategory(String category) {
        if (category == null || category.isEmpty()) return "Others";
        return category.substring(0, 1).toUpperCase(Locale.ROOT) + category.substring(1).toLowerCase(Locale.ROOT);
    }

    private static void findExistingCategory(String targetCategory, DatabaseReference groceryRef, OnCategoryFoundListener listener) {
        groceryRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String normalizedTarget = normalizeCategory(targetCategory);
                String existingCategory = null;

                for (DataSnapshot categorySnapshot : snapshot.getChildren()) {
                    String category = categorySnapshot.getKey();
                    if (normalizeCategory(category).equals(normalizedTarget)) {
                        existingCategory = category;
                        break;
                    }
                }

                listener.onCategoryFound(existingCategory != null ? existingCategory : normalizedTarget);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Failed to check existing categories: " + error.getMessage());
                listener.onCategoryFound(normalizeCategory(targetCategory));
            }
        });
    }

    interface OnCategoryFoundListener {
        void onCategoryFound(String category);
    }

    private void showAddIngredientDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_ingredient, null);
        builder.setView(dialogView);

        EditText nameEditText = dialogView.findViewById(R.id.nameEditText);
        EditText quantityEditText = dialogView.findViewById(R.id.quantityEditText);
        EditText unitEditText = dialogView.findViewById(R.id.unitEditText);
        EditText categoryEditText = dialogView.findViewById(R.id.categoryEditText);
        Button cancelButton = dialogView.findViewById(R.id.cancelButton);
        Button addButton = dialogView.findViewById(R.id.addButton);

        AlertDialog dialog = builder.create();

        cancelButton.setOnClickListener(v -> dialog.dismiss());

        addButton.setOnClickListener(v -> {
            String name = nameEditText.getText().toString().trim();
            String quantity = quantityEditText.getText().toString().trim();
            String unit = unitEditText.getText().toString().trim();
            String category = categoryEditText.getText().toString().trim();

            if (name.isEmpty()) {
                Toast.makeText(getContext(), "Please enter the ingredient name", Toast.LENGTH_SHORT).show();
                return;
            }

            if (category.isEmpty()) {
                category = categorizeIngredient(name);
            }

            String finalCategory = category;
            findExistingCategory(finalCategory, groceryRef, existingCategory -> {
                GroceryItem newItem = new GroceryItem(name, quantity.isEmpty() ? "" : quantity, unit.isEmpty() ? "" : unit, existingCategory);

                String key = groceryRef.child(existingCategory).push().getKey();
                if (key != null) {
                    newItem.setId(key);
                    groceryRef.child(existingCategory).child(key).setValue(newItem, (error, ref) -> {
                        if (error != null) {
                            Log.e(TAG, "Failed to add ingredient: " + error.getMessage());
                            Toast.makeText(getContext(), "Failed to add ingredient: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        } else {
                            Log.d(TAG, "Ingredient added successfully: " + name);
                            Toast.makeText(getContext(), "Ingredient added", Toast.LENGTH_SHORT).show();
                        }
                    });
                } else {
                    Log.e(TAG, "Failed to generate key for new ingredient");
                    Toast.makeText(getContext(), "Failed to add ingredient", Toast.LENGTH_SHORT).show();
                }
            });

            InputMethodManager imm = (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(addButton.getWindowToken(), 0);
            }

            dialog.dismiss();
        });

        dialog.show();
        Log.d(TAG, "Add ingredient dialog shown");
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Log.d(TAG, "onViewCreated called");
        loadGroceryList();
    }

    @Override
    public void onResume() {
        super.onResume();
        Log.d(TAG, "onResume called");
        loadGroceryList();
        if (adapter != null) {
            adapter.updateData(viewModel.getCategorizedItems());
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        Log.d(TAG, "onStop called");
        if (groceryListener != null && groceryRef != null) {
            groceryRef.removeEventListener(groceryListener);
            Log.d(TAG, "Removed grocery list listener");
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

    private void showLocationSelectionDialog() {
        try {
            AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
            View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_select_location, null);
            builder.setView(dialogView);

            MapView mapView = dialogView.findViewById(R.id.mapView);
            EditText searchEditText = dialogView.findViewById(R.id.searchEditText);
            Button cancelButton = dialogView.findViewById(R.id.cancelButton);
            Button confirmButton = dialogView.findViewById(R.id.confirmButton);
            ProgressBar mapLoadingIndicator = dialogView.findViewById(R.id.mapLoadingIndicator);

            try {
                mapView.onCreate(null);
                mapView.onStart();
                mapView.onResume();
                Log.d(TAG, "MapView lifecycle initialized");
            } catch (Exception e) {
                Log.e(TAG, "Failed to initialize MapView: " + e.getMessage(), e);
                Toast.makeText(getContext(), "Failed to load map", Toast.LENGTH_SHORT).show();
                return;
            }

            final GoogleMap[] googleMapInstance = {null};

            mapView.getMapAsync(googleMap -> {
                try {
                    googleMapInstance[0] = googleMap;
                    Log.d(TAG, "GoogleMap instance obtained");

                    googleMap.getUiSettings().setScrollGesturesEnabled(true);
                    googleMap.getUiSettings().setZoomGesturesEnabled(true);
                    googleMap.getUiSettings().setZoomControlsEnabled(true);

                    if (ActivityCompat.checkSelfPermission(getContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                        try {
                            googleMap.setMyLocationEnabled(true);
                            googleMap.getUiSettings().setMyLocationButtonEnabled(true);
                            Log.d(TAG, "My location and button enabled on map");
                        } catch (Exception e) {
                            Log.e(TAG, "Error enabling my location: " + e.getMessage(), e);
                            Toast.makeText(getContext(), "Failed to enable location", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        Log.d(TAG, "Location permission not granted, requesting permissions");
                        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, LOCATION_PERMISSION_REQUEST_CODE);
                    }

                    if (selectedLocation != null) {
                        googleMap.clear();
                        googleMap.addMarker(new MarkerOptions().position(selectedLocation).title("Previously Selected Store"));
                        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(selectedLocation, 15));
                        Log.d(TAG, "Showing previously selected location: " + selectedLocation);
                    } else {
                        if (ActivityCompat.checkSelfPermission(getContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                            fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
                                try {
                                    if (location != null) {
                                        LatLng currentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                                        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLocation, 15));
                                        Log.d(TAG, "Current location: " + currentLocation);
                                    } else {
                                        LatLng defaultLocation = new LatLng(37.7749, -122.4194);
                                        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, 12));
                                        Toast.makeText(getContext(), "Unable to get current location, showing default location", Toast.LENGTH_SHORT).show();
                                        Log.w(TAG, "Current location unavailable, using default location");
                                    }
                                } catch (Exception e) {
                                    Log.e(TAG, "Error processing current location: " + e.getMessage(), e);
                                    LatLng defaultLocation = new LatLng(37.7749, -122.4194);
                                    googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, 12));
                                    Toast.makeText(getContext(), "Error getting location, showing default", Toast.LENGTH_SHORT).show();
                                } finally {
                                    mapLoadingIndicator.setVisibility(View.GONE);
                                }
                            }).addOnFailureListener(e -> {
                                Log.e(TAG, "Failed to get current location: " + e.getMessage(), e);
                                LatLng defaultLocation = new LatLng(37.7749, -122.4194);
                                googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, 12));
                                Toast.makeText(getContext(), "Failed to get current location, showing default location", Toast.LENGTH_SHORT).show();
                                mapLoadingIndicator.setVisibility(View.GONE);
                            });
                        } else {
                            LatLng defaultLocation = new LatLng(37.7749, -122.4194);
                            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, 12));
                            Toast.makeText(getContext(), "Location permission not granted, showing default location", Toast.LENGTH_SHORT).show();
                            Log.d(TAG, "Location permission not granted, using default location");
                            mapLoadingIndicator.setVisibility(View.GONE);
                        }
                    }

                    mapLoadingIndicator.setVisibility(View.GONE);

                    googleMap.setOnMapClickListener(latLng -> {
                        try {
                            googleMap.clear();
                            selectedLocation = latLng;
                            googleMap.addMarker(new MarkerOptions().position(latLng).title("Selected Store Location"));
                            Log.d(TAG, "Location selected via map click: " + latLng);
                        } catch (Exception e) {
                            Log.e(TAG, "Error handling map click: " + e.getMessage(), e);
                        }
                    });

                    searchEditText.setOnEditorActionListener((v, actionId, event) -> {
                        if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                            String query = searchEditText.getText().toString().trim();
                            if (query.isEmpty()) {
                                Toast.makeText(getContext(), "Please enter a location to search", Toast.LENGTH_SHORT).show();
                                return true;
                            }

                            try {
                                if (ActivityCompat.checkSelfPermission(getContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                    fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
                                        FindAutocompletePredictionsRequest request;
                                        if (location != null) {
                                            LatLng currentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                                            double radius = 50000;
                                            double latDiff = radius / 111320.0;
                                            double lngDiff = radius / (111320.0 * Math.cos(Math.toRadians(currentLocation.latitude)));
                                            LatLng southwest = new LatLng(currentLocation.latitude - latDiff, currentLocation.longitude - lngDiff);
                                            LatLng northeast = new LatLng(currentLocation.latitude + latDiff, currentLocation.longitude + lngDiff);
                                            RectangularBounds bounds = RectangularBounds.newInstance(southwest, northeast);

                                            request = FindAutocompletePredictionsRequest.builder()
                                                    .setQuery(query)
                                                    .setTypesFilter(Arrays.asList("establishment", "geocode"))
                                                    .setLocationBias(bounds)
                                                    .build();
                                            Log.d(TAG, "Search with location bias: " + bounds);
                                        } else {
                                            request = FindAutocompletePredictionsRequest.builder()
                                                    .setQuery(query)
                                                    .setTypesFilter(Arrays.asList("establishment", "geocode"))
                                                    .build();
                                            Log.d(TAG, "Search without location bias (current location unavailable)");
                                        }

                                        performSearch(request, googleMapInstance, searchEditText);
                                    }).addOnFailureListener(e -> {
                                        Log.e(TAG, "Failed to get current location for search bias: " + e.getMessage(), e);
                                        FindAutocompletePredictionsRequest request = FindAutocompletePredictionsRequest.builder()
                                                .setQuery(query)
                                                .setTypesFilter(Arrays.asList("establishment", "geocode"))
                                                .build();
                                        performSearch(request, googleMapInstance, searchEditText);
                                    });
                                } else {
                                    FindAutocompletePredictionsRequest request = FindAutocompletePredictionsRequest.builder()
                                            .setQuery(query)
                                            .setTypesFilter(Arrays.asList("establishment", "geocode"))
                                            .build();
                                    performSearch(request, googleMapInstance, searchEditText);
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error initiating search: " + e.getMessage(), e);
                                Toast.makeText(getContext(), "Search error", Toast.LENGTH_SHORT).show();
                            }

                            return true;
                        }
                        return false;
                    });
                } catch (Exception e) {
                    Log.e(TAG, "Error in getMapAsync: " + e.getMessage(), e);
                    Toast.makeText(getContext(), "Failed to load map", Toast.LENGTH_SHORT).show();
                    mapLoadingIndicator.setVisibility(View.GONE);
                }
            });

            AlertDialog dialog = builder.create();

            cancelButton.setOnClickListener(v -> {
                try {
                    dialog.dismiss();
                    mapView.onPause();
                    mapView.onStop();
                    mapView.onDestroy();
                    Log.d(TAG, "Dialog dismissed via Cancel");
                } catch (Exception e) {
                    Log.e(TAG, "Error during MapView cleanup on cancel: " + e.getMessage(), e);
                }
            });

            confirmButton.setOnClickListener(v -> {
                try {
                    if (selectedLocation == null) {
                        Toast.makeText(getContext(), "Please select a location", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    selectLocationButton.setText("Store Location Selected");
                    saveSelectedLocation();
                    dialog.dismiss();
                    mapView.onPause();
                    mapView.onStop();
                    mapView.onDestroy();
                    Log.d(TAG, "Dialog dismissed via Confirm");
                } catch (Exception e) {
                    Log.e(TAG, "Error during MapView cleanup on confirm: " + e.getMessage(), e);
                }
            });

            dialog.setOnDismissListener(dialogInterface -> {
                try {
                    mapView.onPause();
                    mapView.onStop();
                    mapView.onDestroy();
                    Log.d(TAG, "Dialog dismissed");
                } catch (Exception e) {
                    Log.e(TAG, "Error during MapView cleanup on dismiss: " + e.getMessage(), e);
                }
            });

            dialog.show();
            Log.d(TAG, "Dialog shown successfully");
        } catch (Exception e) {
            Log.e(TAG, "Failed to show location selection dialog: " + e.getMessage(), e);
            Toast.makeText(getContext(), "Failed to open location dialog", Toast.LENGTH_SHORT).show();
        }
    }

    private void performSearch(FindAutocompletePredictionsRequest request, GoogleMap[] googleMapInstance, EditText searchEditText) {
        placesClient.findAutocompletePredictions(request).addOnSuccessListener(response -> {
            try {
                if (!response.getAutocompletePredictions().isEmpty()) {
                    String placeId = response.getAutocompletePredictions().get(0).getPlaceId();
                    List<Place.Field> placeFields = Arrays.asList(Place.Field.ID, Place.Field.NAME, Place.Field.LAT_LNG);

                    com.google.android.libraries.places.api.net.FetchPlaceRequest fetchRequest = com.google.android.libraries.places.api.net.FetchPlaceRequest.builder(placeId, placeFields).build();
                    placesClient.fetchPlace(fetchRequest).addOnSuccessListener(fetchResponse -> {
                        try {
                            Place place = fetchResponse.getPlace();
                            LatLng latLng = place.getLatLng();
                            if (latLng != null && googleMapInstance[0] != null) {
                                googleMapInstance[0].clear();
                                selectedLocation = latLng;
                                googleMapInstance[0].addMarker(new MarkerOptions().position(latLng).title(place.getName()));
                                googleMapInstance[0].moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15));
                                Log.d(TAG, "Place selected: " + place.getName() + ", LatLng: " + latLng);
                            } else {
                                Log.w(TAG, "Selected place has no LatLng or map is null");
                                Toast.makeText(getContext(), "Unable to get location", Toast.LENGTH_SHORT).show();
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error processing place fetch: " + e.getMessage(), e);
                            Toast.makeText(getContext(), "Failed to find location", Toast.LENGTH_SHORT).show();
                        }
                    }).addOnFailureListener(e -> {
                        Log.e(TAG, "Failed to fetch place: " + e.getMessage(), e);
                        Toast.makeText(getContext(), "Failed to find location", Toast.LENGTH_SHORT).show();
                    });
                } else {
                    Log.w(TAG, "No predictions found for query: " + searchEditText.getText().toString());
                    Toast.makeText(getContext(), "No locations found", Toast.LENGTH_SHORT).show();
                }
            } catch (Exception e) {
                Log.e(TAG, "Error processing autocomplete predictions: " + e.getMessage(), e);
                Toast.makeText(getContext(), "Search failed", Toast.LENGTH_SHORT).show();
            }
        }).addOnFailureListener(e -> {
            Log.e(TAG, "Search failed: " + e.getMessage(), e);
            Toast.makeText(getContext(), "Search failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(getContext(), "Location permission granted", Toast.LENGTH_SHORT).show();
            showLocationSelectionDialog();
        } else {
            Toast.makeText(getContext(), "Location permission denied", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadGroceryList() {
        Log.d(TAG, "loadGroceryList called");
        if (groceryListener != null && groceryRef != null) {
            groceryRef.removeEventListener(groceryListener);
            Log.d(TAG, "Removed existing grocery list listener before re-adding");
        }

        groceryListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                Log.d(TAG, "onDataChange triggered");
                Map<String, List<GroceryItem>> categorizedItems = new HashMap<>();
                if (!snapshot.exists()) {
                    Log.d(TAG, "No data found in grocery list");
                    viewModel.setCategorizedItems(categorizedItems);
                    adapter.updateData(categorizedItems);
                    updateEmptyStateVisibility(categorizedItems);
                    return;
                }
                for (DataSnapshot categorySnapshot : snapshot.getChildren()) {
                    String category = categorySnapshot.getKey();
                    Log.d(TAG, "Found category: " + category);
                    List<GroceryItem> items = new ArrayList<>();
                    for (DataSnapshot itemSnapshot : categorySnapshot.getChildren()) {
                        GroceryItem item = itemSnapshot.getValue(GroceryItem.class);
                        if (item != null && item.getName() != null && !item.getName().isEmpty()) {
                            item.setId(itemSnapshot.getKey());
                            if (item.getQuantity() == null) item.setQuantity("");
                            if (item.getUnit() == null) item.setUnit("");
                            if (item.getCategory() == null) item.setCategory(category);
                            items.add(item);
                            Log.d(TAG, "Loaded item: " + item.getName() + ", Quantity: " + item.getQuantity() + ", Unit: " + item.getUnit() + ", Category: " + item.getCategory());
                        } else {
                            Log.w(TAG, "Removing invalid item for key: " + itemSnapshot.getKey());
                            itemSnapshot.getRef().removeValue((error, ref) -> {
                                if (error != null) {
                                    Log.e(TAG, "Failed to remove invalid item: " + error.getMessage());
                                } else {
                                    Log.d(TAG, "Successfully removed invalid item: " + itemSnapshot.getKey());
                                }
                            });
                        }
                    }
                    if (!items.isEmpty()) {
                        items.sort((item1, item2) -> {
                            if (item1.isPurchased() == item2.isPurchased()) {
                                return item1.getName().compareToIgnoreCase(item2.getName());
                            }
                            return item1.isPurchased() ? 1 : -1;
                        });
                        categorizedItems.put(category, items);
                        Log.d(TAG, "Added " + items.size() + " items to category: " + category);
                    } else {
                        Log.d(TAG, "No valid items found for category: " + category);
                    }
                }
                Log.d(TAG, "Total categories loaded: " + categorizedItems.size());
                viewModel.setCategorizedItems(categorizedItems);
                if (adapter != null) {
                    adapter.updateData(categorizedItems);
                    Log.d(TAG, "Adapter updated with new data");
                    updateEmptyStateVisibility(categorizedItems);
                } else {
                    Log.e(TAG, "Adapter is null, cannot update data");
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Log.e(TAG, "Failed to load grocery list: " + error.getMessage());
                Toast.makeText(getContext(), "Failed to load grocery list: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        groceryRef.addValueEventListener(groceryListener);
        Log.d(TAG, "Added grocery list listener");
    }

    private void updateEmptyStateVisibility(Map<String, List<GroceryItem>> categorizedItems) {
        if (categorizedItems.isEmpty()) {
            groceryRecyclerView.setVisibility(View.GONE);
            emptyStateView.setVisibility(View.VISIBLE);
        } else {
            groceryRecyclerView.setVisibility(View.VISIBLE);
            emptyStateView.setVisibility(View.GONE);
        }
    }

    public static void addRecipeToGroceryList(Recipe recipe, String userId, DatabaseReference.CompletionListener completionListener) {
        DatabaseReference groceryRef = FirebaseDatabase.getInstance().getReference("mealmate1/users/" + userId + "/groceryList");
        Map<String, List<GroceryItem>> categorized = new HashMap<>();

        List<GroceryItem> allItems = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients().values()) {
            if (ingredient.getName() == null || ingredient.getName().isEmpty()) {
                Log.w(TAG, "Skipping ingredient with null or empty name");
                continue;
            }
            String category = categorizeIngredient(ingredient.getName());
            String quantity = ingredient.getQuantity() != null ? String.valueOf(ingredient.getQuantity()) : "";
            String unit = ingredient.getUnit() != null ? ingredient.getUnit() : "";
            GroceryItem groceryItem = new GroceryItem(
                    ingredient.getName(),
                    quantity,
                    unit,
                    category
            );
            categorized.computeIfAbsent(category, k -> new ArrayList<>()).add(groceryItem);
            allItems.add(groceryItem);
            Log.d(TAG, "Adding item: " + groceryItem.getName() + ", Category: " + category);
        }

        int totalItems = allItems.size();
        Log.d(TAG, "Total items to process: " + totalItems);

        if (totalItems == 0) {
            Log.d(TAG, "No valid items to add to grocery list");
            completionListener.onComplete(null, null);
            return;
        }

        int[] itemsProcessed = {0};
        DatabaseError[] lastError = {null};

        for (Map.Entry<String, List<GroceryItem>> entry : categorized.entrySet()) {
            String category = entry.getKey();
            List<GroceryItem> items = entry.getValue();

            findExistingCategory(category, groceryRef, existingCategory -> {
                for (GroceryItem item : items) {
                    item.setCategory(existingCategory);
                    String key = groceryRef.child(existingCategory).push().getKey();
                    if (key != null) {
                        item.setId(key);
                        groceryRef.child(existingCategory).child(key).setValue(item, (error, ref) -> {
                            itemsProcessed[0]++;
                            Log.d(TAG, "Processed item " + itemsProcessed[0] + " of " + totalItems + ": " + item.getName());
                            if (error != null) {
                                lastError[0] = error;
                                Log.e(TAG, "Error saving item: " + error.getMessage());
                            }
                            if (itemsProcessed[0] == totalItems) {
                                Log.d(TAG, "All items processed, calling completion listener");
                                completionListener.onComplete(lastError[0], ref);
                            }
                        });
                    } else {
                        itemsProcessed[0]++;
                        lastError[0] = DatabaseError.fromException(new Exception("Failed to generate key for item"));
                        Log.e(TAG, "Failed to generate key for item");
                        if (itemsProcessed[0] == totalItems) {
                            Log.d(TAG, "All items processed (with error), calling completion listener");
                            completionListener.onComplete(lastError[0], null);
                        }
                    }
                }
            });
        }
    }

    private static String categorizeIngredient(String name) {
        if (name == null) return "Others";
        name = name.toLowerCase().trim();

        if (name.contains("chicken") || name.contains("beef") || name.contains("pork") ||
                name.contains("fish") || name.contains("salmon") || name.contains("tuna") ||
                name.contains("shrimp") || name.contains("egg") || name.contains("tofu") ||
                name.contains("turkey") || name.contains("lamb")) {
            return "Proteins";
        } else if (name.contains("rice") || name.contains("wheat") || name.contains("bread") ||
                name.contains("pasta") || name.contains("quinoa") || name.contains("oats") ||
                name.contains("barley") || name.contains("flour") || name.contains("noodle")) {
            return "Grains";
        } else if (name.contains("tomato") || name.contains("carrot") || name.contains("lettuce") ||
                name.contains("onion") || name.contains("broccoli") || name.contains("spinach") ||
                name.contains("pepper") || name.contains("cucumber") || name.contains("zucchini") ||
                name.contains("potato") || name.contains("mushroom") || name.contains("garlic")) {
            return "Vegetables";
        } else if (name.contains("apple") || name.contains("banana") || name.contains("orange") ||
                name.contains("lemon") || name.contains("lime") || name.contains("avocado") ||
                name.contains("strawberry") || name.contains("blueberry") || name.contains("mango") ||
                name.contains("pineapple")) {
            return "Fruits";
        } else if (name.contains("milk") || name.contains("cheese") || name.contains("yogurt") ||
                name.contains("butter") || name.contains("cream") || name.contains("sour cream")) {
            return "Dairy";
        } else if (name.contains("sauce") || name.contains("soy") || name.contains("vinegar") ||
                name.contains("oil") || name.contains("salt") || name.contains("pepper") ||
                name.contains("sugar") || name.contains("honey") || name.contains("mustard") ||
                name.contains("ketchup") || name.contains("mayo") || name.contains("spice") ||
                name.contains("herb") || name.contains("basil") || name.contains("oregano") ||
                name.contains("thyme") || name.contains("rosemary")) {
            return "Condiments & Spices";
        } else {
            return "Others";
        }
    }

    private void updateGroceryItem(String category, String itemId, GroceryItem updatedItem) {
        if (itemId == null) {
            Toast.makeText(getContext(), "Item ID is null, cannot update", Toast.LENGTH_SHORT).show();
            return;
        }
        groceryRef.child(category).child(itemId).setValue(updatedItem, (error, ref) -> {
            if (error != null) {
                Toast.makeText(getContext(), "Failed to update item: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void deleteGroceryItem(String category, String itemId) {
        if (itemId == null) {
            Toast.makeText(getContext(), "Item ID is null, cannot delete", Toast.LENGTH_SHORT).show();
            return;
        }
        groceryRef.child(category).child(itemId).removeValue((error, ref) -> {
            if (error != null) {
                Toast.makeText(getContext(), "Failed to delete item: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(getContext(), "Item deleted", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void deleteSelectedItems() {
        Map<String, List<GroceryItem>> categorizedItems = viewModel.getCategorizedItems();
        List<Map.Entry<String, String>> itemsToDelete = new ArrayList<>();

        for (Map.Entry<String, List<GroceryItem>> entry : categorizedItems.entrySet()) {
            String category = entry.getKey();
            List<GroceryItem> items = entry.getValue();
            for (GroceryItem item : items) {
                if (item.isSelected()) {
                    itemsToDelete.add(new AbstractMap.SimpleEntry<>(category, item.getId()));
                    item.setSelected(false);
                }
            }
        }

        if (itemsToDelete.isEmpty()) {
            Toast.makeText(getContext(), "No items selected to delete", Toast.LENGTH_SHORT).show();
            return;
        }

        for (Map.Entry<String, String> entry : itemsToDelete) {
            String category = entry.getKey();
            String itemId = entry.getValue();
            deleteGroceryItem(category, itemId);
        }

        Toast.makeText(getContext(), "Deleted " + itemsToDelete.size() + " selected items", Toast.LENGTH_SHORT).show();
        adapter.updateData(viewModel.getCategorizedItems());
    }

    private void markSelectedItemsAsPurchased() {
        Map<String, List<GroceryItem>> categorizedItems = viewModel.getCategorizedItems();
        List<Map.Entry<String, String>> itemsToMark = new ArrayList<>();

        for (Map.Entry<String, List<GroceryItem>> entry : categorizedItems.entrySet()) {
            String category = entry.getKey();
            List<GroceryItem> items = entry.getValue();
            for (GroceryItem item : items) {
                if (item.isSelected()) {
                    itemsToMark.add(new AbstractMap.SimpleEntry<>(category, item.getId()));
                    item.setSelected(false);
                }
            }
        }

        if (itemsToMark.isEmpty()) {
            Toast.makeText(getContext(), "No items selected to mark as purchased", Toast.LENGTH_SHORT).show();
            return;
        }

        for (Map.Entry<String, String> entry : itemsToMark) {
            String category = entry.getKey();
            String itemId = entry.getValue();
            groceryRef.child(category).child(itemId).child("purchased").setValue(true, (error, ref) -> {
                if (error != null) {
                    Toast.makeText(getContext(), "Failed to mark item as purchased: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        }

        Toast.makeText(getContext(), "Marked " + itemsToMark.size() + " items as purchased", Toast.LENGTH_SHORT).show();
        adapter.updateData(viewModel.getCategorizedItems());
    }

    private void shareSelectedItems() {
        Map<String, List<GroceryItem>> categorizedItems = viewModel.getCategorizedItems();
        Map<String, List<GroceryItem>> selectedItems = new HashMap<>();

        for (Map.Entry<String, List<GroceryItem>> entry : categorizedItems.entrySet()) {
            String category = entry.getKey();
            List<GroceryItem> items = entry.getValue();
            List<GroceryItem> checkedItems = new ArrayList<>();
            for (GroceryItem item : items) {
                if (item.isSelected()) {
                    checkedItems.add(item);
                    item.setSelected(false);
                }
            }
            if (!checkedItems.isEmpty()) {
                selectedItems.put(category, checkedItems);
            }
        }

        if (selectedItems.isEmpty()) {
            Toast.makeText(getContext(), "No items selected to share", Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder shareText = new StringBuilder("My Grocery List:\n\n");
        for (Map.Entry<String, List<GroceryItem>> entry : selectedItems.entrySet()) {
            String category = entry.getKey();
            List<GroceryItem> items = entry.getValue();
            shareText.append(category).append(":\n");
            for (GroceryItem item : items) {
                shareText.append("- ")
                        .append(item.getName())
                        .append(" (")
                        .append(item.getQuantity())
                        .append(" ")
                        .append(item.getUnit())
                        .append(")\n");
            }
            shareText.append("\n");
        }

        if (selectedLocation != null) {
            String mapsLink = "https://www.google.com/maps/search/?api=1&query=" + selectedLocation.latitude + "," + selectedLocation.longitude;
            shareText.append("Store Location: ").append(mapsLink).append("\n");
        } else {
            shareText.append("Store Location: Not selected\n");
        }

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "My Grocery List");
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareText.toString());
        startActivity(Intent.createChooser(shareIntent, "Share Grocery List"));
        adapter.updateData(viewModel.getCategorizedItems());
    }
}