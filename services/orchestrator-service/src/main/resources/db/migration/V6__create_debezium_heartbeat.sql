-- Debezium heartbeat (local-development.md §4.3). WAL bütün cluster için tek, slot ise DB başına: outbox'ı sessiz bir
-- servisin slot'u, başka DB'ler WAL ürettikçe geride kalır. Connector heartbeat.action.query ile bu satırı düzenli
-- günceller; değişiklik publication'dan gelir, slot ilerler. Tablo table.include.list'te değildir: Kafka'ya event gitmez.
CREATE TABLE debezium_heartbeat
(
    id      smallint    PRIMARY KEY,
    beat_at timestamptz NOT NULL
);

ALTER PUBLICATION orchestrator_outbox_pub ADD TABLE debezium_heartbeat;

-- INSERT ... ON CONFLICT DO UPDATE: çakışma kontrolü SELECT yetkisi de ister.
DO
$$
    BEGIN
        IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'debezium') THEN
            GRANT SELECT, INSERT, UPDATE ON debezium_heartbeat TO debezium;
        END IF;
    END
$$;
