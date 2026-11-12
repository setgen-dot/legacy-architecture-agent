import { useQuery } from '@tanstack/react-query';
import { api } from '../api/client';
import { isActive } from '../utils/format';

export const keys = {
  info: ['info'] as const,
  projects: (page: number) => ['projects', page] as const,
  project: (id: string) => ['project', id] as const,
  runs: (id: string, page: number) => ['runs', id, page] as const,
  run: (id: string) => ['run', id] as const,
  steps: (id: string) => ['steps', id] as const,
};
export const useInfo = () =>
  useQuery({
    queryKey: keys.info,
    queryFn: ({ signal }) => api.info(signal),
    refetchInterval: 15000,
  });
export const useProjects = (page = 0) =>
  useQuery({ queryKey: keys.projects(page), queryFn: ({ signal }) => api.projects(page, signal) });
export const useProject = (id: string) =>
  useQuery({
    queryKey: keys.project(id),
    queryFn: ({ signal }) => api.project(id, signal),
    enabled: !!id,
  });
export const useRuns = (id: string, page = 0) =>
  useQuery({
    queryKey: keys.runs(id, page),
    queryFn: ({ signal }) => api.runs(id, page, signal),
    enabled: !!id,
    refetchInterval: (query) =>
      query.state.data?.some((run) => isActive(run.status)) ? 1500 : false,
  });
export const useRun = (id: string) =>
  useQuery({
    queryKey: keys.run(id),
    queryFn: ({ signal }) => api.run(id, signal),
    enabled: !!id,
    refetchInterval: (query) =>
      query.state.data && isActive(query.state.data.status) ? 1000 : false,
  });
export const useSteps = (id: string, active: boolean) =>
  useQuery({
    queryKey: keys.steps(id),
    queryFn: ({ signal }) => api.steps(id, signal),
    enabled: !!id,
    refetchInterval: active ? 1000 : false,
  });
