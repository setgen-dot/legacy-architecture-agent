import type {
  AgentInfo,
  AgentStep,
  AnalysisRun,
  CreateProjectRequest,
  Project,
  SourceFile,
} from '../types/api';

export class ApiError extends Error {
  constructor(
    message: string,
    public status: number,
    public fields: Record<string, string> = {},
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

export function parseApiError(body: unknown, status: number): ApiError {
  if (typeof body !== 'object' || body === null)
    return new ApiError(`Ошибка запроса (${status}).`, status);
  const error = body as Record<string, unknown>;
  const fields: Record<string, string> = {};
  if (Array.isArray(error.errors)) {
    for (const item of error.errors) {
      if (typeof item?.field === 'string' && typeof item?.message === 'string')
        fields[item.field] = item.message;
    }
  }
  const message =
    typeof error.message === 'string'
      ? error.message
      : typeof error.detail === 'string'
        ? error.detail
        : Object.values(fields)[0] || `Ошибка запроса (${status}).`;
  return new ApiError(message, status, fields);
}

async function request<T>(path: string, options: RequestInit = {}, text = false): Promise<T> {
  let response: Response;
  try {
    response = await fetch(`/api/v1${path}`, {
      ...options,
      headers: {
        Accept: text ? 'text/markdown' : 'application/json',
        ...(options.body ? { 'Content-Type': 'application/json' } : {}),
        ...options.headers,
      },
      signal: options.signal
        ? AbortSignal.any([options.signal, AbortSignal.timeout(20000)])
        : AbortSignal.timeout(20000),
    });
  } catch (error) {
    if (options.signal?.aborted) throw error;
    throw new ApiError(
      'Не удалось связаться с backend. Проверьте, что он запущен, и повторите запрос.',
      0,
    );
  }
  if (!response.ok) {
    let body: unknown;
    try {
      body = await response.json();
    } catch {
      body = null;
    }
    throw parseApiError(body, response.status);
  }
  if (text) return (await response.text()) as T;
  try {
    return (await response.json()) as T;
  } catch {
    throw new ApiError('Backend вернул некорректный ответ.', response.status);
  }
}

export const api = {
  info: (signal?: AbortSignal) => request<AgentInfo>('/info', { signal }),
  projects: (page = 0, signal?: AbortSignal) =>
    request<Project[]>(`/projects?page=${page}`, { signal }),
  project: (id: string, signal?: AbortSignal) =>
    request<Project>(`/projects/${encodeURIComponent(id)}`, { signal }),
  createProject: (data: CreateProjectRequest) =>
    request<Project>('/projects', { method: 'POST', body: JSON.stringify(data) }),
  runs: (id: string, page = 0, signal?: AbortSignal) =>
    request<AnalysisRun[]>(`/projects/${encodeURIComponent(id)}/runs?page=${page}`, { signal }),
  run: (id: string, signal?: AbortSignal) =>
    request<AnalysisRun>(`/runs/${encodeURIComponent(id)}`, { signal }),
  start: (id: string, task: string) =>
    request<AnalysisRun>(`/projects/${encodeURIComponent(id)}/runs`, {
      method: 'POST',
      body: JSON.stringify({ task }),
    }),
  cancel: (id: string) =>
    request<AnalysisRun>(`/runs/${encodeURIComponent(id)}/cancel`, { method: 'POST' }),
  steps: (id: string, signal?: AbortSignal) =>
    request<AgentStep[]>(`/runs/${encodeURIComponent(id)}/steps`, { signal }),
  source: (id: string, path: string, start: number, signal?: AbortSignal) =>
    request<SourceFile>(
      `/runs/${encodeURIComponent(id)}/source?${new URLSearchParams({ path, startLine: String(start), maxLines: '120' })}`,
      { signal },
    ),
  report: (id: string, signal?: AbortSignal) =>
    request<string>(`/runs/${encodeURIComponent(id)}/report`, { signal }, true),
};
