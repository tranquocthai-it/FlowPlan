package com.flowplan.auth.web;

/** Sửa ảnh và chú thích góc riêng. Trường bỏ trống (null) giữ nguyên; chuỗi rỗng xóa giá trị. */
public record ProfileRequest(String personalPhoto, String photoCaption) {

    static final ProfileRequest EMPTY = new ProfileRequest(null, null);
}
