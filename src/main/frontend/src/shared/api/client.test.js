import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError, api } from './client.js';

function respond(status, body, headers = {}) {
    return Promise.resolve(
        new Response(body == null ? null : JSON.stringify(body), {
            status,
            headers: { 'Content-Type': 'application/problem+json', ...headers },
        }),
    );
}

describe('api client (ARCH-11)', () => {
    let events;
    const listener = (e) => events.push(e.type);

    beforeEach(() => {
        events = [];
        window.addEventListener('flowplan:conflict', listener);
        window.addEventListener('flowplan:unauthorized', listener);
    });

    afterEach(() => {
        window.removeEventListener('flowplan:conflict', listener);
        window.removeEventListener('flowplan:unauthorized', listener);
        vi.unstubAllGlobals();
    });

    it('gọi /api/v1 và gửi version khi sửa sự kiện', async () => {
        const fetchMock = vi.fn(() => respond(200, { id: 'evt-1', version: 3 }));
        vi.stubGlobal('fetch', fetchMock);

        await api.updateItem('evt-1', { title: 'X', version: 2 });

        const [url, options] = fetchMock.mock.calls[0];
        expect(url).toBe('api/v1/events/evt-1');
        expect(options.method).toBe('PUT');
        expect(JSON.parse(options.body).version).toBe(2);
    });

    it('409 ném ApiError với câu của server và phát flowplan:conflict', async () => {
        vi.stubGlobal('fetch', () => respond(409, { detail: 'vừa được sửa ở nơi khác', requestId: 'r-1' }));

        const err = await api.updateItem('evt-1', { version: 0 }).catch((e) => e);

        expect(err).toBeInstanceOf(ApiError);
        expect(err.status).toBe(409);
        expect(err.message).toBe('vừa được sửa ở nơi khác');
        expect(err.requestId).toBe('r-1');
        expect(events).toEqual(['flowplan:conflict']);
    });

    it('401 ngoài nhóm auth phát flowplan:unauthorized; 401 khi đăng nhập thì không', async () => {
        vi.stubGlobal('fetch', () => respond(401, { detail: 'Vui lòng đăng nhập.' }));

        await api.listItems().catch(() => {});
        await api.loginAccount('a@example.com', 'sai').catch(() => {});

        expect(events).toEqual(['flowplan:unauthorized']);
    });

    it('204 trả null', async () => {
        vi.stubGlobal('fetch', () => respond(204, null));
        expect(await api.deleteItem('evt-1')).toBeNull();
    });
});
