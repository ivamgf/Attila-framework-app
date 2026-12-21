-- Attila Framework App: esquema inicial (versão 1)
CREATE TABLE virtual_worlds (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    uuid             TEXT    NOT NULL UNIQUE,
    name             TEXT    NOT NULL,
    platform         TEXT    NOT NULL,
    url              TEXT,
    learning_context TEXT,
    description      TEXT,
    created_at       TEXT    NOT NULL,
    updated_at       TEXT    NOT NULL
);
CREATE INDEX idx_virtual_worlds_name ON virtual_worlds (name COLLATE NOCASE);

CREATE TABLE assets (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    virtual_world_id INTEGER NOT NULL REFERENCES virtual_worlds (id) ON DELETE CASCADE,
    name             TEXT    NOT NULL,
    type             TEXT    NOT NULL,
    alt_text         TEXT,
    color            TEXT,
    level_of_detail  TEXT,
    dimensions       TEXT,
    scale            TEXT,
    description      TEXT
);
CREATE INDEX idx_assets_world ON assets (virtual_world_id);

CREATE TABLE assistive_approaches (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    uuid        TEXT    NOT NULL UNIQUE,
    name        TEXT    NOT NULL,
    vendor      TEXT,
    technology  TEXT,
    reference   TEXT,
    description TEXT,
    created_at  TEXT    NOT NULL,
    updated_at  TEXT    NOT NULL
);
CREATE INDEX idx_approaches_name ON assistive_approaches (name COLLATE NOCASE);

-- RN02: AUTOINCREMENT garante que um identificador nunca é reaproveitado
CREATE TABLE evaluations (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    uuid             TEXT    NOT NULL UNIQUE,
    title            TEXT    NOT NULL,
    virtual_world_id INTEGER NOT NULL REFERENCES virtual_worlds (id) ON DELETE RESTRICT,
    approach_id      INTEGER REFERENCES assistive_approaches (id) ON DELETE RESTRICT,
    evaluator        TEXT,
    status           TEXT    NOT NULL,
    notes            TEXT,
    recommendations  TEXT,
    created_at       TEXT    NOT NULL,
    updated_at       TEXT    NOT NULL
);
CREATE INDEX idx_evaluations_world ON evaluations (virtual_world_id);
CREATE INDEX idx_evaluations_approach ON evaluations (approach_id);
CREATE INDEX idx_evaluations_updated ON evaluations (updated_at);
CREATE INDEX idx_evaluations_title ON evaluations (title COLLATE NOCASE);

CREATE TABLE checklist_scores (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    evaluation_id  INTEGER NOT NULL REFERENCES evaluations (id) ON DELETE CASCADE,
    checklist_type TEXT    NOT NULL,
    criterion_code TEXT    NOT NULL,
    likert         INTEGER NOT NULL CHECK (likert BETWEEN 0 AND 5),
    note           TEXT,
    updated_at     TEXT    NOT NULL,
    UNIQUE (evaluation_id, checklist_type, criterion_code)
);

CREATE TABLE participants (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    evaluation_id    INTEGER NOT NULL REFERENCES evaluations (id) ON DELETE CASCADE,
    code             TEXT    NOT NULL,
    vision_condition TEXT    NOT NULL,
    notes            TEXT,
    UNIQUE (evaluation_id, code)
);

CREATE TABLE participant_scores (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    participant_id INTEGER NOT NULL REFERENCES participants (id) ON DELETE CASCADE,
    criterion_code TEXT    NOT NULL,
    likert         INTEGER NOT NULL CHECK (likert BETWEEN 0 AND 5),
    note           TEXT,
    updated_at     TEXT    NOT NULL,
    UNIQUE (participant_id, criterion_code)
);
