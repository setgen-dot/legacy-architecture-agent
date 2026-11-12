import { Check, ChevronDown, Code2, Cpu, Flag, Play, X } from 'lucide-react';
import type { AgentStep } from '../types/api';
import { date } from '../utils/format';
import { EmptyState } from './ui';

const labels: Record<string, string> = {
  START: 'Начало исследования',
  MODEL: 'Ответ модели',
  TOOL: 'Выполнение инструмента',
  RESULT_VALIDATED: 'Результат проверен',
  VALIDATION_ERROR: 'Ошибка проверки результата',
  STOP: 'Исследование остановлено',
};
const toolLabels: Record<string, string> = {
  list_files: 'Изучение структуры проекта',
  read_file: 'Чтение исходного кода',
  search_code: 'Поиск в исходниках',
  analyze_java: 'Разбор Java-файла',
};
export function AgentJournal({ steps }: { steps: AgentStep[] }) {
  if (!steps.length)
    return (
      <EmptyState
        title="Журнал пока пуст"
        description="Здесь появятся действия агента и результаты инструментов после начала исследования."
      />
    );
  return (
    <div className="journal">
      <div className="list-toolbar">
        <h3>
          Ход исследования <span className="count-pill">{steps.length}</span>
        </h3>
        <span className="muted small-text">От первого наблюдения до результата</span>
      </div>
      <div className="journal-items">
        {steps.map((step) => (
          <details
            className={`journal-step ${step.success ? '' : 'unsuccessful'}`}
            key={step.sequence}
          >
            <summary>
              <span className="journal-marker">
                {!step.success ? (
                  <X size={15} />
                ) : step.kind === 'START' ? (
                  <Play size={13} />
                ) : step.kind === 'MODEL' ? (
                  <Cpu size={15} />
                ) : step.kind === 'RESULT_VALIDATED' ? (
                  <Check size={16} />
                ) : step.kind === 'TOOL' ? (
                  <Code2 size={15} />
                ) : (
                  <Flag size={14} />
                )}
              </span>
              <span className="journal-copy">
                <strong>
                  {step.tool ? toolLabels[step.tool] || step.tool : labels[step.kind] || step.kind}
                </strong>
                <small>
                  Шаг {step.sequence}
                  {step.tool ? ` · ${step.tool}` : ''}
                </small>
              </span>
              <time>{date(step.createdAt, true)}</time>
              <ChevronDown className="details-chevron" size={15} />
            </summary>
            <div className="journal-detail">
              {step.input != null && (
                <>
                  <h4>Входные данные</h4>
                  <pre>{JSON.stringify(step.input, null, 2)}</pre>
                </>
              )}
              {step.output != null && (
                <>
                  <h4>Наблюдение</h4>
                  <pre>{JSON.stringify(step.output, null, 2)}</pre>
                </>
              )}
            </div>
          </details>
        ))}
      </div>
    </div>
  );
}
