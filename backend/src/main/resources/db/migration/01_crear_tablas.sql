-- Instalación de EduCore en MySQL 8. Ejecutar sobre una base vacía.
CREATE DATABASE IF NOT EXISTS educore_sge DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE educore_sge;

CREATE TABLE `tenants` (
  `id` varchar(36) NOT NULL,
  `name` varchar(150) NOT NULL,
  `cue_code` varchar(50) DEFAULT NULL,
  `education_level` varchar(20) NOT NULL DEFAULT 'JARDIN',
  `slug` varchar(255) NOT NULL,
  `status` varchar(40) NOT NULL DEFAULT 'ACTIVE',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `website_url` varchar(255) DEFAULT NULL,
  `direccion` varchar(255) DEFAULT NULL,
  `google_maps_url` varchar(255) DEFAULT NULL,
  `phone` varchar(255) DEFAULT NULL,
  `whatsapp_number` varchar(255) DEFAULT NULL,
  `social_facebook` varchar(255) DEFAULT NULL,
  `social_instagram` varchar(255) DEFAULT NULL,
  `logo_url` varchar(255) DEFAULT NULL,
  `cuit` varchar(255) DEFAULT NULL,
  `receipt_email` varchar(255) DEFAULT NULL,
  `fee_query_email` varchar(255) DEFAULT NULL,
  `principal_director_id` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenants_slug` (`slug`),
  KEY `idx_tenants_education_level` (`education_level`),
  CONSTRAINT `chk_tenants_education_level` CHECK ((`education_level` in (_utf8mb4'JARDIN',_utf8mb4'PRIMARIA',_utf8mb4'SECUNDARIA')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `school_profiles` (
  `tenant_id` varchar(36) NOT NULL,
  `name` varchar(150) NOT NULL,
  `academic_year` int NOT NULL,
  `cutoff_date` date NOT NULL,
  `cue` varchar(50) DEFAULT NULL,
  `sector` varchar(50) DEFAULT NULL,
  `levels` varchar(50) DEFAULT NULL,
  `legal_name` varchar(150) DEFAULT NULL,
  `district` varchar(100) DEFAULT NULL,
  `dipregep` varchar(50) DEFAULT NULL,
  `shifts` varchar(50) DEFAULT NULL,
  `address` varchar(150) DEFAULT NULL,
  `city` varchar(100) DEFAULT NULL,
  `phone` varchar(50) DEFAULT NULL,
  `email` varchar(150) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`tenant_id`),
  CONSTRAINT `fk_profile_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `institution_classrooms_config` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `name` varchar(255) NOT NULL,
  `minimum_age` int NOT NULL,
  `shift` varchar(20) NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_classrooms_config_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `students` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `first_name` varchar(100) NOT NULL,
  `last_name` varchar(100) NOT NULL,
  `document_number` varchar(30) NOT NULL,
  `legajo_number` varchar(50) DEFAULT NULL,
  `birth_date` date NOT NULL,
  `academic_year` int NOT NULL,
  `classroom` varchar(100) DEFAULT NULL,
  `student_shift` varchar(20) DEFAULT NULL,
  `status` varchar(20) DEFAULT 'ACTIVE',
  `dni_status` varchar(20) DEFAULT NULL,
  `cuil` varchar(15) DEFAULT NULL,
  `has_cpi` tinyint(1) DEFAULT NULL,
  `has_foreign_document` tinyint(1) DEFAULT NULL,
  `foreign_document_type` varchar(50) DEFAULT NULL,
  `foreign_document_number` varchar(50) DEFAULT NULL,
  `gender_identity` varchar(30) DEFAULT NULL,
  `birth_country` varchar(20) DEFAULT NULL,
  `nationality` varchar(100) DEFAULT NULL,
  `birth_province` varchar(100) DEFAULT NULL,
  `birth_district` varchar(100) DEFAULT NULL,
  `birth_locality` varchar(100) DEFAULT NULL,
  `address_street` varchar(255) DEFAULT NULL,
  `address_number` varchar(20) DEFAULT NULL,
  `address_floor` varchar(10) DEFAULT NULL,
  `address_tower` varchar(20) DEFAULT NULL,
  `address_apartment` varchar(10) DEFAULT NULL,
  `address_between_streets` varchar(255) DEFAULT NULL,
  `address_other_details` varchar(255) DEFAULT NULL,
  `address_district` varchar(100) DEFAULT NULL,
  `address_locality` varchar(100) DEFAULT NULL,
  `student_landline_phone` varchar(30) DEFAULT NULL,
  `student_cellphone` varchar(30) DEFAULT NULL,
  `has_siblings` tinyint(1) DEFAULT NULL,
  `sibling_count` int DEFAULT NULL,
  `siblings_in_this_school` int DEFAULT NULL,
  `speaks_other_language_at_home` tinyint(1) DEFAULT NULL,
  `indigenous_language` tinyint(1) DEFAULT NULL,
  `other_language` tinyint(1) DEFAULT NULL,
  `belongs_to_native_people` tinyint(1) DEFAULT NULL,
  `receives_auh` tinyint(1) DEFAULT NULL,
  `transportation_methods` varchar(255) DEFAULT NULL,
  `gender` varchar(255) DEFAULT NULL,
  `blood_type` varchar(255) DEFAULT NULL,
  `health_insurance` varchar(255) DEFAULT NULL,
  `allergies` varchar(255) DEFAULT NULL,
  `birth_place` varchar(255) DEFAULT NULL,
  `address` varchar(255) DEFAULT NULL,
  `contact_phone` varchar(255) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_students_tenant` (`tenant_id`),
  KEY `idx_students_document` (`document_number`),
  KEY `idx_students_classroom` (`classroom`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `tutors` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `first_name` varchar(100) NOT NULL,
  `last_name` varchar(100) NOT NULL,
  `document_number` varchar(50) NOT NULL,
  `relationship` varchar(50) NOT NULL,
  `nacionalidad` varchar(100) DEFAULT 'Argentina',
  `profesion` varchar(150) DEFAULT NULL,
  `condicion_actividad` varchar(50) DEFAULT 'Trabaja',
  `phone` varchar(50) DEFAULT NULL,
  `phone_fijo` varchar(50) DEFAULT NULL,
  `email` varchar(150) DEFAULT NULL,
  `convive` varchar(10) DEFAULT 'Sí',
  `direccion` varchar(255) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_tutors_tenant` (`tenant_id`),
  KEY `idx_tutors_dni` (`document_number`),
  CONSTRAINT `fk_tutors_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `student_tutors` (
  `student_id` varchar(36) NOT NULL,
  `tutor_id` varchar(36) NOT NULL,
  `is_primary` tinyint(1) NOT NULL DEFAULT '0',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`student_id`,`tutor_id`),
  KEY `idx_st_student` (`student_id`),
  KEY `idx_st_tutor` (`tutor_id`),
  CONSTRAINT `fk_st_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_st_tutor` FOREIGN KEY (`tutor_id`) REFERENCES `tutors` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `institution_staff` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `first_name` varchar(100) NOT NULL,
  `last_name` varchar(100) NOT NULL,
  `email` varchar(150) NOT NULL,
  `password` varchar(255) NOT NULL,
  `role` varchar(50) NOT NULL,
  `document_number` varchar(50) DEFAULT NULL,
  `phone` varchar(50) DEFAULT NULL,
  `hire_date` date NOT NULL,
  `status` varchar(50) NOT NULL DEFAULT 'ACTIVE',
  `classroom` varchar(100) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `unq_staff_email_tenant` (`email`,`tenant_id`),
  KEY `idx_staff_tenant` (`tenant_id`),
  KEY `idx_staff_role` (`role`),
  CONSTRAINT `fk_staff_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `staff_assignments` (
  `id` varchar(36) NOT NULL,
  `staff_id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `subject` varchar(100) NOT NULL,
  `classroom` varchar(100) NOT NULL,
  `shift` varchar(50) NOT NULL DEFAULT 'MANANA',
  `is_classroomTeacher` tinyint(1) NOT NULL DEFAULT '0',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_asg_staff` (`staff_id`),
  KEY `idx_asg_classroom` (`classroom`),
  KEY `idx_asg_tenant` (`tenant_id`),
  CONSTRAINT `fk_asg_staff` FOREIGN KEY (`staff_id`) REFERENCES `institution_staff` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_asg_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `institution_announcements` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `author_id` varchar(36) NOT NULL,
  `author_name` varchar(150) NOT NULL,
  `author_role` varchar(50) NOT NULL,
  `title` varchar(200) NOT NULL,
  `content` text NOT NULL,
  `category` varchar(50) NOT NULL DEFAULT 'GENERAL',
  `scope` varchar(50) NOT NULL,
  `target_classroom` varchar(100) DEFAULT NULL,
  `target_student_id` varchar(36) DEFAULT NULL,
  `media_url` varchar(500) DEFAULT NULL,
  `is_pinned` tinyint(1) NOT NULL DEFAULT '0',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_announcement_tenant` (`tenant_id`),
  KEY `idx_announcement_scope` (`scope`,`target_classroom`),
  KEY `idx_announcement_student` (`target_student_id`),
  CONSTRAINT `fk_announcement_student` FOREIGN KEY (`target_student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_announcement_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `student_authorized_pickups` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `full_name` varchar(150) NOT NULL,
  `document_number` varchar(50) NOT NULL,
  `birth_date` date NOT NULL,
  `age` int NOT NULL,
  `relationship` varchar(100) NOT NULL,
  `phone` varchar(50) NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_pickup_student` (`student_id`),
  KEY `idx_pickup_tenant` (`tenant_id`),
  CONSTRAINT `fk_pickup_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_pickup_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `student_judicial_restrictions` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `first_name` varchar(100) NOT NULL,
  `last_name` varchar(100) NOT NULL,
  `document_type` varchar(20) NOT NULL DEFAULT 'DNI',
  `document_number` varchar(50) NOT NULL,
  `description` text NOT NULL,
  `legajo_number` varchar(50) DEFAULT NULL,
  `matrix_number` varchar(50) DEFAULT NULL,
  `folio_number` varchar(50) DEFAULT NULL,
  `inscription_date` date DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_restr_student` (`student_id`),
  KEY `idx_restr_tenant` (`tenant_id`),
  CONSTRAINT `fk_restr_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_restr_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `student_fees` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `academic_year` int NOT NULL,
  `month_number` int NOT NULL,
  `status` varchar(50) NOT NULL DEFAULT 'PENDING',
  `amount` decimal(10,2) NOT NULL DEFAULT '0.00',
  `paid_at` timestamp NULL DEFAULT NULL,
  `fee_type` varchar(50) NOT NULL DEFAULT 'MENSUALIDAD',
  `due_date` date DEFAULT NULL,
  `payment_date` datetime(6) DEFAULT NULL,
  `registered_by_user_id` varchar(150) DEFAULT NULL,
  `receipt_email` varchar(150) DEFAULT NULL,
  `query_email` varchar(150) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `unq_student_fee_tenant` (`tenant_id`,`student_id`,`academic_year`,`fee_type`,`month_number`),
  KEY `idx_fees_tenant` (`tenant_id`),
  KEY `fk_fees_student` (`student_id`),
  CONSTRAINT `fk_fees_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_fees_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `student_history` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `first_name` varchar(100) NOT NULL,
  `last_name` varchar(100) NOT NULL,
  `document_number` varchar(50) NOT NULL,
  `classroom` varchar(100) DEFAULT NULL,
  `birth_date` date NOT NULL,
  `contact_phone` varchar(50) DEFAULT NULL,
  `address` varchar(255) DEFAULT NULL,
  `baja_date` date NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_student_history_tenant` (`tenant_id`),
  CONSTRAINT `fk_student_history_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `staff_history` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `first_name` varchar(100) NOT NULL,
  `last_name` varchar(100) NOT NULL,
  `email` varchar(150) NOT NULL,
  `role` varchar(50) NOT NULL,
  `hire_date` date NOT NULL,
  `baja_date` date NOT NULL,
  `classroom` varchar(100) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_staff_history_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `teacher_portfolios` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `staff_id` varchar(36) NOT NULL,
  `title` varchar(200) NOT NULL,
  `category` varchar(50) NOT NULL DEFAULT 'CURSO',
  `description` text NOT NULL,
  `media_url` varchar(500) DEFAULT NULL,
  `activity_date` date NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_portfolio_staff` (`staff_id`),
  KEY `idx_portfolio_tenant` (`tenant_id`),
  CONSTRAINT `fk_portf_staff` FOREIGN KEY (`staff_id`) REFERENCES `institution_staff` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_portf_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `academic_subjects` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `name` varchar(100) NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `unq_subject_name_tenant` (`tenant_id`,`name`),
  CONSTRAINT `fk_subject_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `school_change_tickets` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `requested_by_email` varchar(150) NOT NULL,
  `reason` text NOT NULL,
  `proposed_data_json` text NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'PENDING',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `resolved_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ticket_tenant` (`tenant_id`),
  CONSTRAINT `fk_ticket_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `institution_email_settings` (
  `tenant_id` varchar(36) NOT NULL,
  `receipt_email` varchar(150) DEFAULT NULL,
  `fee_query_email` varchar(150) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`tenant_id`),
  CONSTRAINT `fk_email_settings_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `student_medical_records` (
  `id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `obra_social` varchar(10) DEFAULT 'NO',
  `detalle_obra_social` varchar(255) DEFAULT NULL,
  `nro_afiliado` varchar(100) DEFAULT NULL,
  `asma` tinyint(1) DEFAULT '0',
  `alergia_general` tinyint(1) DEFAULT '0',
  `problemas_cardiacos` tinyint(1) DEFAULT '0',
  `diabetes` tinyint(1) DEFAULT '0',
  `presion_arterial_elevada` tinyint(1) DEFAULT '0',
  `convulsiones` tinyint(1) DEFAULT '0',
  `alteraciones_sanguineas` tinyint(1) DEFAULT '0',
  `quemaduras_severas` tinyint(1) DEFAULT '0',
  `falta_organo` tinyint(1) DEFAULT '0',
  `enfermedad_oncohematologica` tinyint(1) DEFAULT '0',
  `inmunodeficiencias` tinyint(1) DEFAULT '0',
  `fracturas_lesiones` tinyint(1) DEFAULT '0',
  `otro_problema_huesos` tinyint(1) DEFAULT '0',
  `traumatismo_craneo` tinyint(1) DEFAULT '0',
  `problemas_piel` tinyint(1) DEFAULT '0',
  `desmayos` tinyint(1) DEFAULT '0',
  `dolor_pecho` tinyint(1) DEFAULT '0',
  `mareos` tinyint(1) DEFAULT '0',
  `mayor_cansancio` tinyint(1) DEFAULT '0',
  `palpitaciones` tinyint(1) DEFAULT '0',
  `dificultad_respirar` tinyint(1) DEFAULT '0',
  `internacion_sala_comun` tinyint(1) DEFAULT '0',
  `internacion_terapia` tinyint(1) DEFAULT '0',
  `detalle_internacion` text,
  `operacion` tinyint(1) DEFAULT '0',
  `motivo_operacion` text,
  `anio_operacion` varchar(10) DEFAULT NULL,
  `alergia_medicamentos` tinyint(1) DEFAULT '0',
  `internacion_med` tinyint(1) DEFAULT '0',
  `alergia_vacunas` tinyint(1) DEFAULT '0',
  `internacion_vac` tinyint(1) DEFAULT '0',
  `alergia_alimentos` tinyint(1) DEFAULT '0',
  `internacion_alim` tinyint(1) DEFAULT '0',
  `alergia_insectos` tinyint(1) DEFAULT '0',
  `internacion_ins` tinyint(1) DEFAULT '0',
  `alergia_estacionales` tinyint(1) DEFAULT '0',
  `internacion_est` tinyint(1) DEFAULT '0',
  `alergia_otras` tinyint(1) DEFAULT '0',
  `internacion_otr` tinyint(1) DEFAULT '0',
  `disminucion_auditiva` tinyint(1) DEFAULT '0',
  `usa_audifonos` tinyint(1) DEFAULT '0',
  `disminucion_visual` tinyint(1) DEFAULT '0',
  `usa_lentes` tinyint(1) DEFAULT '0',
  `medicacion_habitual` tinyint(1) DEFAULT '0',
  `cual_medicacion` text,
  `muerte_subita_familiar` tinyint(1) DEFAULT '0',
  `diabetes_familiar` tinyint(1) DEFAULT '0',
  `problemas_cardiacos_familiar` tinyint(1) DEFAULT '0',
  `tos_cronica_familiar` tinyint(1) DEFAULT '0',
  `celiaquia_familiar` tinyint(1) DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `fk_medical_student` (`student_id`),
  CONSTRAINT `fk_medical_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `class_schedules` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `classroom_id` varchar(36) NOT NULL,
  `subject` varchar(255) NOT NULL,
  `teacher_name` varchar(255) NOT NULL,
  `day_of_week` int NOT NULL,
  `start_time` time NOT NULL,
  `end_time` time NOT NULL,
  `subject_id` varchar(36) DEFAULT NULL,
  `teacher_id` varchar(36) DEFAULT NULL,
  `valid_from` date NOT NULL,
  `valid_until` date NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_schedule_tenant_day` (`tenant_id`,`day_of_week`),
  KEY `idx_schedule_classroom` (`classroom_id`),
  CONSTRAINT `chk_class_schedule_validity` CHECK ((`valid_from` < `valid_until`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `school_calendar_events` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `title` varchar(255) NOT NULL,
  `date` date NOT NULL,
  `category` varchar(40) NOT NULL,
  `section` varchar(40) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_school_events_tenant_date` (`tenant_id`,`date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `calendar_events` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(255) NOT NULL,
  `date` date NOT NULL,
  `category` varchar(255) NOT NULL,
  `section` varchar(255) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `historial_alumnos_baja` (
  `id` varchar(255) NOT NULL,
  `first_name` varchar(255) DEFAULT NULL,
  `last_name` varchar(255) DEFAULT NULL,
  `document_number` varchar(255) DEFAULT NULL,
  `classroom` varchar(255) DEFAULT NULL,
  `birth_date` date DEFAULT NULL,
  `telefono_contacto` varchar(255) DEFAULT NULL,
  `direccion` varchar(255) DEFAULT NULL,
  `fecha_baja` date DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `historial_tutores_baja` (
  `id` varchar(255) NOT NULL,
  `first_name` varchar(255) DEFAULT NULL,
  `last_name` varchar(255) DEFAULT NULL,
  `document_number` varchar(255) DEFAULT NULL,
  `relationship` varchar(255) DEFAULT NULL,
  `phone` varchar(255) DEFAULT NULL,
  `email` varchar(255) DEFAULT NULL,
  `fecha_baja` date DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `auth_users` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `email` varchar(190) NOT NULL,
  `password_hash` varchar(100) NOT NULL,
  `role` varchar(30) NOT NULL,
  `enabled` tinyint(1) NOT NULL DEFAULT '1',
  `must_change_password` tinyint(1) NOT NULL DEFAULT '1',
  `tutor_id` varchar(36) DEFAULT NULL,
  `staff_id` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_auth_users_tenant_email` (`tenant_id`,`email`),
  UNIQUE KEY `uk_auth_users_tutor` (`tenant_id`,`tutor_id`),
  UNIQUE KEY `uk_auth_users_staff` (`tenant_id`,`staff_id`),
  KEY `fk_auth_user_tutor` (`tutor_id`),
  KEY `fk_auth_user_staff` (`staff_id`),
  CONSTRAINT `fk_auth_user_staff` FOREIGN KEY (`staff_id`) REFERENCES `institution_staff` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_auth_user_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_auth_user_tutor` FOREIGN KEY (`tutor_id`) REFERENCES `tutors` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_auth_user_identity` CHECK (((`tutor_id` is null) or (`staff_id` is null)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `auth_sessions` (
  `token_hash` varchar(64) NOT NULL,
  `user_id` varchar(36) NOT NULL,
  `account_id` varchar(36) DEFAULT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `expires_at` datetime(6) NOT NULL,
  PRIMARY KEY (`token_hash`),
  KEY `fk_auth_session_user` (`user_id`),
  KEY `idx_auth_sessions_expiry` (`expires_at`),
  CONSTRAINT `fk_auth_session_user` FOREIGN KEY (`user_id`) REFERENCES `auth_users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `student_siblings` (
  `tenant_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `sibling_id` varchar(36) NOT NULL,
  `confirmed_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`student_id`,`sibling_id`),
  KEY `idx_student_siblings_tenant` (`tenant_id`),
  KEY `idx_student_siblings_sibling` (`sibling_id`),
  CONSTRAINT `fk_siblings_other` FOREIGN KEY (`sibling_id`) REFERENCES `students` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_siblings_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_siblings_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_student_siblings_order` CHECK ((`student_id` < `sibling_id`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `password_reset_tokens` (
  `user_id` varchar(36) NOT NULL,
  `code_hash` varchar(100) NOT NULL,
  `expires_at` datetime(6) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `attempt_count` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`user_id`),
  CONSTRAINT `fk_password_reset_user` FOREIGN KEY (`user_id`) REFERENCES `auth_users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `student_accounts` (
  `tenant_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `auth_user_id` varchar(36) DEFAULT NULL,
  `personal_email` varchar(190) DEFAULT NULL,
  PRIMARY KEY (`tenant_id`,`student_id`),
  UNIQUE KEY `uq_student_account_user` (`auth_user_id`),
  KEY `fk_student_account_student` (`student_id`),
  CONSTRAINT `fk_student_account_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_student_account_user` FOREIGN KEY (`auth_user_id`) REFERENCES `auth_users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `classroom_forum_folders` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `classroom_id` varchar(36) NOT NULL,
  `subject_id` varchar(36) NOT NULL,
  `academic_year` int NOT NULL,
  `parent_id` varchar(36) DEFAULT NULL,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_forum_folder_parent` (`parent_id`),
  KEY `idx_forum_folder_space` (`tenant_id`,`classroom_id`,`subject_id`,`academic_year`,`parent_id`),
  CONSTRAINT `fk_forum_folder_parent` FOREIGN KEY (`parent_id`) REFERENCES `classroom_forum_folders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `classroom_forum_posts` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `classroom_id` varchar(36) NOT NULL,
  `subject_id` varchar(36) NOT NULL,
  `academic_year` int NOT NULL,
  `author_name` varchar(210) NOT NULL,
  `kind` varchar(10) NOT NULL,
  `title` varchar(150) NOT NULL,
  `body` text NOT NULL,
  `due_date` date DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `folder_id` varchar(36) DEFAULT NULL,
  `resource_url` varchar(2048) DEFAULT NULL,
  `file_name` varchar(180) DEFAULT NULL,
  `file_data` mediumblob,
  PRIMARY KEY (`id`),
  KEY `idx_forum_space` (`tenant_id`,`classroom_id`,`subject_id`,`academic_year`,`created_at`),
  KEY `fk_forum_post_folder` (`folder_id`),
  CONSTRAINT `fk_forum_post_folder` FOREIGN KEY (`folder_id`) REFERENCES `classroom_forum_folders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `classroom_forum_submissions` (
  `post_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `body` text NOT NULL,
  `file_name` varchar(180) DEFAULT NULL,
  `file_data` mediumblob,
  `submitted_at` timestamp(6) NOT NULL,
  `grade` decimal(4,2) DEFAULT NULL,
  `feedback` text,
  `reviewed_at` timestamp(6) NULL DEFAULT NULL,
  PRIMARY KEY (`post_id`,`student_id`),
  KEY `fk_forum_submission_student` (`student_id`),
  CONSTRAINT `fk_forum_submission_post` FOREIGN KEY (`post_id`) REFERENCES `classroom_forum_posts` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_forum_submission_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `class_schedule_exceptions` (
  `schedule_id` varchar(36) NOT NULL,
  `class_date` date NOT NULL,
  `start_time` time DEFAULT NULL,
  `end_time` time DEFAULT NULL,
  PRIMARY KEY (`schedule_id`,`class_date`),
  CONSTRAINT `fk_schedule_exception` FOREIGN KEY (`schedule_id`) REFERENCES `class_schedules` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `attendance_policies` (
  `tenant_id` varchar(36) NOT NULL,
  `academic_year` int NOT NULL,
  `limit_units` smallint unsigned DEFAULT NULL,
  `count_excused` tinyint(1) NOT NULL,
  PRIMARY KEY (`tenant_id`,`academic_year`),
  CONSTRAINT `fk_attendance_policy_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `attendance_days` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `classroom_id` varchar(36) NOT NULL,
  `academic_year` int NOT NULL,
  `shift` varchar(20) NOT NULL,
  `class_date` date NOT NULL,
  `revision` int NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_attendance_day` (`tenant_id`,`classroom_id`,`shift`,`class_date`),
  KEY `idx_attendance_month` (`tenant_id`,`academic_year`,`class_date`),
  CONSTRAINT `fk_attendance_day_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `attendance_marks` (
  `day_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `units` tinyint unsigned NOT NULL,
  `excused` tinyint(1) NOT NULL,
  PRIMARY KEY (`day_id`,`student_id`),
  KEY `idx_attendance_student` (`student_id`,`day_id`),
  CONSTRAINT `fk_attendance_marks_day` FOREIGN KEY (`day_id`) REFERENCES `attendance_days` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_attendance_units` CHECK ((`units` in (0,1,2)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `attendance_changes` (
  `day_id` varchar(36) NOT NULL,
  `revision` int NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `old_units` tinyint unsigned DEFAULT NULL,
  `old_excused` tinyint(1) DEFAULT NULL,
  `units` tinyint unsigned NOT NULL,
  `excused` tinyint(1) NOT NULL,
  `actor_email` varchar(190) NOT NULL,
  `recorded_at` timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`day_id`,`revision`,`student_id`),
  CONSTRAINT `fk_attendance_changes_day` FOREIGN KEY (`day_id`) REFERENCES `attendance_days` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `gradebook_periods` (
  `id` varchar(36) NOT NULL,
  `tenant_id` varchar(36) NOT NULL,
  `academic_year` int NOT NULL,
  `name` varchar(70) NOT NULL,
  `starts_on` date NOT NULL,
  `ends_on` date NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_gradebook_period` (`tenant_id`,`academic_year`,`name`),
  CONSTRAINT `fk_gradebook_period_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `gradebook_evaluations` (
  `id` varchar(36) NOT NULL,
  `period_id` varchar(36) NOT NULL,
  `classroom_id` varchar(36) NOT NULL,
  `shift` varchar(20) NOT NULL,
  `subject_id` varchar(36) NOT NULL,
  `source_post_id` varchar(36) DEFAULT NULL,
  `title` varchar(150) NOT NULL,
  `assessed_on` date NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_gradebook_task_shift` (`source_post_id`,`shift`),
  KEY `idx_gradebook_sheet` (`period_id`,`classroom_id`,`shift`,`subject_id`),
  CONSTRAINT `fk_gradebook_evaluation_period` FOREIGN KEY (`period_id`) REFERENCES `gradebook_periods` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_gradebook_evaluation_task` FOREIGN KEY (`source_post_id`) REFERENCES `classroom_forum_posts` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `gradebook_marks` (
  `evaluation_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `grade` decimal(4,2) NOT NULL,
  PRIMARY KEY (`evaluation_id`,`student_id`),
  CONSTRAINT `fk_gradebook_mark_evaluation` FOREIGN KEY (`evaluation_id`) REFERENCES `gradebook_evaluations` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_gradebook_mark` CHECK ((`grade` between 0 and 10))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `gradebook_remarks` (
  `period_id` varchar(36) NOT NULL,
  `classroom_id` varchar(36) NOT NULL,
  `shift` varchar(20) NOT NULL,
  `subject_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `remark` varchar(1000) NOT NULL,
  PRIMARY KEY (`period_id`,`classroom_id`,`shift`,`subject_id`,`student_id`),
  CONSTRAINT `fk_gradebook_remark_period` FOREIGN KEY (`period_id`) REFERENCES `gradebook_periods` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `report_cards` (
  `id` varchar(36) NOT NULL,
  `period_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `student_name` varchar(210) NOT NULL,
  `classroom_name` varchar(255) NOT NULL,
  `shift` varchar(20) NOT NULL,
  `version` int NOT NULL,
  `published_by` varchar(190) NOT NULL,
  `published_at` timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_report_card_version` (`period_id`,`student_id`,`version`),
  KEY `idx_report_card_student` (`student_id`,`period_id`),
  CONSTRAINT `fk_report_card_period` FOREIGN KEY (`period_id`) REFERENCES `gradebook_periods` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `report_card_subjects` (
  `report_id` varchar(36) NOT NULL,
  `subject_id` varchar(36) NOT NULL,
  `subject_name` varchar(100) NOT NULL,
  `grade` decimal(4,2) DEFAULT NULL,
  `graded_count` int NOT NULL,
  `pending_count` int NOT NULL,
  `remark` varchar(1000) DEFAULT NULL,
  PRIMARY KEY (`report_id`,`subject_id`),
  CONSTRAINT `fk_report_card_subject_report` FOREIGN KEY (`report_id`) REFERENCES `report_cards` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `report_card_assessments` (
  `report_id` varchar(36) NOT NULL,
  `subject_id` varchar(36) NOT NULL,
  `evaluation_id` varchar(36) NOT NULL,
  `title` varchar(150) NOT NULL,
  `assessed_on` date NOT NULL,
  `grade` decimal(4,2) DEFAULT NULL,
  PRIMARY KEY (`report_id`,`subject_id`,`evaluation_id`),
  CONSTRAINT `fk_report_assessment_subject` FOREIGN KEY (`report_id`, `subject_id`) REFERENCES `report_card_subjects` (`report_id`, `subject_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `academic_enrollment_history` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `classroom_id` varchar(36) NOT NULL,
  `academic_year` int NOT NULL,
  `shift` varchar(20) NOT NULL,
  `starts_on` date NOT NULL,
  `ends_before` date DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_enrollment_roster` (`tenant_id`,`classroom_id`,`academic_year`,`shift`,`starts_on`,`ends_before`),
  KEY `idx_enrollment_student` (`tenant_id`,`student_id`,`ends_before`),
  CONSTRAINT `fk_enrollment_hist_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

DELIMITER $$
CREATE PROCEDURE sync_academic_enrollment(
    IN school_id VARCHAR(36), IN pupil_id VARCHAR(36), IN room_name VARCHAR(100),
    IN school_year INT, IN school_shift VARCHAR(20), IN pupil_status VARCHAR(20))
BEGIN
    DECLARE room_id VARCHAR(36);
    DECLARE effective_date DATE;
    SET effective_date = DATE(UTC_TIMESTAMP() - INTERVAL 3 HOUR);
    SET room_id = NULL;
    IF pupil_status = 'ACTIVE' AND school_shift IN ('MANANA','TARDE') THEN
        SET room_id = (SELECT c.id FROM institution_classrooms_config c WHERE c.tenant_id=school_id
                       AND c.name=room_name AND c.shift IN (school_shift,'AMBOS')
                       ORDER BY (c.shift=school_shift) DESC,c.id LIMIT 1);
    END IF;
    UPDATE academic_enrollment_history h
    SET ends_before=GREATEST(h.starts_on,effective_date)
    WHERE h.tenant_id=school_id AND h.student_id=pupil_id AND h.ends_before IS NULL
      AND (room_id IS NULL OR h.classroom_id<>room_id OR h.academic_year<>school_year OR h.shift<>school_shift);
    IF room_id IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM academic_enrollment_history h WHERE h.tenant_id=school_id AND h.student_id=pupil_id
          AND h.ends_before IS NULL AND h.classroom_id=room_id AND h.academic_year=school_year AND h.shift=school_shift
    ) THEN
        INSERT INTO academic_enrollment_history (tenant_id,student_id,classroom_id,academic_year,shift,starts_on)
        VALUES (school_id,pupil_id,room_id,school_year,school_shift,GREATEST(effective_date,MAKEDATE(school_year,1)));
    END IF;
END$$

CREATE TRIGGER student_enrollment_after_insert AFTER INSERT ON students FOR EACH ROW
BEGIN
    CALL sync_academic_enrollment(NEW.tenant_id,NEW.id,NEW.classroom,NEW.academic_year,NEW.student_shift,NEW.status);
END$$

CREATE TRIGGER student_enrollment_after_update AFTER UPDATE ON students FOR EACH ROW
BEGIN
    IF NOT (OLD.classroom <=> NEW.classroom) OR NOT (OLD.student_shift <=> NEW.student_shift)
       OR NOT (OLD.academic_year <=> NEW.academic_year) OR NOT (OLD.status <=> NEW.status) THEN
        CALL sync_academic_enrollment(NEW.tenant_id,NEW.id,NEW.classroom,NEW.academic_year,NEW.student_shift,NEW.status);
    END IF;
END$$
DELIMITER ;

CREATE TABLE IF NOT EXISTS classroom_post_edits (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    post_id VARCHAR(36) NOT NULL,
    edited_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    editor_staff_id VARCHAR(36) NOT NULL,
    editor_name VARCHAR(220) NOT NULL,
    changes_json JSON NOT NULL,
    INDEX idx_post_edits_space (tenant_id, classroom_id, subject_id, academic_year, post_id, id)
);

-- Regularizar legajos vacíos o duplicados antes de aplicar. Nunca se inventan identificadores.
ALTER TABLE students
  MODIFY legajo_number VARCHAR(50) NOT NULL,
  ADD CONSTRAINT chk_student_legajo CHECK (CHAR_LENGTH(TRIM(legajo_number)) > 0),
  ADD UNIQUE INDEX uq_student_legajo (tenant_id, (LOWER(TRIM(legajo_number))));

CREATE TABLE institutional_audit (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 tenant_id VARCHAR(36) NOT NULL,
 actor_id VARCHAR(36) NOT NULL,
 actor_role VARCHAR(32) NOT NULL,
 operation VARCHAR(10) NOT NULL,
 route VARCHAR(255) NOT NULL,
 entity_id VARCHAR(80),
 occurred_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 INDEX audit_school (tenant_id,id)
);
CREATE TABLE notification_reads (
 tenant_id VARCHAR(36) NOT NULL, account_id VARCHAR(36) NOT NULL,
 event_id VARCHAR(120) NOT NULL, seen_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 PRIMARY KEY(tenant_id,account_id,event_id)
);
CREATE TABLE leadership_changes (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(36) NOT NULL,
 previous_id VARCHAR(36), successor_id VARCHAR(36) NOT NULL,
 changed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 INDEX leadership_school(tenant_id,id)
);

CREATE TABLE campus_drafts (
 tenant_id VARCHAR(36) NOT NULL,
 account_id VARCHAR(36) NOT NULL,
 classroom_id VARCHAR(36) NOT NULL,
 subject_id VARCHAR(36) NOT NULL,
 academic_year INT NOT NULL,
 folder VARCHAR(36) NOT NULL,
 kind VARCHAR(10) NOT NULL,
 title VARCHAR(150) NOT NULL,
 body TEXT NOT NULL,
 resource_url VARCHAR(2048) NOT NULL,
 due_date DATE,
 PRIMARY KEY(tenant_id,account_id,classroom_id,subject_id,academic_year,folder)
);

CREATE TABLE gradebook_closures (
 period_id VARCHAR(36) NOT NULL,
 classroom_id VARCHAR(36) NOT NULL,
 shift VARCHAR(20) NOT NULL,
 revision INT NOT NULL,
 closed BOOLEAN NOT NULL,
 actor VARCHAR(190) NOT NULL,
 reason VARCHAR(500) NOT NULL,
 changed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(period_id,classroom_id,shift,revision),
 CONSTRAINT fk_close_period FOREIGN KEY(period_id) REFERENCES gradebook_periods(id)
);
ALTER TABLE report_cards
 ADD COLUMN final_room_id VARCHAR(36) NULL,
 ADD COLUMN final_revision INT NULL,
 ADD INDEX ix_report_closure(period_id,final_room_id,shift,final_revision);
ALTER TABLE student_fees ADD COLUMN payment_revision BIGINT NOT NULL DEFAULT 0;
ALTER TABLE students ADD COLUMN edit_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE institution_staff ADD COLUMN edit_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE tutors ADD COLUMN edit_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE school_profiles ADD COLUMN edit_version BIGINT NOT NULL DEFAULT 0;
