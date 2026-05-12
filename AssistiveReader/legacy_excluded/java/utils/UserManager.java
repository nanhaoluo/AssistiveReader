package top.cartol.ecochain.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;

import top.cartol.ecochain.model.User;

public class UserManager {
    private static final String PREF_NAME = "user_prefs";
    private static final String KEY_USER_INFO = "user_info";
    private static final String KEY_IS_LOGGED_IN = "is_logged_in";
    private static final String KEY_TOKEN = "token";

    private static UserManager instance;
    private SharedPreferences preferences;
    private Gson gson;
    private User currentUser;

    private UserManager(Context context) {
        preferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        gson = new Gson();
        loadUserInfo();
    }

    public static synchronized UserManager getInstance(Context context) {
        if (instance == null) {
            instance = new UserManager(context.getApplicationContext());
        }
        return instance;
    }

    public boolean isLoggedIn() {
        return preferences.getBoolean(KEY_IS_LOGGED_IN, false) && currentUser != null;
    }

    public void login(User user, String token) {
        currentUser = user;
        currentUser.setLastLoginTime(System.currentTimeMillis());
        
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putString(KEY_USER_INFO, gson.toJson(user));
        editor.putString(KEY_TOKEN, token);
        editor.apply();
    }

    public void logout() {
        currentUser = null;
        
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean(KEY_IS_LOGGED_IN, false);
        editor.remove(KEY_USER_INFO);
        editor.remove(KEY_TOKEN);
        editor.apply();
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public String getToken() {
        return preferences.getString(KEY_TOKEN, null);
    }

    public void updateUserInfo(User user) {
        if (user != null && isLoggedIn()) {
            currentUser = user;
            SharedPreferences.Editor editor = preferences.edit();
            editor.putString(KEY_USER_INFO, gson.toJson(user));
            editor.apply();
        }
    }

    public void updateCarbonPoints(int points) {
        if (currentUser != null) {
            currentUser.setCarbonPoints(points);
            updateUserInfo(currentUser);
        }
    }

    public void updateNFTCount(int count) {
        if (currentUser != null) {
            currentUser.setNftCount(count);
            updateUserInfo(currentUser);
        }
    }

    public void updateRecycleCount(int count) {
        if (currentUser != null) {
            currentUser.setRecycleCount(count);
            updateUserInfo(currentUser);
        }
    }

    private void loadUserInfo() {
        if (preferences.getBoolean(KEY_IS_LOGGED_IN, false)) {
            String userJson = preferences.getString(KEY_USER_INFO, null);
            if (userJson != null) {
                try {
                    currentUser = gson.fromJson(userJson, User.class);
                } catch (Exception e) {
                    // 如果解析失败，清除登录状态
                    logout();
                }
            }
        }
    }
}

