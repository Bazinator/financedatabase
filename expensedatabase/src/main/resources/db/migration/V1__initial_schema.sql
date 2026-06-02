create table expenses (
    expense_id uuid primary key,
    source_row integer not null,
    expense_date date not null,
    category varchar(40),
    merchant varchar(255) not null,
    amount numeric(14, 2) not null,
    payment_method varchar(20) not null,
    description text,
    source_hash varchar(64) not null,
    active boolean not null default true,
    first_synced_at timestamptz not null default now(),
    last_synced_at timestamptz not null default now()
);

create table sync_runs (
    id bigserial primary key,
    started_at timestamptz not null default now(),
    finished_at timestamptz,
    status varchar(20) not null,
    inserted_count integer not null default 0,
    updated_count integer not null default 0,
    deactivated_count integer not null default 0,
    rejected_count integer not null default 0,
    error_message text
);

create table sync_issues (
    id bigserial primary key,
    sync_run_id bigint not null references sync_runs(id) on delete cascade,
    source_row integer not null,
    expense_id uuid,
    reason text not null
);

create table budget_goals (
    id bigserial primary key,
    override_month date,
    goal_key varchar(40) not null,
    amount numeric(14, 2) not null check (amount >= 0),
    updated_at timestamptz not null default now()
);

create unique index budget_goals_default_key_idx
    on budget_goals(goal_key) where override_month is null;
create unique index budget_goals_override_key_idx
    on budget_goals(override_month, goal_key) where override_month is not null;

create table report_deliveries (
    id bigserial primary key,
    period_start date not null,
    recipient varchar(320) not null,
    sync_run_id bigint references sync_runs(id),
    status varchar(20) not null,
    attempted_at timestamptz not null default now(),
    sent_at timestamptz,
    failure_reason text,
    unique(period_start, recipient)
);
