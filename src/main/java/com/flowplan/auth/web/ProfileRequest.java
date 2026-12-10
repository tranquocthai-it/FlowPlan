package com.flowplan.auth.web;

/**
 * Sửa ảnh, chú thích góc riêng và múi giờ (ARCH-08). Trường bỏ trống (null) giữ nguyên; chuỗi rỗng xóa giá trị (múi giờ
 * rỗng là quay về múi giờ máy chủ).
 */
public record ProfileRequest(String personalPhoto, String photoCaption, String timeZone) {

    static final ProfileRequest EMPTY = new ProfileRequest(null, null, null);
}
