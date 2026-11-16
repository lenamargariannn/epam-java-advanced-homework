-- Demo accounts for the local, dev and test profiles only (stg and prod do not load db/seed).
--   user  / user-password   -> USER
--   admin / admin-password  -> USER, ADMIN
-- Repeatable migration: Flyway reruns it when this file changes, so every statement is idempotent.

INSERT INTO app_user (username, password, enabled)
SELECT 'user', '{bcrypt}$2y$10$yWdzOHYT3eQVRe036eXR/.ejwe0csWsbf9xiH/Kx7E8rQ0pH/7x0S', TRUE
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'user');

INSERT INTO app_user (username, password, enabled)
SELECT 'admin', '{bcrypt}$2y$10$b54j4etP0dUciXuSvN4mZOO4GQGRuIeG8cBQtw3R8eG9fY.8VeDNi', TRUE
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'admin');

INSERT INTO app_user_role (user_id, role)
SELECT u.id, r.role
FROM app_user u
         JOIN (SELECT 'user' AS username, 'USER' AS role
               UNION ALL SELECT 'admin', 'USER'
               UNION ALL SELECT 'admin', 'ADMIN') r ON r.username = u.username
WHERE NOT EXISTS (SELECT 1 FROM app_user_role ur WHERE ur.user_id = u.id AND ur.role = r.role);
