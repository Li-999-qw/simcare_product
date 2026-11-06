package com.simcare.backend.modules.auth.vo;
import com.simcare.backend.modules.auth.entity.User;
public class UserView {
    public final String id;
    public final String username;
    public final String nickName;
    public final int permissionId;
    public UserView(User user) {
        id = Long.toString(user.id);
        username = user.username;
        nickName = user.nickName;
        permissionId = user.permissionId;
    }
}
