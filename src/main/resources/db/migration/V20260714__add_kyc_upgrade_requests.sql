create table if not exists kyc_upgrade_requests (
    id bigserial primary key,
    user_id bigint not null references users(id),
    requested_tier varchar(20) not null,
    requested_wallet_balance_limit numeric(19, 2),
    status varchar(20) not null default 'PENDING',
    id_document_url varchar(255),
    proof_of_address_url varchar(255),
    request_note varchar(1000),
    admin_note varchar(1000),
    reviewed_by varchar(255),
    reviewed_at timestamp,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp
);

create index if not exists idx_kyc_upgrade_requests_user_status
    on kyc_upgrade_requests(user_id, status);

create index if not exists idx_kyc_upgrade_requests_status_created
    on kyc_upgrade_requests(status, created_at desc);
