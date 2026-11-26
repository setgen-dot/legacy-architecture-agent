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
    if (status === 413) return new ApiError('Размер ZIP превышает 25 МиБ.', status);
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

async function request<T>(
    path: string,
    options: RequestInit = {},
    text = false,
    timeout = 20000,
): Promise<T> {
    let response: Response;
    try {
        response = await fetch(`/api/v1${path}`, {
            ...options,
            headers: {
                Accept: text ? 'text/markdown' : 'application/json',
                ...(typeof options.body === 'string' ? { 'Content-Type': 'application/json' } : {}),
                ...options.headers,
            },
            signal: options.signal
                ? AbortSignal.any([options.signal, AbortSignal.timeout(timeout)])
                : AbortSignal.timeout(timeout),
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
    importZip: (name: string, file: File) => {
        const body = new FormData();
        body.append('name', name);
        body.append('file', file);
        return request<Project>('/projects/import/zip', { method: 'POST', body }, false, 70000);
    },
    importGit: (name: string, url: string) =>
        request<Project>(
            '/projects/import/git',
            { method: 'POST', body: JSON.stringify({ name, url }) },
            false,
            70000,
        ),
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
