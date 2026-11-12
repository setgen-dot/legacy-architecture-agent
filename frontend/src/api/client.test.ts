import { describe, expect, it } from 'vitest';
import { parseApiError } from './client';

describe('API errors', () => {
  it('preserves backend field validation messages', () => {
    const error = parseApiError(
      { code: 'VALIDATION_ERROR', errors: [{ field: 'name', message: 'Название обязательно' }] },
      400,
    );
    expect(error.message).toBe('Название обязательно');
    expect(error.fields).toEqual({ name: 'Название обязательно' });
  });
  it('supports business errors and Problem Details', () => {
    expect(parseApiError({ message: 'Проект не найден' }, 404).message).toBe('Проект не найден');
    expect(parseApiError({ detail: 'Snapshot not available' }, 409).message).toBe(
      'Snapshot not available',
    );
  });
  it('handles a non-JSON proxy failure without leaking markup', () => {
    expect(parseApiError('<html>bad gateway</html>', 502).message).toBe('Ошибка запроса (502).');
  });
});
