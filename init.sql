-- ОЧИСТКА БАЗЫ ДАННЫХ 
DROP TABLE IF EXISTS bookings CASCADE;
DROP TABLE IF EXISTS group_sessions CASCADE;
DROP TABLE IF EXISTS memberships CASCADE;
DROP TABLE IF EXISTS users CASCADE;

-- ТАБЛИЦА ПОЛЬЗОВАТЕЛЕЙ (SINGLE_TABLE)
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    first_name VARCHAR(255) NOT NULL,
    last_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,          
    role VARCHAR(50) NOT NULL,               
    specialization VARCHAR(50),              
    birth_date DATE,                        
    phone VARCHAR(50),
    address VARCHAR(255)
);

-- ТАБЛИЦА АБОНЕМЕНТОВ
CREATE TABLE memberships (
    id BIGSERIAL PRIMARY KEY,
    client_id BIGINT NOT NULL,
    duration VARCHAR(50) NOT NULL,           
    access VARCHAR(50) NOT NULL,             
    visits_left INT NOT NULL,                
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    FOREIGN KEY (client_id) REFERENCES users(id) ON DELETE CASCADE
);

-- ТАБЛИЦА ГРУППОВЫХ ЗАНЯТИЙ 
CREATE TABLE group_sessions (
    id BIGSERIAL PRIMARY KEY,
    trainer_id BIGINT NOT NULL,
    session_type VARCHAR(50) NOT NULL,       
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP NOT NULL,
    max_participants INT NOT NULL,           
    current_participants INT DEFAULT 0,      
    status VARCHAR(50) NOT NULL DEFAULT 'SCHEDULED', 
    FOREIGN KEY (trainer_id) REFERENCES users(id) ON DELETE CASCADE
);

-- ТАБЛИЦА ЗАПИСЕЙ НА ЗАНЯТИЯ
CREATE TABLE bookings (
    id BIGSERIAL PRIMARY KEY,
    client_id BIGINT NOT NULL,
    session_id BIGINT NOT NULL,
    membership_id BIGINT,                    -- абонемент, с которого списано посещение
    status VARCHAR(50) NOT NULL DEFAULT 'BOOKED',
    booked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (client_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (session_id) REFERENCES group_sessions(id) ON DELETE CASCADE,
    FOREIGN KEY (membership_id) REFERENCES memberships(id) ON DELETE SET NULL
);

-- ТЕСТОВЫЕ ДАННЫЕ 
-- 1. Пользователи 
INSERT INTO users (first_name, last_name, email, password, role, specialization) VALUES
('Иван', 'Админов', 'admin@fitness.ru', '$2a$10$tW8GVNnA1w54oKbSYVvNmO0/d018b76bwMyMvK0/wMNPVQbjpiANG', 'ADMIN', NULL),
('Петр', 'Менеджеров', 'manager@fitness.ru', '$2a$10$JPvngCu85ngmtCtcTOWGZOPKxejEERMhLa3aeyphsMbRLsjguGo26', 'MANAGER', NULL),
('Анна', 'Клиентова', 'client@fitness.ru', '$2a$10$H5NKJnyFCkfI2hJiE3u2OOak6pmDv24HG4bEEDyOv494NufFX7Jne', 'CUSTOMER', NULL),
('Сергей', 'Тренеров', 'trainer@fitness.ru', '$2a$10$pD4fvqPMfWqkmWS2nhR6v.a75x5P.UECORuSuske25FL5ap4OP5Ma', 'TRAINER', 'CROSSFIT');

-- 2. Абонементы
INSERT INTO memberships (client_id, duration, access, visits_left, is_active, start_date, end_date) VALUES
(3, 'YEARLY', 'GYM_ONLY', -1, TRUE, CURRENT_DATE, CURRENT_DATE + INTERVAL '1 year');

INSERT INTO memberships (client_id, duration, access, visits_left, is_active, start_date, end_date) VALUES
(3, 'MONTHLY', 'GROUP_8', 8, TRUE, CURRENT_DATE, CURRENT_DATE + INTERVAL '1 month');

-- 3. Групповые занятия
INSERT INTO group_sessions (trainer_id, session_type, start_time, end_time, max_participants, current_participants, status) VALUES
(4, 'CROSSFIT', CURRENT_TIMESTAMP + INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '1 day' + INTERVAL '1 hour', 15, 0, 'SCHEDULED'),
(4, 'CROSSFIT', CURRENT_TIMESTAMP + INTERVAL '2 days', CURRENT_TIMESTAMP + INTERVAL '2 days' + INTERVAL '1 hour', 15, 0, 'SCHEDULED');