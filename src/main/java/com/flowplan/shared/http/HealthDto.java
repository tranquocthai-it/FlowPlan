package com.flowplan.shared.http;

/** Trạng thái server: {@code status} luôn là ok khi server trả lời được. */
public record HealthDto(String status, String storage, boolean authRequired) {}
