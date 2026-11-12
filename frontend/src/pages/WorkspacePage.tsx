import { useMutation, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft,
  ArrowRight,
  Box,
  Check,
  ChevronDown,
  ChevronUp,
  Clock3,
  Copy,
  Download,
  FileText,
  GitBranch,
  History,
  Layers3,
  LoaderCircle,
  Network,
  Play,
  Plus,
  Square,
  Terminal,
  TriangleAlert,
} from 'lucide-react';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api/client';
import { AgentJournal } from '../components/AgentJournal';
import { ArchitectureGraph, type Selection } from '../components/ArchitectureGraph';
import { EvidencePanel } from '../components/EvidencePanel';
import { ComponentsList, DependenciesList } from '../components/ResultLists';
import { ReportView } from '../components/ReportView';
import { EmptyState, ErrorState, Loading, StatusBadge } from '../components/ui';
import { keys, useInfo, useProject, useRun, useRuns, useSteps } from '../hooks/queries';
import { date, duration, isActive, number, saveText } from '../utils/format';

type Tab = 'graph' | 'components' | 'dependencies' | 'journal' | 'report';
const defaultTask =
  'Восстанови основные компоненты приложения, объясни их назначение и зависимости. Для каждого вывода укажи подтверждающие файлы и строки. Отдели факты от гипотез.';
const tabs: { key: Tab; label: string; icon: typeof Network }[] = [
  { key: 'graph', label: 'Архитектура', icon: Network },
  { key: 'components', label: 'Компоненты', icon: Box },
  { key: 'dependencies', label: 'Связи', icon: GitBranch },
  { key: 'journal', label: 'Журнал агента', icon: Terminal },
  { key: 'report', label: 'Отчёт', icon: FileText },
];

