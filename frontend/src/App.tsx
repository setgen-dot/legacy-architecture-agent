import { Component, lazy, Suspense, type ErrorInfo, type ReactNode } from 'react';
import { Link, Navigate, Route, Routes } from 'react-router-dom';
import { Shell } from './components/Shell';
import { EmptyState, Loading } from './components/ui';
import { ProjectsPage } from './pages/ProjectsPage';
const WorkspacePage = lazy(() =>
  import('./pages/WorkspacePage').then((module) => ({ default: module.WorkspacePage })),
);
const HistoryPage = lazy(() =>
  import('./pages/HistoryPage').then((module) => ({ default: module.HistoryPage })),
);

export class ErrorBoundary extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false };
  static getDerivedStateFromError() {
    return { failed: true };
  }
  componentDidCatch(_error: Error, _info: ErrorInfo) {
    /* No project source or provider credentials are sent to external telemetry. */
  }
  render() {
    return this.state.failed ? (
      <div className="fatal-error">
        <h1>Не удалось отобразить страницу</h1>
        <p>Попробуйте обновить приложение. Данные исследований сохранены на стороне backend.</p>
        <button className="button primary" onClick={() => window.location.reload()}>
          Обновить страницу
        </button>
      </div>
    ) : (
      this.props.children
    );
  }
}
export function App() {
  return (
    <Routes>
      <Route element={<Shell />}>
        <Route index element={<Navigate to="/projects" replace />} />
        <Route path="projects" element={<ProjectsPage />} />
        <Route
          path="projects/:projectId"
          element={
            <Suspense fallback={<Loading />}>
              <WorkspacePage />
            </Suspense>
          }
        />
        <Route
          path="projects/:projectId/runs/:runId"
          element={
            <Suspense fallback={<Loading />}>
              <WorkspacePage />
            </Suspense>
          }
        />
        <Route
          path="history"
          element={
            <Suspense fallback={<Loading />}>
              <HistoryPage />
            </Suspense>
          }
        />
        <Route
          path="*"
          element={
            <EmptyState
              title="Страница не найдена"
              description="Перейдите к списку проектов, чтобы продолжить работу."
              action={
                <Link to="/projects" className="button primary">
                  К проектам
                </Link>
              }
            />
          }
        />
      </Route>
    </Routes>
  );
}
