-- Employees: only name + email (plus lifecycle flags). Never hard-deleted, so history stays attributable.
CREATE TABLE employees (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    email       VARCHAR(254) NOT NULL,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    deleted     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_employees_email_live ON employees (lower(email)) WHERE deleted = FALSE;

CREATE TABLE user_accounts (
    id                    BIGSERIAL PRIMARY KEY,
    email                 VARCHAR(254) NOT NULL,
    password_hash         VARCHAR(100) NOT NULL,
    role                  VARCHAR(20)  NOT NULL CHECK (role IN ('ADMIN', 'EMPLOYEE')),
    employee_id           BIGINT REFERENCES employees (id),
    enabled               BOOLEAN      NOT NULL DEFAULT TRUE,
    must_change_password  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK ((role = 'EMPLOYEE' AND employee_id IS NOT NULL) OR (role = 'ADMIN' AND employee_id IS NULL))
);
CREATE UNIQUE INDEX uq_user_accounts_email ON user_accounts (lower(email));
CREATE UNIQUE INDEX uq_user_accounts_employee ON user_accounts (employee_id) WHERE employee_id IS NOT NULL;

-- A period accepts reports from work_start until submission_time (the deadline, exclusive).
CREATE TABLE reporting_periods (
    id               BIGSERIAL PRIMARY KEY,
    code             VARCHAR(10) NOT NULL UNIQUE,
    name             VARCHAR(60) NOT NULL,
    work_start       TIME        NOT NULL,
    work_end         TIME        NOT NULL,
    submission_time  TIME        NOT NULL,
    sort_order       INT         NOT NULL UNIQUE,
    CHECK (work_end > work_start),
    CHECK (submission_time >= work_end)
);
INSERT INTO reporting_periods (code, name, work_start, work_end, submission_time, sort_order) VALUES
    ('R1', 'Report 1', '09:30', '11:30', '11:45', 1),
    ('R2', 'Report 2', '11:30', '13:00', '13:30', 2),
    ('R3', 'Report 3', '14:00', '16:00', '16:15', 3),
    ('R4', 'Report 4', '16:00', '18:00', '18:10', 4);

CREATE TABLE employee_reports (
    id                BIGSERIAL PRIMARY KEY,
    employee_id       BIGINT      NOT NULL REFERENCES employees (id),
    period_id         BIGINT      NOT NULL REFERENCES reporting_periods (id),
    report_date       DATE        NOT NULL,
    work_description  TEXT,
    status            VARCHAR(12) NOT NULL CHECK (status IN ('SUBMITTED', 'MISSED')),
    submitted_at      TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_report_employee_period_date UNIQUE (employee_id, period_id, report_date),
    CONSTRAINT ck_report_content CHECK (
        (status = 'SUBMITTED' AND work_description IS NOT NULL AND length(btrim(work_description)) > 0 AND submitted_at IS NOT NULL)
        OR (status = 'MISSED' AND work_description IS NULL)
    )
);
CREATE INDEX ix_reports_date_period ON employee_reports (report_date, period_id);
CREATE INDEX ix_reports_employee_date ON employee_reports (employee_id, report_date DESC);

-- Reports are permanent history: no deletes, and a MISSED report can never be changed.
CREATE FUNCTION fn_reports_immutable() RETURNS trigger AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'employee_reports rows are permanent and cannot be deleted';
    END IF;
    IF OLD.status = 'MISSED' THEN
        RAISE EXCEPTION 'MISSED reports are locked and cannot be modified';
    END IF;
    IF NEW.employee_id <> OLD.employee_id OR NEW.period_id <> OLD.period_id OR NEW.report_date <> OLD.report_date THEN
        RAISE EXCEPTION 'report ownership, period and date cannot be changed';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_reports_no_delete BEFORE DELETE ON employee_reports
    FOR EACH ROW EXECUTE FUNCTION fn_reports_immutable();
CREATE TRIGGER trg_reports_locked_update BEFORE UPDATE ON employee_reports
    FOR EACH ROW EXECUTE FUNCTION fn_reports_immutable();

CREATE TABLE whatsapp_submission_logs (
    id                    BIGSERIAL PRIMARY KEY,
    period_id             BIGINT      NOT NULL REFERENCES reporting_periods (id),
    report_date           DATE        NOT NULL,
    status                VARCHAR(16) NOT NULL CHECK (status IN ('PENDING','IN_PROGRESS','SENT','FAILED','EXHAUSTED','DRY_RUN')),
    attempts              INT         NOT NULL DEFAULT 0,
    total_chunks          INT         NOT NULL DEFAULT 1,
    sent_chunks           INT         NOT NULL DEFAULT 0,
    submitted_count       INT         NOT NULL DEFAULT 0,
    missed_count          INT         NOT NULL DEFAULT 0,
    message_body          TEXT        NOT NULL,
    whatsapp_message_ids  TEXT,
    last_error            TEXT,
    next_attempt_at       TIMESTAMPTZ,
    locked_until          TIMESTAMPTZ,
    workspace_cleared     BOOLEAN     NOT NULL DEFAULT FALSE,
    sent_at               TIMESTAMPTZ,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_wa_log_period_date UNIQUE (period_id, report_date)
);
CREATE INDEX ix_wa_log_status ON whatsapp_submission_logs (status);
CREATE INDEX ix_wa_log_date ON whatsapp_submission_logs (report_date DESC);

CREATE TABLE whatsapp_delivery_attempts (
    id                   BIGSERIAL PRIMARY KEY,
    submission_log_id    BIGINT      NOT NULL REFERENCES whatsapp_submission_logs (id),
    attempt_no           INT         NOT NULL,
    chunk_index          INT         NOT NULL,
    success              BOOLEAN     NOT NULL,
    http_status          INT,
    whatsapp_message_id  VARCHAR(200),
    error_message        TEXT,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_wa_attempt_log ON whatsapp_delivery_attempts (submission_log_id, created_at);
