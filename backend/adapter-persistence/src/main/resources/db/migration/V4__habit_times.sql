-- Horários de hábitos sem checklist e de cada etapa de checklist. Só acrescenta.
CREATE TABLE habit_times (
    habit_id         uuid NOT NULL REFERENCES habits (id) ON DELETE CASCADE,
    position         int  NOT NULL,
    start_time       time NOT NULL,
    duration_minutes int,
    PRIMARY KEY (habit_id, position)
);
ALTER TABLE habit_substeps ADD COLUMN start_time time;
ALTER TABLE habit_substeps ADD COLUMN duration_minutes int;
