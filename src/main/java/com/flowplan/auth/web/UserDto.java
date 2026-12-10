package com.flowplan.auth.web;

import com.flowplan.auth.domain.UserAccount;

/** Thông tin công khai của người dùng (không có mật khẩu băm). */
public record UserDto(
        String id,
        String email,
        String fullName,
        String avatarColor,
        String createdAt,
        String personalPhoto,
        String photoCaption,
        String timeZone) {

    public static UserDto from(UserAccount user) {
        return new UserDto(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getAvatarColor(),
                user.getCreatedAt(),
                user.getPersonalPhoto(),
                user.getPhotoCaption(),
                user.getTimeZone());
    }
}
