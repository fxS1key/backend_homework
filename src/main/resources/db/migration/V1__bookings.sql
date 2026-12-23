CREATE TABLE slots (
    id bigint PRIMARY KEY,
    starts_at timestamptz NOT NULL UNIQUE
);

INSERT INTO slots (id, starts_at) VALUES
    (1, '2030-01-15 10:00:00+03'),
    (2, '2030-01-15 11:00:00+03'),
    (3, '2030-01-15 12:00:00+03');

CREATE TABLE bookings (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    slot_id bigint NOT NULL CONSTRAINT fk_booking_slot REFERENCES slots(id),
    name varchar(80) NOT NULL,
    status text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'CANCELLED'))
);

-- Отменённые брони не мешают занять слот снова.
CREATE UNIQUE INDEX one_active_booking ON bookings(slot_id) WHERE status = 'ACTIVE';
