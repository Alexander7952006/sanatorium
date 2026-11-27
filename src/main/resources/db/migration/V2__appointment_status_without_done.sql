-- V2. Статус записи «Проведена» (DONE) больше не хранится: не отменённая запись, время которой наступило,
-- считается проведённой. В базах, созданных до миграций, ещё могут быть записи DONE и старое ограничение
-- статусов, где DONE разрешён. Переводим такие записи в SCHEDULED и оставляем только два статуса.
-- В новой базе (созданной V1) записей DONE нет, и ограничение просто пересоздаётся таким же.

UPDATE appointments SET status = 'SCHEDULED' WHERE status = 'DONE';

ALTER TABLE appointments DROP CONSTRAINT IF EXISTS appointments_status_check;
ALTER TABLE appointments
    ADD CONSTRAINT appointments_status_check CHECK (status IN ('SCHEDULED', 'CANCELLED'));
