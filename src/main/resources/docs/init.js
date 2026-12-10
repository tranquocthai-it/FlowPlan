// Swagger UI cho /api/v1 (ARCH-05). Tách khỏi index.html để không cần script inline.
window.ui = SwaggerUIBundle({
    url: 'openapi.yaml',
    dom_id: '#swagger-ui',
    deepLinking: true,
    tryItOutEnabled: false,
});
