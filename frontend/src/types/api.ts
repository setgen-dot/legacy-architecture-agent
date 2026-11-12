export type RunStatus =
  | 'QUEUED'
  | 'RUNNING'
  | 'COMPLETED'
  | 'CANCELLED'
  | 'LIMIT_REACHED'
  | 'FAILED';
export type Basis = 'FACT' | 'HYPOTHESIS';

export interface Project {
  id: string;
  name: string;
  createdAt: string;
}
export interface Evidence {
  path: string;
  startLine: number;
  endLine: number;
}
export interface ArchitectureComponent {
  id: string;
  name: string;
  description: string;
  kind: string;
  basis: Basis;
  evidence: Evidence[];
}
export interface Dependency {
  sourceId: string;
  targetId: string;
  type: string;
  basis: Basis;
  evidence: Evidence[];
}
export interface ArchitectureResult {
  summary: string;
  components: ArchitectureComponent[];
  dependencies: Dependency[];
  limitations: string[];
}
export interface AnalysisRun {
  id: string;
  projectId: string;
  task: string;
  status: RunStatus;
  provider: string;
  model: string;
  createdAt: string;
  startedAt: string | null;
  finishedAt: string | null;
  cancelRequested: boolean;
  snapshotHash: string | null;
  result: ArchitectureResult | null;
  error: string | null;
  inputTokens: number;
  outputTokens: number;
}
export interface AgentStep {
  sequence: number;
  kind: string;
  tool: string | null;
  input: unknown;
  output: unknown;
  success: boolean;
  createdAt: string;
}
export interface SourceFile {
  path: string;
  totalLines: number;
  lines: { line: number; text: string }[];
}
export interface AgentInfo {
  name: string;
  version: string;
  provider: string;
  model: string;
  tools: string[];
  limits: {
    maxSteps: number;
    maxToolCalls: number;
    timeoutSeconds: number;
    maxContextChars: number;
    maxTotalTokens: number;
  };
}
export interface CreateProjectRequest {
  name: string;
  path: string;
}
