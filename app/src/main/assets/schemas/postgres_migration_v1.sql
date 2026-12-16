-- ============================================================================
-- LINAJE GENEALOGY PLATFORM - POSTGRESQL MIGRATION v1.0
-- Estándar: GEDCOM 5.5.1 / 7.0 + Privacidad GDPR / Ley 172-13 (Rep. Dominicana)
-- Motor objetivo: PostgreSQL 16+ con extensiones uuid-ossp, fuzzystrmatch, pg_trgm
-- ============================================================================

BEGIN;

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "fuzzystrmatch";
CREATE EXTENSION IF NOT EXISTS "pg_trgm";
CREATE EXTENSION IF NOT EXISTS "unaccent";

-- ----------------------------------------------------------------------------
-- 1. USUARIOS Y ÁRBOLES GENEALÓGICOS
-- ----------------------------------------------------------------------------
CREATE TABLE trees (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    owner_user_id   UUID NOT NULL,
    title           VARCHAR(160) NOT NULL,
    description     TEXT,
    source_system   VARCHAR(60) NOT NULL DEFAULT 'NATIVE', -- MYHERITAGE_GED, FAMILYSEARCH, NATIVE
    default_privacy VARCHAR(24) NOT NULL DEFAULT 'HIDE_LIVING',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ----------------------------------------------------------------------------
-- 2. INDIVIDUOS (GEDCOM INDI)
-- ----------------------------------------------------------------------------
CREATE TYPE sex_enum AS ENUM ('M', 'F', 'X', 'U');
CREATE TYPE privacy_enum AS ENUM ('PUBLIC', 'FAMILY_ONLY', 'PRIVATE_LIVING');

CREATE TABLE persons (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tree_id         UUID NOT NULL REFERENCES trees(id) ON DELETE CASCADE,
    gedcom_xref     VARCHAR(32),                           -- ej. @I12@
    given_names     VARCHAR(160) NOT NULL,
    surnames        VARCHAR(160) NOT NULL,
    maiden_name     VARCHAR(120),
    sex             sex_enum NOT NULL DEFAULT 'U',
    is_living       BOOLEAN NOT NULL DEFAULT FALSE,
    privacy_level   privacy_enum NOT NULL DEFAULT 'PRIVATE_LIVING',
    soundex_surname    VARCHAR(16) GENERATED ALWAYS AS (soundex(surnames)) STORED,
    metaphone_name     VARCHAR(32) GENERATED ALWAYS AS (metaphone(given_names || ' ' || surnames, 12)) STORED,
    nationality        VARCHAR(120),
    current_address    TEXT,
    residence_location VARCHAR(180),
    social_links       TEXT,
    biography_notes    TEXT,
    portrait_url       TEXT,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_persons_tree ON persons(tree_id);
CREATE INDEX idx_persons_soundex ON persons(soundex_surname);
CREATE INDEX idx_persons_metaphone ON persons(metaphone_name);
CREATE INDEX idx_persons_trgm_name ON persons USING GIN ((given_names || ' ' || surnames) gin_trgm_ops);

-- ----------------------------------------------------------------------------
-- 3. FAMILIAS Y VÍNCULOS (GEDCOM FAM, HUSB, WIFE, CHIL)
-- ----------------------------------------------------------------------------
CREATE TYPE union_type_enum AS ENUM ('MARRIAGE', 'CIVIL_UNION', 'COMMON_LAW', 'DIVORCED', 'UNKNOWN');
CREATE TYPE child_rel_enum AS ENUM ('BIOLOGICAL', 'ADOPTED', 'FOSTER', 'STEP');

CREATE TABLE families (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tree_id         UUID NOT NULL REFERENCES trees(id) ON DELETE CASCADE,
    gedcom_xref     VARCHAR(32),                           -- ej. @F4@
    partner1_id     UUID REFERENCES persons(id) ON DELETE SET NULL,
    partner2_id     UUID REFERENCES persons(id) ON DELETE SET NULL,
    union_type      union_type_enum NOT NULL DEFAULT 'MARRIAGE',
    marriage_date   VARCHAR(48),
    marriage_place  VARCHAR(240),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_distinct_partners CHECK (partner1_id IS DISTINCT FROM partner2_id)
);

CREATE TABLE family_children (
    family_id         UUID NOT NULL REFERENCES families(id) ON DELETE CASCADE,
    child_id          UUID NOT NULL REFERENCES persons(id) ON DELETE CASCADE,
    relationship_type child_rel_enum NOT NULL DEFAULT 'BIOLOGICAL',
    birth_order       SMALLINT,
    PRIMARY KEY (family_id, child_id)
);

CREATE INDEX idx_family_children_child ON family_children(child_id);

-- ----------------------------------------------------------------------------
-- 4. EVENTOS HISTÓRICOS NORMALIZADOS (BIRT, BAPM, MARR, RESI, MIGR, DEAT)
-- ----------------------------------------------------------------------------
CREATE TYPE event_type_enum AS ENUM ('BIRTH', 'BAPTISM', 'MARRIAGE', 'MIGRATION', 'CENSUS', 'RESIDENCE', 'DEATH', 'BURIAL', 'OTHER');

CREATE TABLE events (
    id               UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tree_id          UUID NOT NULL REFERENCES trees(id) ON DELETE CASCADE,
    person_id        UUID REFERENCES persons(id) ON DELETE CASCADE,
    family_id        UUID REFERENCES families(id) ON DELETE CASCADE,
    event_type       event_type_enum NOT NULL,
    date_raw         VARCHAR(64),                          -- ej. ABT 1898, 14 MAR 1924
    date_exact       DATE,
    year_approx      INTEGER,
    is_approximate   BOOLEAN NOT NULL DEFAULT FALSE,
    place_raw        VARCHAR(255),
    place_normalized VARCHAR(255),
    latitude         DOUBLE PRECISION,
    longitude        DOUBLE PRECISION,
    description      TEXT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_events_person ON events(person_id);
CREATE INDEX idx_events_year ON events(year_approx);

-- ----------------------------------------------------------------------------
-- 5. FUENTES, MULTIMEDIA, ETIQUETADO DE ROSTROS Y OCR
-- ----------------------------------------------------------------------------
CREATE TABLE sources (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tree_id         UUID NOT NULL REFERENCES trees(id) ON DELETE CASCADE,
    gedcom_xref     VARCHAR(32),
    title           VARCHAR(240) NOT NULL,
    repository_name VARCHAR(180),
    citation_text   TEXT,
    document_type   VARCHAR(64),                           -- ACTA_NACIMIENTO, CENSO, BAUTISMO, FOTO, VIDEO
    media_kind      VARCHAR(24) NOT NULL DEFAULT 'DOCUMENT',
    storage_uri     TEXT,
    external_url    TEXT,
    story_text      TEXT,
    ocr_text        TEXT,
    ocr_confidence  REAL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE person_citations (
    person_id       UUID NOT NULL REFERENCES persons(id) ON DELETE CASCADE,
    source_id       UUID NOT NULL REFERENCES sources(id) ON DELETE CASCADE,
    event_id        UUID REFERENCES events(id) ON DELETE SET NULL,
    quality_score   SMALLINT DEFAULT 2 CHECK (quality_score BETWEEN 0 AND 3),
    PRIMARY KEY (person_id, source_id)
);

CREATE TABLE face_tags (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    source_id       UUID NOT NULL REFERENCES sources(id) ON DELETE CASCADE,
    person_id       UUID NOT NULL REFERENCES persons(id) ON DELETE CASCADE,
    bbox_x          REAL NOT NULL,
    bbox_y          REAL NOT NULL,
    bbox_w          REAL NOT NULL,
    bbox_h          REAL NOT NULL,
    verified        BOOLEAN NOT NULL DEFAULT FALSE
);

-- ----------------------------------------------------------------------------
-- 6. MÓDULO DE ADN (CENTIMORGANS cM Y SEGMENTOS)
-- ----------------------------------------------------------------------------
CREATE TABLE dna_kits (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    person_id       UUID NOT NULL REFERENCES persons(id) ON DELETE CASCADE,
    provider        VARCHAR(40) NOT NULL,                  -- MYHERITAGE, 23ANDME, ANCESTRY
    kit_code        VARCHAR(64) UNIQUE NOT NULL,
    snp_count       INTEGER,
    uploaded_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE dna_shared_segments (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    kit_a_id        UUID NOT NULL REFERENCES dna_kits(id) ON DELETE CASCADE,
    kit_b_id        UUID NOT NULL REFERENCES dna_kits(id) ON DELETE CASCADE,
    chromosome      SMALLINT NOT NULL CHECK (chromosome BETWEEN 1 AND 23),
    start_pos       BIGINT NOT NULL,
    end_pos         BIGINT NOT NULL,
    centimorgans    NUMERIC(7,2) NOT NULL,
    snps            INTEGER NOT NULL
);

-- ----------------------------------------------------------------------------
-- 7. TRAZABILIDAD / AUDITORÍA (ROLLBACK COLABORATIVO)
-- ----------------------------------------------------------------------------
CREATE TABLE audit_logs (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tree_id         UUID NOT NULL REFERENCES trees(id) ON DELETE CASCADE,
    actor_user_id   UUID NOT NULL,
    entity_type     VARCHAR(32) NOT NULL,                  -- PERSON, FAMILY, EVENT, SOURCE, GEDCOM_IMPORT
    entity_id       UUID NOT NULL,
    action          VARCHAR(24) NOT NULL,                  -- CREATE, UPDATE, DELETE, MERGE, REVERT
    previous_json   JSONB,
    new_json        JSONB,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_tree_time ON audit_logs(tree_id, created_at DESC);

-- ----------------------------------------------------------------------------
-- 8. VISTA PÚBLICA DE PRIVACIDAD (GDPR / LEY 172-13 REPÚBLICA DOMINICANA)
-- Oculta automáticamente datos sensibles de personas vivas a usuarios externos
-- ----------------------------------------------------------------------------
CREATE OR REPLACE VIEW v_public_persons AS
SELECT
    id,
    tree_id,
    CASE WHEN is_living OR privacy_level = 'PRIVATE_LIVING'
         THEN 'Persona Viva' ELSE given_names END AS given_names,
    CASE WHEN is_living OR privacy_level = 'PRIVATE_LIVING'
         THEN '(Privado)' ELSE surnames END AS surnames,
    sex,
    is_living,
    CASE WHEN is_living OR privacy_level = 'PRIVATE_LIVING'
         THEN NULL ELSE biography_notes END AS biography_notes
FROM persons;

COMMIT;
