drop table if exists transactions, account_owners, accounts, account_applications, users cascade;

create table users (
    user_id SERIAL primary key,
    username VARCHAR(100) not null unique,
    pass VARCHAR(100) not null,
    first_name VARCHAR(20) not null,
    last_name VARCHAR(20) not null,
    email VARCHAR(50) not null,
    role VARCHAR(20) not null default 'CUSTOMER',

    constraint valid_user_type
        check (role in ('CUSTOMER', 'ADMIN'))
);

create table account_applications (
    application_id SERIAL primary key,
    applicant_id INT not null,
    approver_id INT,
    account_type VARCHAR(20) not null,
    status VARCHAR(20) not null default 'PENDING',

    foreign key (applicant_id)
        references users(user_id),

    foreign key (approver_id)
        references users(user_id),

    constraint valid_application_account_type
        check (account_type in ('CHECKING', 'SAVINGS')),

    constraint valid_application_status
        check (status in ('PENDING', 'APPROVED', 'DENIED'))
);

create table accounts (
    account_id SERIAL primary key,
    application_id INT not null unique,
    account_number VARCHAR(20) not null unique,
    account_type VARCHAR(20) not null,
    balance NUMERIC(15,2) not null default 0.00,
    status VARCHAR(20) not null default 'OPEN',

    foreign key (application_id)
        references account_applications(application_id),

    constraint valid_account_type
        check (account_type in ('CHECKING', 'SAVINGS')),

    constraint valid_account_status
        check (status in ('OPEN', 'CANCELLED')),

    constraint non_negative_balance
        check (balance >= 0)
);

create table account_owners (
    account_id INT not null,
    user_id INT not null,
    primary key (account_id, user_id),

    foreign key (account_id)
        references accounts(account_id)
        on delete cascade,

    foreign key (user_id)
        references users(user_id)
        on delete cascade
);

create table transactions (
    transaction_id SERIAL primary key,
    account_id INT not null,
    transaction_type VARCHAR(20) not null,
    amount NUMERIC(15,2) not null,
    created_at TIMESTAMP not null default CURRENT_TIMESTAMP,

    foreign key (account_id)
        references accounts(account_id),

    constraint positive_transaction_amount
        check (amount > 0),

    constraint valid_transaction_type
        check (
            transaction_type in (
                'DEPOSIT',
                'WITHDRAWAL',
                'TRANSFER_IN',
                'TRANSFER_OUT'
            )
        )
);
