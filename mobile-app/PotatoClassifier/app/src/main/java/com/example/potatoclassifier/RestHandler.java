package com.example.potatoclassifier;

import android.content.Context;
import android.content.res.AssetManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Properties;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RestHandler {

    private final String GCP_URL= "https://us-central1-molten-reserve-464817-n0.cloudfunctions.net/predict";
    private String ID_TOKEN;

    private OkHttpClient client;
    public String disease, confidence;
    private final String TAG = "RestHandler";
    public RestHandler(Context context) {
        client = new OkHttpClient();
        InputStream inputStream = null;
        Properties properties = new Properties();
        AssetManager assetManager = context.getAssets();
        try {
            inputStream = assetManager.open("env.properties");
            properties.load(inputStream);
            ID_TOKEN = properties.getProperty("ID_TOKEN");
        } catch (IOException e) {
            Log.e(TAG, "Not Able to find env.properties");
            e.printStackTrace();
            // Handle the error, e.g., log it or show a toast
        } finally {
            if (inputStream != null) {
                try {
                    inputStream.close();
                } catch (IOException e) {
                    Log.e(TAG, "Unable to clear input stream");
                    e.printStackTrace();
                }
            }
        }
    }
    public void uploadImage(Context context, Uri fileUri, MyResultCallback myResultCallback) {
        if (fileUri == null) {
            Log.i(TAG, "Please select an image first");
            return;
        }

        // Get the real path from the URI
        String filePath = getRealPathFromURI(context, fileUri);
        if (filePath == null) {
            Log.i(TAG, "Could not get image path");
            return;
        }

        File file = new File(filePath);

        // Create RequestBody for the image file
        RequestBody requestFile = RequestBody.create(MediaType.parse(context.getContentResolver().getType(fileUri)), file);

        // Create MultipartBody.Part from the RequestBody
        // "image" should match the @Part name in your ApiInterface
        MultipartBody.Part imagePart = MultipartBody.Part.createFormData("file", file.getName(), requestFile);

        // Create RequestBody for other fields (e.g., description)
        // RequestBody description = RequestBody.create(MediaType.parse("text/plain"), "This is a test image upload.");

        // Get Retrofit client
        ApiInterface apiService = ApiClient.getClient().create(ApiInterface.class);

        // Call the API
        Call<MyResponse> call = apiService.uploadImage(imagePart, "Bearer "+ID_TOKEN);
        // If you only send image: Call<MyResponse> call = apiService.uploadImageOnly(imagePart);


        call.enqueue(new Callback<MyResponse>() {

            @Override
            public void onResponse(Call<MyResponse> call, Response<MyResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    MyResponse myResponse = response.body();
                    HashMap<String, String> mp = new HashMap<>();
                    mp.put("disease", myResponse.getClassName());
                    mp.put("confidence", myResponse.getConfidence());
                    myResultCallback.onSuccess(mp);
                    Log.d(TAG, "Disease: " + myResponse.getClassName());
                    Log.d(TAG, "Confidence: " + myResponse.getConfidence());
                } else {
                    Log.e(TAG,  "Error: " + response.errorBody().toString());
                }
            }

            @Override
            public void onFailure(Call<MyResponse> call, Throwable t) {
                Log.e("Upload", "Error: " + t.getMessage(), t);
                HashMap<String, String> mp = new HashMap<>();
                mp.put("msg", t.getMessage());
                myResultCallback.onFailure(mp);
            }
        });
    }
    // Helper method to get the real path from URI (important for file handling)
    private String getRealPathFromURI(Context context, Uri contentUri) {
        String[] proj = {MediaStore.Images.Media.DATA};
        Cursor cursor = context.getContentResolver().query(contentUri, proj, null, null, null);
        if (cursor == null) return null;
        int column_index = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA);
        cursor.moveToFirst();
        String path = cursor.getString(column_index);
        cursor.close();
        return path;
    }
}
