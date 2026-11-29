-- Demo data. Run once, directly after schema.sql: the ids below assume empty tables
-- with fresh SERIAL sequences.
--
-- Logins (passwords are stored as BCrypt hashes):
--   admin / admin123   (ADMIN)
--   alice / pass123    (CUSTOMER)
--   bob   / pass123    (CUSTOMER)

begin;

-- user ids: 1 admin, 2 alice, 3 bob
insert into users (username, pass, first_name, last_name, email, role) values
    ('admin', '$2a$10$KlnqqnIaBXEW.NuV/ND3ROhJzT5YLDv9kHdDzc127T7SbNhirnIfe',
        'Ada', 'Admin', 'admin@example.com', 'ADMIN'),
    ('alice', '$2a$10$PO/U/g9mP6ueSt0Fmi/eVeXGFChJHvw49818s/1dC1PD3MUrEnrmu',
        'Alice', 'Anderson', 'alice@example.com', 'CUSTOMER'),
    ('bob', '$2a$10$aeiM14JXPDpPpsOueFz2H.su.BDSC0gg/m7Hdpri/n6/bhCE/b04a',
        'Bob', 'Brown', 'bob@example.com', 'CUSTOMER');

-- application ids 1-3 are approved; id 4 is waiting for an admin
insert into account_applications (applicant_id, approver_id, account_type, status) values
    (2, 1, 'CHECKING', 'APPROVED'),
    (3, 1, 'SAVINGS',  'APPROVED'),
    (2, 1, 'SAVINGS',  'APPROVED'),
    (3, null, 'CHECKING', 'PENDING');

-- account ids: 1 alice only, 2 bob only, 3 joint (alice and bob)
insert into accounts (application_id, account_number, account_type, balance, status) values
    (1, '1000000001', 'CHECKING',  500.00, 'OPEN'),
    (2, '1000000002', 'SAVINGS',   750.00, 'OPEN'),
    (3, '1000000003', 'SAVINGS',  2000.00, 'OPEN');

insert into account_owners (account_id, user_id) values
    (1, 2),
    (2, 3),
    (3, 2),
    (3, 3);

-- Each account's history adds up to its balance.
insert into transactions (account_id, transaction_type, amount, created_at) values
    (1, 'DEPOSIT',      1000.00, current_timestamp - interval '10 days'),
    (2, 'DEPOSIT',       750.00, current_timestamp - interval '9 days'),
    (3, 'DEPOSIT',      1700.00, current_timestamp - interval '8 days'),
    (1, 'WITHDRAWAL',    200.00, current_timestamp - interval '5 days'),
    (1, 'TRANSFER_OUT',  300.00, current_timestamp - interval '2 days'),
    (3, 'TRANSFER_IN',   300.00, current_timestamp - interval '2 days');

commit;
