package com.flowplan.servlet;

import com.flowplan.config.AppContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public class HealthServlet extends BaseJsonServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        AppContext ctx = AppContext.getInstance();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "ok");
        status.put("storage", ctx.getStorageMode());
        status.put("authRequired", ctx.isAuthRequired());
        writeJson(resp, HttpServletResponse.SC_OK, status);
    }
}
