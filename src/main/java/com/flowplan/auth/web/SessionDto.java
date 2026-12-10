package com.flowplan.auth.web;

/** Trạng thái phiên: đã đăng nhập chưa, server có bắt đăng nhập không, kho lưu trữ đang dùng. */
public record SessionDto(boolean authenticated, boolean authRequired, String storage, UserDto user) {}
