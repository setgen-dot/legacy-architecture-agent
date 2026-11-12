CREATE TABLE projects (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    source_path VARCHAR(2048) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE analysis_runs (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id),
    task TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    model_name VARCHAR(120) NOT NULL,
    provider VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE,
    finished_at TIMESTAMP WITH TIME ZONE,
    cancel_requested BOOLEAN NOT NULL DEFAULT FALSE,
    snapshot_hash VARCHAR(64),
    result_json TEXT,
    error TEXT,
    input_tokens BIGINT NOT NULL DEFAULT 0,
    output_tokens BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_runs_project_created ON analysis_runs(project_id, created_at);
CREATE TABLE agent_steps (
    id UUID PRIMARY KEY,
    run_id UUID NOT NULL REFERENCES analysis_runs(id),
    sequence_number INTEGER NOT NULL,
    kind VARCHAR(32) NOT NULL,
    tool_name VARCHAR(80),
    input_json TEXT,
    output_json TEXT,
    success BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE(run_id, sequence_number)
);
CREATE INDEX ix_steps_run ON agent_steps(run_id, sequence_number);
