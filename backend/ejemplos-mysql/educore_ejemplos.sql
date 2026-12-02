-- EduCore · base de ejemplos para MySQL 8.
-- Pegá y ejecutá el archivo completo una vez en Workbench.
-- Crea un esquema propio. Para volver a cargar, usá otro esquema de pruebas vacío.
-- Todas las cuentas de este archivo pertenecen al entorno de ejemplos.
-- Dirección de Primario: direccion.primaria@onceunidos.example / Demo-EduCore-2026!
-- Dirección de Secundario: direccion.secundaria@onceunidos.example / Demo-EduCore-2026!
-- Las cuentas anteriores piden cambio de contraseña al entrar.
-- Dirección de Jardín: direccion.jardin@onceunidos.example / Demo-EduCore-2026!
-- Docente, Administración, Preceptoría y tutor: Demo-EduCore-2026!
-- Correos auxiliares: docente, administracion, preceptoria o tutor,
-- seguidos de .primaria@onceunidos.example o .secundaria@onceunidos.example.
-- Los alumnos ingresan con DNI 89000061 o 89000062 y la misma contraseña de ejemplo.
CREATE SCHEMA educore_ejemplos DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE educore_ejemplos;
SET NAMES utf8mb4;
SET @demo_safe_updates_original = @@SESSION.SQL_SAFE_UPDATES;
SET SESSION SQL_SAFE_UPDATES = 0;

-- V1 sin los datos de demostración de Jardín. V3 y posteriores se aplican normalmente.
-- V1 histórico se conserva para bases ya migradas y para validar su checksum.



-- 1. TABLA INSTITUCIONES (TENANTS)
CREATE TABLE tenants (
                         id VARCHAR(36) NOT NULL,
                         name VARCHAR(150) NOT NULL,
                         cue_code VARCHAR(50) NULL,
                         education_level VARCHAR(20) NOT NULL DEFAULT 'JARDIN',
                         slug VARCHAR(255) NOT NULL,
                         status VARCHAR(40) NOT NULL DEFAULT 'ACTIVE',
                         created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                         website_url VARCHAR(255) NULL,
                         direccion VARCHAR(255) NULL,
                         google_maps_url VARCHAR(255) NULL,
                         phone VARCHAR(255) NULL,
                         whatsapp_number VARCHAR(255) NULL,
                         social_facebook VARCHAR(255) NULL,
                         social_instagram VARCHAR(255) NULL,
                         logo_url VARCHAR(255) NULL,
                         cuit VARCHAR(255) NULL,
                         receipt_email VARCHAR(255) NULL,
                         fee_query_email VARCHAR(255) NULL,
                         PRIMARY KEY (id),
                         CONSTRAINT chk_tenants_education_level CHECK (education_level IN ('JARDIN', 'PRIMARIA', 'SECUNDARIA')),
                         INDEX idx_tenants_education_level (education_level),
                         UNIQUE INDEX uk_tenants_slug (slug)
);

