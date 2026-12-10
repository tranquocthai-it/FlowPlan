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
        },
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
