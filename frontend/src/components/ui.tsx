import {
  AlertCircle,
  ArrowRight,
  Check,
  Clock3,
  LoaderCircle,
  Network,
  RotateCw,
  X,
} from 'lucide-react';
import { useEffect, useRef, type ReactNode } from 'react';
import type { Basis, RunStatus } from '../types/api';
import { errorMessage } from '../utils/format';

const statuses: Record<RunStatus, { label: string; className: string }> = {
  QUEUED: { label: 'В очереди', className: 'queued' },
  RUNNING: { label: 'Исследуется', className: 'running' },
  COMPLETED: { label: 'Завершён', className: 'completed' },
  CANCELLED: { label: 'Отменён', className: 'cancelled' },
  LIMIT_REACHED: { label: 'Достигнут лимит', className: 'limit' },
  FAILED: { label: 'Ошибка', className: 'failed' },
};
export function StatusBadge({ status }: { status: RunStatus }) {
  const item = statuses[status] || { label: status, className: 'queued' };
  return (
    <span className={`status-badge ${item.className}`}>
      <span className="status-dot" />
      {item.label}
    </span>
  );
}
export function BasisBadge({ basis }: { basis: Basis }) {
  return (
    <span className={`basis-badge ${basis === 'FACT' ? 'fact' : 'hypothesis'}`}>
      {basis === 'FACT' ? <Check size={12} /> : <span className="tiny-dot" />}
      {basis === 'FACT' ? 'Факт' : 'Гипотеза'}
    </span>
  );
}
export function Loading({ label = 'Загрузка…' }: { label?: string }) {
  return (
    <div className="loading-state" role="status">
      <LoaderCircle className="spin" size={23} />
      <span>{label}</span>
    </div>
  );
}
export function ErrorState({
  error,
  retry,
  compact = false,
}: {
  error: unknown;
  retry?: () => void;
  compact?: boolean;
}) {
  return (
    <div className={compact ? 'inline-error' : 'error-state'} role="alert">
      <AlertCircle size={compact ? 18 : 27} />
      <div>
        <strong>{compact ? 'Не удалось выполнить запрос' : 'Данные пока недоступны'}</strong>
        <p>{errorMessage(error)}</p>
      </div>
      {retry && (
        <button className="button secondary small" onClick={retry}>
          <RotateCw size={15} />
          Повторить
        </button>
      )}
    </div>
  );
}
export function EmptyState({
  title,
  description,
  action,
}: {
  title: string;
  description: string;
  action?: ReactNode;
}) {
  return (
    <div className="empty-state">
      <div className="empty-symbol">
        <Network size={32} strokeWidth={1.4} />
      </div>
      <h2>{title}</h2>
      <p>{description}</p>
      {action}
    </div>
  );
}
export function Modal({
  title,
  description,
  children,
  onClose,
  busy = false,
}: {
  title: string;
  description?: string;
  children: ReactNode;
  onClose: () => void;
  busy?: boolean;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    dialog?.showModal();
    return () => dialog?.close();
  }, []);
  return (
    <dialog
      ref={ref}
      className="modal"
      aria-labelledby="modal-title"
      onCancel={(e) => {
        e.preventDefault();
        if (!busy) onClose();
      }}
      onClick={(e) => {
        if (e.target === e.currentTarget && !busy) onClose();
      }}
    >
      <div className="modal-content">
        <button
          className="icon-button modal-close"
          aria-label="Закрыть окно"
          onClick={onClose}
          disabled={busy}
        >
          <X size={20} />
        </button>
        <div className="eyebrow">LEGACY ATLAS</div>
        <h2 id="modal-title">{title}</h2>
        {description && <p className="modal-description">{description}</p>}
        {children}
      </div>
    </dialog>
  );
}
export function Logo() {
  return (
    <span className="brand-symbol" aria-hidden="true">
      <svg viewBox="0 0 32 32" fill="none">
        <path d="M6 26V6h9v9h11v11h-9v-9H8v9H6Z" fill="currentColor" />
        <rect x="21" y="6" width="5" height="5" rx="1" fill="currentColor" />
      </svg>
    </span>
  );
}
export function Hint({ children }: { children: ReactNode }) {
  return (
    <span className="hint">
      <Clock3 size={13} />
      {children}
    </span>
  );
}
export function TextArrow() {
  return <ArrowRight size={17} />;
}
