import { useMutation, useQueryClient } from '@tanstack/react-query';
import { ArrowRight, Folder, LoaderCircle } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, ApiError } from '../api/client';
import { ErrorState, Modal } from './ui';

export function NewProjectDialog({ onClose }: { onClose: () => void }) {
  const [name, setName] = useState('');
  const [path, setPath] = useState('');
  const client = useQueryClient();
  const navigate = useNavigate();
  const mutation = useMutation({
    mutationFn: api.createProject,
    onSuccess: (project) => {
      void client.invalidateQueries({ queryKey: ['projects'] });
      navigate(`/projects/${project.id}`);
      onClose();
    },
  });
  const fields = mutation.error instanceof ApiError ? mutation.error.fields : {};
  function submit(event: FormEvent) {
    event.preventDefault();
    if (name.trim() && path.trim()) mutation.mutate({ name: name.trim(), path: path.trim() });
  }
  return (
    <Modal
      title="Подключить проект"
      description="Добавьте локальные исходники, архитектуру которых нужно исследовать."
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
          Путь относительно папки проектов backend. Для включённого примера укажите{' '}
          <code>demo-monolith</code>.
        </p>
        {fields.path && <span className="field-error">{fields.path}</span>}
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
            disabled={mutation.isPending || !name.trim() || !path.trim()}
          >
            {mutation.isPending ? <LoaderCircle className="spin" size={17} /> : null}Подключить
            проект
            <ArrowRight size={17} />
          </button>
        </div>
      </form>
    </Modal>
  );
}
