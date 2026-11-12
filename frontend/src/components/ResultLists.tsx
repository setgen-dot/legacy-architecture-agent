import { ArrowRight, Box, ChevronRight, FileCode2, Search } from 'lucide-react';
import { useState } from 'react';
import type { ArchitectureResult } from '../types/api';
import type { Selection } from './ArchitectureGraph';
import { BasisBadge, EmptyState } from './ui';

export function ComponentsList({
  result,
  onSelect,
}: {
  result: ArchitectureResult;
  onSelect: (selection: Selection) => void;
}) {
  const [search, setSearch] = useState('');
  const filtered = result.components.filter((item) =>
    `${item.name} ${item.id} ${item.description}`.toLowerCase().includes(search.toLowerCase()),
  );
  return (
    <div className="result-list">
      <div className="list-toolbar">
        <h3>
          Компоненты <span className="count-pill">{result.components.length}</span>
        </h3>
        <div className="search-input">
          <Search size={16} />
          <input
            aria-label="Поиск в списке компонентов"
            placeholder="Название или назначение"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>
      </div>
      {filtered.length ? (
        filtered.map((component) => (
          <button
            className="component-row"
            key={component.id}
            onClick={() => onSelect({ kind: 'component', component })}
          >
            <span className="node-icon">
              <Box size={19} />
            </span>
            <span className="component-row-copy">
              <strong>{component.name}</strong>
              <code>{component.id}</code>
              <span>{component.description}</span>
            </span>
            <span className="component-row-meta">
              <BasisBadge basis={component.basis} />
              <small>
                <FileCode2 size={12} />
                {component.evidence.length} фрагм.
              </small>
            </span>
            <ChevronRight size={17} />
          </button>
        ))
      ) : (
        <EmptyState title="Компоненты не найдены" description="Измените поисковый запрос." />
      )}
    </div>
  );
}
export function DependenciesList({
  result,
  onSelect,
}: {
  result: ArchitectureResult;
  onSelect: (selection: Selection) => void;
}) {
  const name = (id: string) =>
    result.components.find((component) => component.id === id)?.name || id;
  return (
    <div className="result-list">
      <div className="list-toolbar">
        <h3>
          Зависимости <span className="count-pill">{result.dependencies.length}</span>
        </h3>
        <span className="muted small-text">Выберите связь для просмотра оснований</span>
      </div>
      {result.dependencies.length ? (
        result.dependencies.map((dependency, index) => (
          <button
            key={index}
            className="dependency-row"
            onClick={() => onSelect({ kind: 'dependency', dependency, index })}
          >
            <div>
              <strong>{name(dependency.sourceId)}</strong>
              <ArrowRight size={17} />
              <strong>{name(dependency.targetId)}</strong>
            </div>
            <code>{dependency.type}</code>
            <BasisBadge basis={dependency.basis} />
            <ChevronRight size={17} />
          </button>
        ))
      ) : (
        <EmptyState
          title="Связи не обнаружены"
          description="В этом исследовании агент не зафиксировал зависимости между найденными компонентами."
        />
      )}
    </div>
  );
}
