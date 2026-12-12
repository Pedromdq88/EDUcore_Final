-- EduCore | 02. Cargar los datos de demostración en MySQL 8
-- Ejecutá 01_crear_tablas.sql primero y usá el esquema educore_sge con las tablas vacías.
-- Pegá y ejecutá este archivo completo una vez.
-- Todas las cuentas de este archivo pertenecen al entorno de ejemplos.
-- Dirección de Primario: direccionP@gmail.com / ObPncxf5kjwhZ0wHzD8q
-- Dirección de Secundario: direccionS@gmail.com / 2OhDQ5vLwP-xuB9Vr6vN
-- Las cuentas anteriores piden cambio de contraseña al entrar.
-- Dirección de Jardín: direccion.jardin@onceunidos.example / Demo-EduCore-2026!
-- Docente, Administración, Preceptoría y tutor: Demo-EduCore-2026!
-- Correos auxiliares: docente, administracion, preceptoria o tutor,
-- seguidos de .primaria@onceunidos.example o .secundaria@onceunidos.example.
-- Los alumnos ingresan con DNI 89000061 o 89000062 y la misma contraseña de ejemplo.
USE educore_sge;

START TRANSACTION;

INSERT INTO `tenants` (`id`, `name`, `cue_code`, `education_level`, `slug`, `status`, `direccion`, `phone`, `receipt_email`, `fee_query_email`) VALUES
    ('5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'Primario Once Unidos', NULL, 'PRIMARIA', 'primario-once-unidos', 'ACTIVE', NULL, NULL, NULL, NULL),
    ('5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'Secundario Once Unidos', NULL, 'SECUNDARIA', 'secundario-once-unidos', 'ACTIVE', NULL, NULL, NULL, NULL),
    ('88888888-4444-4444-4444-121212121212', 'Jardín Once Unidos', '0600123-4', 'JARDIN', 'jardin-once-unidos', 'ACTIVE', 'Ruperto Mazpero 2550, Mar del Plata', '+54 223 472-0000', 'administracion@onceunidos.com', 'tesoreria@onceunidos.com');

INSERT INTO `school_profiles` (`tenant_id`, `name`, `academic_year`, `cutoff_date`, `cue`, `sector`, `levels`, `legal_name`, `district`, `dipregep`, `shifts`, `address`, `city`, `phone`, `email`) VALUES
    ('5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'Primario Once Unidos', YEAR(CURRENT_DATE), STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-06-30'), '%Y-%m-%d'), NULL, NULL, 'Nivel Primario', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL),
    ('5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'Secundario Once Unidos', YEAR(CURRENT_DATE), STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-06-30'), '%Y-%m-%d'), NULL, NULL, 'Nivel Secundario', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL),
    ('88888888-4444-4444-4444-121212121212', 'Jardín Once Unidos', YEAR(CURRENT_DATE), STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-06-30'), '%Y-%m-%d'), '0600123-4', 'Privado', 'Nivel Inicial', 'Asociación Civil Once Unidos', 'General Pueyrredón', '1425', 'Mañana y Tarde', 'Ruperto Mazpero 2550', 'Mar del Plata', '+54 223 472-0000', 'contacto@onceunidos.edu.ar');

INSERT INTO `institution_classrooms_config` (`id`, `tenant_id`, `name`, `minimum_age`, `shift`) VALUES
    ('44444444-0000-0000-0000-000000000101', '88888888-4444-4444-4444-121212121212', 'Maternal (1-2 años) (Mañana)', 1, 'MANANA'),
    ('44444444-0000-0000-0000-000000000102', '88888888-4444-4444-4444-121212121212', 'Maternal (1-2 años) (Tarde)', 1, 'TARDE'),
    ('44444444-0000-0000-0000-000000000301', '88888888-4444-4444-4444-121212121212', 'Primera sección (3 años) (Mañana)', 3, 'MANANA'),
    ('44444444-0000-0000-0000-000000000302', '88888888-4444-4444-4444-121212121212', 'Primera sección (3 años) (Tarde)', 3, 'TARDE'),
    ('44444444-0000-0000-0000-000000000401', '88888888-4444-4444-4444-121212121212', 'Segunda sección (4 años) (Mañana)', 4, 'MANANA'),
    ('44444444-0000-0000-0000-000000000402', '88888888-4444-4444-4444-121212121212', 'Segunda sección (4 años) (Tarde)', 4, 'TARDE'),
    ('44444444-0000-0000-0000-000000000501', '88888888-4444-4444-4444-121212121212', 'Tercera sección (5 años) (Mañana)', 5, 'MANANA'),
    ('44444444-0000-0000-0000-000000000502', '88888888-4444-4444-4444-121212121212', 'Tercera sección (5 años) (Tarde)', 5, 'TARDE'),
    ('5db999a1-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '1° Grado (Mañana)', 6, 'MANANA'),
    ('5db99adf-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '1° Año (Mañana)', 12, 'MANANA');

INSERT INTO `academic_subjects` (`id`, `tenant_id`, `name`) VALUES
    ('5db999a6-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'Matemática'),
    ('5db99ae2-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'Lengua'),
    ('55555555-0000-0000-0000-000000000003', '88888888-4444-4444-4444-121212121212', 'Arte'),
    ('55555555-0000-0000-0000-000000000001', '88888888-4444-4444-4444-121212121212', 'Educación Física'),
    ('55555555-0000-0000-0000-000000000002', '88888888-4444-4444-4444-121212121212', 'Música');

INSERT INTO `institution_email_settings` (`tenant_id`, `receipt_email`, `fee_query_email`) VALUES
    ('5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'comprobantes.primaria@onceunidos.example', 'tesoreria.primaria@onceunidos.example'),
    ('5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'comprobantes.secundaria@onceunidos.example', 'tesoreria.secundaria@onceunidos.example'),
    ('88888888-4444-4444-4444-121212121212', 'administracion@onceunidos.com', 'tesoreria@onceunidos.com');

INSERT INTO `institution_staff` (`id`, `tenant_id`, `first_name`, `last_name`, `email`, `password`, `role`, `hire_date`, `status`, `document_number`) VALUES
    ('5db83712-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'Lucía', 'Ferreyra', 'direccionP@gmail.com', 'AUTH_USERS_MANAGED', 'DIRECTOR', CURRENT_DATE, 'ACTIVE', NULL),
    ('5db83e62-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'Martín', 'Quiroga', 'direccionS@gmail.com', 'AUTH_USERS_MANAGED', 'DIRECTOR', CURRENT_DATE, 'ACTIVE', NULL),
    ('5db95845-f3fb-11f1-bee5-d85ed3de6a1e', '88888888-4444-4444-4444-121212121212', 'Dirección', 'Jardín', 'direccion.jardin@onceunidos.example', 'AUTH_USERS_MANAGED', 'DIRECTOR', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-01-01'), '%Y-%m-%d'), 'ACTIVE', NULL),
    ('5db999a9-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'Sofía', 'Luna', 'docente.primaria@onceunidos.example', 'AUTH_USERS_MANAGED', 'TEACHER', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-01-01'), '%Y-%m-%d'), 'ACTIVE', '30100022'),
    ('5db999aa-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'Pablo', 'Díaz', 'administracion.primaria@onceunidos.example', 'AUTH_USERS_MANAGED', 'ADMINISTRATIVE', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-01-01'), '%Y-%m-%d'), 'ACTIVE', '30100023'),
    ('5db999ac-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'Julieta', 'Vega', 'preceptoria.primaria@onceunidos.example', 'AUTH_USERS_MANAGED', 'PRECEPTOR', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-01-01'), '%Y-%m-%d'), 'ACTIVE', '30100024'),
    ('5db99ae4-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'Sofía', 'Luna', 'docente.secundaria@onceunidos.example', 'AUTH_USERS_MANAGED', 'TEACHER', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-01-01'), '%Y-%m-%d'), 'ACTIVE', '30100022'),
    ('5db99ae6-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'Pablo', 'Díaz', 'administracion.secundaria@onceunidos.example', 'AUTH_USERS_MANAGED', 'ADMINISTRATIVE', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-01-01'), '%Y-%m-%d'), 'ACTIVE', '30100023'),
    ('5db99ae8-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'Julieta', 'Vega', 'preceptoria.secundaria@onceunidos.example', 'AUTH_USERS_MANAGED', 'PRECEPTOR', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-01-01'), '%Y-%m-%d'), 'ACTIVE', '30100024');

