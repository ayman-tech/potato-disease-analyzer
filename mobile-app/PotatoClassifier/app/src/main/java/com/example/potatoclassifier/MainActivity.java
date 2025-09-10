package com.example.potatoclassifier;

import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.appcompat.app.AlertDialog;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;

public class MainActivity extends AppCompatActivity {

    private ImageView imageView;
    private TextView labelTV;
    private Button startBT, runBT;
    private AssetManager assetManager;
    private RestHandler restHandler;
    private Uri currentPhotoUri; // To store the URI of the image captured by camera

    private final String TAG = "MainClass";
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        currentPhotoUri = null;
        restHandler = new RestHandler(getApplicationContext());
        imageView = findViewById(R.id.imgView);
        startBT = findViewById(R.id.startBT);
        runBT = findViewById(R.id.runBT);
        labelTV = findViewById(R.id.labelTV);

        labelTV.setText("");
        startBT.setOnClickListener(v -> {
            currentPhotoUri = null;
            imageView.setImageDrawable(null);
            labelTV.setText("");
            checkPermissionsAndShowDialog();
        });
        runBT.setOnClickListener(v -> {
            labelTV.setText("Processing");
            SendRequest();
        });
    }
    private void SendRequest(){
        if(currentPhotoUri==null) {
            Log.i(TAG, "No image selected");
            labelTV.setText("No Img selected");
        }
        else{
            try {
                Log.i(TAG, "Sending request");
                restHandler.uploadImage(
                        getApplicationContext(),
                        currentPhotoUri,
                        new MyResultCallback(){
                            @Override
                            public void onSuccess(HashMap<String, String> resultMap) {
                                Log.i(TAG, "Response "+resultMap.get("code"));
                                labelTV.setText(
                                        String.format("%s : %s",resultMap.get("disease"), resultMap.get("confidence"))
                                );
                            }

                            @Override
                            public void onFailure(HashMap<String, String> resultMap) {
                                Log.i(TAG, "Failure Returned");
                            }
                        }
                );
            } catch (Exception e) {
                Log.i(TAG, "Error getting response");
                labelTV.setText("Error encountered");
                throw new RuntimeException(e);
            }
        }
    }

    // Register for activity results
    private final ActivityResultLauncher<Intent> pickImageGallery = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    currentPhotoUri = result.getData().getData();
                    if (currentPhotoUri != null) {
                        imageView.setImageURI(currentPhotoUri);
                        Toast.makeText(this, "Image from Gallery selected", Toast.LENGTH_SHORT).show();
                        Log.i(TAG, "Image from Gallery selected");
                    }
                } else {
                    Toast.makeText(this, "Gallery selection cancelled", Toast.LENGTH_SHORT).show();
                }
            }
    );

    private final ActivityResultLauncher<Intent> takePictureCamera = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    if (currentPhotoUri != null) {
                        imageView.setImageURI(currentPhotoUri);
                        Toast.makeText(this, "Image from Camera captured", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    // If the camera activity was cancelled, delete the temporary file if it exists
                    if (currentPhotoUri != null) {
                        getContentResolver().delete(currentPhotoUri, null, null);
                        currentPhotoUri = null;
                    }
                    Toast.makeText(this, "Camera capture cancelled", Toast.LENGTH_SHORT).show();
                }
            }
    );

    // Permission launcher for camera and storage
    private final ActivityResultLauncher<String[]> requestPermissionsLauncher =
        registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), permissions -> {
            boolean cameraGranted = permissions.getOrDefault(android.Manifest.permission.CAMERA, false);
            boolean writeStorageGranted = true; // Assume granted for modern Android
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) { // For Android 9 and below
                writeStorageGranted = permissions.getOrDefault(android.Manifest.permission.WRITE_EXTERNAL_STORAGE, false);
            } else if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) { // For Android 10-12
                writeStorageGranted = permissions.getOrDefault(android.Manifest.permission.READ_EXTERNAL_STORAGE, false);
            }
            // For Android 13+ (API 33+), READ_MEDIA_IMAGES permission is used, WRITE_EXTERNAL_STORAGE is not needed for media
            // Also, READ_EXTERNAL_STORAGE is not needed for Android 13+ if only accessing media created by the app itself.

            if (cameraGranted && writeStorageGranted) {
                // Permissions granted, show selection dialog
                showImageSourceDialog();
            } else {
                Toast.makeText(this, "Permissions are required to pick images.", Toast.LENGTH_LONG).show();
            }
        });

    private void checkPermissionsAndShowDialog() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            String[] permissions;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Android 13 (API 33) and above
                permissions = new String[]{android.Manifest.permission.CAMERA, android.Manifest.permission.READ_MEDIA_IMAGES};
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Android 10 (API 29) to Android 12 (API 32)
                permissions = new String[]{android.Manifest.permission.CAMERA, android.Manifest.permission.READ_EXTERNAL_STORAGE};
            } else {
                // Android 9 (API 28) and below
                permissions = new String[]{android.Manifest.permission.CAMERA, android.Manifest.permission.WRITE_EXTERNAL_STORAGE, android.Manifest.permission.READ_EXTERNAL_STORAGE};
            }

            boolean allGranted = true;
            for (String permission : permissions) {
                if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }

            if (allGranted) {
                showImageSourceDialog();
            } else {
                requestPermissionsLauncher.launch(permissions);
            }
        } else {
            // Permissions not required for Android M (API 23) and below at runtime
            showImageSourceDialog();
        }
    }

    private void showImageSourceDialog() {
        String[] options = {"Camera", "Gallery"};
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Choose Image Source");
        builder.setItems(options, (dialog, which) -> {
            if (which == 0) { // Camera
                openCamera();
            } else { // Gallery
                openGallery();
            }
        });
        builder.show();
    }

    private void openCamera() {
        Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        // Ensure that there's a camera activity to handle the intent
        if (takePictureIntent.resolveActivity(getPackageManager()) != null) {
            // Create the File where the photo should go
            File photoFile = null;
            try {
                photoFile = createImageFile();
            } catch (IOException ex) {
                Log.e(TAG, "Error creating image file", ex);
                Toast.makeText(this, "Error creating image file", Toast.LENGTH_SHORT).show();
            }
            // Continue only if the File was successfully created
            if (photoFile != null) {
                currentPhotoUri = FileProvider.getUriForFile(
                        this,
                        getApplicationContext().getPackageName() + ".fileprovider",
                        photoFile
                );
                takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, currentPhotoUri);
                takePictureCamera.launch(takePictureIntent);
            }
        } else {
            Toast.makeText(this, "No camera app found", Toast.LENGTH_SHORT).show();
        }
    }

    private File createImageFile() throws IOException {
        // Create an image file name
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String imageFileName = "JPEG_" + timeStamp + "_";
        File storageDir = getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES);
        // If storageDir is null, handle the error (e.g., no external storage available)
        if (storageDir == null) {
            throw new IOException("External storage not available for pictures.");
        }
        return File.createTempFile(
                imageFileName,  /* prefix */
                ".jpg",         /* suffix */
                storageDir      /* directory */
        );
    }

    private void openGallery() {
        Intent pickPhoto = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        pickImageGallery.launch(pickPhoto);
    }

    // You might also want to save the image to MediaStore after capturing for it to appear in the gallery
    private void galleryAddPic() {
        if (currentPhotoUri != null) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, Objects.requireNonNull(currentPhotoUri.getLastPathSegment()));
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
            }

            Uri collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            Uri itemUri = getContentResolver().insert(collection, values);

            if (itemUri != null) {
                try (java.io.OutputStream fos = getContentResolver().openOutputStream(itemUri)) {
                    if (fos != null) {
                        java.io.InputStream is = getContentResolver().openInputStream(currentPhotoUri);
                        if (is != null) {
                            byte[] buffer = new byte[1024];
                            int length;
                            while ((length = is.read(buffer)) != -1) {
                                fos.write(buffer, 0, length);
                            }
                            is.close();
                        }
                        fos.close();
                    }
                } catch (IOException e) {
                    Log.e(TAG, "Error saving image to gallery", e);
                } finally {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear();
                        values.put(MediaStore.Images.Media.IS_PENDING, 0);
                        getContentResolver().update(itemUri, values, null, null);
                    }
                    // Delete the temporary file created by the camera
                    getContentResolver().delete(currentPhotoUri, null, null);
                    currentPhotoUri = null;
                }
            }
        }
    }
}
