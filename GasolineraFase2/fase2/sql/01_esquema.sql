-- ============================================================================
-- FASE 2 - SCRIPT 01: ESQUEMA MySQL (InnoDB)
-- Partida del esquema de la Fase 1, traducido de SQLite a MySQL 8.
-- Correccion importante: precio_venta, precio_anterior/nuevo y precio_compra
-- usan DECIMAL(10,3) porque los precios de combustible tienen 3 decimales
-- (1.659). En la Fase 1 estaban como NUMERIC(10,2) y MySQL redondearia.
-- ============================================================================

SET FOREIGN_KEY_CHECKS = 0;

DROP TRIGGER IF EXISTS trg_devolucion_no_excede_linea;
DROP TRIGGER IF EXISTS trg_pago_no_excede_venta;
DROP TRIGGER IF EXISTS trg_historial_precio;
DROP PROCEDURE IF EXISTS sp_resumen_ticket;

DROP TABLE IF EXISTS incidencia;
DROP TABLE IF EXISTS devolucion;
DROP TABLE IF EXISTS pago;
DROP TABLE IF EXISTS linea_venta;
DROP TABLE IF EXISTS venta;
DROP TABLE IF EXISTS inscripcion_campana;
DROP TABLE IF EXISTS campana;
DROP TABLE IF EXISTS acuerdo_suministro;
DROP TABLE IF EXISTS proveedor;
DROP TABLE IF EXISTS historial_precio;
DROP TABLE IF EXISTS producto;
DROP TABLE IF EXISTS tarjeta_fidelizacion;
DROP TABLE IF EXISTS cliente;
DROP TABLE IF EXISTS asignacion_funcion;
DROP TABLE IF EXISTS empleado;
DROP TABLE IF EXISTS surtidor;
DROP TABLE IF EXISTS estacion;
DROP TABLE IF EXISTS configuracion_facturacion;

SET FOREIGN_KEY_CHECKS = 1;

