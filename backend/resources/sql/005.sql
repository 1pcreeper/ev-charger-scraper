-- 005.sql: Add ev_boy_tasks table for asynchronous background jobs
-- Created: 2026-11-30

BEGIN;

-- Create the ENUM type if it doesn't already exist (it should exist from ev_boy_searches, but just in case)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'search_status') THEN
        CREATE TYPE search_status AS ENUM ('PENDING', 'PROCESSING', 'READY', 'FAILED');
    END IF;
END
$$;

-- Create the tasks table
CREATE TABLE IF NOT EXISTS ev_boy_tasks (
    id VARCHAR(36) PRIMARY KEY,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE,
    is_active BOOLEAN DEFAULT TRUE,
    status search_status DEFAULT 'PENDING',
    task_type VARCHAR(50) NOT NULL,
    request_params JSONB,
    result_data JSONB
);

-- Add index on status for faster polling queries
CREATE INDEX IF NOT EXISTS idx_ev_boy_tasks_status ON ev_boy_tasks(status);

-- Add index on created_at for cleanup jobs
CREATE INDEX IF NOT EXISTS idx_ev_boy_tasks_created_at ON ev_boy_tasks(created_at);

COMMIT;
