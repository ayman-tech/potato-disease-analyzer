package com.example.potatoclassifier;
import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Header;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;

public interface ApiInterface {

    @Multipart
    @POST("predict") // Replace with your actual API endpoint
    Call<MyResponse> uploadImage(
            @Part MultipartBody.Part image,
            @Header("Authorization") String authHeader
    );
}