-- 1. ESTACIONES, CONFIGURACIÓN DE FACTURACIÓN Y SURTIDORES
CREATE TABLE configuracion_facturacion (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codigo_configuracion VARCHAR(50) NOT NULL UNIQUE,
    serie_ticket VARCHAR(10) NOT NULL,
    siguiente_numero INT NOT NULL DEFAULT 1,
    texto_pie VARCHAR(255) NOT NULL,
    CONSTRAINT chk_siguiente_num CHECK (siguiente_numero >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE estacion (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codigo_interno VARCHAR(50) NOT NULL UNIQUE,
    nombre_comercial VARCHAR(150) NOT NULL,
    direccion VARCHAR(255) NOT NULL,
    telefono VARCHAR(30) NOT NULL,
    email VARCHAR(150) NOT NULL,
    fecha_apertura DATE NOT NULL,
    hora_apertura TIME NOT NULL,
    hora_cierre TIME NOT NULL,
    abierta_24h TINYINT(1) NOT NULL DEFAULT 0,
    id_configuracion INT NOT NULL UNIQUE,
    CONSTRAINT chk_abierta_24h CHECK (abierta_24h IN (0, 1)),
    CONSTRAINT fk_estacion_config
        FOREIGN KEY (id_configuracion) REFERENCES configuracion_facturacion(id)
            ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE surtidor (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codigo_equipo VARCHAR(50) NOT NULL UNIQUE,
    numero_visible INT NOT NULL,
    tipo_combustible VARCHAR(80) NOT NULL,
    estado_servicio VARCHAR(20) NOT NULL DEFAULT 'OPERATIVO',
    id_estacion INT NOT NULL,
    CONSTRAINT chk_estado_surtidor
        CHECK (estado_servicio IN ('OPERATIVO', 'AVERIADO', 'MANTENIMIENTO')),
    CONSTRAINT uq_surtidor_estacion_num UNIQUE (id_estacion, numero_visible),
    CONSTRAINT fk_surtidor_estacion
        FOREIGN KEY (id_estacion) REFERENCES estacion(id)
            ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. PERSONAL, SUPERVISIÓN Y FUNCIONES
CREATE TABLE empleado (
    id INT AUTO_INCREMENT PRIMARY KEY,
    numero_interno VARCHAR(50) NOT NULL UNIQUE,
    documento_identidad VARCHAR(30) NOT NULL UNIQUE,
    nombre VARCHAR(150) NOT NULL,
    telefono VARCHAR(30) NOT NULL,
    email VARCHAR(150) NOT NULL,
    fecha_incorporacion DATE NOT NULL,
    id_estacion INT NOT NULL,
    id_supervisor INT NULL,
    CONSTRAINT fk_empleado_estacion
        FOREIGN KEY (id_estacion) REFERENCES estacion(id)
            ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_empleado_supervisor
        FOREIGN KEY (id_supervisor) REFERENCES empleado(id)
            ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE asignacion_funcion (
    id INT AUTO_INCREMENT PRIMARY KEY,
    id_empleado INT NOT NULL,
    tipo_funcion VARCHAR(30) NOT NULL,
    fecha_inicio DATE NOT NULL,
    fecha_fin DATE NULL,
    limite_devolucion DECIMAL(10,2) NULL,
    num_acreditacion VARCHAR(50) NULL,
    caducidad_acreditacion DATE NULL,
    presupuesto_compras DECIMAL(10,2) NULL,
    nivel_autorizacion INT NULL,
    CONSTRAINT chk_tipo_funcion
        CHECK (tipo_funcion IN ('CAJERO', 'EXPENDEDOR', 'RESPONSABLE_TIENDA', 'JEFE_ESTACION')),
    CONSTRAINT chk_fechas_funcion CHECK (fecha_fin IS NULL OR fecha_fin >= fecha_inicio),
    CONSTRAINT fk_asignacion_empleado
        FOREIGN KEY (id_empleado) REFERENCES empleado(id)
            ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. CLIENTES Y TARJETAS
CREATE TABLE cliente (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codigo_cliente VARCHAR(50) NOT NULL UNIQUE,
    nombre VARCHAR(150) NOT NULL,
    telefono VARCHAR(30) NULL,
    email VARCHAR(150) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE tarjeta_fidelizacion (
    id INT AUTO_INCREMENT PRIMARY KEY,
    numero_tarjeta VARCHAR(50) NOT NULL UNIQUE,
    fecha_emision DATE NOT NULL,
    fecha_asignacion DATE NULL,
    id_cliente INT NULL UNIQUE,
    CONSTRAINT chk_fecha_tarjeta
        CHECK (fecha_asignacion IS NULL OR fecha_asignacion >= fecha_emision),
    CONSTRAINT fk_tarjeta_cliente
        FOREIGN KEY (id_cliente) REFERENCES cliente(id)
            ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. CATÁLOGO DE PRODUCTOS Y PROVEEDORES
CREATE TABLE producto (
    id INT AUTO_INCREMENT PRIMARY KEY,
    referencia_comercial VARCHAR(50) NOT NULL UNIQUE,
    descripcion VARCHAR(200) NOT NULL,
    precio_venta DECIMAL(10,3) NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'ACTIVO',
    modalidad VARCHAR(20) NOT NULL,
    formato_envase VARCHAR(100) NULL,
    precision_pesada DECIMAL(5,3) NULL,
    CONSTRAINT chk_estado_producto CHECK (estado IN ('ACTIVO', 'RETIRADO')),
    CONSTRAINT chk_precio_positivo CHECK (precio_venta > 0),
    CONSTRAINT chk_modalidad_producto CHECK (modalidad IN ('ENVASADO', 'GRANEL')),
    CONSTRAINT chk_modalidad_datos CHECK (
        (modalidad = 'ENVASADO' AND formato_envase IS NOT NULL AND precision_pesada IS NULL) OR
        (modalidad = 'GRANEL' AND precision_pesada IS NOT NULL AND precision_pesada > 0 AND formato_envase IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE historial_precio (
    id INT AUTO_INCREMENT PRIMARY KEY,
    id_producto INT NOT NULL,
    precio_anterior DECIMAL(10,3) NOT NULL,
    precio_nuevo DECIMAL(10,3) NOT NULL,
    fecha_cambio DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_historial_producto
        FOREIGN KEY (id_producto) REFERENCES producto(id)
            ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE proveedor (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codigo_interno VARCHAR(50) NOT NULL UNIQUE,
    nif VARCHAR(30) NOT NULL UNIQUE,
    razon_social VARCHAR(150) NOT NULL,
    telefono VARCHAR(30) NOT NULL,
    email VARCHAR(150) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE acuerdo_suministro (
    id INT AUTO_INCREMENT PRIMARY KEY,
    id_proveedor INT NOT NULL,
    id_producto INT NOT NULL,
    referencia_proveedor VARCHAR(50) NOT NULL,
    precio_compra DECIMAL(10,3) NOT NULL,
    plazo_entrega_dias INT NOT NULL,
    CONSTRAINT chk_precio_compra CHECK (precio_compra > 0),
    CONSTRAINT chk_plazo_entrega CHECK (plazo_entrega_dias >= 0),
    CONSTRAINT uq_proveedor_producto UNIQUE (id_proveedor, id_producto),
    CONSTRAINT fk_acuerdo_proveedor
        FOREIGN KEY (id_proveedor) REFERENCES proveedor(id)
            ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_acuerdo_producto
        FOREIGN KEY (id_producto) REFERENCES producto(id)
            ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. CAMPAÑAS PROMOCIONALES
CREATE TABLE campana (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codigo_campana VARCHAR(50) NOT NULL UNIQUE,
    nombre VARCHAR(150) NOT NULL,
    descripcion VARCHAR(255) NULL,
    fecha_inicio DATE NOT NULL,
    fecha_fin DATE NOT NULL,
    CONSTRAINT chk_fechas_campana CHECK (fecha_fin >= fecha_inicio)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE inscripcion_campana (
    id INT AUTO_INCREMENT PRIMARY KEY,
    id_cliente INT NOT NULL,
    id_campana INT NOT NULL,
    fecha_inscripcion DATE NOT NULL,
    CONSTRAINT uq_cliente_campana UNIQUE (id_cliente, id_campana),
    CONSTRAINT fk_inscripcion_cliente
        FOREIGN KEY (id_cliente) REFERENCES cliente(id)
            ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_inscripcion_campana
        FOREIGN KEY (id_campana) REFERENCES campana(id)
            ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. VENTAS, LÍNEAS, PAGOS Y DEVOLUCIONES
CREATE TABLE venta (
    id INT AUTO_INCREMENT PRIMARY KEY,
    referencia_ticket VARCHAR(50) NOT NULL UNIQUE,
    fecha_hora DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    estado VARCHAR(20) NOT NULL DEFAULT 'ABIERTA',
    id_estacion INT NOT NULL,
    id_empleado INT NOT NULL,
    id_cliente INT NULL,
    CONSTRAINT chk_estado_venta CHECK (estado IN ('ABIERTA', 'PAGADA', 'ANULADA')),
    CONSTRAINT fk_venta_estacion
        FOREIGN KEY (id_estacion) REFERENCES estacion(id)
            ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_venta_empleado
        FOREIGN KEY (id_empleado) REFERENCES empleado(id)
            ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_venta_cliente
        FOREIGN KEY (id_cliente) REFERENCES cliente(id)
            ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE linea_venta (
    id INT AUTO_INCREMENT PRIMARY KEY,
    id_venta INT NOT NULL,
    numero_orden INT NOT NULL,
    id_producto INT NOT NULL,
    cantidad DECIMAL(10,3) NOT NULL,
    precio_unitario_aplicado DECIMAL(10,3) NOT NULL,
    importe_linea DECIMAL(10,2) NOT NULL,
    CONSTRAINT chk_cantidad_positiva CHECK (cantidad > 0),
    CONSTRAINT chk_precio_linea CHECK (precio_unitario_aplicado > 0),
    CONSTRAINT chk_importe_linea CHECK (importe_linea > 0),
    CONSTRAINT uq_venta_orden UNIQUE (id_venta, numero_orden),
    CONSTRAINT fk_linea_venta
        FOREIGN KEY (id_venta) REFERENCES venta(id)
            ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_linea_producto
        FOREIGN KEY (id_producto) REFERENCES producto(id)
            ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE pago (
    id INT AUTO_INCREMENT PRIMARY KEY,
    id_venta INT NOT NULL,
    fecha_hora DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    importe DECIMAL(10,2) NOT NULL,
    medio_pago VARCHAR(20) NOT NULL,
    referencia_operacion VARCHAR(80) NULL,
    CONSTRAINT chk_importe_pago CHECK (importe > 0),
    CONSTRAINT chk_medio_pago CHECK (medio_pago IN ('EFECTIVO', 'TARJETA', 'BIZUM', 'VALE')),
    CONSTRAINT fk_pago_venta
        FOREIGN KEY (id_venta) REFERENCES venta(id)
            ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE devolucion (
    id INT AUTO_INCREMENT PRIMARY KEY,
    id_linea_venta INT NOT NULL,
    id_empleado INT NOT NULL,
    fecha_hora DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cantidad_devuelta DECIMAL(10,3) NOT NULL,
    importe_reintegrado DECIMAL(10,2) NOT NULL,
    motivo VARCHAR(255) NOT NULL,
    apta_reventa TINYINT(1) NOT NULL DEFAULT 0,
    CONSTRAINT chk_cant_devuelta CHECK (cantidad_devuelta > 0),
    CONSTRAINT chk_imp_reintegrado CHECK (importe_reintegrado > 0),
    CONSTRAINT chk_apta_reventa CHECK (apta_reventa IN (0, 1)),
    CONSTRAINT fk_devolucion_linea
        FOREIGN KEY (id_linea_venta) REFERENCES linea_venta(id)
            ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_devolucion_empleado
        FOREIGN KEY (id_empleado) REFERENCES empleado(id)
            ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. INCIDENCIAS DE TRABAJO
CREATE TABLE incidencia (
    id INT AUTO_INCREMENT PRIMARY KEY,
    referencia VARCHAR(50) NOT NULL UNIQUE,
    descripcion VARCHAR(255) NOT NULL,
    fecha_apertura DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    estado VARCHAR(20) NOT NULL DEFAULT 'ABIERTA',
    id_estacion INT NOT NULL,
    id_empleado_responsable INT NULL,
    CONSTRAINT chk_estado_incidencia
        CHECK (estado IN ('ABIERTA', 'EN_CURSO', 'RESUELTA', 'CERRADA')),
    CONSTRAINT fk_incidencia_estacion
        FOREIGN KEY (id_estacion) REFERENCES estacion(id)
            ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_incidencia_empleado
        FOREIGN KEY (id_empleado_responsable) REFERENCES empleado(id)
            ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
