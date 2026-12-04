CREATE TABLE chunk_resources (
    id BINARY(16) NOT NULL,
    chunk_id BINARY(16) NOT NULL,
    resource_type VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    title VARCHAR(255) NOT NULL,
    url VARCHAR(2048) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    sequence_number INT NOT NULL,
    start_seconds INT NULL,
    end_seconds INT NULL,
    credit VARCHAR(255) NULL,
    license_text VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    -- Index absent bounds as -1 so MariaDB also detects duplicates with NULL bounds.
    start_seconds_key INT GENERATED ALWAYS AS (COALESCE(start_seconds, -1)) PERSISTENT,
    end_seconds_key INT GENERATED ALWAYS AS (COALESCE(end_seconds, -1)) PERSISTENT,
    CONSTRAINT pk_chunk_resources PRIMARY KEY (id),
    CONSTRAINT fk_chunk_resources_chunk FOREIGN KEY (chunk_id) REFERENCES course_chunks(id),
    CONSTRAINT uq_chunk_resources_chunk_sequence UNIQUE (chunk_id, sequence_number),
    CONSTRAINT uq_chunk_resources_chunk_link UNIQUE (chunk_id, url, start_seconds_key, end_seconds_key),
    CONSTRAINT ck_chunk_resources_type CHECK (BINARY resource_type IN ('VIDEO', 'ARTICLE', 'PRACTICE')),
    CONSTRAINT ck_chunk_resources_url CHECK (LEFT(url, 8) = 'https://' AND CHAR_LENGTH(url) > 8),
    CONSTRAINT ck_chunk_resources_sequence CHECK (sequence_number > 0),
    CONSTRAINT ck_chunk_resources_video_bounds CHECK (
        (start_seconds IS NULL AND end_seconds IS NULL)
        OR (
            resource_type = 'VIDEO'
            AND start_seconds IS NOT NULL
            AND start_seconds >= 0
            AND (end_seconds IS NULL OR end_seconds > start_seconds)
        )
    )
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
