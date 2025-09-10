package com.example.potatoclassifier;
public class MyResponse {
    private String className;
    private String confidence; // Or whatever your server returns

    public String getClassName() {
        return className;
    }

    public String getConfidence() {
        return confidence;
    }
}