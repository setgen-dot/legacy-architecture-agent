import { useQuery } from '@tanstack/react-query';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import { api } from '../api/client';
import { ErrorState, Loading } from './ui';

export function ReportView({ runId }: { runId: string }) {
  const report = useQuery({
    queryKey: ['report', runId],
    queryFn: ({ signal }) => api.report(runId, signal),
    staleTime: Infinity,
  });
  if (report.isPending) return <Loading label="Загружаем отчёт…" />;
  if (report.isError)
    return <ErrorState error={report.error} retry={() => void report.refetch()} />;
  return (
    <article className="markdown-report">
      <ReactMarkdown remarkPlugins={[remarkGfm]}>{report.data}</ReactMarkdown>
    </article>
  );
}