export function WorkspacePage() {
  const { projectId = '', runId: requestedRunId } = useParams();
  const project = useProject(projectId);
  const runs = useRuns(projectId);
  const runId = requestedRunId || runs.data?.[0]?.id || '';
  const runQuery = useRun(runId);
  const run = runQuery.data;
  const active = !!run && isActive(run.status);
  const steps = useSteps(runId, active);
  const info = useInfo();
  const [tab, setTab] = useState<Tab>('graph');
  const [selection, setSelection] = useState<Selection | null>(null);
  const [task, setTask] = useState(defaultTask);
  const [composerOpen, setComposerOpen] = useState(true);
  const [copied, setCopied] = useState(false);
  const [notice, setNotice] = useState('');
  const [, updateClock] = useState(0);
  const taskRef = useRef<HTMLTextAreaElement>(null);
  const navigate = useNavigate();
  const client = useQueryClient();
  useEffect(() => {
    setSelection(null);
    setTab('graph');
    setComposerOpen(!runId);
    setNotice('');
  }, [runId]);
  useEffect(() => {
    if (run?.status) {
      void client.invalidateQueries({ queryKey: keys.steps(runId) });
      void client.invalidateQueries({ queryKey: ['runs', projectId] });
    }
  }, [run?.status, runId, projectId, client]);
  useEffect(() => {
    if (!active) return;
    const timer = setInterval(() => updateClock((value) => value + 1), 1000);
    return () => clearInterval(timer);
  }, [active]);
  const start = useMutation({
    mutationFn: () => api.start(projectId, task.trim()),
    onSuccess: (created) => {
      client.setQueryData(keys.run(created.id), created);
      void client.invalidateQueries({ queryKey: ['runs', projectId] });
      navigate(`/projects/${projectId}/runs/${created.id}`);
      setComposerOpen(false);
    },
  });
  const cancel = useMutation({
    mutationFn: () => api.cancel(runId),
    onSuccess: (updated) => {
      client.setQueryData(keys.run(runId), updated);
      void client.invalidateQueries({ queryKey: ['runs', projectId] });
    },
  });
  const download = useMutation({
    mutationFn: () => api.report(runId),
    onSuccess: (report) => saveText(report, `architecture-${runId.slice(0, 8)}.md`),
  });
  const activeInProject = runs.data?.find((item) => isActive(item.status));
  function openComposer() {
    setComposerOpen(true);
    requestAnimationFrame(() => {
      taskRef.current?.scrollIntoView({ behavior: 'smooth', block: 'center' });
      taskRef.current?.focus();
    });
  }
  function submit(event: FormEvent) {
    event.preventDefault();
    if (task.trim() && !start.isPending && !activeInProject) start.mutate();
  }
  async function copyHash() {
    try {
      await navigator.clipboard.writeText(run?.snapshotHash || '');
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      setNotice('Не удалось скопировать хеш. Его можно выделить в блоке снимка.');
    }
  }
  if (project.isPending) return <Loading label="Открываем проект…" />;
  if (project.isError)
    return <ErrorState error={project.error} retry={() => void project.refetch()} />;
  if (run && run.projectId !== projectId)
    return (
      <ErrorState
        error={
          new Error('Этот запуск относится к другому проекту. Откройте историю нужного проекта.')
        }
      />
    );
  const result = run?.result;
  const selectionKey =
    selection?.kind === 'component'
      ? selection.component.id
      : selection?.kind === 'dependency'
        ? `edge-${selection.index}`
        : '';
  return (
    <div className="page workspace-page">
      <Link className="back-link" to="/projects">
        <ArrowLeft size={15} />
        Все проекты
      </Link>
      <div className="page-heading workspace-heading">
        <div>
          <div className="eyebrow">
            <span />
            РАБОЧАЯ ОБЛАСТЬ ПРОЕКТА
          </div>
          <h1>{project.data.name}</h1>
          <p>
            Подключён {date(project.data.createdAt)}
            <span className="inline-separator">·</span>
            <code>{projectId.slice(0, 8)}</code>
          </p>
        </div>
        <div className="heading-actions">
          <Link className="button secondary" to={`/history?projectId=${projectId}`}>
            <History size={16} />
            История
          </Link>
          <button
            className="button primary"
            disabled={!!activeInProject || start.isPending}
            onClick={openComposer}
          >
            <Plus size={17} />
            Новый анализ
          </button>
        </div>
      </div>
      <section className={`task-composer ${composerOpen ? 'expanded' : ''}`}>
        <button
          className="composer-toggle"
          aria-expanded={composerOpen}
          onClick={() => setComposerOpen(!composerOpen)}
        >
          <span className="composer-icon">
            <Terminal size={18} />
          </span>
          <span>
            <strong>Задача для агента</strong>
            <small>
              {composerOpen
                ? 'Опишите, что вы хотите узнать о системе'
                : 'Сформулировать новое исследование'}
            </small>
          </span>
          {composerOpen ? <ChevronUp size={17} /> : <ChevronDown size={17} />}
        </button>
        {composerOpen && (
          <form onSubmit={submit}>
            <textarea
              ref={taskRef}
              aria-label="Задача для агента"
              required
              maxLength={4000}
              value={task}
              onChange={(e) => setTask(e.target.value)}
              rows={3}
              placeholder="Например: определи компоненты, их назначение и зависимости…"
            />
            <div className="composer-bottom">
              <span className="small-text muted">
                {info.data?.provider === 'demo'
                  ? 'Демо: фиксированный разбор до 6 Java-файлов'
                  : `Модель: ${info.data?.model || 'ожидание подключения'}`}
              </span>
              <button
                className="button primary"
                disabled={!task.trim() || start.isPending || !!activeInProject}
              >
                {start.isPending ? <LoaderCircle className="spin" size={16} /> : <Play size={15} />}
                Запустить исследование
                <ArrowRight size={16} />
              </button>
            </div>
            {activeInProject && (
              <p className="field-hint">
                В этом проекте уже выполняется анализ.{' '}
                <Link to={`/projects/${projectId}/runs/${activeInProject.id}`}>
                  Перейти к запуску
                </Link>
              </p>
            )}
            {start.isError && <ErrorState compact error={start.error} />}
          </form>
        )}
      </section>
      {runs.isError && <ErrorState compact error={runs.error} retry={() => void runs.refetch()} />}
      {!runId && runs.isPending ? (
        <Loading label="Загружаем историю…" />
      ) : !runId ? (
        <div className="workspace-empty">
          <EmptyState
            title="Первое исследование — впереди"
            description="Сформулируйте задачу и запустите агента. Здесь появится архитектурная карта с компонентами, связями и подтверждениями."
            action={
              <button className="button secondary" onClick={openComposer}>
                <Play size={15} />К задаче исследования
              </button>
            }
          />
          <div className="empty-workflow">
            <span>
              <FileText size={18} />
              Исходники
            </span>
            <ArrowRight size={16} />
            <span>
              <Layers3 size={18} />
              Исследование
            </span>
            <ArrowRight size={16} />
            <span>
              <Network size={18} />
              Архитектура
            </span>
          </div>
        </div>
      ) : runQuery.isPending ? (
        <Loading label="Загружаем исследование…" />
      ) : runQuery.isError && !run ? (
        <ErrorState error={runQuery.error} retry={() => void runQuery.refetch()} />
      ) : (
        run && (
          <>
            <div className="run-bar">
              <div>
                <span className="eyebrow">ИССЛЕДОВАНИЕ</span>
                <select
                  aria-label="Выбрать запуск анализа"
                  value={runId}
                  onChange={(e) => navigate(`/projects/${projectId}/runs/${e.target.value}`)}
                >
                  {!(runs.data || []).some((item) => item.id === runId) && (
                    <option value={runId}>
                      Запуск {runId.slice(0, 8)} · {date(run.createdAt, true)}
                    </option>
                  )}
                  {runs.data?.map((item) => (
                    <option key={item.id} value={item.id}>
                      {date(item.createdAt, true)} · {item.id.slice(0, 8)}
                    </option>
                  ))}
                </select>
              </div>
              <div className="run-actions">
                <StatusBadge status={run.status} />
                {active ? (
                  <button
                    className="button secondary small"
                    disabled={cancel.isPending || run.cancelRequested}
                    onClick={() => cancel.mutate()}
                  >
                    {cancel.isPending ? (
                      <LoaderCircle className="spin" size={13} />
                    ) : (
                      <Square size={12} />
                    )}
                    {run.cancelRequested ? 'Отмена запрошена' : 'Остановить'}
                  </button>
                ) : (
                  <button
                    className="button secondary small"
                    disabled={run.status !== 'COMPLETED' || download.isPending}
                    onClick={() => download.mutate()}
                  >
                    {download.isPending ? (
                      <LoaderCircle className="spin" size={15} />
                    ) : (
                      <Download size={15} />
                    )}
                    Скачать отчёт
                  </button>
                )}
              </div>
            </div>
            {run.provider === 'demo' && (
              <div className="demo-banner">
                <span className="demo-label">DEMO</span>
                <p>
                  Фиксированный разбор исходников без LLM. Для архитектурной интерпретации
                  подключите модель на стороне backend.
                </p>
              </div>
            )}
            {runQuery.isError && (
              <ErrorState compact error={runQuery.error} retry={() => void runQuery.refetch()} />
            )}
            {cancel.isError && <ErrorState compact error={cancel.error} />}
            {download.isError && <ErrorState compact error={download.error} />}
            {active && (
              <div className="running-banner" role="status">
                <LoaderCircle className="spin" size={19} />
                <div>
                  <strong>
                    {run.status === 'QUEUED'
                      ? 'Запуск ожидает своей очереди'
                      : run.cancelRequested
                        ? 'Останавливаем исследование…'
                        : 'Агент исследует проект'}
                  </strong>
                  <span>
                    Журнал обновляется автоматически. Получено событий: {steps.data?.length ?? 0}.
                  </span>
                </div>
                <div className="activity-bars">
                  <i />
                  <i />
                  <i />
                  <i />
                </div>
              </div>
            )}
            {run.error && (
              <div className="run-error" role="alert">
                <TriangleAlert size={19} />
                <div>
                  <strong>Исследование остановлено</strong>
                  <p>{run.error}</p>
                  <button className="text-button" onClick={openComposer}>
                    Изменить задачу и повторить
                    <ArrowRight size={15} />
                  </button>
                </div>
              </div>
            )}
            <div className="run-metrics">
              <div>
                <span>Компоненты</span>
                <strong>
                  {result ? String(result.components.length).padStart(2, '0') : '—'}
                  <Box size={17} />
                </strong>
              </div>
              <div>
                <span>Связи</span>
                <strong>
                  {result ? String(result.dependencies.length).padStart(2, '0') : '—'}
                  <GitBranch size={18} />
                </strong>
              </div>
              <div>
                <span>Компоненты-гипотезы</span>
                <strong>
                  {result
                    ? result.components.filter((item) => item.basis === 'HYPOTHESIS').length
                    : '—'}
                  <Layers3 size={17} />
                </strong>
              </div>
              <div>
                <span>Длительность</span>
                <strong className="duration-value">
                  {duration(run.startedAt, run.finishedAt)}
                  <Clock3 size={17} />
                </strong>
              </div>
            </div>
            {result?.summary && (
              <div className="summary-note">
                <span className="summary-icon">
                  <FileText size={18} />
                </span>
                <div>
                  <strong>Что удалось восстановить</strong>
                  <p>{result.summary}</p>
                </div>
              </div>
            )}
            <div className="analysis-results">
              <div className="result-tabs" role="tablist" aria-label="Результаты исследования">
                {tabs.map((item) => (
                  <button
                    key={item.key}
                    id={`tab-${item.key}`}
                    role="tab"
                    aria-selected={tab === item.key}
                    aria-controls="result-panel"
                    onClick={() => setTab(item.key)}
                    className={tab === item.key ? 'active' : ''}
                  >
                    <item.icon size={16} />
                    {item.label}
                    {item.key === 'journal' && !!steps.data?.length && (
                      <span>{steps.data.length}</span>
                    )}
                  </button>
                ))}
              </div>
              <div
                id="result-panel"
                role="tabpanel"
                aria-labelledby={`tab-${tab}`}
                className={`result-body ${selection && result && tab !== 'journal' && tab !== 'report' ? 'has-evidence' : ''}`}
              >
                <div className="result-main">
                  {tab === 'journal' ? (
                    steps.isPending ? (
                      <Loading label="Загружаем журнал…" />
                    ) : steps.isError ? (
                      <ErrorState error={steps.error} retry={() => void steps.refetch()} />
                    ) : (
                      <AgentJournal steps={steps.data} />
                    )
                  ) : !result ? (
                    <EmptyState
                      title={
                        active ? 'Архитектура формируется' : 'Архитектурная модель не сформирована'
                      }
                      description={
                        active
                          ? 'После завершения исследования здесь появятся компоненты и связи. Текущие действия доступны в журнале.'
                          : 'Посмотрите журнал запуска, чтобы узнать, на каком этапе завершилось исследование.'
                      }
                      action={
                        <button className="button secondary" onClick={() => setTab('journal')}>
                          <Terminal size={16} />
                          Открыть журнал
                        </button>
                      }
                    />
                  ) : tab === 'graph' ? (
                    <ArchitectureGraph
                      result={result}
                      selection={selection}
                      onSelect={setSelection}
                    />
                  ) : tab === 'components' ? (
                    <ComponentsList result={result} onSelect={setSelection} />
                  ) : tab === 'dependencies' ? (
                    <DependenciesList result={result} onSelect={setSelection} />
                  ) : (
                    <ReportView runId={runId} />
                  )}
                </div>
                {selection && result && tab !== 'journal' && tab !== 'report' && (
                  <EvidencePanel
                    key={`${runId}-${selectionKey}`}
                    runId={runId}
                    result={result}
                    selection={selection}
                    onClose={() => setSelection(null)}
                  />
                )}
              </div>
            </div>
            {!!result?.limitations.length && (
              <details className="limitations">
                <summary>
                  <TriangleAlert size={16} />
                  <span>Ограничения исследования</span>
                  <span className="count-pill">{result.limitations.length}</span>
                  <ChevronDown size={15} />
                </summary>
                <ul>
                  {result.limitations.map((item, index) => (
                    <li key={index}>{item}</li>
                  ))}
                </ul>
              </details>
            )}
            <div className="run-footer">
              <div>
                <span>Модель</span>
                <code>{run.model}</code>
              </div>
              <div>
                <span>Токены: вход / выход</span>
                <code>
                  {number(run.inputTokens)} / {number(run.outputTokens)}
                </code>
              </div>
              {run.snapshotHash && (
                <div className="snapshot-info">
                  <span>Снимок SHA-256</span>
                  <code title={run.snapshotHash}>{run.snapshotHash.slice(0, 18)}…</code>
                  <button
                    className="icon-button"
                    aria-label="Скопировать хеш снимка"
                    onClick={() => void copyHash()}
                  >
                    {copied ? <Check size={14} /> : <Copy size={14} />}
                  </button>
                </div>
              )}
            </div>
            {notice && (
              <p role="status" className="small-text muted">
                {notice}
                <button className="text-button" onClick={() => setNotice('')}>
                  Закрыть
                </button>
              </p>
            )}
          </>
        )
      )}
    </div>
  );
}
