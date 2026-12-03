CREATE TABLE course_chunks (
    id BINARY(16) NOT NULL,
    course_id BINARY(16) NOT NULL,
    sequence_number INT NOT NULL,
    title VARCHAR(255) NOT NULL,
    instructions_markdown LONGTEXT NOT NULL,
    estimated_minutes INT NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_course_chunks PRIMARY KEY (id),
    CONSTRAINT fk_course_chunks_course FOREIGN KEY (course_id) REFERENCES courses(id),
    CONSTRAINT uq_course_chunks_course_sequence UNIQUE (course_id, sequence_number),
    CONSTRAINT ck_course_chunks_sequence CHECK (sequence_number > 0),
    CONSTRAINT ck_course_chunks_estimated_minutes CHECK (estimated_minutes BETWEEN 1 AND 120),
    CONSTRAINT ck_course_chunks_status CHECK (BINARY status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
