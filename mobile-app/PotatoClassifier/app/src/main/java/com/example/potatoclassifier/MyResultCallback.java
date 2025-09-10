package com.example.potatoclassifier;

import java.util.HashMap;

public interface MyResultCallback {
    void onSuccess(HashMap<String, String> resultMap);
    void onFailure(HashMap<String, String> resultMap);
}
