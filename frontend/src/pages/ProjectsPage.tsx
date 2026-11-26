import { useMutation, useQueryClient } from '@tanstack/react-query';
import {
    ArrowRight,
    ArrowUpRight,
    Box,
    ChevronLeft,
    ChevronRight,
    Code2,
    Cpu,
    FileCode2,
    FolderGit2,
    LoaderCircle,
    Plus,
    Search,
    Sparkles,
} from 'lucide-react';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import { NewProjectDialog } from '../components/NewProjectDialog';
import { EmptyState, ErrorState, Loading } from '../components/ui';
import { useInfo, useProjects } from '../hooks/queries';
import { date } from '../utils/format';

export function ProjectsPage() {
    const [page, setPage] = useState(0);
    const [search, setSearch] = useState('');
    const [dialog, setDialog] = useState(false);
    const projects = useProjects(page);
    const info = useInfo();
    const navigate = useNavigate();
    const client = useQueryClient();
    const demo = useMutation({
        mutationFn: () =>
            api.createProject({ name: 'Демонстрационный монолит', path: 'demo-monolith' }),
        onSuccess: (project) => {
            void client.invalidateQueries({ queryKey: ['projects'] });
            navigate(`/projects/${project.id}`);
        },
    });
    const visible =
        projects.data?.filter((project) =>
            project.name.toLocaleLowerCase().includes(search.toLocaleLowerCase()),
        ) ?? [];
    return (
        <div className="page projects-page">
            <div className="page-heading">
                <div>
                    <div className="eyebrow">
                        <span />
                        АРХИТЕКТУРНОЕ ИССЛЕДОВАНИЕ
                    </div>
                    <h1>
                        Ваши проекты<span className="heading-period">.</span>
                    </h1>
                    <p>Восстановите структуру системы. Найдите связи. Проверьте выводы по коду.</p>
                </div>
                <button className="button primary" onClick={() => setDialog(true)}>
                    <Plus size={18} />
                    Новый проект
                </button>
            </div>
            <section className="overview-strip" aria-label="Сведения о рабочем пространстве">
                <div>
                    <span className="metric-icon">
                        <FolderGit2 size={20} />
                    </span>
                    <div>
                        <span className="metric-label">Проекты на странице</span>
                        <strong>
                            {projects.data ? projects.data.length.toString().padStart(2, '0') : '—'}
                            <small>подключённые исходники</small>
                        </strong>
                    </div>
                </div>
                <div>
                    <span className="metric-icon">
                        <Cpu size={20} />
                    </span>
                    <div>
                        <span className="metric-label">Режим агента</span>
                        <strong className="metric-text">
                            {info.data
                                ? info.data.provider === 'demo'
                                    ? 'Демонстрационный'
                                    : 'AI-исследование'
                                : '—'}
                            <small>
                                {info.data?.provider === 'demo'
                                    ? 'без обращения к LLM'
                                    : info.data?.model || 'ожидание backend'}
                            </small>
                        </strong>
                    </div>
                </div>
                <div>
                    <span className="metric-icon">
                        <Code2 size={20} />
                    </span>
                    <div>
                        <span className="metric-label">Инструменты исследования</span>
                        <strong>
                            {info.data?.tools.length ?? '—'}
                            <small>код, структура и поиск</small>
                        </strong>
                    </div>
                </div>
            </section>
            <section className="getting-started">
                <div className="intro-copy">
                    <span className="eyebrow">ПЕРВОЕ ИССЛЕДОВАНИЕ</span>
                    <h2>Начните с небольшого проекта</h2>
                    <p>
                        Подключите свои исходники или откройте готовый пример, чтобы пройти весь
                        путь от анализа до архитектурной схемы.
                    </p>
                    <button
                        className="text-button"
                        onClick={() => demo.mutate()}
                        disabled={demo.isPending}
                    >
                        {demo.isPending ? (
                            <LoaderCircle size={16} className="spin" />
                        ) : (
                            <Sparkles size={16} />
                        )}
                        Подключить пример
                        <ArrowRight size={17} />
                    </button>
                </div>
                <div className="intro-illustration" aria-hidden="true">
                    <div className="illustration-dots" />
                    <div className="mini-code">
                        <FileCode2 size={17} />
                        <span>Исходный код</span>
                        <i />
                        <i />
                        <i />
                    </div>
                    <div className="connector connector-one" />
                    <div className="mini-node mini-one">
                        <Box size={16} />
                        Компонент
                    </div>
                    <div className="connector connector-two" />
                    <div className="mini-node mini-two">
                        <Box size={16} />
                        Компонент
                    </div>
                    <div className="illustration-label">СТРУКТУРА СТАНОВИТСЯ ВИДИМОЙ</div>
                </div>
            </section>
            {demo.isError && <ErrorState compact error={demo.error} retry={() => demo.mutate()} />}
            <div className="section-heading">
                <div>
                    <h2>
                        Подключённые проекты{' '}
                        <span className="count-pill">{projects.data?.length ?? '—'}</span>
                    </h2>
                    <p>Выберите проект, чтобы начать или продолжить исследование.</p>
                </div>
                <div className="search-input">
                    <Search size={17} />
                    <input
                        aria-label="Поиск проектов на странице"
                        placeholder="Найти проект…"
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                    />
                </div>
            </div>
            {projects.isPending ? (
                <Loading label="Загружаем проекты…" />
            ) : projects.isError ? (
                <ErrorState error={projects.error} retry={() => void projects.refetch()} />
            ) : visible.length ? (
                <div className="project-grid">
                    {visible.map((project, index) => (
                        <Link
                            className="project-card"
                            key={project.id}
                            to={`/projects/${project.id}`}
                            style={{ animationDelay: `${Math.min(index, 5) * 40}ms` }}
                        >
                            <div className="project-card-top">
                                <span className={`project-symbol tone-${index % 3}`}>
                                    <FolderGit2 size={24} strokeWidth={1.5} />
                                </span>
                                <span className="project-type">ПРОЕКТ</span>
                                <ArrowUpRight className="project-arrow" size={19} />
                            </div>
                            <h3>{project.name}</h3>
                            <p>Исходники подключены и готовы к исследованию</p>
                            <div className="project-card-bottom">
                                <span>Добавлен {date(project.createdAt)}</span>
                                <code>{project.id.slice(0, 8)}</code>
                            </div>
                        </Link>
                    ))}
                </div>
            ) : (
                <EmptyState
                    title={
                        search
                            ? 'Совпадений не найдено'
                            : page
                              ? 'На этой странице нет проектов'
                              : 'Здесь появятся ваши проекты'
                    }
                    description={
                        search
                            ? 'Попробуйте другое название или очистите поиск.'
                            : 'Подключите проект, чтобы построить его архитектурную карту.'
                    }
                    action={
                        <button
                            className="button secondary"
                            onClick={() => (search ? setSearch('') : setDialog(true))}
                        >
                            {search ? (
                                'Очистить поиск'
                            ) : (
                                <>
                                    <Plus size={16} />
                                    Подключить проект
                                </>
                            )}
                        </button>
                    }
                />
            )}
            {(page > 0 || projects.data?.length === 50) && (
                <div className="pagination">
                    <button
                        className="button secondary small"
                        disabled={!page || projects.isFetching}
                        onClick={() => {
                            setPage(page - 1);
                            setSearch('');
                        }}
                    >
                        <ChevronLeft size={15} />
                        Назад
                    </button>
                    <span>Страница {page + 1}</span>
                    <button
                        className="button secondary small"
                        disabled={projects.data?.length !== 50 || projects.isFetching}
                        onClick={() => {
                            setPage(page + 1);
                            setSearch('');
                        }}
                    >
                        Далее
                        <ChevronRight size={15} />
                    </button>
                </div>
            )}
            <div className="principle-row">
                <span>
                    <span className="principle-dot" />
                    Исходники остаются неизменными
                </span>
                <span>Факты и гипотезы разделены</span>
                <span>Выводы связаны с кодом</span>
            </div>
            {dialog && <NewProjectDialog onClose={() => setDialog(false)} />}
        </div>
    );
}
