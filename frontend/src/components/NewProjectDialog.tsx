import { useMutation, useQueryClient } from '@tanstack/react-query';
import { ArrowRight, Folder, LoaderCircle } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, ApiError } from '../api/client';
import { ErrorState, Modal } from './ui';

type ProjectSource =
    | { kind: 'local'; name: string; path: string }
    | { kind: 'zip'; name: string; file: File }
    | { kind: 'git'; name: string; url: string };

export function NewProjectDialog({ onClose }: { onClose: () => void }) {
    const [name, setName] = useState('');
    const [kind, setKind] = useState<ProjectSource['kind']>('local');
    const [path, setPath] = useState('');
    const [file, setFile] = useState<File | null>(null);
    const [url, setUrl] = useState('');
    const client = useQueryClient();
    const navigate = useNavigate();
    const mutation = useMutation({
        mutationFn: (source: ProjectSource) => {
            switch (source.kind) {
                case 'local':
                    return api.createProject({ name: source.name, path: source.path });
                case 'zip':
                    return api.importZip(source.name, source.file);
                case 'git':
                    return api.importGit(source.name, source.url);
            }
        },
        onSuccess: (project) => {
            void client.invalidateQueries({ queryKey: ['projects'] });
            navigate(`/projects/${project.id}`);
            onClose();
        },
    });
    const fields = mutation.error instanceof ApiError ? mutation.error.fields : {};
    const fileTooLarge = file !== null && file.size > 25 * 1024 * 1024;
    const sourceReady =
        kind === 'local' ? !!path.trim() : kind === 'zip' ? !!file && !fileTooLarge : !!url.trim();

    function submit(event: FormEvent) {
        event.preventDefault();
        if (!name.trim() || !sourceReady || mutation.isPending) return;
        const projectName = name.trim();
        switch (kind) {
            case 'local':
                mutation.mutate({ kind, name: projectName, path: path.trim() });
                break;
            case 'zip':
                if (file) mutation.mutate({ kind, name: projectName, file });
                break;
            case 'git':
                mutation.mutate({ kind, name: projectName, url: url.trim() });
                break;
        }
    }
    return (
        <Modal
            title="Подключить проект"
            description="Выберите источник кода для исследования."
            onClose={onClose}
            busy={mutation.isPending}
        >
            <form onSubmit={submit} className="project-form">
                <label htmlFor="project-name">Название проекта</label>
                <input
                    id="project-name"
                    autoFocus
                    required
                    maxLength={120}
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="Например, Billing monolith"
                    aria-invalid={!!fields.name}
                    aria-describedby={fields.name ? 'name-error' : undefined}
                />
                {fields.name && (
                    <span className="field-error" id="name-error">
                        {fields.name}
                    </span>
                )}
                <label htmlFor="project-source">Источник проекта</label>
                <select
                    id="project-source"
                    value={kind}
                    disabled={mutation.isPending}
                    onChange={(event) => {
                        setKind(event.target.value as ProjectSource['kind']);
                        setFile(null);
                        mutation.reset();
                    }}
                >
                    <option value="local">Локальная папка</option>
                    <option value="zip">ZIP-архив</option>
                    <option value="git">Git-репозиторий</option>
                </select>
                {kind === 'local' && (
                    <>
                        <label htmlFor="project-path">Путь к исходникам</label>
                        <div className="input-icon">
                            <Folder size={17} />
                            <input
                                id="project-path"
                                required
                                maxLength={1000}
                                value={path}
                                onChange={(e) => setPath(e.target.value)}
                                placeholder="my-project"
                                aria-invalid={!!fields.path}
                                aria-describedby="path-hint"
                            />
                        </div>
                        <p className="field-hint" id="path-hint">
                            Путь относительно папки проектов backend. Для включённого примера
                            укажите <code>demo-monolith</code>.
                        </p>
                        {fields.path && <span className="field-error">{fields.path}</span>}
                    </>
                )}
                {kind === 'zip' && (
                    <>
                        <label htmlFor="project-zip">ZIP-архив</label>
                        <input
                            id="project-zip"
                            type="file"
                            accept=".zip,application/zip"
                            required
                            disabled={mutation.isPending}
                            aria-invalid={fileTooLarge}
                            aria-describedby="zip-hint"
                            onChange={(event) => setFile(event.target.files?.[0] ?? null)}
                        />
                        <p className={fileTooLarge ? 'field-error' : 'field-hint'} id="zip-hint">
                            {fileTooLarge
                                ? 'Размер ZIP превышает 25 МиБ.'
                                : 'Максимальный размер файла — 25 МиБ.'}
                        </p>
                    </>
                )}
                {kind === 'git' && (
                    <>
                        <label htmlFor="project-url">HTTPS-ссылка на репозиторий</label>
                        <input
                            id="project-url"
                            type="url"
                            required
                            maxLength={1000}
                            value={url}
                            placeholder="https://github.com/owner/repository.git"
                            disabled={mutation.isPending}
                            onChange={(event) => setUrl(event.target.value)}
                            aria-invalid={!!fields.url}
                            aria-describedby="git-hint"
                        />
                        <p className="field-hint" id="git-hint">
                            Публичный репозиторий GitHub, GitLab или Bitbucket. Импортируется
                            основная ветка.
                        </p>
                        {fields.url && <span className="field-error">{fields.url}</span>}
                    </>
                )}
                {mutation.isError && <ErrorState compact error={mutation.error} />}
                <div className="modal-actions">
                    <button
                        type="button"
                        className="button secondary"
                        onClick={onClose}
                        disabled={mutation.isPending}
                    >
                        Отмена
                    </button>
                    <button
                        className="button primary"
                        disabled={mutation.isPending || !name.trim() || !sourceReady}
                    >
                        {mutation.isPending && <LoaderCircle className="spin" size={17} />}
                        {mutation.isPending ? 'Подключаем…' : 'Подключить проект'}
                        <ArrowRight size={17} />
                    </button>
                </div>
            </form>
        </Modal>
    );
}
