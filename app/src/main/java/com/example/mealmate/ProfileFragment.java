package com.example.mealmate;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import de.hdodenhof.circleimageview.CircleImageView;

public class ProfileFragment extends Fragment {

    private CircleImageView userImageView;
    private EditText fullNameEditText, addressEditText, emailEditText, mobileEditText;
    private Spinner genderSpinner;
    private Button changeImageButton, editProfileButton;
    private ImageView menuIcon;
    private Switch notificationsSwitch, darkModeSwitch;
    private TextView createdRecipesCount, favoriteRecipesCount, mealPlansCount;
    private DatabaseReference userRef;
    private FirebaseUser currentUser;
    private Uri selectedImageUri;
    private ActivityResultLauncher<Intent> imagePickerLauncher;
    private boolean isEditing = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
        imagePickerLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                selectedImageUri = result.getData().getData();
                Glide.with(this).load(selectedImageUri).into(userImageView);
            }
        });
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        // Initialize views
        initializeViews(view);
        
        // Set up listeners
        setupListeners();
        
        // Load user data
        loadUserProfile();
        loadUserStatistics();
        loadUserPreferences();

        return view;
    }

    private void initializeViews(View view) {
        userImageView = view.findViewById(R.id.userImageView);
        fullNameEditText = view.findViewById(R.id.fullNameEditText);
        addressEditText = view.findViewById(R.id.addressEditText);
        emailEditText = view.findViewById(R.id.emailEditText);
        mobileEditText = view.findViewById(R.id.mobileEditText);
        genderSpinner = view.findViewById(R.id.genderSpinner);
        changeImageButton = view.findViewById(R.id.changeImageButton);
        editProfileButton = view.findViewById(R.id.editProfileButton);
        menuIcon = view.findViewById(R.id.menu_icon);
        notificationsSwitch = view.findViewById(R.id.notificationsSwitch);
        darkModeSwitch = view.findViewById(R.id.darkModeSwitch);
        createdRecipesCount = view.findViewById(R.id.createdRecipesCount);
        favoriteRecipesCount = view.findViewById(R.id.favoriteRecipesCount);
        mealPlansCount = view.findViewById(R.id.mealPlansCount);

        // Setup gender spinner
        ArrayAdapter<CharSequence> genderAdapter = ArrayAdapter.createFromResource(getContext(),
                R.array.gender_options, android.R.layout.simple_spinner_item);
        genderAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        genderSpinner.setAdapter(genderAdapter);
    }

    private void setupListeners() {
        currentUser = FirebaseAuth.getInstance().getCurrentUser();
        userRef = FirebaseDatabase.getInstance().getReference("mealmate1/users/" + currentUser.getUid());

        changeImageButton.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK);
            intent.setType("image/*");
            imagePickerLauncher.launch(intent);
        });

        editProfileButton.setOnClickListener(v -> toggleEditMode());

        menuIcon.setOnClickListener(v -> showOptionsMenu());

        setupEditTextListeners();
        setupPreferenceListeners();
    }

    private void setupEditTextListeners() {
        fullNameEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_NEXT || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                addressEditText.requestFocus();
                return true;
            }
            return false;
        });

        addressEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_NEXT || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                emailEditText.requestFocus();
                return true;
            }
            return false;
        });

        emailEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_NEXT || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                mobileEditText.requestFocus();
                return true;
            }
            return false;
        });

        mobileEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
                }
                return true;
            }
            return false;
        });
    }

    private void setupPreferenceListeners() {
        notificationsSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            userRef.child("preferences").child("notifications").setValue(isChecked)
                    .addOnFailureListener(e -> Toast.makeText(getContext(), "Failed to update notification preference", Toast.LENGTH_SHORT).show());
        });

        darkModeSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            userRef.child("preferences").child("darkMode").setValue(isChecked)
                    .addOnFailureListener(e -> Toast.makeText(getContext(), "Failed to update theme preference", Toast.LENGTH_SHORT).show());
        });
    }

    private void loadUserProfile() {
        userRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    String fullName = snapshot.child("fullName").getValue(String.class);
                    String address = snapshot.child("address").getValue(String.class);
                    String email = snapshot.child("email").getValue(String.class);
                    String mobile = snapshot.child("mobile").getValue(String.class);
                    String gender = snapshot.child("gender").getValue(String.class);
                    String imageUrl = snapshot.child("imageUrl").getValue(String.class);

                    fullNameEditText.setText(fullName != null ? fullName : "");
                    addressEditText.setText(address != null ? address : "");
                    emailEditText.setText(email != null ? email : currentUser.getEmail());
                    mobileEditText.setText(mobile != null ? mobile : "");
                    if (gender != null) {
                        int spinnerPosition = ((ArrayAdapter) genderSpinner.getAdapter()).getPosition(gender);
                        genderSpinner.setSelection(spinnerPosition);
                    }
                    if (imageUrl != null) {
                        Glide.with(ProfileFragment.this).load(imageUrl).into(userImageView);
                    }
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(getContext(), "Failed to load profile: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadUserStatistics() {
        DatabaseReference recipesRef = FirebaseDatabase.getInstance().getReference("mealmate1/recipes");
        
        // Count created recipes
        recipesRef.child("recentlyAdded").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                int count = 0;
                for (DataSnapshot recipeSnapshot : snapshot.getChildren()) {
                    // Check if the recipe belongs to the current user
                    // Since we don't have a userId field in the Recipe class, we'll count all recipes
                    // This is a workaround - ideally, we should add a userId field to the Recipe class
                    count++;
                }
                createdRecipesCount.setText(String.valueOf(count));
            }

            @Override
            public void onCancelled(DatabaseError error) {
                createdRecipesCount.setText("0");
                Toast.makeText(getContext(), "Failed to load created recipes count", Toast.LENGTH_SHORT).show();
            }
        });

        // Count favorite recipes - favorites are stored in the user's node
        DatabaseReference userFavoritesRef = FirebaseDatabase.getInstance().getReference("mealmate1/users")
                .child(currentUser.getUid()).child("favoriteRecipes");
        userFavoritesRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                favoriteRecipesCount.setText(String.valueOf(snapshot.getChildrenCount()));
            }

            @Override
            public void onCancelled(DatabaseError error) {
                favoriteRecipesCount.setText("0");
                Toast.makeText(getContext(), "Failed to load favorites count", Toast.LENGTH_SHORT).show();
            }
        });

        // Count meal plans - meal plans are stored in the mealPlans node
        DatabaseReference mealPlansRef = FirebaseDatabase.getInstance().getReference("mealmate1/mealPlans")
                .child(currentUser.getUid());
        mealPlansRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                // Count the number of days that have recipes
                int daysWithRecipes = 0;
                for (DataSnapshot daySnapshot : snapshot.getChildren()) {
                    DataSnapshot recipesSnapshot = daySnapshot.child("recipes");
                    if (recipesSnapshot.exists() && recipesSnapshot.getChildrenCount() > 0) {
                        daysWithRecipes++;
                    }
                }
                mealPlansCount.setText(String.valueOf(daysWithRecipes));
            }

            @Override
            public void onCancelled(DatabaseError error) {
                mealPlansCount.setText("0");
                Toast.makeText(getContext(), "Failed to load meal plans count", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadUserPreferences() {
        userRef.child("preferences").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    Boolean notifications = snapshot.child("notifications").getValue(Boolean.class);
                    Boolean darkMode = snapshot.child("darkMode").getValue(Boolean.class);
                    
                    notificationsSwitch.setChecked(notifications != null ? notifications : true);
                    darkModeSwitch.setChecked(darkMode != null ? darkMode : false);
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(getContext(), "Failed to load preferences", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showOptionsMenu() {
        androidx.appcompat.widget.PopupMenu popup = new androidx.appcompat.widget.PopupMenu(getContext(), menuIcon);
        popup.getMenuInflater().inflate(R.menu.profile_menu, popup.getMenu());
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_change_password) {
                showChangePasswordDialog();
                return true;
            } else if (item.getItemId() == R.id.action_logout) {
                logout();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void toggleEditMode() {
        if (isEditing) {
            saveUserProfile();
            isEditing = false;
            editProfileButton.setText("Edit Profile");
            changeImageButton.setVisibility(View.GONE);
            setFieldsEditable(false);
        } else {
            isEditing = true;
            editProfileButton.setText("Save Changes");
            changeImageButton.setVisibility(View.VISIBLE);
            setFieldsEditable(true);
        }
    }

    private void setFieldsEditable(boolean editable) {
        fullNameEditText.setEnabled(editable);
        addressEditText.setEnabled(editable);
        emailEditText.setEnabled(editable);
        mobileEditText.setEnabled(editable);
        genderSpinner.setEnabled(editable);
    }

    private void saveUserProfile() {
        String fullName = fullNameEditText.getText().toString().trim();
        String address = addressEditText.getText().toString().trim();
        String email = emailEditText.getText().toString().trim();
        String mobile = mobileEditText.getText().toString().trim();
        String gender = genderSpinner.getSelectedItem().toString();
        String imageUrl = selectedImageUri != null ? selectedImageUri.toString() : null;

        if (fullName.isEmpty() || address.isEmpty() || email.isEmpty() || mobile.isEmpty() || gender.equals("Select Gender")) {
            Toast.makeText(getContext(), "Please fill all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        userRef.child("fullName").setValue(fullName);
        userRef.child("address").setValue(address);
        userRef.child("email").setValue(email);
        userRef.child("mobile").setValue(mobile);
        userRef.child("gender").setValue(gender);
        if (imageUrl != null) {
            userRef.child("imageUrl").setValue(imageUrl);
        }

        currentUser.updateEmail(email).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Toast.makeText(getContext(), "Profile updated successfully", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(getContext(), "Failed to update email: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showChangePasswordDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(getContext());
        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_change_password, null);
        builder.setView(dialogView);

        EditText currentPasswordEditText = dialogView.findViewById(R.id.currentPasswordEditText);
        EditText newPasswordEditText = dialogView.findViewById(R.id.newPasswordEditText);
        EditText confirmPasswordEditText = dialogView.findViewById(R.id.confirmPasswordEditText);

        builder.setTitle("Change Password")
                .setPositiveButton("Change", (dialog, which) -> {
                    String currentPassword = currentPasswordEditText.getText().toString().trim();
                    String newPassword = newPasswordEditText.getText().toString().trim();
                    String confirmPassword = confirmPasswordEditText.getText().toString().trim();

                    if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
                        Toast.makeText(getContext(), "Please fill all fields", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (!newPassword.equals(confirmPassword)) {
                        Toast.makeText(getContext(), "New passwords do not match", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // Reauthenticate user before changing password
                    currentUser.reauthenticate(com.google.firebase.auth.EmailAuthProvider
                            .getCredential(currentUser.getEmail(), currentPassword))
                            .addOnCompleteListener(task -> {
                                if (task.isSuccessful()) {
                                    currentUser.updatePassword(newPassword)
                                            .addOnCompleteListener(updateTask -> {
                                                if (updateTask.isSuccessful()) {
                                                    Toast.makeText(getContext(), "Password updated successfully", Toast.LENGTH_SHORT).show();
                                                } else {
                                                    Toast.makeText(getContext(), "Failed to update password: " + updateTask.getException().getMessage(), Toast.LENGTH_SHORT).show();
                                                }
                                            });
                                } else {
                                    Toast.makeText(getContext(), "Current password is incorrect", Toast.LENGTH_SHORT).show();
                                }
                            });
                })
                .setNegativeButton("Cancel", null);

        builder.create().show();
    }

    private void logout() {
        FirebaseAuth.getInstance().signOut();
        startActivity(new Intent(getActivity(), LoginActivity.class));
        getActivity().finish();
    }

    @Override
    public void onCreateOptionsMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
        super.onCreateOptionsMenu(menu, inflater);
        // We're using a PopupMenu instead of the options menu, so clear the default menu
        menu.clear();
    }
}