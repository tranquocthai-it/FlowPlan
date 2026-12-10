import { describe, expect, it } from 'vitest';
import { dyn, setHtml, applyDynamicStyles } from './dom.js';

describe('style động không qua thuộc tính style (TECH-03)', () => {
    it('dyn() sinh thuộc tính data-*, không sinh style="..."', () => {
        const attrs = dyn({ background: '#ff0000', '--now-offset': 2.5 });
        expect(attrs).not.toContain('style=');
        expect(attrs).toContain('data-dyn');
    });

    it('setHtml() gán HTML rồi đặt style qua CSSOM và gỡ thuộc tính tạm', () => {
        const root = document.createElement('div');
        setHtml(root, `<span id="a" ${dyn({ background: '#ff0000', '--now-offset': 2.5, top: '12px' })}>x</span>`);
        const span = root.querySelector('#a');
        expect(span.style.background).toContain('rgb(255, 0, 0)');
        expect(span.style.getPropertyValue('--now-offset')).toBe('2.5');
        expect(span.style.top).toBe('12px');
        expect([...span.attributes].map((a) => a.name).filter((n) => n.startsWith('data-'))).toEqual([]);
    });

    it('giá trị lạ không chèn thêm khai báo khác (chống CSS injection)', () => {
        const root = document.createElement('div');
        setHtml(root, `<b id="b" ${dyn({ background: 'red;background-image:url(https://evil.test/x)' })}></b>`);
        expect(root.querySelector('#b').style.backgroundImage).toBe('');
    });

    it('bỏ qua null / undefined; escape dấu nháy trong giá trị', () => {
        expect(dyn({ top: null, left: undefined })).not.toContain('top');
        const root = document.createElement('div');
        root.innerHTML = `<i id="c" ${dyn({ 'font-family': '"Lexend"' })}></i>`;
        applyDynamicStyles(root);
        expect(root.querySelector('#c').style.fontFamily).toContain('Lexend');
    });
});
