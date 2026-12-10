package com.flowplan.config;

import java.util.List;

/** Cấu hình môi trường sai hoặc thiếu; chứa đủ mọi lỗi để sửa một lần. */
public class InvalidConfigException extends RuntimeException {

    private final List<String> problems;

    public InvalidConfigException(List<String> problems) {
        super("Cấu hình chưa hợp lệ:\n  - " + String.join("\n  - ", problems));
        this.problems = List.copyOf(problems);
    }

    public List<String> problems() {
        return problems;
    }
}
