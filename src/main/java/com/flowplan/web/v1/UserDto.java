package com.flowplan.web.v1;

import com.flowplan.model.UserAccount;

/** Thông tin công khai của người dùng (không có mật khẩu băm). */
public record UserDto(
        String id,
        String email,
        String fullName,
        String avatarColor,
        String createdAt,
        String personalPhoto,
        String photoCaption) {

    public static UserDto from(UserAccount user) {
        return new UserDto(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getAvatarColor(),
                user.getCreatedAt(),
                user.getPersonalPhoto(),
                user.getPhotoCaption());
    }
}