INSERT INTO `staff_assignments` (`id`, `staff_id`, `tenant_id`, `subject`, `classroom`, `shift`, `is_classroomTeacher`) VALUES
    ('5db9eb0d-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a9-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'Matemática', '1° Grado (Mañana)', 'MANANA', 1),
    ('5db9ed82-f3fb-11f1-bee5-d85ed3de6a1e', '5db99ae4-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'Lengua', '1° Año (Mañana)', 'MANANA', 1);

INSERT INTO `students` (`id`, `tenant_id`, `first_name`, `last_name`, `document_number`, `birth_date`, `academic_year`, `classroom`, `student_shift`, `status`, `dni_status`, `legajo_number`) VALUES
    ('5db999ad-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'Ana', 'Ferreyra', '89000061', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE) - 6, '-06-30'), '%Y-%m-%d'), YEAR(CURRENT_DATE), '1° Grado (Mañana)', 'MANANA', 'ACTIVE', 'FISICO', '0001'),
    ('5db99aea-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'Mateo', 'Quiroga', '89000062', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE) - 12, '-06-30'), '%Y-%m-%d'), YEAR(CURRENT_DATE), '1° Año (Mañana)', 'MANANA', 'ACTIVE', 'FISICO', '0001');

INSERT INTO `tutors` (`id`, `tenant_id`, `first_name`, `last_name`, `document_number`, `relationship`, `email`) VALUES
    ('5db999ae-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'Valeria', 'Ferreyra', '30100041', 'MADRE', 'tutor.primaria@onceunidos.example'),
    ('5db99aed-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'Valeria', 'Quiroga', '30100041', 'MADRE', 'tutor.secundaria@onceunidos.example');

INSERT INTO `student_tutors` (`student_id`, `tutor_id`, `is_primary`) VALUES
    ('5db999ad-f3fb-11f1-bee5-d85ed3de6a1e', '5db999ae-f3fb-11f1-bee5-d85ed3de6a1e', 1),
    ('5db99aea-f3fb-11f1-bee5-d85ed3de6a1e', '5db99aed-f3fb-11f1-bee5-d85ed3de6a1e', 1);

INSERT INTO `auth_users` (`id`, `tenant_id`, `staff_id`, `email`, `password_hash`, `role`, `enabled`, `must_change_password`, `tutor_id`) VALUES
    ('5db83716-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '5db83712-f3fb-11f1-bee5-d85ed3de6a1e', 'direccionP@gmail.com', '$2a$12$pjbKZvDcxgycMJsFz3B0l.Y5uO4POLAqN5Lxu0QefguAku7T9Uo0m', 'DIRECTOR', 1, 1, NULL),
    ('5db83e66-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e62-f3fb-11f1-bee5-d85ed3de6a1e', 'direccionS@gmail.com', '$2a$12$ziDmx0brVOicpjKo2ZL5SunjAH4ETTLd4a6XxgZ.f08dv/s5oUnsq', 'DIRECTOR', 1, 1, NULL),
    ('5db9658a-f3fb-11f1-bee5-d85ed3de6a1e', '88888888-4444-4444-4444-121212121212', '5db95845-f3fb-11f1-bee5-d85ed3de6a1e', 'direccion.jardin@onceunidos.example', '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2', 'DIRECTOR', 1, 0, NULL),
    ('5db999af-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', NULL, '5db999af-f3fb-11f1-bee5-d85ed3de6a1e@students.invalid', '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2', 'STUDENT', 1, 0, NULL),
    ('5db99aef-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', NULL, '5db99aef-f3fb-11f1-bee5-d85ed3de6a1e@students.invalid', '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2', 'STUDENT', 1, 0, NULL),
    ('5db9c664-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a9-f3fb-11f1-bee5-d85ed3de6a1e', 'docente.primaria@onceunidos.example', '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2', 'TEACHER', 1, 0, NULL),
    ('5db9c880-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '5db999aa-f3fb-11f1-bee5-d85ed3de6a1e', 'administracion.primaria@onceunidos.example', '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2', 'ADMINISTRATIVE', 1, 0, NULL),
    ('5db9c9e9-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '5db999ac-f3fb-11f1-bee5-d85ed3de6a1e', 'preceptoria.primaria@onceunidos.example', '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2', 'PRECEPTOR', 1, 0, NULL),
    ('5db9cba1-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '5db99ae4-f3fb-11f1-bee5-d85ed3de6a1e', 'docente.secundaria@onceunidos.example', '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2', 'TEACHER', 1, 0, NULL),
    ('5db9ccf2-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '5db99ae6-f3fb-11f1-bee5-d85ed3de6a1e', 'administracion.secundaria@onceunidos.example', '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2', 'ADMINISTRATIVE', 1, 0, NULL),
    ('5db9ce42-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '5db99ae8-f3fb-11f1-bee5-d85ed3de6a1e', 'preceptoria.secundaria@onceunidos.example', '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2', 'PRECEPTOR', 1, 0, NULL),
    ('5dbac083-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', NULL, 'tutor.primaria@onceunidos.example', '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2', 'TUTOR', 1, 0, '5db999ae-f3fb-11f1-bee5-d85ed3de6a1e'),
    ('5dbac301-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', NULL, 'tutor.secundaria@onceunidos.example', '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2', 'TUTOR', 1, 0, '5db99aed-f3fb-11f1-bee5-d85ed3de6a1e');

INSERT INTO `student_accounts` (`tenant_id`, `student_id`, `auth_user_id`) VALUES
    ('5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '5db999ad-f3fb-11f1-bee5-d85ed3de6a1e', '5db999af-f3fb-11f1-bee5-d85ed3de6a1e'),
    ('5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '5db99aea-f3fb-11f1-bee5-d85ed3de6a1e', '5db99aef-f3fb-11f1-bee5-d85ed3de6a1e');

INSERT INTO `student_fees` (`id`, `tenant_id`, `student_id`, `academic_year`, `month_number`, `fee_type`, `due_date`, `status`, `payment_date`) VALUES
    ('5dbb196d-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '5db999ad-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 0, 'MATRICULA', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-02-28'), '%Y-%m-%d'), 'PAID', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-01-01'), '%Y-%m-%d')),
    ('5dbb1c3b-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '5db99aea-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 0, 'MATRICULA', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-02-28'), '%Y-%m-%d'), 'PAID', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-01-01'), '%Y-%m-%d'));

INSERT INTO `class_schedules` (`id`, `tenant_id`, `classroom_id`, `subject`, `teacher_name`, `day_of_week`, `start_time`, `end_time`, `subject_id`, `teacher_id`, `valid_from`, `valid_until`) VALUES
    ('5dbb272f-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a1-f3fb-11f1-bee5-d85ed3de6a1e', 'Matemática', 'Sofía Luna', 1, '08:00:00.000000', '09:00:00.000000', '5db999a6-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a9-f3fb-11f1-bee5-d85ed3de6a1e', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-01-01'), '%Y-%m-%d'), STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE) + 1, '-01-01'), '%Y-%m-%d')),
    ('5dbb291d-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '5db99adf-f3fb-11f1-bee5-d85ed3de6a1e', 'Lengua', 'Sofía Luna', 1, '08:00:00.000000', '09:00:00.000000', '5db99ae2-f3fb-11f1-bee5-d85ed3de6a1e', '5db99ae4-f3fb-11f1-bee5-d85ed3de6a1e', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-01-01'), '%Y-%m-%d'), STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE) + 1, '-01-01'), '%Y-%m-%d'));

INSERT INTO `school_calendar_events` (`id`, `tenant_id`, `title`, `date`, `category`, `section`) VALUES
    ('5dbb411c-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', 'Reunión con familias', DATE_ADD(CURRENT_DATE, INTERVAL 7 DAY), 'REUNION', 'FAMILIAS'),
    ('5dbb4278-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', 'Reunión con familias', DATE_ADD(CURRENT_DATE, INTERVAL 7 DAY), 'REUNION', 'FAMILIAS');

INSERT INTO `attendance_policies` (`tenant_id`, `academic_year`, `limit_units`, `count_excused`) VALUES
    ('5db83708-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 40, 0),
    ('5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 40, 0);

INSERT INTO `attendance_days` (`id`, `tenant_id`, `classroom_id`, `academic_year`, `shift`, `class_date`, `revision`) VALUES
    ('5db999b3-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a1-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 'MANANA', GREATEST(MAKEDATE(YEAR(CURRENT_DATE), 1), DATE_SUB(CURRENT_DATE, INTERVAL WEEKDAY(CURRENT_DATE) DAY)), 1),
    ('5db99af5-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '5db99adf-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 'MANANA', GREATEST(MAKEDATE(YEAR(CURRENT_DATE), 1), DATE_SUB(CURRENT_DATE, INTERVAL WEEKDAY(CURRENT_DATE) DAY)), 1);

INSERT INTO `attendance_marks` (`day_id`, `student_id`, `units`, `excused`) VALUES
    ('5db999b3-f3fb-11f1-bee5-d85ed3de6a1e', '5db999ad-f3fb-11f1-bee5-d85ed3de6a1e', 1, 0),
    ('5db99af5-f3fb-11f1-bee5-d85ed3de6a1e', '5db99aea-f3fb-11f1-bee5-d85ed3de6a1e', 2, 0);

INSERT INTO `attendance_changes` (`day_id`, `revision`, `student_id`, `units`, `excused`, `actor_email`) VALUES
    ('5db999b3-f3fb-11f1-bee5-d85ed3de6a1e', 1, '5db999ad-f3fb-11f1-bee5-d85ed3de6a1e', 1, 0, 'preceptoria.primaria@onceunidos.example'),
    ('5db99af5-f3fb-11f1-bee5-d85ed3de6a1e', 1, '5db99aea-f3fb-11f1-bee5-d85ed3de6a1e', 2, 0, 'preceptoria.secundaria@onceunidos.example');

INSERT INTO `classroom_forum_folders` (`id`, `tenant_id`, `classroom_id`, `subject_id`, `academic_year`, `name`) VALUES
    ('5db999b0-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a1-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a6-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 'Unidad 1'),
    ('5db99af1-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '5db99adf-f3fb-11f1-bee5-d85ed3de6a1e', '5db99ae2-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 'Unidad 1');

INSERT INTO `classroom_forum_posts` (`id`, `tenant_id`, `classroom_id`, `subject_id`, `academic_year`, `author_name`, `kind`, `title`, `body`, `due_date`, `folder_id`) VALUES
    ('5db999b2-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a1-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a6-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 'Sofía Luna', 'TASK', 'Trabajo de la unidad 1', 'Resolvé las actividades de la unidad y justificá tus respuestas.', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-04-10'), '%Y-%m-%d'), '5db999b0-f3fb-11f1-bee5-d85ed3de6a1e'),
    ('5db99af3-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '5db99adf-f3fb-11f1-bee5-d85ed3de6a1e', '5db99ae2-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 'Sofía Luna', 'TASK', 'Trabajo de la unidad 1', 'Resolvé las actividades de la unidad y justificá tus respuestas.', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-04-10'), '%Y-%m-%d'), '5db99af1-f3fb-11f1-bee5-d85ed3de6a1e'),
    ('5dbbf15d-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a1-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a6-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 'Sofía Luna', 'NOTICE', 'Bienvenida al espacio', 'En esta carpeta vas a encontrar las tareas y avisos de la materia.', NULL, '5db999b0-f3fb-11f1-bee5-d85ed3de6a1e'),
    ('5dbbf301-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', '5db99adf-f3fb-11f1-bee5-d85ed3de6a1e', '5db99ae2-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 'Sofía Luna', 'NOTICE', 'Bienvenida al espacio', 'En esta carpeta vas a encontrar las tareas y avisos de la materia.', NULL, '5db99af1-f3fb-11f1-bee5-d85ed3de6a1e');

INSERT INTO `classroom_forum_submissions` (`post_id`, `student_id`, `body`, `submitted_at`, `grade`, `feedback`, `reviewed_at`) VALUES
    ('5db999b2-f3fb-11f1-bee5-d85ed3de6a1e', '5db999ad-f3fb-11f1-bee5-d85ed3de6a1e', 'Actividades resueltas y revisadas.', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-04-10'), '%Y-%m-%d'), 9, 'Buen trabajo.', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-04-10'), '%Y-%m-%d')),
    ('5db99af3-f3fb-11f1-bee5-d85ed3de6a1e', '5db99aea-f3fb-11f1-bee5-d85ed3de6a1e', 'Actividades resueltas y revisadas.', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-04-10'), '%Y-%m-%d'), 9, 'Buen trabajo.', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-04-10'), '%Y-%m-%d'));

INSERT INTO `gradebook_periods` (`id`, `tenant_id`, `academic_year`, `name`, `starts_on`, `ends_on`) VALUES
    ('5db999b4-f3fb-11f1-bee5-d85ed3de6a1e', '5db83708-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 'Primer trimestre', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-03-01'), '%Y-%m-%d'), STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-05-31'), '%Y-%m-%d')),
    ('5db99af7-f3fb-11f1-bee5-d85ed3de6a1e', '5db83e59-f3fb-11f1-bee5-d85ed3de6a1e', YEAR(CURRENT_DATE), 'Primer trimestre', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-03-01'), '%Y-%m-%d'), STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-05-31'), '%Y-%m-%d'));

INSERT INTO `gradebook_evaluations` (`id`, `period_id`, `classroom_id`, `shift`, `subject_id`, `title`, `assessed_on`, `source_post_id`) VALUES
    ('5db999b5-f3fb-11f1-bee5-d85ed3de6a1e', '5db999b4-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a1-f3fb-11f1-bee5-d85ed3de6a1e', 'MANANA', '5db999a6-f3fb-11f1-bee5-d85ed3de6a1e', 'Evaluación de la unidad', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-03-20'), '%Y-%m-%d'), NULL),
    ('5db999b6-f3fb-11f1-bee5-d85ed3de6a1e', '5db999b4-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a1-f3fb-11f1-bee5-d85ed3de6a1e', 'MANANA', '5db999a6-f3fb-11f1-bee5-d85ed3de6a1e', 'Trabajo de la unidad 1', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-04-10'), '%Y-%m-%d'), '5db999b2-f3fb-11f1-bee5-d85ed3de6a1e'),
    ('5db99afa-f3fb-11f1-bee5-d85ed3de6a1e', '5db99af7-f3fb-11f1-bee5-d85ed3de6a1e', '5db99adf-f3fb-11f1-bee5-d85ed3de6a1e', 'MANANA', '5db99ae2-f3fb-11f1-bee5-d85ed3de6a1e', 'Evaluación de la unidad', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-03-20'), '%Y-%m-%d'), NULL),
    ('5db99afc-f3fb-11f1-bee5-d85ed3de6a1e', '5db99af7-f3fb-11f1-bee5-d85ed3de6a1e', '5db99adf-f3fb-11f1-bee5-d85ed3de6a1e', 'MANANA', '5db99ae2-f3fb-11f1-bee5-d85ed3de6a1e', 'Trabajo de la unidad 1', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-04-10'), '%Y-%m-%d'), '5db99af3-f3fb-11f1-bee5-d85ed3de6a1e');

INSERT INTO `gradebook_marks` (`evaluation_id`, `student_id`, `grade`) VALUES
    ('5db999b5-f3fb-11f1-bee5-d85ed3de6a1e', '5db999ad-f3fb-11f1-bee5-d85ed3de6a1e', 8),
    ('5db99afa-f3fb-11f1-bee5-d85ed3de6a1e', '5db99aea-f3fb-11f1-bee5-d85ed3de6a1e', 8);

INSERT INTO `gradebook_remarks` (`period_id`, `classroom_id`, `shift`, `subject_id`, `student_id`, `remark`) VALUES
    ('5db999b4-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a1-f3fb-11f1-bee5-d85ed3de6a1e', 'MANANA', '5db999a6-f3fb-11f1-bee5-d85ed3de6a1e', '5db999ad-f3fb-11f1-bee5-d85ed3de6a1e', 'Buen desempeño durante el período.'),
    ('5db99af7-f3fb-11f1-bee5-d85ed3de6a1e', '5db99adf-f3fb-11f1-bee5-d85ed3de6a1e', 'MANANA', '5db99ae2-f3fb-11f1-bee5-d85ed3de6a1e', '5db99aea-f3fb-11f1-bee5-d85ed3de6a1e', 'Buen desempeño durante el período.');

INSERT INTO `report_cards` (`id`, `period_id`, `student_id`, `student_name`, `classroom_name`, `shift`, `version`, `published_by`) VALUES
    ('5db999b8-f3fb-11f1-bee5-d85ed3de6a1e', '5db999b4-f3fb-11f1-bee5-d85ed3de6a1e', '5db999ad-f3fb-11f1-bee5-d85ed3de6a1e', 'Ferreyra, Ana', '1° Grado (Mañana)', 'MANANA', 1, 'administracion.primaria@onceunidos.example'),
    ('5db99afe-f3fb-11f1-bee5-d85ed3de6a1e', '5db99af7-f3fb-11f1-bee5-d85ed3de6a1e', '5db99aea-f3fb-11f1-bee5-d85ed3de6a1e', 'Quiroga, Mateo', '1° Año (Mañana)', 'MANANA', 1, 'administracion.secundaria@onceunidos.example');

INSERT INTO `report_card_subjects` (`report_id`, `subject_id`, `subject_name`, `grade`, `graded_count`, `pending_count`, `remark`) VALUES
    ('5db999b8-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a6-f3fb-11f1-bee5-d85ed3de6a1e', 'Matemática', 8.5, 2, 0, 'Buen desempeño durante el período.'),
    ('5db99afe-f3fb-11f1-bee5-d85ed3de6a1e', '5db99ae2-f3fb-11f1-bee5-d85ed3de6a1e', 'Lengua', 8.5, 2, 0, 'Buen desempeño durante el período.');

INSERT INTO `report_card_assessments` (`report_id`, `subject_id`, `evaluation_id`, `title`, `assessed_on`, `grade`) VALUES
    ('5db999b8-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a6-f3fb-11f1-bee5-d85ed3de6a1e', '5db999b5-f3fb-11f1-bee5-d85ed3de6a1e', 'Evaluación de la unidad', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-03-20'), '%Y-%m-%d'), 8),
    ('5db999b8-f3fb-11f1-bee5-d85ed3de6a1e', '5db999a6-f3fb-11f1-bee5-d85ed3de6a1e', '5db999b6-f3fb-11f1-bee5-d85ed3de6a1e', 'Trabajo de la unidad 1', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-04-10'), '%Y-%m-%d'), 9),
    ('5db99afe-f3fb-11f1-bee5-d85ed3de6a1e', '5db99ae2-f3fb-11f1-bee5-d85ed3de6a1e', '5db99afa-f3fb-11f1-bee5-d85ed3de6a1e', 'Evaluación de la unidad', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-03-20'), '%Y-%m-%d'), 8),
    ('5db99afe-f3fb-11f1-bee5-d85ed3de6a1e', '5db99ae2-f3fb-11f1-bee5-d85ed3de6a1e', '5db99afc-f3fb-11f1-bee5-d85ed3de6a1e', 'Trabajo de la unidad 1', STR_TO_DATE(CONCAT(YEAR(CURRENT_DATE), '-04-10'), '%Y-%m-%d'), 9);

COMMIT;
