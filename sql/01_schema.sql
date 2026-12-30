SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS college (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(80) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_college_code (code),
    UNIQUE KEY uk_college_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS major (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_id BIGINT NOT NULL,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(80) NOT NULL,
    duration TINYINT UNSIGNED NOT NULL DEFAULT 4,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_major_code (code),
    UNIQUE KEY uk_major_college_name (college_id, name),
    KEY idx_major_college (college_id),
    CONSTRAINT fk_major_college FOREIGN KEY (college_id) REFERENCES college (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_major_duration CHECK (duration BETWEEN 2 AND 8)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS class_group (
    id BIGINT NOT NULL AUTO_INCREMENT,
    major_id BIGINT NOT NULL,
    grade_year SMALLINT NOT NULL,
    name VARCHAR(60) NOT NULL,
    counselor VARCHAR(40) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_class_name (name),
    KEY idx_class_major (major_id),
    CONSTRAINT fk_class_major FOREIGN KEY (major_id) REFERENCES major (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_class_grade_year CHECK (grade_year BETWEEN 2000 AND 2100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS student (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_no VARCHAR(20) NOT NULL,
    name VARCHAR(40) NOT NULL,
    gender VARCHAR(4) NOT NULL,
    class_id BIGINT NOT NULL,
    enrollment_year SMALLINT NOT NULL,
    phone VARCHAR(20) NULL,
    email VARCHAR(80) NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_no (student_no),
    KEY idx_student_class (class_id),
    KEY idx_student_status (status),
    CONSTRAINT fk_student_class FOREIGN KEY (class_id) REFERENCES class_group (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_student_gender CHECK (gender IN ('男', '女')),
    CONSTRAINT chk_student_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'GRADUATED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS teacher (
    id BIGINT NOT NULL AUTO_INCREMENT,
    teacher_no VARCHAR(20) NOT NULL,
    name VARCHAR(40) NOT NULL,
    gender VARCHAR(4) NOT NULL,
    title VARCHAR(30) NOT NULL DEFAULT '讲师',
    college_id BIGINT NOT NULL,
    phone VARCHAR(20) NULL,
    email VARCHAR(80) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_teacher_no (teacher_no),
    KEY idx_teacher_college (college_id),
    CONSTRAINT fk_teacher_college FOREIGN KEY (college_id) REFERENCES college (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS course (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(80) NOT NULL,
    college_id BIGINT NOT NULL,
    category VARCHAR(24) NOT NULL,
    credits DECIMAL(3,1) NOT NULL,
    total_hours SMALLINT UNSIGNED NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_course_code (code),
    KEY idx_course_college (college_id),
    CONSTRAINT fk_course_college FOREIGN KEY (college_id) REFERENCES college (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_course_category CHECK (category IN
        ('GENERAL_REQUIRED', 'MAJOR_REQUIRED', 'MAJOR_ELECTIVE', 'GENERAL_ELECTIVE')),
    CONSTRAINT chk_course_credits CHECK (credits > 0 AND credits <= 10),
    CONSTRAINT chk_course_hours CHECK (total_hours >= 8 AND total_hours <= 256)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS academic_term (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(40) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    is_current TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_term_name (name),
    CONSTRAINT chk_term_dates CHECK (end_date > start_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS course_offering (
    id BIGINT NOT NULL AUTO_INCREMENT,
    term_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    class_group_id BIGINT NOT NULL,
    classroom VARCHAR(60) NOT NULL,
    schedule_info VARCHAR(100) NOT NULL,
    usual_weight TINYINT UNSIGNED NOT NULL,
    midterm_weight TINYINT UNSIGNED NOT NULL,
    final_weight TINYINT UNSIGNED NOT NULL,
    review_remark VARCHAR(255) NULL,
    reviewed_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_offering_term_course_class (term_id, course_id, class_group_id),
    KEY idx_offering_teacher (teacher_id),
    KEY idx_offering_term (term_id),
    KEY idx_offering_class (class_group_id),
    CONSTRAINT fk_offering_term FOREIGN KEY (term_id) REFERENCES academic_term (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_offering_course FOREIGN KEY (course_id) REFERENCES course (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_offering_teacher FOREIGN KEY (teacher_id) REFERENCES teacher (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_offering_class FOREIGN KEY (class_group_id) REFERENCES class_group (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_offering_weights CHECK (
        usual_weight <= 100 AND midterm_weight <= 100 AND final_weight <= 100
        AND usual_weight + midterm_weight + final_weight = 100
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS grade_record (
    id BIGINT NOT NULL AUTO_INCREMENT,
    offering_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    usual_score DECIMAL(4,1) NULL,
    midterm_score DECIMAL(4,1) NULL,
    final_score DECIMAL(4,1) NULL,
    total_score DECIMAL(4,1) NULL,
    grade_point DECIMAL(2,1) NULL,
    letter_grade VARCHAR(2) NULL,
    exam_status VARCHAR(16) NOT NULL DEFAULT 'NORMAL',
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    submitted_at DATETIME NULL,
    published_at DATETIME NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_grade_offering_student (offering_id, student_id),
    KEY idx_grade_offering_status (offering_id, status),
    KEY idx_grade_student_status (student_id, status),
    CONSTRAINT fk_grade_offering FOREIGN KEY (offering_id) REFERENCES course_offering (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_grade_student FOREIGN KEY (student_id) REFERENCES student (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_grade_scores CHECK (
        (usual_score IS NULL OR usual_score BETWEEN 0 AND 100)
        AND (midterm_score IS NULL OR midterm_score BETWEEN 0 AND 100)
        AND (final_score IS NULL OR final_score BETWEEN 0 AND 100)
        AND (total_score IS NULL OR total_score BETWEEN 0 AND 100)
    ),
    CONSTRAINT chk_grade_exam_status CHECK (exam_status IN ('NORMAL', 'ABSENT', 'DEFERRED', 'CHEAT')),
    CONSTRAINT chk_grade_status CHECK (status IN ('DRAFT', 'SUBMITTED', 'PUBLISHED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(30) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(40) NOT NULL,
    role VARCHAR(16) NOT NULL,
    ref_id BIGINT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    UNIQUE KEY uk_user_role_ref (role, ref_id),
    KEY idx_user_role (role),
    CONSTRAINT chk_user_role CHECK (role IN ('ADMIN', 'TEACHER', 'STUDENT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS grade_appeal (
    id BIGINT NOT NULL AUTO_INCREMENT,
    grade_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    reply VARCHAR(500) NULL,
    handled_by BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    handled_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_appeal_grade (grade_id),
    KEY idx_appeal_student (student_id),
    KEY idx_appeal_status (status),
    CONSTRAINT fk_appeal_grade FOREIGN KEY (grade_id) REFERENCES grade_record (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_appeal_student FOREIGN KEY (student_id) REFERENCES student (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_appeal_handler FOREIGN KEY (handled_by) REFERENCES sys_user (id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT chk_appeal_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS grade_audit_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    offering_id BIGINT NOT NULL,
    operator_id BIGINT NULL,
    action VARCHAR(32) NOT NULL,
    detail VARCHAR(500) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_log_offering_time (offering_id, created_at),
    CONSTRAINT fk_log_offering FOREIGN KEY (offering_id) REFERENCES course_offering (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_log_operator FOREIGN KEY (operator_id) REFERENCES sys_user (id)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