-- 2. TABLA PERFIL ESCOLAR Y GOBIERNO DE CICLO
CREATE TABLE school_profiles (
                                 tenant_id VARCHAR(36) NOT NULL,
                                 name VARCHAR(150) NOT NULL,
                                 academic_year INT NOT NULL,
                                 cutoff_date DATE NOT NULL,
                                 cue VARCHAR(50) NULL,
                                 sector VARCHAR(50) NULL,
                                 levels VARCHAR(50) NULL,
                                 legal_name VARCHAR(150) NULL,
                                 district VARCHAR(100) NULL,
                                 dipregep VARCHAR(50) NULL,
                                 shifts VARCHAR(50) NULL,
                                 address VARCHAR(150) NULL,
                                 city VARCHAR(100) NULL,
                                 phone VARCHAR(50) NULL,
                                 email VARCHAR(150) NULL,
                                 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                 updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                                 PRIMARY KEY (tenant_id),
                                 CONSTRAINT fk_profile_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- 3. TABLA CONFIGURACIÓN DE AULAS Y TURNOS (GESTOR DE AULAS)
CREATE TABLE institution_classrooms_config (
                                               id VARCHAR(36) NOT NULL PRIMARY KEY,
                                               tenant_id VARCHAR(36) NOT NULL,
                                               name VARCHAR(255) NOT NULL,
                                               minimum_age INT NOT NULL,
                                               shift VARCHAR(20) NOT NULL, -- 'MANANA', 'TARDE', 'AMBOS'
                                               created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                               updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                                               INDEX idx_classrooms_config_tenant (tenant_id)
);

-- 4. TABLA ALUMNOS
CREATE TABLE students (
    -- Identificación principal y multi-tenant
                          id VARCHAR(36) PRIMARY KEY,
                          tenant_id VARCHAR(36) NOT NULL,

    -- Datos básicos del estudiante
                          first_name VARCHAR(100) NOT NULL,
                          last_name VARCHAR(100) NOT NULL,
                          document_number VARCHAR(30) NOT NULL,
                          legajo_number VARCHAR(50),
                          birth_date DATE NOT NULL,
                          academic_year INT NOT NULL,
                          classroom VARCHAR(100),
                          student_shift VARCHAR(20),             -- 🟢 Turno asignado al alumno ('MANANA', 'TARDE')
                          status VARCHAR(20) DEFAULT 'ACTIVE',

    -- ========================================================
    -- 1. IDENTIDAD Y DOCUMENTACIÓN LEGAL
    -- ========================================================
                          dni_status VARCHAR(20),                -- 'FISICO', 'EN_TRAMITE', 'NO_POSEE'
                          cuil VARCHAR(15),
                          has_cpi BOOLEAN,                       -- Certificado de Pre-Identificación
                          has_foreign_document BOOLEAN,          -- Documento extranjero
                          foreign_document_type VARCHAR(50),     -- Tipo (Pasaporte, Cédula, etc.)
                          foreign_document_number VARCHAR(50),   -- N° de documento extranjero
                          gender_identity VARCHAR(30),           -- 'MUJER', 'VARON', 'NO_BINARIO', etc.

    -- ========================================================
    -- 2. ORIGEN Y NACIMIENTO
    -- ========================================================
                          birth_country VARCHAR(20),             -- 'ARGENTINA', 'EXTRANJERO'
                          nationality VARCHAR(100),
                          birth_province VARCHAR(100),
                          birth_district VARCHAR(100),
                          birth_locality VARCHAR(100),

    -- ========================================================
    -- 3. DOMICILIO ESTRUCTURADO Y CONTACTO
    -- ========================================================
                          address_street VARCHAR(255),           -- Calle
                          address_number VARCHAR(20),            -- N°
                          address_floor VARCHAR(10),             -- Piso
                          address_tower VARCHAR(20),             -- Torre
                          address_apartment VARCHAR(10),         -- Depto
                          address_between_streets VARCHAR(255),  -- Entre calle y calle
                          address_other_details VARCHAR(255),    -- Otro dato / Referencia
                          address_district VARCHAR(100),         -- Distrito
                          address_locality VARCHAR(100),         -- Localidad

                          student_landline_phone VARCHAR(30),    -- Teléfono fijo (cód. área)
                          student_cellphone VARCHAR(30),         -- Teléfono celular (cód. área)

    -- ========================================================
    -- 4. OTROS DATOS (SOCIODEMOGRÁFICOS Y ESCOLARES)
    -- ========================================================
                          has_siblings BOOLEAN,                  -- ¿Tiene hermanas o hermanos?
                          sibling_count INT,                     -- Cantidad total de hermanos
                          siblings_in_this_school INT,           -- Cantidad que asiste a este establecimiento

                          speaks_other_language_at_home BOOLEAN, -- ¿Hablan lenguas distintas al castellano?
                          indigenous_language BOOLEAN,           -- Lengua indígena
                          other_language BOOLEAN,                -- Otra lengua

                          belongs_to_native_people BOOLEAN,      -- ¿Pertenece a Pueblos Originarios?
                          receives_auh BOOLEAN,                  -- Asignación Universal por Hijo (AUH)
                          transportation_methods VARCHAR(255),   -- Medio de transporte (ej: 'COLECTIVO,BICICLETA')

    -- Datos generales complementarios
                          gender VARCHAR(255) NULL,
                          blood_type VARCHAR(255) NULL,
                          health_insurance VARCHAR(255) NULL,
                          allergies VARCHAR(255) NULL,
                          birth_place VARCHAR(255) NULL,
                          address VARCHAR(255) NULL,
                          contact_phone VARCHAR(255) NULL,

    -- Auditoría básica
                          created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                          updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- Índices recomendados para búsquedas rápidas por tenant y DNI
CREATE INDEX idx_students_tenant ON students(tenant_id);
CREATE INDEX idx_students_document ON students(document_number);
CREATE INDEX idx_students_classroom ON students(classroom);

-- 5. TABLA TUTORES Y RESPONSABLES
CREATE TABLE tutors (
                        id VARCHAR(36) NOT NULL,
                        tenant_id VARCHAR(36) NOT NULL,
                        first_name VARCHAR(100) NOT NULL,
                        last_name VARCHAR(100) NOT NULL,
                        document_number VARCHAR(50) NOT NULL,
                        relationship VARCHAR(50) NOT NULL,
                        nacionalidad VARCHAR(100) NULL DEFAULT 'Argentina',
                        profesion VARCHAR(150) NULL,
                        condicion_actividad VARCHAR(50) NULL DEFAULT 'Trabaja',
                        phone VARCHAR(50) NULL,
                        phone_fijo VARCHAR(50) NULL,
                        email VARCHAR(150) NULL,
                        convive VARCHAR(10) NULL DEFAULT 'Sí',
                        direccion VARCHAR(255) NULL,
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                        updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                        PRIMARY KEY (id),
                        INDEX idx_tutors_tenant (tenant_id),
                        INDEX idx_tutors_dni (document_number),
                        CONSTRAINT fk_tutors_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- 6. TABLA RELACIÓN ALUMNO - TUTORES
CREATE TABLE student_tutors (
                                student_id VARCHAR(36) NOT NULL,
                                tutor_id VARCHAR(36) NOT NULL,
                                is_primary BOOLEAN NOT NULL DEFAULT FALSE,
                                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                PRIMARY KEY (student_id, tutor_id),
                                INDEX idx_st_student (student_id),
                                INDEX idx_st_tutor (tutor_id),
                                CONSTRAINT fk_st_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
                                CONSTRAINT fk_st_tutor FOREIGN KEY (tutor_id) REFERENCES tutors(id) ON DELETE CASCADE
);

-- 7. TABLA STAFF (DOCENTES Y PERSONAL)
CREATE TABLE institution_staff (
                                   id VARCHAR(36) NOT NULL,
                                   tenant_id VARCHAR(36) NOT NULL,
                                   first_name VARCHAR(100) NOT NULL,
                                   last_name VARCHAR(100) NOT NULL,
                                   email VARCHAR(150) NOT NULL,
                                   password VARCHAR(255) NOT NULL,
                                   role VARCHAR(50) NOT NULL,
                                   document_number VARCHAR(50) NULL,
                                   phone VARCHAR(50) NULL,
                                   hire_date DATE NOT NULL,
                                   status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
                                   classroom VARCHAR(100) NULL,
                                   created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                   updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                                   PRIMARY KEY (id),
                                   UNIQUE INDEX unq_staff_email_tenant (email, tenant_id),
                                   INDEX idx_staff_tenant (tenant_id),
                                   INDEX idx_staff_role (role),
                                   CONSTRAINT fk_staff_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- 8. TABLA ASIGNACIONES DOCENTE
CREATE TABLE staff_assignments (
                                   id VARCHAR(36) NOT NULL,
                                   staff_id VARCHAR(36) NOT NULL,
                                   tenant_id VARCHAR(36) NOT NULL,
                                   subject VARCHAR(100) NOT NULL,
                                   classroom VARCHAR(100) NOT NULL,
                                   shift VARCHAR(50) NOT NULL DEFAULT 'MANANA',
                                   is_classroomTeacher BOOLEAN NOT NULL DEFAULT FALSE,
                                   created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                   PRIMARY KEY (id),
                                   INDEX idx_asg_staff (staff_id),
                                   INDEX idx_asg_classroom (classroom),
                                   INDEX idx_asg_tenant (tenant_id),
                                   CONSTRAINT fk_asg_staff FOREIGN KEY (staff_id) REFERENCES institution_staff(id) ON DELETE CASCADE,
                                   CONSTRAINT fk_asg_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- 9. TABLA DE COMUNICADOS INSTITUCIONALES
CREATE TABLE institution_announcements (
                                           id VARCHAR(36) NOT NULL,
                                           tenant_id VARCHAR(36) NOT NULL,
                                           author_id VARCHAR(36) NOT NULL,
                                           author_name VARCHAR(150) NOT NULL,
                                           author_role VARCHAR(50) NOT NULL,
                                           title VARCHAR(200) NOT NULL,
                                           content TEXT NOT NULL,
                                           category VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
                                           scope VARCHAR(50) NOT NULL,
                                           target_classroom VARCHAR(100) NULL,
                                           target_student_id VARCHAR(36) NULL,
                                           media_url VARCHAR(500) NULL,
                                           is_pinned BOOLEAN NOT NULL DEFAULT FALSE,
                                           created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                           updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                                           PRIMARY KEY (id),
                                           INDEX idx_announcement_tenant (tenant_id),
                                           INDEX idx_announcement_scope (scope, target_classroom),
                                           INDEX idx_announcement_student (target_student_id),
                                           CONSTRAINT fk_announcement_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE,
                                           CONSTRAINT fk_announcement_student FOREIGN KEY (target_student_id) REFERENCES students(id) ON DELETE CASCADE
);

-- 10. TABLA PERSONAS AUTORIZADAS PARA RETIRO
CREATE TABLE student_authorized_pickups (
                                            id VARCHAR(36) NOT NULL,
                                            tenant_id VARCHAR(36) NOT NULL,
                                            student_id VARCHAR(36) NOT NULL,
                                            full_name VARCHAR(150) NOT NULL,
                                            document_number VARCHAR(50) NOT NULL,
                                            birth_date DATE NOT NULL,
                                            age INT NOT NULL,
                                            relationship VARCHAR(100) NOT NULL,
                                            phone VARCHAR(50) NOT NULL,
                                            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                            updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                                            PRIMARY KEY (id),
                                            INDEX idx_pickup_student (student_id),
                                            INDEX idx_pickup_tenant (tenant_id),
                                            CONSTRAINT fk_pickup_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
                                            CONSTRAINT fk_pickup_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- 11. TABLA RESTRICCIONES JUDICIALES CERTIFICADAS
CREATE TABLE student_judicial_restrictions (
                                               id VARCHAR(36) NOT NULL,
                                               tenant_id VARCHAR(36) NOT NULL,
                                               student_id VARCHAR(36) NOT NULL,
                                               first_name VARCHAR(100) NOT NULL,
                                               last_name VARCHAR(100) NOT NULL,
                                               document_type VARCHAR(20) NOT NULL DEFAULT 'DNI',
                                               document_number VARCHAR(50) NOT NULL,
                                               description TEXT NOT NULL,
                                               legajo_number VARCHAR(50) NULL,
                                               matrix_number VARCHAR(50) NULL,
                                               folio_number VARCHAR(50) NULL,
                                               inscription_date DATE NULL,
                                               created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                               updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                                               PRIMARY KEY (id),
                                               INDEX idx_restr_student (student_id),
                                               INDEX idx_restr_tenant (tenant_id),
                                               CONSTRAINT fk_restr_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
                                               CONSTRAINT fk_restr_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- 12. TABLA CUOTAS Y ARANCELES ESCOLARES
CREATE TABLE student_fees (
                              id VARCHAR(36) NOT NULL,
                              tenant_id VARCHAR(36) NOT NULL,
                              student_id VARCHAR(36) NOT NULL,
                              academic_year INT NOT NULL,
                              month_number INT NOT NULL,
                              status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
                              amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                              paid_at TIMESTAMP NULL,
                              fee_type VARCHAR(50) NOT NULL DEFAULT 'MENSUALIDAD',
                              due_date DATE NULL,
                              payment_date DATETIME(6) NULL,
                              registered_by_user_id VARCHAR(150) NULL,
                              receipt_email VARCHAR(150) NULL,
                              query_email VARCHAR(150) NULL,
                              created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                              updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                              PRIMARY KEY (id),
                              UNIQUE INDEX unq_student_fee_tenant (tenant_id, student_id, academic_year, fee_type, month_number),
                              INDEX idx_fees_tenant (tenant_id),
                              CONSTRAINT fk_fees_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
                              CONSTRAINT fk_fees_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- 13. TABLA HISTÓRICO DE BAJAS
CREATE TABLE student_history (
                                 id VARCHAR(36) NOT NULL,
                                 tenant_id VARCHAR(36) NOT NULL,
                                 first_name VARCHAR(100) NOT NULL,
                                 last_name VARCHAR(100) NOT NULL,
                                 document_number VARCHAR(50) NOT NULL,
                                 classroom VARCHAR(100) NULL,
                                 birth_date DATE NOT NULL,
                                 contact_phone VARCHAR(50) NULL,
                                 address VARCHAR(255) NULL,
                                 baja_date DATE NOT NULL,
                                 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                 PRIMARY KEY (id),
                                 INDEX idx_student_history_tenant (tenant_id),
                                 CONSTRAINT fk_student_history_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

CREATE TABLE staff_history (
                               id VARCHAR(36) NOT NULL,
                               tenant_id VARCHAR(36) NOT NULL,
                               first_name VARCHAR(100) NOT NULL,
                               last_name VARCHAR(100) NOT NULL,
                               email VARCHAR(150) NOT NULL,
                               role VARCHAR(50) NOT NULL,
                               hire_date DATE NOT NULL,
                               baja_date DATE NOT NULL,
                               classroom VARCHAR(100) NULL,
                               created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                               PRIMARY KEY (id),
                               INDEX idx_staff_history_tenant (tenant_id)
);

-- 14. TABLA PORTFOLIOS DOCENTES
CREATE TABLE teacher_portfolios (
                                    id VARCHAR(36) NOT NULL,
                                    tenant_id VARCHAR(36) NOT NULL,
                                    staff_id VARCHAR(36) NOT NULL,
                                    title VARCHAR(200) NOT NULL,
                                    category VARCHAR(50) NOT NULL DEFAULT 'CURSO',
                                    description TEXT NOT NULL,
                                    media_url VARCHAR(500) NULL,
                                    activity_date DATE NOT NULL,
                                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                                    PRIMARY KEY (id),
                                    INDEX idx_portfolio_staff (staff_id),
                                    INDEX idx_portfolio_tenant (tenant_id),
                                    CONSTRAINT fk_portf_staff FOREIGN KEY (staff_id) REFERENCES institution_staff(id) ON DELETE CASCADE,
                                    CONSTRAINT fk_portf_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- 15. TABLA CATÁLOGO DE ASIGNATURAS
CREATE TABLE academic_subjects (
                                   id VARCHAR(36) NOT NULL,
                                   tenant_id VARCHAR(36) NOT NULL,
                                   name VARCHAR(100) NOT NULL,
                                   created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                   updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                                   PRIMARY KEY (id),
                                   UNIQUE INDEX unq_subject_name_tenant (tenant_id, name),
                                   CONSTRAINT fk_subject_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- 16. TABLA TICKETS DE SOLICITUD DE CAMBIO (ADMINISTRACIÓN -> DIRECCIÓN)
CREATE TABLE school_change_tickets (
                                       id VARCHAR(36) NOT NULL,
                                       tenant_id VARCHAR(36) NOT NULL,
                                       requested_by_email VARCHAR(150) NOT NULL,
                                       reason TEXT NOT NULL,
                                       proposed_data_json TEXT NOT NULL,
                                       status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                                       created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                       resolved_at TIMESTAMP NULL,
                                       PRIMARY KEY (id),
                                       INDEX idx_ticket_tenant (tenant_id),
                                       CONSTRAINT fk_ticket_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- 17. TABLA CONFIGURACIÓN DE CORREOS PARA CUOTAS (POR TENANT)
CREATE TABLE institution_email_settings (
                                            tenant_id VARCHAR(36) NOT NULL,
                                            receipt_email VARCHAR(150) NULL,
                                            fee_query_email VARCHAR(150) NULL,
                                            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                            updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                                            PRIMARY KEY (tenant_id),
                                            CONSTRAINT fk_email_settings_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- 18. TABLA FICHA MÉDICA
CREATE TABLE student_medical_records (
                                         id VARCHAR(36) PRIMARY KEY,
                                         student_id VARCHAR(36) NOT NULL,
                                         tenant_id VARCHAR(36) NOT NULL,

    -- Información de Salud / Cobertura
                                         obra_social VARCHAR(10) DEFAULT 'NO',
                                         detalle_obra_social VARCHAR(255),
                                         nro_afiliado VARCHAR(100),

    -- Antecedentes Personales de Salud
                                         asma BOOLEAN DEFAULT FALSE,
                                         alergia_general BOOLEAN DEFAULT FALSE,
                                         problemas_cardiacos BOOLEAN DEFAULT FALSE,
                                         diabetes BOOLEAN DEFAULT FALSE,
                                         presion_arterial_elevada BOOLEAN DEFAULT FALSE,
                                         convulsiones BOOLEAN DEFAULT FALSE,
                                         alteraciones_sanguineas BOOLEAN DEFAULT FALSE,
                                         quemaduras_severas BOOLEAN DEFAULT FALSE,
                                         falta_organo BOOLEAN DEFAULT FALSE,
                                         enfermedad_oncohematologica BOOLEAN DEFAULT FALSE,
                                         inmunodeficiencias BOOLEAN DEFAULT FALSE,
                                         fracturas_lesiones BOOLEAN DEFAULT FALSE,
                                         otro_problema_huesos BOOLEAN DEFAULT FALSE,
                                         traumatismo_craneo BOOLEAN DEFAULT FALSE,
                                         problemas_piel BOOLEAN DEFAULT FALSE,

    -- Ejercicio y Actividad Física
                                         desmayos BOOLEAN DEFAULT FALSE,
                                         dolor_pecho BOOLEAN DEFAULT FALSE,
                                         mareos BOOLEAN DEFAULT FALSE,
                                         mayor_cansancio BOOLEAN DEFAULT FALSE,
                                         palpitaciones BOOLEAN DEFAULT FALSE,
                                         dificultad_respirar BOOLEAN DEFAULT FALSE,

    -- Internaciones y Operaciones
                                         internacion_sala_comun BOOLEAN DEFAULT FALSE,
                                         internacion_terapia BOOLEAN DEFAULT FALSE,
                                         detalle_internacion TEXT,
                                         operacion BOOLEAN DEFAULT FALSE,
                                         motivo_operacion TEXT,
                                         anio_operacion VARCHAR(10),

    -- Alergias Graves Detalladas
                                         alergia_medicamentos BOOLEAN DEFAULT FALSE,
                                         internacion_med BOOLEAN DEFAULT FALSE,
                                         alergia_vacunas BOOLEAN DEFAULT FALSE,
                                         internacion_vac BOOLEAN DEFAULT FALSE,
                                         alergia_alimentos BOOLEAN DEFAULT FALSE,
                                         internacion_alim BOOLEAN DEFAULT FALSE,
                                         alergia_insectos BOOLEAN DEFAULT FALSE,
                                         internacion_ins BOOLEAN DEFAULT FALSE,
                                         alergia_estacionales BOOLEAN DEFAULT FALSE,
                                         internacion_est BOOLEAN DEFAULT FALSE,
                                         alergia_otras BOOLEAN DEFAULT FALSE,
                                         internacion_otr BOOLEAN DEFAULT FALSE,

    -- Discapacidades y Tratamientos
                                         disminucion_auditiva BOOLEAN DEFAULT FALSE,
                                         usa_audifonos BOOLEAN DEFAULT FALSE,
                                         disminucion_visual BOOLEAN DEFAULT FALSE,
                                         usa_lentes BOOLEAN DEFAULT FALSE,
                                         medicacion_habitual BOOLEAN DEFAULT FALSE,
                                         cual_medicacion TEXT,

    -- Antecedentes Familiares de Salud
                                         muerte_subita_familiar BOOLEAN DEFAULT FALSE,
                                         diabetes_familiar BOOLEAN DEFAULT FALSE,
                                         problemas_cardiacos_familiar BOOLEAN DEFAULT FALSE,
                                         tos_cronica_familiar BOOLEAN DEFAULT FALSE,
                                         celiaquia_familiar BOOLEAN DEFAULT FALSE,

                                         CONSTRAINT fk_medical_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

CREATE TABLE class_schedules (
                                 id VARCHAR(36) NOT NULL PRIMARY KEY,
                                 tenant_id VARCHAR(36) NOT NULL,
                                 classroom_id VARCHAR(36) NOT NULL,
                                 subject VARCHAR(255) NOT NULL,
                                 teacher_name VARCHAR(255) NOT NULL,
                                 day_of_week INT NOT NULL,
                                 start_time TIME NOT NULL,
                                 end_time TIME NOT NULL,
                                 INDEX idx_schedule_tenant_day (tenant_id, day_of_week),
                                 INDEX idx_schedule_classroom (classroom_id)
);

CREATE TABLE school_calendar_events (
                                        id VARCHAR(36) NOT NULL PRIMARY KEY,
                                        tenant_id VARCHAR(36) NOT NULL,
                                        title VARCHAR(255) NOT NULL,
                                        date DATE NOT NULL,
                                        category VARCHAR(40) NOT NULL,
                                        section VARCHAR(40) NOT NULL,
                                        INDEX idx_school_events_tenant_date (tenant_id, date)
);


-- Tablas adicionales mapeadas por las entidades Java actuales.
CREATE TABLE calendar_events (
                                 id BIGINT NOT NULL AUTO_INCREMENT,
                                 title VARCHAR(255) NOT NULL,
                                 date DATE NOT NULL,
                                 category VARCHAR(255) NOT NULL,
                                 section VARCHAR(255) NOT NULL,
                                 PRIMARY KEY (id)
);

CREATE TABLE historial_alumnos_baja (
                                        id VARCHAR(255) NOT NULL PRIMARY KEY,
                                        first_name VARCHAR(255) NULL,
                                        last_name VARCHAR(255) NULL,
                                        document_number VARCHAR(255) NULL,
                                        classroom VARCHAR(255) NULL,
                                        birth_date DATE NULL,
                                        telefono_contacto VARCHAR(255) NULL,
                                        direccion VARCHAR(255) NULL,
                                        fecha_baja DATE NULL
);

CREATE TABLE historial_tutores_baja (
                                        id VARCHAR(255) NOT NULL PRIMARY KEY,
                                        first_name VARCHAR(255) NULL,
                                        last_name VARCHAR(255) NULL,
                                        document_number VARCHAR(255) NULL,
                                        relationship VARCHAR(255) NULL,
                                        phone VARCHAR(255) NULL,
                                        email VARCHAR(255) NULL,
                                        fecha_baja DATE NULL
);

CREATE TABLE auth_users (
                            id VARCHAR(36) NOT NULL PRIMARY KEY,
                            tenant_id VARCHAR(36) NOT NULL,
                            email VARCHAR(190) NOT NULL,
                            password_hash VARCHAR(100) NOT NULL,
                            role VARCHAR(30) NOT NULL,
                            enabled BOOLEAN NOT NULL DEFAULT TRUE,
                            must_change_password BOOLEAN NOT NULL DEFAULT TRUE,
                            tutor_id VARCHAR(36) NULL,
                            staff_id VARCHAR(36) NULL,
                            CONSTRAINT fk_auth_user_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE,
                            CONSTRAINT fk_auth_user_tutor FOREIGN KEY (tutor_id) REFERENCES tutors(id) ON DELETE CASCADE,
                            CONSTRAINT fk_auth_user_staff FOREIGN KEY (staff_id) REFERENCES institution_staff(id) ON DELETE CASCADE,
                            CONSTRAINT uk_auth_users_tenant_email UNIQUE (tenant_id, email),
                            CONSTRAINT uk_auth_users_tutor UNIQUE (tenant_id, tutor_id),
                            CONSTRAINT uk_auth_users_staff UNIQUE (tenant_id, staff_id),
                            CONSTRAINT chk_auth_user_identity CHECK (NOT (tutor_id IS NOT NULL AND staff_id IS NOT NULL))
);

CREATE TABLE auth_sessions (
                               token_hash VARCHAR(64) NOT NULL PRIMARY KEY,
                               user_id VARCHAR(36) NOT NULL,
                               account_id VARCHAR(36) NULL,
                               tenant_id VARCHAR(36) NOT NULL,
                               expires_at DATETIME(6) NOT NULL,
                               CONSTRAINT fk_auth_session_user FOREIGN KEY (user_id) REFERENCES auth_users(id) ON DELETE CASCADE,
                               INDEX idx_auth_sessions_expiry (expires_at)
);

CREATE TABLE IF NOT EXISTS student_siblings (
                                                tenant_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    sibling_id VARCHAR(36) NOT NULL,
    confirmed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (student_id, sibling_id),

    INDEX idx_student_siblings_tenant (tenant_id),
    INDEX idx_student_siblings_sibling (sibling_id),

    CONSTRAINT fk_siblings_tenant
    FOREIGN KEY (tenant_id)
    REFERENCES tenants(id) ON DELETE CASCADE,

    CONSTRAINT fk_siblings_student
    FOREIGN KEY (student_id)
    REFERENCES students(id) ON DELETE CASCADE,

    CONSTRAINT fk_siblings_other
    FOREIGN KEY (sibling_id)
    REFERENCES students(id) ON DELETE CASCADE,

    CONSTRAINT chk_student_siblings_order
    CHECK (student_id < sibling_id)
    );

-- V3__student_siblings.sql
CREATE TABLE IF NOT EXISTS student_siblings (
                                                tenant_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    sibling_id VARCHAR(36) NOT NULL,
    confirmed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (student_id, sibling_id),

    INDEX idx_student_siblings_tenant (tenant_id),
    INDEX idx_student_siblings_sibling (sibling_id),

    CONSTRAINT fk_siblings_tenant
    FOREIGN KEY (tenant_id)
    REFERENCES tenants(id) ON DELETE CASCADE,

    CONSTRAINT fk_siblings_student
    FOREIGN KEY (student_id)
    REFERENCES students(id) ON DELETE CASCADE,

    CONSTRAINT fk_siblings_other
    FOREIGN KEY (sibling_id)
    REFERENCES students(id) ON DELETE CASCADE,

    CONSTRAINT chk_student_siblings_order
    CHECK (student_id < sibling_id)
    );

-- V4__password_reset_tokens.sql
CREATE TABLE IF NOT EXISTS password_reset_tokens (
    user_id VARCHAR(36) NOT NULL,
    code_hash VARCHAR(100) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id)
        REFERENCES auth_users(id) ON DELETE CASCADE
);

-- V5__principal_director.sql
ALTER TABLE tenants ADD COLUMN principal_director_id VARCHAR(36) NULL;

UPDATE tenants t
JOIN (
    SELECT tenant_id, COALESCE(MIN(CASE WHEN staff_id IS NOT NULL THEN id END), MIN(id)) AS director_id
    FROM auth_users
    WHERE role = 'DIRECTOR' AND enabled = TRUE
    GROUP BY tenant_id
) directors ON directors.tenant_id = t.id
SET t.principal_director_id = directors.director_id;

-- V6__classroom_forum_posts.sql
CREATE TABLE classroom_forum_posts (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    author_name VARCHAR(210) NOT NULL,
    kind VARCHAR(10) NOT NULL,
    title VARCHAR(150) NOT NULL,
    body TEXT NOT NULL,
    due_date DATE NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_forum_space (tenant_id, classroom_id, subject_id, academic_year, created_at)
);

-- V7__student_accounts.sql
CREATE TABLE student_accounts (
    tenant_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    auth_user_id VARCHAR(36) NULL,
    personal_email VARCHAR(190) NULL,
    PRIMARY KEY (tenant_id, student_id),
    UNIQUE KEY uq_student_account_user (auth_user_id),
    CONSTRAINT fk_student_account_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
    CONSTRAINT fk_student_account_user FOREIGN KEY (auth_user_id) REFERENCES auth_users(id) ON DELETE CASCADE
);

-- V8__campus_folders_and_submissions.sql
CREATE TABLE classroom_forum_folders (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    parent_id VARCHAR(36),
    name VARCHAR(100) NOT NULL,
    CONSTRAINT fk_forum_folder_parent FOREIGN KEY (parent_id) REFERENCES classroom_forum_folders(id),
    INDEX idx_forum_folder_space (tenant_id, classroom_id, subject_id, academic_year, parent_id)
);

ALTER TABLE classroom_forum_posts
    ADD folder_id VARCHAR(36),
    ADD resource_url VARCHAR(2048),
    ADD file_name VARCHAR(180),
    ADD file_data MEDIUMBLOB,
    ADD CONSTRAINT fk_forum_post_folder FOREIGN KEY (folder_id) REFERENCES classroom_forum_folders(id);

CREATE TABLE classroom_forum_submissions (
    post_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    body TEXT NOT NULL,
    file_name VARCHAR(180),
    file_data MEDIUMBLOB,
    submitted_at TIMESTAMP(6) NOT NULL,
    grade DECIMAL(4,2),
    feedback TEXT,
    reviewed_at TIMESTAMP(6),
    PRIMARY KEY (post_id, student_id),
    CONSTRAINT fk_forum_submission_post FOREIGN KEY (post_id) REFERENCES classroom_forum_posts(id) ON DELETE CASCADE,
    CONSTRAINT fk_forum_submission_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

-- V9__academic_calendar_and_attendance.sql
ALTER TABLE class_schedules ADD COLUMN subject_id VARCHAR(36), ADD COLUMN teacher_id VARCHAR(36);

CREATE TABLE class_schedule_exceptions (
    schedule_id VARCHAR(36) NOT NULL,
    class_date DATE NOT NULL,
    start_time TIME NULL,
    end_time TIME NULL,
    PRIMARY KEY (schedule_id, class_date),
    CONSTRAINT fk_schedule_exception FOREIGN KEY (schedule_id) REFERENCES class_schedules(id) ON DELETE CASCADE
);

CREATE TABLE attendance_policies (
    tenant_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    limit_units SMALLINT UNSIGNED NULL,
    count_excused BOOLEAN NOT NULL,
    PRIMARY KEY (tenant_id, academic_year),
    CONSTRAINT fk_attendance_policy_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

CREATE TABLE attendance_days (
    id VARCHAR(36) PRIMARY KEY,
    tenant_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    shift VARCHAR(20) NOT NULL,
    class_date DATE NOT NULL,
    revision INT NOT NULL,
    UNIQUE KEY uq_attendance_day (tenant_id, classroom_id, shift, class_date),
    INDEX idx_attendance_month (tenant_id, academic_year, class_date),
    CONSTRAINT fk_attendance_day_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

CREATE TABLE attendance_marks (
    day_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    units TINYINT UNSIGNED NOT NULL,
    excused BOOLEAN NOT NULL,
    PRIMARY KEY (day_id, student_id),
    INDEX idx_attendance_student (student_id, day_id),
    CONSTRAINT fk_attendance_marks_day FOREIGN KEY (day_id) REFERENCES attendance_days(id) ON DELETE CASCADE,
    CONSTRAINT chk_attendance_units CHECK (units IN (0, 1, 2))
);

CREATE TABLE attendance_changes (
    day_id VARCHAR(36) NOT NULL,
    revision INT NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    old_units TINYINT UNSIGNED NULL,
    old_excused BOOLEAN NULL,
    units TINYINT UNSIGNED NOT NULL,
    excused BOOLEAN NOT NULL,
    actor_email VARCHAR(190) NOT NULL,
    recorded_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (day_id, revision, student_id),
    CONSTRAINT fk_attendance_changes_day FOREIGN KEY (day_id) REFERENCES attendance_days(id) ON DELETE CASCADE
);

-- V10__gradebook_and_report_cards.sql
CREATE TABLE gradebook_periods (
    id VARCHAR(36) PRIMARY KEY,
    tenant_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    name VARCHAR(70) NOT NULL,
    starts_on DATE NOT NULL,
    ends_on DATE NOT NULL,
    UNIQUE KEY uq_gradebook_period (tenant_id, academic_year, name),
    CONSTRAINT fk_gradebook_period_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

CREATE TABLE gradebook_evaluations (
    id VARCHAR(36) PRIMARY KEY,
    period_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    shift VARCHAR(20) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    source_post_id VARCHAR(36),
    title VARCHAR(150) NOT NULL,
    assessed_on DATE NOT NULL,
    UNIQUE KEY uq_gradebook_task_shift (source_post_id, shift),
    INDEX idx_gradebook_sheet (period_id, classroom_id, shift, subject_id),
    CONSTRAINT fk_gradebook_evaluation_period FOREIGN KEY (period_id) REFERENCES gradebook_periods(id) ON DELETE CASCADE,
    CONSTRAINT fk_gradebook_evaluation_task FOREIGN KEY (source_post_id) REFERENCES classroom_forum_posts(id) ON DELETE CASCADE
);

CREATE TABLE gradebook_marks (
    evaluation_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    grade DECIMAL(4,2) NOT NULL,
    PRIMARY KEY (evaluation_id, student_id),
    CONSTRAINT chk_gradebook_mark CHECK (grade BETWEEN 0 AND 10),
    CONSTRAINT fk_gradebook_mark_evaluation FOREIGN KEY (evaluation_id) REFERENCES gradebook_evaluations(id) ON DELETE CASCADE
);

CREATE TABLE gradebook_remarks (
    period_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    shift VARCHAR(20) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    remark VARCHAR(1000) NOT NULL,
    PRIMARY KEY (period_id, classroom_id, shift, subject_id, student_id),
    CONSTRAINT fk_gradebook_remark_period FOREIGN KEY (period_id) REFERENCES gradebook_periods(id) ON DELETE CASCADE
);

CREATE TABLE report_cards (
    id VARCHAR(36) PRIMARY KEY,
    period_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    student_name VARCHAR(210) NOT NULL,
    classroom_name VARCHAR(255) NOT NULL,
    shift VARCHAR(20) NOT NULL,
    version INT NOT NULL,
    published_by VARCHAR(190) NOT NULL,
    published_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_report_card_version (period_id, student_id, version),
    INDEX idx_report_card_student (student_id, period_id),
    CONSTRAINT fk_report_card_period FOREIGN KEY (period_id) REFERENCES gradebook_periods(id) ON DELETE CASCADE
);

CREATE TABLE report_card_subjects (
    report_id VARCHAR(36) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    subject_name VARCHAR(100) NOT NULL,
    grade DECIMAL(4,2),
    graded_count INT NOT NULL,
    pending_count INT NOT NULL,
    remark VARCHAR(1000),
    PRIMARY KEY (report_id, subject_id),
    CONSTRAINT fk_report_card_subject_report FOREIGN KEY (report_id) REFERENCES report_cards(id) ON DELETE CASCADE
);

CREATE TABLE report_card_assessments (
    report_id VARCHAR(36) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    evaluation_id VARCHAR(36) NOT NULL,
    title VARCHAR(150) NOT NULL,
    assessed_on DATE NOT NULL,
    grade DECIMAL(4,2),
    PRIMARY KEY (report_id, subject_id, evaluation_id),
    CONSTRAINT fk_report_assessment_subject FOREIGN KEY (report_id, subject_id)
        REFERENCES report_card_subjects(report_id, subject_id) ON DELETE CASCADE
);

-- Datos de Jardín separados de V1.
INSERT INTO tenants (
    id, name, cue_code, education_level, slug, status,
    direccion, phone, receipt_email, fee_query_email
) VALUES (
             '88888888-4444-4444-4444-121212121212', 'Jardín Once Unidos',
             '0600123-4', 'JARDIN', 'jardin-once-unidos', 'ACTIVE',
             'Ruperto Mazpero 2550, Mar del Plata', '+54 223 472-0000',
             'administracion@onceunidos.com', 'tesoreria@onceunidos.com'
         );

INSERT INTO school_profiles (
    tenant_id, name, academic_year, cutoff_date, cue, sector, levels,
    legal_name, district, dipregep, shifts, address, city, phone, email
) VALUES (
             '88888888-4444-4444-4444-121212121212', 'Jardín Once Unidos',
             2026, '2026-06-30', '0600123-4', 'Privado', 'Nivel Inicial',
             'Asociación Civil Once Unidos', 'General Pueyrredón', '1425',
             'Mañana y Tarde', 'Ruperto Mazpero 2550', 'Mar del Plata',
             '+54 223 472-0000', 'contacto@onceunidos.edu.ar'
         );

INSERT INTO institution_classrooms_config (id, tenant_id, name, minimum_age, shift) VALUES
                                                                                        ('44444444-0000-0000-0000-000000000101','88888888-4444-4444-4444-121212121212','Maternal (1-2 años) (Mañana)',1,'MANANA'),
                                                                                        ('44444444-0000-0000-0000-000000000102','88888888-4444-4444-4444-121212121212','Maternal (1-2 años) (Tarde)',1,'TARDE'),
                                                                                        ('44444444-0000-0000-0000-000000000301','88888888-4444-4444-4444-121212121212','Primera sección (3 años) (Mañana)',3,'MANANA'),
                                                                                        ('44444444-0000-0000-0000-000000000302','88888888-4444-4444-4444-121212121212','Primera sección (3 años) (Tarde)',3,'TARDE'),
                                                                                        ('44444444-0000-0000-0000-000000000401','88888888-4444-4444-4444-121212121212','Segunda sección (4 años) (Mañana)',4,'MANANA'),
                                                                                        ('44444444-0000-0000-0000-000000000402','88888888-4444-4444-4444-121212121212','Segunda sección (4 años) (Tarde)',4,'TARDE'),
                                                                                        ('44444444-0000-0000-0000-000000000501','88888888-4444-4444-4444-121212121212','Tercera sección (5 años) (Mañana)',5,'MANANA'),
                                                                                        ('44444444-0000-0000-0000-000000000502','88888888-4444-4444-4444-121212121212','Tercera sección (5 años) (Tarde)',5,'TARDE');

INSERT INTO academic_subjects (id, tenant_id, name) VALUES
                                                        ('55555555-0000-0000-0000-000000000001','88888888-4444-4444-4444-121212121212','Educación Física'),
                                                        ('55555555-0000-0000-0000-000000000002','88888888-4444-4444-4444-121212121212','Música'),
                                                        ('55555555-0000-0000-0000-000000000003','88888888-4444-4444-4444-121212121212','Arte');

INSERT INTO institution_email_settings (tenant_id, receipt_email, fee_query_email) VALUES
    ('88888888-4444-4444-4444-121212121212','administracion@onceunidos.com','tesoreria@onceunidos.com');

-- Altas de demostración. Para una instalación completa usar educore_ejemplos.sql.
-- Si un slug ya existe, el script conserva esa escuela y su director.
-- No requiere las migraciones del campus. Las tablas base deben existir.
USE educore_ejemplos;

DROP TEMPORARY TABLE IF EXISTS seed_once_unidos;
CREATE TEMPORARY TABLE seed_once_unidos (
    tenant_id VARCHAR(36) NOT NULL,
    staff_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(36) NOT NULL,
    school_name VARCHAR(150) NOT NULL,
    slug VARCHAR(255) NOT NULL PRIMARY KEY,
    education_level VARCHAR(20) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(100) NOT NULL
);

START TRANSACTION;

INSERT INTO seed_once_unidos
SELECT UUID(), UUID(), UUID(), 'Primario Once Unidos', 'primario-once-unidos', 'PRIMARIA',
       'Lucía', 'Ferreyra', 'direccion.primaria@onceunidos.example',
       '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2'
WHERE NOT EXISTS (SELECT 1 FROM tenants WHERE slug = 'primario-once-unidos');

INSERT INTO seed_once_unidos
SELECT UUID(), UUID(), UUID(), 'Secundario Once Unidos', 'secundario-once-unidos', 'SECUNDARIA',
       'Martín', 'Quiroga', 'direccion.secundaria@onceunidos.example',
       '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2'
WHERE NOT EXISTS (SELECT 1 FROM tenants WHERE slug = 'secundario-once-unidos');

INSERT INTO tenants (id, name, slug, education_level, status)
SELECT tenant_id, school_name, slug, education_level, 'ACTIVE'
FROM seed_once_unidos;

INSERT INTO school_profiles (tenant_id, name, academic_year, cutoff_date, levels)
SELECT tenant_id, school_name, YEAR(CURRENT_DATE),
       MAKEDATE(YEAR(CURRENT_DATE), 1) + INTERVAL 5 MONTH + INTERVAL 29 DAY,
       CASE education_level WHEN 'PRIMARIA' THEN 'Nivel Primario' ELSE 'Nivel Secundario' END
FROM seed_once_unidos;

INSERT INTO institution_staff (id, tenant_id, first_name, last_name, email, password, role, hire_date, status)
SELECT staff_id, tenant_id, first_name, last_name, email, 'AUTH_USERS_MANAGED', 'DIRECTOR', CURRENT_DATE, 'ACTIVE'
FROM seed_once_unidos;

INSERT INTO auth_users (id, tenant_id, staff_id, email, password_hash, role, enabled, must_change_password)
SELECT account_id, tenant_id, staff_id, email, password_hash, 'DIRECTOR', TRUE, TRUE
FROM seed_once_unidos;

SELECT t.name AS escuela, CONCAT(s.first_name, ' ', s.last_name) AS director,
       u.email AS correo, u.must_change_password AS cambio_de_clave
FROM tenants t
JOIN auth_users u ON u.tenant_id = t.id AND u.role = 'DIRECTOR' AND u.enabled = TRUE
JOIN institution_staff s ON s.id = u.staff_id AND s.tenant_id = t.id
WHERE t.slug IN ('primario-once-unidos', 'secundario-once-unidos')
ORDER BY t.name, u.email;

COMMIT;
DROP TEMPORARY TABLE seed_once_unidos;

-- Cuentas de los ejemplos adicionales: contraseña Demo-EduCore-2026!
START TRANSACTION;
SET @demo_hash = '$2a$12$XC0TwPAdwB0SYaNpXAlQbOY.vN8dZQonNU8DY0WJD5Cpne3aoYzU2';
SET @demo_anio = YEAR(CURRENT_DATE);
SET @demo_inicio = MAKEDATE(@demo_anio, 1);
SET @demo_corte = STR_TO_DATE(CONCAT(@demo_anio, '-06-30'), '%Y-%m-%d');
SET @demo_fecha_lista = IF(
    YEAR(DATE_SUB(CURRENT_DATE, INTERVAL WEEKDAY(CURRENT_DATE) DAY)) = @demo_anio,
    DATE_SUB(CURRENT_DATE, INTERVAL WEEKDAY(CURRENT_DATE) DAY), @demo_inicio
);
SET @demo_fecha_prueba = STR_TO_DATE(CONCAT(@demo_anio, '-03-20'), '%Y-%m-%d');
SET @demo_fecha_tarea = STR_TO_DATE(CONCAT(@demo_anio, '-04-10'), '%Y-%m-%d');

SET @demo_jardin = '88888888-4444-4444-4444-121212121212';
SET @demo_director_jardin = UUID();
INSERT INTO institution_staff (id,tenant_id,first_name,last_name,email,password,role,hire_date,status)
VALUES (@demo_director_jardin,@demo_jardin,'Dirección','Jardín','direccion.jardin@onceunidos.example',
        'AUTH_USERS_MANAGED','DIRECTOR',@demo_inicio,'ACTIVE');
INSERT INTO auth_users (id,tenant_id,staff_id,email,password_hash,role,enabled,must_change_password)
VALUES (UUID(),@demo_jardin,@demo_director_jardin,'direccion.jardin@onceunidos.example',@demo_hash,'DIRECTOR',TRUE,FALSE);
UPDATE school_profiles SET academic_year=@demo_anio,cutoff_date=@demo_corte WHERE tenant_id=@demo_jardin;

CREATE TEMPORARY TABLE demo_cursos_once AS
SELECT t.id AS tenant_id, t.slug, cfg.*,
       UUID() AS room_id, UUID() AS subject_id, UUID() AS teacher_id, UUID() AS admin_id,
       UUID() AS preceptor_id, UUID() AS student_id, UUID() AS tutor_id, UUID() AS student_account_id,
       UUID() AS folder_id, UUID() AS task_id, UUID() AS attendance_id, UUID() AS period_id,
       UUID() AS exam_id, UUID() AS task_assessment_id, UUID() AS report_id
FROM tenants AS t
JOIN (
    SELECT 'PRIMARIA' AS level, 'primaria' AS prefix, '1° Grado (Mañana)' AS room_name,
           'Matemática' AS subject_name, 'Ana' AS pupil, 'Ferreyra' AS surname, '89000061' AS student_dni, 6 AS age
    UNION ALL
    SELECT 'SECUNDARIA','secundaria','1° Año (Mañana)','Lengua','Mateo','Quiroga','89000062',12
) AS cfg ON cfg.level=t.education_level
WHERE t.slug IN ('primario-once-unidos','secundario-once-unidos');

INSERT INTO institution_classrooms_config (id,tenant_id,name,minimum_age,shift)
SELECT room_id,tenant_id,room_name,age,'MANANA' FROM demo_cursos_once;

INSERT INTO academic_subjects (id,tenant_id,name)
SELECT subject_id,tenant_id,subject_name FROM demo_cursos_once;

INSERT INTO institution_staff (id,tenant_id,first_name,last_name,email,password,role,document_number,hire_date,status)
SELECT CASE roles.role WHEN 'TEACHER' THEN d.teacher_id WHEN 'ADMINISTRATIVE' THEN d.admin_id ELSE d.preceptor_id END,
       d.tenant_id,roles.first_name,roles.last_name,CONCAT(roles.email_prefix,'.',d.prefix,'@onceunidos.example'),
       'AUTH_USERS_MANAGED',roles.role,roles.dni,@demo_inicio,'ACTIVE'
FROM demo_cursos_once d
CROSS JOIN (
    SELECT 'TEACHER' AS role, 'Sofía' AS first_name, 'Luna' AS last_name, 'docente' AS email_prefix, '30100022' AS dni
    UNION ALL SELECT 'ADMINISTRATIVE','Pablo','Díaz','administracion','30100023'
    UNION ALL SELECT 'PRECEPTOR','Julieta','Vega','preceptoria','30100024'
) AS roles;

INSERT INTO auth_users (id,tenant_id,staff_id,email,password_hash,role,enabled,must_change_password)
SELECT UUID(),s.tenant_id,s.id,s.email,@demo_hash,s.role,TRUE,FALSE
FROM institution_staff s JOIN demo_cursos_once d ON d.tenant_id=s.tenant_id
WHERE s.id IN (d.teacher_id,d.admin_id,d.preceptor_id);

INSERT INTO staff_assignments (id,staff_id,tenant_id,subject,classroom,shift,is_classroomTeacher)
SELECT UUID(),teacher_id,tenant_id,subject_name,room_name,'MANANA',TRUE FROM demo_cursos_once;

INSERT INTO students (id,tenant_id,first_name,last_name,document_number,birth_date,academic_year,classroom,student_shift,status,dni_status)
SELECT student_id,tenant_id,pupil,surname,student_dni,DATE_SUB(@demo_corte, INTERVAL age YEAR),
       @demo_anio,room_name,'MANANA','ACTIVE','FISICO'
FROM demo_cursos_once;
INSERT INTO tutors (id,tenant_id,first_name,last_name,document_number,relationship,email)
SELECT tutor_id,tenant_id,'Valeria',surname,'30100041','MADRE',CONCAT('tutor.',prefix,'@onceunidos.example')
FROM demo_cursos_once;
INSERT INTO student_tutors (student_id,tutor_id,is_primary)
SELECT student_id,tutor_id,TRUE FROM demo_cursos_once;
INSERT INTO auth_users (id,tenant_id,tutor_id,email,password_hash,role,enabled,must_change_password)
SELECT UUID(),tenant_id,tutor_id,CONCAT('tutor.',prefix,'@onceunidos.example'),@demo_hash,'TUTOR',TRUE,FALSE
FROM demo_cursos_once;
INSERT INTO auth_users (id,tenant_id,email,password_hash,role,enabled,must_change_password)
SELECT student_account_id,tenant_id,CONCAT(student_account_id,'@students.invalid'),@demo_hash,'STUDENT',TRUE,FALSE
FROM demo_cursos_once;
INSERT INTO student_accounts (tenant_id,student_id,auth_user_id)
SELECT tenant_id,student_id,student_account_id FROM demo_cursos_once;

INSERT INTO institution_email_settings (tenant_id,receipt_email,fee_query_email)
SELECT tenant_id,CONCAT('comprobantes.',prefix,'@onceunidos.example'),CONCAT('tesoreria.',prefix,'@onceunidos.example')
FROM demo_cursos_once;
INSERT INTO student_fees (id,tenant_id,student_id,academic_year,month_number,fee_type,due_date,status,payment_date)
SELECT UUID(),tenant_id,student_id,@demo_anio,0,'MATRICULA',
       STR_TO_DATE(CONCAT(@demo_anio,'-02-28'),'%Y-%m-%d'),'PAID',@demo_inicio
FROM demo_cursos_once;

INSERT INTO class_schedules (id,tenant_id,classroom_id,subject,teacher_name,day_of_week,start_time,end_time,subject_id,teacher_id)
SELECT UUID(),tenant_id,room_id,subject_name,'Sofía Luna',1,'08:00','09:00',subject_id,teacher_id FROM demo_cursos_once;
INSERT INTO school_calendar_events (id,tenant_id,title,date,category,section)
SELECT UUID(),tenant_id,'Reunión con familias',DATE_ADD(CURRENT_DATE,INTERVAL 7 DAY),'REUNION','FAMILIAS'
FROM demo_cursos_once;
INSERT INTO attendance_policies (tenant_id,academic_year,limit_units,count_excused)
SELECT tenant_id,@demo_anio,40,FALSE FROM demo_cursos_once;
INSERT INTO attendance_days (id,tenant_id,classroom_id,academic_year,shift,class_date,revision)
SELECT attendance_id,tenant_id,room_id,@demo_anio,'MANANA',@demo_fecha_lista,1 FROM demo_cursos_once;
INSERT INTO attendance_marks (day_id,student_id,units,excused)
SELECT attendance_id,student_id,CASE level WHEN 'PRIMARIA' THEN 1 ELSE 2 END,FALSE FROM demo_cursos_once;
INSERT INTO attendance_changes (day_id,revision,student_id,units,excused,actor_email)
SELECT attendance_id,1,student_id,CASE level WHEN 'PRIMARIA' THEN 1 ELSE 2 END,FALSE,
       CONCAT('preceptoria.',prefix,'@onceunidos.example')
FROM demo_cursos_once;

INSERT INTO classroom_forum_folders (id,tenant_id,classroom_id,subject_id,academic_year,name)
SELECT folder_id,tenant_id,room_id,subject_id,@demo_anio,'Unidad 1' FROM demo_cursos_once;
INSERT INTO classroom_forum_posts (id,tenant_id,classroom_id,subject_id,academic_year,author_name,kind,title,body,due_date,folder_id)
SELECT task_id,tenant_id,room_id,subject_id,@demo_anio,'Sofía Luna','TASK','Trabajo de la unidad 1',
       'Resolvé las actividades de la unidad y justificá tus respuestas.',@demo_fecha_tarea,folder_id
FROM demo_cursos_once;
INSERT INTO classroom_forum_posts (id,tenant_id,classroom_id,subject_id,academic_year,author_name,kind,title,body,folder_id)
SELECT UUID(),tenant_id,room_id,subject_id,@demo_anio,'Sofía Luna','NOTICE','Bienvenida al espacio',
       'En esta carpeta vas a encontrar las tareas y avisos de la materia.',folder_id
FROM demo_cursos_once;
INSERT INTO classroom_forum_submissions (post_id,student_id,body,submitted_at,grade,feedback,reviewed_at)
SELECT task_id,student_id,'Actividades resueltas y revisadas.',@demo_fecha_tarea,9,'Buen trabajo.',@demo_fecha_tarea
FROM demo_cursos_once;

INSERT INTO gradebook_periods (id,tenant_id,academic_year,name,starts_on,ends_on)
SELECT period_id,tenant_id,@demo_anio,'Primer trimestre',STR_TO_DATE(CONCAT(@demo_anio,'-03-01'),'%Y-%m-%d'),
       STR_TO_DATE(CONCAT(@demo_anio,'-05-31'),'%Y-%m-%d')
FROM demo_cursos_once;
INSERT INTO gradebook_evaluations (id,period_id,classroom_id,shift,subject_id,title,assessed_on)
SELECT exam_id,period_id,room_id,'MANANA',subject_id,'Evaluación de la unidad',@demo_fecha_prueba FROM demo_cursos_once;
INSERT INTO gradebook_evaluations (id,period_id,classroom_id,shift,subject_id,source_post_id,title,assessed_on)
SELECT task_assessment_id,period_id,room_id,'MANANA',subject_id,task_id,'Trabajo de la unidad 1',@demo_fecha_tarea
FROM demo_cursos_once;
INSERT INTO gradebook_marks (evaluation_id,student_id,grade)
SELECT exam_id,student_id,8 FROM demo_cursos_once;
INSERT INTO gradebook_remarks (period_id,classroom_id,shift,subject_id,student_id,remark)
SELECT period_id,room_id,'MANANA',subject_id,student_id,'Buen desempeño durante el período.' FROM demo_cursos_once;
INSERT INTO report_cards (id,period_id,student_id,student_name,classroom_name,shift,version,published_by)
SELECT report_id,period_id,student_id,CONCAT(surname,', ',pupil),room_name,'MANANA',1,
       CONCAT('administracion.',prefix,'@onceunidos.example')
FROM demo_cursos_once;
INSERT INTO report_card_subjects (report_id,subject_id,subject_name,grade,graded_count,pending_count,remark)
SELECT report_id,subject_id,subject_name,8.50,2,0,'Buen desempeño durante el período.' FROM demo_cursos_once;
INSERT INTO report_card_assessments (report_id,subject_id,evaluation_id,title,assessed_on,grade)
SELECT report_id,subject_id,exam_id,'Evaluación de la unidad',@demo_fecha_prueba,8 FROM demo_cursos_once;
INSERT INTO report_card_assessments (report_id,subject_id,evaluation_id,title,assessed_on,grade)
SELECT report_id,subject_id,task_assessment_id,'Trabajo de la unidad 1',@demo_fecha_tarea,9 FROM demo_cursos_once;
COMMIT;
DROP TEMPORARY TABLE demo_cursos_once;


SET SESSION SQL_SAFE_UPDATES = @demo_safe_updates_original;

SELECT DATABASE() AS esquema_activo;
SELECT t.name AS escuela, t.education_level AS nivel, u.email AS director
FROM tenants t JOIN auth_users u ON u.tenant_id=t.id AND u.role='DIRECTOR' AND u.enabled=TRUE
ORDER BY t.name;
SELECT t.name AS escuela, s.document_number AS dni_alumno, CONCAT(s.first_name,' ',s.last_name) AS alumno
FROM students s JOIN tenants t ON t.id=s.tenant_id ORDER BY t.name;
