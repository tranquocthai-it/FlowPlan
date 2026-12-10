import { defineConfig } from 'vite';

// ARCH-11 (ADR 0006): Vite build giao diện từ src/main/frontend ra target/webapp; Tomcat nhúng phục vụ thư mục đó.
// Tên file có mã băm thay cho ?v= sửa tay. `npm run dev` chạy dev server, chuyển /api và /docs sang backend :8080.
export default defineConfig({
    root: 'src/main/frontend',
    base: '/',
    build: {
        outDir: '../../../target/webapp',
        emptyOutDir: true,
        target: 'es2022',
        sourcemap: true,
    },
    // Vitest (ARCH-11): test JS chạy trong jsdom, file *.test.js đặt cạnh module; Maven chạy ở pha test.
    test: {
        environment: 'jsdom',
        include: ['src/**/*.test.js'],
    },
    server: {
        port: 5173,
        proxy: {
            '/api': 'http://localhost:8080',
            '/docs': 'http://localhost:8080',
        },
    },
});
