import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, ArrowRight, Braces, ChevronRight, FileCode2, X } from 'lucide-react';
import { useState } from 'react';
import { api } from '../api/client';
import type { ArchitectureResult, Evidence } from '../types/api';
import { filename } from '../utils/format';
import type { Selection } from './ArchitectureGraph';
import { BasisBadge, ErrorState, Loading } from './ui';

export function EvidencePanel({
  runId,
  selection,
  result,
  onClose,
}: {
  runId: string;
  selection: Selection;
  result: ArchitectureResult;
  onClose: () => void;
}) {
  const [evidence, setEvidence] = useState<Evidence | null>(null);
  const [start, setStart] = useState(1);
  const item = selection.kind === 'component' ? selection.component : selection.dependency;
  const source = useQuery({
    queryKey: ['source', runId, evidence?.path, start],
    queryFn: ({ signal }) => api.source(runId, evidence!.path, start, signal),
    enabled: !!evidence,
  });
  const componentName = (id: string) =>
    result.components.find((component) => component.id === id)?.name || id;
  const title =
    selection.kind === 'component'
      ? selection.component.name
      : `${componentName(selection.dependency.sourceId)} → ${componentName(selection.dependency.targetId)}`;
  return (
    <aside className="evidence-panel" aria-label="Основания выбранного вывода">
      <div className="evidence-top">
        <span className="eyebrow">ОСНОВАНИЯ ВЫВОДА</span>
        <button className="icon-button" aria-label="Закрыть основания" onClick={onClose}>
          <X size={18} />
        </button>
      </div>
      <div className="evidence-title">
        <span className="node-icon">
          <Braces size={21} />
        </span>
        <BasisBadge basis={item.basis} />
      </div>
      <h3>{title}</h3>
      {selection.kind === 'component' ? (
        <>
          <code className="component-full-id">{selection.component.id}</code>
          <p className="evidence-description">{selection.component.description}</p>
        </>
      ) : (
        <p className="evidence-description">
          Тип связи: <code>{selection.dependency.type}</code>.{' '}
          {item.basis === 'FACT'
            ? 'Проверьте её основание в исходниках.'
            : 'Это предположение агента, требующее проверки.'}
        </p>
      )}
      <div className="evidence-section-label">
        ПОДТВЕРЖДАЮЩИЕ ФРАГМЕНТЫ <span>{item.evidence.length}</span>
      </div>
      <div className="evidence-files">
        {item.evidence.map((entry, index) => (
          <button
            key={`${entry.path}-${entry.startLine}-${index}`}
            className={`evidence-file ${entry === evidence ? 'active' : ''}`}
            onClick={() => {
              setEvidence(entry);
              setStart(Math.max(1, entry.startLine - 3));
            }}
          >
            <FileCode2 size={18} />
            <span>
              <strong title={entry.path}>{filename(entry.path)}</strong>
              <small>
                Строки {entry.startLine}
                {entry.endLine !== entry.startLine ? `–${entry.endLine}` : ''}
              </small>
            </span>
            <ChevronRight size={15} />
          </button>
        ))}
      </div>
      {evidence && (
        <div className="source-view">
          <div className="source-heading">
            <FileCode2 size={14} />
            <span title={evidence.path}>{evidence.path}</span>
          </div>
          {source.isPending ? (
            <Loading label="Читаем снимок…" />
          ) : source.isError ? (
            <ErrorState compact error={source.error} retry={() => void source.refetch()} />
          ) : (
            <>
              <div
                className="source-code"
                tabIndex={0}
                aria-label={`Исходный код ${evidence.path}`}
              >
                {source.data.lines.map((line) => (
                  <div
                    key={line.line}
                    className={`source-line ${line.line >= evidence.startLine && line.line <= evidence.endLine ? 'highlight' : ''}`}
                  >
                    <span className="line-number">{line.line}</span>
                    <code>{line.text || ' '}</code>
                  </div>
                ))}
              </div>
              <div className="source-pagination">
                <button
                  className="icon-button"
                  aria-label="Предыдущие строки"
                  disabled={start === 1}
                  onClick={() => setStart(Math.max(1, start - 120))}
                >
                  <ArrowLeft size={15} />
                </button>
                <span>
                  {start}–{source.data.lines.at(-1)?.line ?? start} из {source.data.totalLines}
                </span>
                <button
                  className="icon-button"
                  aria-label="Следующие строки"
                  disabled={start + 120 > source.data.totalLines}
                  onClick={() => setStart(start + 120)}
                >
                  <ArrowRight size={15} />
                </button>
              </div>
            </>
          )}
        </div>
      )}
      <p className="evidence-disclaimer">
        Фрагменты взяты из сохранённого снимка этого запуска. Наличие ссылки подтверждает источник,
        но смысл вывода нужно оценить самостоятельно.
      </p>
    </aside>
  );
}
