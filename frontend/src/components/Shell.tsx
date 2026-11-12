import {
  Activity,
  ArrowUpRight,
  ChevronRight,
  CircleHelp,
  FolderGit2,
  History,
  Menu,
  Network,
  X,
} from 'lucide-react';
import { useState } from 'react';
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import { useInfo, useProjects } from '../hooks/queries';
import { Logo, Modal } from './ui';

export function Shell() {
  const [help, setHelp] = useState(false);
  const [menu, setMenu] = useState(false);
  const info = useInfo();
  const projects = useProjects();
  const location = useLocation();
  const connected = !!info.data && !info.isError;
  return (
    <div className="app-shell">
      {menu && (
        <button
          className="sidebar-scrim"
          aria-label="Закрыть меню"
          onClick={() => setMenu(false)}
        />
      )}
      <aside className={`sidebar ${menu ? 'open' : ''}`} aria-label="Основная навигация">
        <Link to="/projects" className="brand" onClick={() => setMenu(false)}>
          <Logo />
          <div>
            <strong>
              Legacy Atlas<span className="brand-dot">.</span>
            </strong>
            <span>Архитектура из исходников</span>
          </div>
        </Link>
        <button
          className="icon-button mobile-close"
          aria-label="Закрыть меню"
          onClick={() => setMenu(false)}
        >
          <X size={20} />
        </button>
        <div className="nav-caption">РАБОЧЕЕ ПРОСТРАНСТВО</div>
        <nav>
          <NavLink to="/projects" onClick={() => setMenu(false)}>
            <FolderGit2 size={19} />
            Проекты
            <ChevronRight size={15} className="nav-arrow" />
          </NavLink>
          <NavLink to="/history" onClick={() => setMenu(false)}>
            <History size={19} />
            История запусков
          </NavLink>
        </nav>
        {!!projects.data?.length && (
          <div className="recent-projects">
            <div className="nav-caption">НЕДАВНО ДОБАВЛЕННЫЕ</div>
            {projects.data.slice(0, 4).map((project) => (
              <Link key={project.id} to={`/projects/${project.id}`} onClick={() => setMenu(false)}>
                <span className="recent-dot" />
                <span>{project.name}</span>
              </Link>
            ))}
          </div>
        )}
        <div className="sidebar-bottom">
          <div className="sidebar-note">
            <Network size={24} strokeWidth={1.3} />
            <strong>У каждого вывода — основание</strong>
            <p>Переходите от архитектурной схемы к конкретным строкам кода.</p>
            <button onClick={() => setHelp(true)}>
              Как это работает
              <ArrowUpRight size={14} />
            </button>
          </div>
          <button className="help-link" onClick={() => setHelp(true)}>
            <CircleHelp size={17} />
            Помощь и запуск
          </button>
          <div className="local-profile">
            <div className="avatar">LA</div>
            <div>
              <strong>Локальное пространство</strong>
              <span>Legacy Architecture Agent</span>
            </div>
          </div>
        </div>
      </aside>
      <div className="main-shell">
        <header className="topbar">
          <button
            className="icon-button mobile-menu"
            onClick={() => setMenu(true)}
            aria-label="Открыть меню"
          >
            <Menu size={21} />
          </button>
          <div className="breadcrumb">
            <span>Рабочее пространство</span>
            <ChevronRight size={13} />
            <strong>{location.pathname.startsWith('/history') ? 'История' : 'Проекты'}</strong>
          </div>
          <div
            className={`connection-badge ${connected ? 'online' : info.isPending ? 'checking' : 'offline'}`}
            title={connected ? `Модель: ${info.data?.model}` : 'Проверьте запуск backend'}
          >
            <span className="status-dot" />
            {connected
              ? 'Backend подключён'
              : info.isPending
                ? 'Подключение…'
                : 'Backend недоступен'}
          </div>
          <button className="icon-button" aria-label="Помощь" onClick={() => setHelp(true)}>
            <CircleHelp size={19} />
          </button>
        </header>
        <main className="main-content">
          <Outlet />
        </main>
        <footer className="app-footer">
          <span>
            LEGACY ATLAS <span className="footer-separator">/</span> Исследование архитектуры
          </span>
          <span>
            <Activity size={12} /> Только чтение исходников
          </span>
        </footer>
      </div>
      {help && (
        <Modal
          title="От исходников к архитектуре"
          onClose={() => setHelp(false)}
          description="Агент исследует проект, находит компоненты и связи и сохраняет подтверждения своих выводов."
        >
          <ol className="help-steps">
            <li>
              <strong>Подключите локальный проект</strong>
              <p>
                Поместите исходники в папку проектов backend и укажите относительный путь. В
                комплекте есть пример <code>demo-monolith</code>.
              </p>
            </li>
            <li>
              <strong>Сформулируйте задачу</strong>
              <p>Запустите исследование. За действиями агента можно следить в журнале.</p>
            </li>
            <li>
              <strong>Проверьте результат</strong>
              <p>
                Выберите компонент или связь на графе, затем откройте подтверждающий фрагмент кода.
              </p>
            </li>
          </ol>
          <div className="help-start">
            <strong>Запуск из папки приложения</strong>
            <code>.\scripts\start-backend.ps1</code>
            <code>.\scripts\start-frontend.ps1</code>
          </div>
          <p className="muted small-text">
            Демонстрационный режим выполняет фиксированный разбор без LLM. Для AI-исследования
            подключите модель на стороне backend по инструкции README.
          </p>
        </Modal>
      )}
    </div>
  );
}
