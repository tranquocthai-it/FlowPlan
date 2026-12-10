package com.flowplan.shared.http;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public class HealthServlet extends BaseJsonServlet {

    private final String storageMode;
    private final boolean authRequired;

    public HealthServlet(String storageMode, boolean authRequired) {
        this.storageMode = storageMode;
        this.authRequired = authRequired;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "ok");
        status.put("storage", storageMode);
        status.put("authRequired", authRequired);
        writeJson(resp, HttpServletResponse.SC_OK, status);
    }
}
