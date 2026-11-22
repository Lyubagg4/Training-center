-- Начальная схема информационной системы «Учебный центр».
--
-- Схема полностью создаётся миграциями Flyway; Hibernate работает
-- в режиме ddl-auto: validate и схему не изменяет.

CREATE TABLE app_user (
                          id UUID PRIMARY KEY,
                          email VARCHAR(254) NOT NULL UNIQUE,
                          display_name VARCHAR(160) NOT NULL,
                          password_hash VARCHAR(100) NOT NULL,
                          enabled BOOLEAN NOT NULL DEFAULT TRUE,
                          password_change_required BOOLEAN NOT NULL DEFAULT TRUE,
                          failed_login_attempts INTEGER NOT NULL DEFAULT 0,
                          locked_until TIMESTAMPTZ,
                          created_at TIMESTAMPTZ NOT NULL,
                          updated_at TIMESTAMPTZ NOT NULL,
                          version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE app_user_role (
                               user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
                               role VARCHAR(32) NOT NULL,
                               PRIMARY KEY (user_id, role)
);

CREATE TABLE refresh_session (
                                 id UUID PRIMARY KEY,
                                 user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
                                 token_hash VARCHAR(64) NOT NULL UNIQUE,
                                 expires_at TIMESTAMPTZ NOT NULL,
                                 revoked_at TIMESTAMPTZ,
                                 replaced_by UUID,
                                 user_agent VARCHAR(500),
                                 ip_address VARCHAR(64),
                                 created_at TIMESTAMPTZ NOT NULL,
                                 last_used_at TIMESTAMPTZ
);

CREATE INDEX idx_refresh_user
    ON refresh_session(user_id);

CREATE INDEX idx_refresh_expires
    ON refresh_session(expires_at);


-- Справочная сущность: учебная программа.
CREATE TABLE course (
                        id UUID PRIMARY KEY,
                        code VARCHAR(50) NOT NULL UNIQUE,
                        name VARCHAR(200),
                        education_type VARCHAR(32),
                        duration_hours INTEGER,
                        active BOOLEAN NOT NULL DEFAULT TRUE,
                        created_at TIMESTAMPTZ NOT NULL,
                        updated_at TIMESTAMPTZ NOT NULL,
                        version BIGINT NOT NULL DEFAULT 0,

                        CONSTRAINT chk_course_education_type
                            CHECK (education_type IN ('FULL_TIME', 'PART_TIME', 'ONLINE')),

                        CONSTRAINT chk_course_duration
                            CHECK (duration_hours IS NULL OR (duration_hours >= 1 AND duration_hours <= 2000))
);

COMMENT ON COLUMN course.education_type
    IS 'Форма обучения: FULL_TIME, PART_TIME, ONLINE (справочник из КР1)';

COMMENT ON COLUMN course.duration_hours
    IS 'Стандартный объём программы в академических часах';

CREATE INDEX idx_course_code
    ON course(code);


-- Основная сущность: заявка на обучение.
CREATE TABLE training_application (
                                      id UUID PRIMARY KEY,
                                      application_number VARCHAR(100) UNIQUE,
                                      participant_name VARCHAR(200) NOT NULL,
                                      email VARCHAR(254),
                                      phone VARCHAR(32),
                                      desired_start_date DATE,
                                      course_id UUID REFERENCES course(id),
                                      status VARCHAR(32) NOT NULL,

    -- Запрашиваемый объём обучения в академических часах (1..999).
                                      requested_hours NUMERIC(6,1),

                                      paid BOOLEAN NOT NULL DEFAULT FALSE,
                                      priority_level VARCHAR(32) NOT NULL,
                                      archived BOOLEAN NOT NULL DEFAULT FALSE,
                                      archived_at TIMESTAMPTZ,
                                      archived_by UUID REFERENCES app_user(id),
                                      created_by UUID REFERENCES app_user(id),
                                      updated_by UUID REFERENCES app_user(id),
                                      created_at TIMESTAMPTZ NOT NULL,
                                      updated_at TIMESTAMPTZ NOT NULL,
                                      version BIGINT NOT NULL DEFAULT 0,

                                      CONSTRAINT chk_application_status
                                          CHECK (status IN ('NEW', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'CANCELLED')),

                                      CONSTRAINT chk_application_hours
                                          CHECK (
                                              requested_hours IS NULL
                                                  OR (requested_hours >= 1.0 AND requested_hours <= 999.0)
                                              )
);

COMMENT ON COLUMN training_application.application_number
    IS 'Отдельный номер заявки — внешний идентификатор для импорта и интеграций';

COMMENT ON COLUMN training_application.requested_hours
    IS 'Запрашиваемый объём обучения в академических часах (1..999)';

CREATE INDEX idx_application_name
    ON training_application(participant_name);

CREATE INDEX idx_application_course
    ON training_application(course_id);

CREATE INDEX idx_application_status
    ON training_application(status);

CREATE INDEX idx_application_archived
    ON training_application(archived);

CREATE INDEX idx_application_priority
    ON training_application(priority_level);

CREATE INDEX idx_application_number
    ON training_application(application_number);


CREATE TABLE application_tag (
                                 application_id UUID NOT NULL REFERENCES training_application(id) ON DELETE CASCADE,
                                 tag VARCHAR(50) NOT NULL,
                                 PRIMARY KEY (application_id, tag)
);

CREATE INDEX idx_application_tag_value
    ON application_tag(tag);


CREATE TABLE application_note (
                                  id UUID PRIMARY KEY,
                                  application_id UUID NOT NULL REFERENCES training_application(id) ON DELETE CASCADE,
                                  author_id UUID NOT NULL REFERENCES app_user(id),
                                  body VARCHAR(4000) NOT NULL,
                                  pinned BOOLEAN NOT NULL DEFAULT FALSE,
                                  created_at TIMESTAMPTZ NOT NULL,
                                  updated_at TIMESTAMPTZ NOT NULL,
                                  version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_note_application
    ON application_note(application_id, pinned DESC, created_at DESC);


CREATE TABLE audit_event (
                             id UUID PRIMARY KEY,
                             actor_id UUID,
                             actor_email VARCHAR(254),
                             event_type VARCHAR(80) NOT NULL,
                             entity_type VARCHAR(80),
                             entity_id UUID,
                             summary VARCHAR(1000) NOT NULL,
                             correlation_id VARCHAR(100),
                             ip_address VARCHAR(64),
                             user_agent VARCHAR(500),
                             occurred_at TIMESTAMPTZ NOT NULL,
                             details_json TEXT
);

CREATE INDEX idx_audit_occurred
    ON audit_event(occurred_at DESC);

CREATE INDEX idx_audit_actor
    ON audit_event(actor_email);

CREATE INDEX idx_audit_entity
    ON audit_event(entity_type, entity_id);
