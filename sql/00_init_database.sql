-- 本地手动初始化：创建数据库与最小权限应用账号（Docker Compose 会自动完成同等配置）
CREATE DATABASE IF NOT EXISTS grade_management
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'grade_app'@'%' IDENTIFIED BY 'grade_app_pwd';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
    ON grade_management.* TO 'grade_app'@'%';
FLUSH PRIVILEGES;
