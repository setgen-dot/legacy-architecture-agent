import { ArrowUpRight, ChevronLeft, ChevronRight, FolderGit2, History } from 'lucide-react';
import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { EmptyState, ErrorState, Loading, StatusBadge } from '../components/ui';
import { useProject, useProjects, useRuns } from '../hooks/queries';
import { date, duration, number } from '../utils/format';

export function HistoryPage() {
  const [params, setParams] = useSearchParams();
  const [page, setPage] = useState(0);
  const projects = useProjects();
  const projectId = params.get('projectId') || projects.data?.[0]?.id || '';
  const project = useProject(projectId);
  const runs = useRuns(projectId, page);
  return (
    <div className="page history-page">
      <div className="page-heading">
        <div>
          <div className="eyebrow">
            <span />
            ИСТОРИЯ ИССЛЕДОВАНИЙ
          </div>
          <h1>
            Каждый запуск — на виду<span className="heading-period">.</span>
          </h1>
          <p>Задачи, результаты и действия агента сохраняются для каждого проекта.</p>
        </div>
      </div>
      {projects.isPending ? (
        <Loading label="Загружаем проекты…" />
      ) : projects.isError ? (
        <ErrorState error={projects.error} retry={() => void projects.refetch()} />
      ) : !projects.data.length && !projectId ? (
        <EmptyState
          title="История начинается с проекта"
          description="Подключите исходники и запустите первое исследование."
          action={
            <Link to="/projects" className="button primary">
              <FolderGit2 size={16} />К проектам
            </Link>
          }
        />
      ) : (
        <>
          <div className="history-toolbar">
            <div>
              <span className="metric-icon">
                <FolderGit2 size={20} />
              </span>
              <div>
                <label htmlFor="history-project">Проект</label>
                <select
                  id="history-project"
                  value={projectId}
                  onChange={(e) => {
                    setPage(0);
                    setParams({ projectId: e.target.value });
                  }}
                >
                  {!projects.data.some((item) => item.id === projectId) && (
                    <option value={projectId}>{project.data?.name || projectId.slice(0, 8)}</option>
                  )}
                  {projects.data.map((item) => (
                    <option value={item.id} key={item.id}>
                      {item.name}
                    </option>
                  ))}
                </select>
              </div>
            </div>
            <span className="small-text muted">Новые запуски сверху</span>
          </div>
          {runs.isPending ? (
            <Loading label="Загружаем историю…" />
          ) : runs.isError ? (
            <ErrorState error={runs.error} retry={() => void runs.refetch()} />
          ) : !runs.data.length ? (
            <EmptyState
              title={page ? 'На этой странице нет запусков' : 'Исследований пока нет'}
              description="Запустите анализ проекта — его задача, статус и результат появятся здесь."
              action={
                <Link to={`/projects/${projectId}`} className="button secondary">
                  <History size={16} />
                  Открыть проект
                </Link>
              }
            />
          ) : (
            <div className="history-table-wrap">
              <table className="history-table">
                <thead>
                  <tr>
                    <th>Исследование</th>
                    <th>Статус</th>
                    <th>Режим / модель</th>
                    <th>Длительность</th>
                    <th>Токены</th>
                    <th>
                      <span className="sr-only">Открыть</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {runs.data.map((run) => (
                    <tr key={run.id}>
                      <td>
                        <Link
                          className="history-run-link"
                          to={`/projects/${projectId}/runs/${run.id}`}
                        >
                          <strong title={run.task}>{run.task}</strong>
                          <span>
                            {date(run.createdAt, true)}
                            <i>·</i>
                            <code>{run.id.slice(0, 8)}</code>
                          </span>
                        </Link>
                      </td>
                      <td>
                        <StatusBadge status={run.status} />
                      </td>
                      <td>
                        <span className="model-label">
                          {run.provider === 'demo' ? 'DEMO' : 'LLM'}
                        </span>
                        <code className="history-model">{run.model}</code>
                      </td>
                      <td className="nowrap">{duration(run.startedAt, run.finishedAt)}</td>
                      <td>{number(run.inputTokens + run.outputTokens)}</td>
                      <td>
                        <Link
                          className="icon-button"
                          aria-label={`Открыть запуск ${run.id.slice(0, 8)}`}
                          to={`/projects/${projectId}/runs/${run.id}`}
                        >
                          <ArrowUpRight size={18} />
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {(page > 0 || runs.data?.length === 50) && (
            <div className="pagination">
              <button
                className="button secondary small"
                disabled={!page || runs.isFetching}
                onClick={() => setPage(page - 1)}
              >
                <ChevronLeft size={15} />
                Назад
              </button>
              <span>Страница {page + 1}</span>
              <button
                className="button secondary small"
                disabled={runs.data?.length !== 50 || runs.isFetching}
                onClick={() => setPage(page + 1)}
              >
                Далее
                <ChevronRight size={15} />
              </button>
            </div>
          )}
        </>
      )}
    </div>
  );
}
