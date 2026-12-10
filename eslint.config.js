import js from '@eslint/js';
import globals from 'globals';

export default [
    { ignores: ['target/**', 'node_modules/**'] },
    js.configs.recommended,
    {
        files: ['src/main/frontend/src/**/*.js'],
        languageOptions: {
            ecmaVersion: 2023,
            sourceType: 'module',
            globals: {
                ...globals.browser,
            },
        },
        rules: {
            'no-unused-vars': ['error', { argsIgnorePattern: '^_', caughtErrors: 'none' }],
            eqeqeq: ['error', 'smart'],
            'no-var': 'error',
            'prefer-const': 'error',
            // TECH-03: CSP không cho style inline; style cố định viết thành class, giá trị động dùng dyn() + setHtml()
            'no-restricted-syntax': [
                'error',
                {
                    selector: 'TemplateElement[value.raw=/style=/]',
                    message: 'Không viết style="..." trong HTML (CSP chặn). Dùng class, hoặc dyn() trong shared/ui/dom.js.',
                },
                {
                    selector: 'Literal[value=/style=/]',
                    message: 'Không viết style="..." trong HTML (CSP chặn). Dùng class, hoặc dyn() trong shared/ui/dom.js.',
                },
                {
                    selector: "CallExpression[callee.property.name='setAttribute'][arguments.0.value='style']",
                    message: 'setAttribute(\'style\') bị CSP chặn. Dùng el.style.setProperty().',
                },
            ],
        },
    },
    {
        // Test được nhắc tới style="..." trong mô tả / kiểm tra
        files: ['src/main/frontend/src/**/*.test.js'],
        rules: { 'no-restricted-syntax': 'off' },
    },
    {
        files: ['vite.config.js'],
        languageOptions: { ecmaVersion: 2023, sourceType: 'module', globals: { ...globals.node } },
    },
    // ARCH-11 (ADR 0006): ranh giới module giống ArchUnit phía Java.
    // shared/ không biết tới tính năng hay khung app; mỗi tính năng chỉ dùng shared/ và file của chính nó.
    {
        files: ['src/main/frontend/src/shared/**/*.js'],
        rules: {
            'no-restricted-imports': [
                'error',
                {
                    patterns: [
                        {
                            regex: '/(features|app)/',
                            message: 'shared/ không được phụ thuộc vào features/ hay app/.',
                        },
                    ],
                },
            ],
        },
    },
    {
        files: ['src/main/frontend/src/features/**/*.js'],
        rules: {
            'no-restricted-imports': [
                'error',
                {
                    patterns: [
                        {
                            regex: '/app/',
                            message: 'Tính năng không được import khung app/; nhận handler qua tham số.',
                        },
                        {
                            regex: '^\\.\\./(?!\\.\\./)',
                            message: 'Tính năng không import tính năng khác; phần dùng chung đưa vào shared/.',
                        },
                    ],
                },
            ],
        },
    },
];
