package top.cartol.ecochain.model;

public class User {
    private String userId;
    private String username;
    private String email;
    private String phone;
    private String avatar;
    private int carbonPoints;
    private int nftCount;
    private int recycleCount;
    private long createTime;
    private long lastLoginTime;

    public User() {}

    public User(String userId, String username, String email) {
        this.userId = userId;
        this.username = username;
        this.email = email;
        this.carbonPoints = 0;
        this.nftCount = 0;
        this.recycleCount = 0;
        this.createTime = System.currentTimeMillis();
        this.lastLoginTime = System.currentTimeMillis();
    }

    // Getters and Setters
    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public int getCarbonPoints() {
        return carbonPoints;
    }

    public void setCarbonPoints(int carbonPoints) {
        this.carbonPoints = carbonPoints;
    }

    public int getNftCount() {
        return nftCount;
    }

    public void setNftCount(int nftCount) {
        this.nftCount = nftCount;
    }

    public int getRecycleCount() {
        return recycleCount;
    }

    public void setRecycleCount(int recycleCount) {
        this.recycleCount = recycleCount;
    }

    public long getCreateTime() {
        return createTime;
    }

    public void setCreateTime(long createTime) {
        this.createTime = createTime;
    }

    public long getLastLoginTime() {
        return lastLoginTime;
    }

    public void setLastLoginTime(long lastLoginTime) {
        this.lastLoginTime = lastLoginTime;
    }
}

