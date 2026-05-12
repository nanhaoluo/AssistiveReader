package top.cartol.ecochain.network;

import android.os.Handler;
import android.os.Looper;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import top.cartol.ecochain.model.NFTItem;
import top.cartol.ecochain.model.RecycleStation;
import top.cartol.ecochain.model.User;

public class ApiClient {
    private static final String BASE_URL = "https://api.cartol.top/ecochain/v2/";
    private static final String API_ENDPOINT = "https://api.cartol.top/ecochain/v2/index.php";
    
    private static ApiClient instance;
    private OkHttpClient httpClient;
    private Gson gson;
    private Handler mainHandler;

    private ApiClient() {
        httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
        gson = new Gson();
        mainHandler = new Handler(Looper.getMainLooper());
    }

    public static synchronized ApiClient getInstance() {
        if (instance == null) {
            instance = new ApiClient();
        }
        return instance;
    }

    public interface ApiCallback<T> {
        void onSuccess(T data);
        void onError(String error);
    }

    // 用户登录
    public void login(String username, String password, ApiCallback<User> callback) {
        String json = gson.toJson(new LoginRequest(username, password));
        RequestBody body = RequestBody.create(json, MediaType.get("application/json; charset=utf-8"));
        
        Request request = new Request.Builder()
                .url(API_ENDPOINT + "?module=auth&action=login")
                .post(body)
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                mainHandler.post(() -> callback.onError("网络连接失败: " + e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body().string();
                mainHandler.post(() -> {
                    if (response.isSuccessful()) {
                        try {
                            ApiResponse<User> apiResponse = gson.fromJson(responseBody, 
                                    new TypeToken<ApiResponse<User>>(){}.getType());
                            if (apiResponse.isSuccess()) {
                                callback.onSuccess(apiResponse.getData());
                            } else {
                                callback.onError(apiResponse.getMessage());
                            }
                        } catch (Exception e) {
                            callback.onError("数据解析失败");
                        }
                    } else {
                        callback.onError("登录失败: " + response.code());
                    }
                });
            }
        });
    }

    // 用户注册
    public void register(String username, String email, String password, ApiCallback<User> callback) {
        String json = gson.toJson(new RegisterRequest(username, email, password));
        RequestBody body = RequestBody.create(json, MediaType.get("application/json; charset=utf-8"));
        
        Request request = new Request.Builder()
                .url(API_ENDPOINT + "?module=auth&action=register")
                .post(body)
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                mainHandler.post(() -> callback.onError("网络连接失败: " + e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body().string();
                mainHandler.post(() -> {
                    if (response.isSuccessful()) {
                        try {
                            ApiResponse<User> apiResponse = gson.fromJson(responseBody, 
                                    new TypeToken<ApiResponse<User>>(){}.getType());
                            if (apiResponse.isSuccess()) {
                                callback.onSuccess(apiResponse.getData());
                            } else {
                                callback.onError(apiResponse.getMessage());
                            }
                        } catch (Exception e) {
                            callback.onError("数据解析失败");
                        }
                    } else {
                        callback.onError("注册失败: " + response.code());
                    }
                });
            }
        });
    }

    // 获取NFT列表
    public void getNFTList(ApiCallback<List<NFTItem>> callback) {
        Request request = new Request.Builder()
                .url(API_ENDPOINT + "?module=nft&action=list")
                .get()
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                mainHandler.post(() -> callback.onError("网络连接失败: " + e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body().string();
                mainHandler.post(() -> {
                    if (response.isSuccessful()) {
                        try {
                            Type listType = new TypeToken<ApiResponse<List<NFTItem>>>(){}.getType();
                            ApiResponse<List<NFTItem>> apiResponse = gson.fromJson(responseBody, listType);
                            if (apiResponse.isSuccess()) {
                                callback.onSuccess(apiResponse.getData());
                            } else {
                                callback.onError(apiResponse.getMessage());
                            }
                        } catch (Exception e) {
                            callback.onError("数据解析失败");
                        }
                    } else {
                        callback.onError("获取NFT列表失败: " + response.code());
                    }
                });
            }
        });
    }

    // 获取回收站列表
    public void getRecycleStations(ApiCallback<List<RecycleStation>> callback) {
        Request request = new Request.Builder()
                .url(API_ENDPOINT + "?module=recycle&action=pois")
                .get()
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                mainHandler.post(() -> callback.onError("网络连接失败: " + e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body().string();
                mainHandler.post(() -> {
                    if (response.isSuccessful()) {
                        try {
                            Type listType = new TypeToken<ApiResponse<List<RecycleStation>>>(){}.getType();
                            ApiResponse<List<RecycleStation>> apiResponse = gson.fromJson(responseBody, listType);
                            if (apiResponse.isSuccess()) {
                                callback.onSuccess(apiResponse.getData());
                            } else {
                                callback.onError(apiResponse.getMessage());
                            }
                        } catch (Exception e) {
                            callback.onError("数据解析失败");
                        }
                    } else {
                        callback.onError("获取回收站列表失败: " + response.code());
                    }
                });
            }
        });
    }

    // 检查版本更新
    public void checkVersion(ApiCallback<VersionInfo> callback) {
        Request request = new Request.Builder()
                .url(API_ENDPOINT + "?module=version&action=get")
                .get()
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                mainHandler.post(() -> callback.onError("检查更新失败: " + e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body().string();
                mainHandler.post(() -> {
                    if (response.isSuccessful()) {
                        try {
                            VersionInfo versionInfo = gson.fromJson(responseBody, VersionInfo.class);
                            callback.onSuccess(versionInfo);
                        } catch (Exception e) {
                            callback.onError("数据解析失败");
                        }
                    } else {
                        callback.onError("检查更新失败: " + response.code());
                    }
                });
            }
        });
    }

    // 请求和响应数据类
    private static class LoginRequest {
        private String username;
        private String password;

        public LoginRequest(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }

    private static class RegisterRequest {
        private String username;
        private String email;
        private String password;

        public RegisterRequest(String username, String email, String password) {
            this.username = username;
            this.email = email;
            this.password = password;
        }
    }

    private static class ApiResponse<T> {
        private boolean success;
        private String message;
        private T data;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        public T getData() {
            return data;
        }
    }

    public static class VersionInfo {
        private String version;
        private String thisid;
        private String updateLog;
        private String releasedate;
        private String downloadUrl;

        // Getters
        public String getVersion() { return version; }
        public String getThisid() { return thisid; }
        public String getUpdateLog() { return updateLog; }
        public String getReleasedate() { return releasedate; }
        public String getDownloadUrl() { return downloadUrl; }
    }
}

