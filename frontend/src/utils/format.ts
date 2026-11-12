import type { RunStatus } from '../types/api';

export const isActive = (status: RunStatus) => status === 'QUEUED' || status === 'RUNNING';
export const number = (value: number) => new Intl.NumberFormat('ru-RU').format(value);
export function date(value: string, time = false) {
  return new Intl.DateTimeFormat('ru-RU', {
    day: 'numeric',
    month: 'short',
    ...(time ? { hour: '2-digit', minute: '2-digit' } : { year: 'numeric' }),
  }).format(new Date(value));
}
export function duration(start: string | null, end: string | null) {
  if (!start) return '—';
  const seconds = Math.max(
    0,
    Math.floor(((end ? new Date(end).getTime() : Date.now()) - new Date(start).getTime()) / 1000),
  );
  return seconds < 60 ? `${seconds} с` : `${Math.floor(seconds / 60)} мин ${seconds % 60} с`;
}
export function errorMessage(error: unknown) {
  return error instanceof Error ? error.message : 'Не удалось выполнить операцию.';
}
export function filename(path: string) {
  return path.split(/[\\/]/).pop() || path;
}
export function saveText(text: string, name: string) {
  const url = URL.createObjectURL(new Blob([text], { type: 'text/markdown;charset=utf-8' }));
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = name;
  anchor.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
