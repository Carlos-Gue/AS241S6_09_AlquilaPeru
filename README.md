# AlquilaPeru — DApp de Gestión de Inmuebles On-Chain

> Plataforma descentralizada para la gestión de propiedades, contratos y pagos de alquiler, con integración blockchain (Web3) y persistencia en MongoDB Atlas.

---

## Índice

1. [Descripción del proyecto](#descripción-del-proyecto)
2. [Tecnologías utilizadas](#tecnologías-utilizadas)
3. [Arquitectura general](#arquitectura-general)
4. [Estructura del repositorio](#estructura-del-repositorio)
5. [Módulos del Frontend](#módulos-del-frontend)
6. [Módulos del Backend](#módulos-del-backend)
7. [Requisitos previos](#requisitos-previos)
8. [Ejecución local — sin Docker](#ejecución-local--sin-docker)
9. [Ejecución local — con Docker](#ejecución-local--con-docker)
10. [Despliegue en la nube (Render)](#despliegue-en-la-nube-render)
11. [Variables de entorno](#variables-de-entorno)
12. [Imágenes Docker publicadas](#imágenes-docker-publicadas)

---

## Descripción del proyecto

**AlquilaPeru** es una aplicación web descentralizada (DApp) orientada a propietarios de inmuebles en Perú. Permite gestionar el ciclo completo de un alquiler:

- **Registro de propiedades** con galería de imágenes, características técnicas (habitaciones, baños, estacionamientos) y amenidades.
- **Contratos on-chain** con hash verificable en blockchain, cronograma de pagos mensual autogenerado, depósito de garantía y firma digital con MetaMask.
- **Gestión de pagos** con registro on-chain de cada cobro, enlace al explorador de bloques y seguimiento del estado (Pendiente / Pagado / Vencido).
- **Perfil de usuario** vinculado a la wallet, con avatar, teléfono y preferencias de notificaciones.
- **Panel de control** con KPIs en tiempo real (propiedades, contratos, ingresos en USDC, ocupabilidad) y actividad reciente.
- **Conexión Web3** con MetaMask y PaliWallet, soporte multi-red (Ethereum, Polygon, Sepolia, Hoodi, BNB Chain), historial de transacciones y envío ETH entre wallets.

Todos los datos de negocio se persisten en **MongoDB Atlas**. Las operaciones blockchain se ejecutan directamente desde el navegador usando **ethers.js**.

---

## Tecnologías utilizadas

### Frontend
| Tecnología | Versión | Uso |
|------------|---------|-----|
| Svelte | 5.x | Framework UI reactivo |
| Vite | 8.x | Bundler y dev server |
| ethers.js | 6.x | Interacción con blockchain |
| svelte-spa-router | 4.x | Enrutamiento SPA |
| Nginx | alpine | Servidor estático en producción |

### Backend
| Tecnología | Versión | Uso |
|------------|---------|-----|
| Java | 21 (LTS) | Lenguaje principal |
| Spring Boot | 3.3.5 | Framework REST API |
| Spring Data MongoDB | 3.3.5 | ORM para MongoDB |
| Lombok | — | Reducción de boilerplate |
| Maven | 3.9.x | Gestión de dependencias |

### Infraestructura
| Herramienta | Uso |
|-------------|-----|
| MongoDB Atlas | Base de datos cloud (cluster en AWS São Paulo) |
| Docker | Contenedorización de backend y frontend |
| Docker Hub | Registro de imágenes |
| Render | Plataforma de despliegue cloud (Free tier) |

---

## Arquitectura general

```
┌─────────────────────────────────────────────────────────┐
│                      USUARIO                            │
│              MetaMask / PaliWallet                      │
└──────────────────────┬──────────────────────────────────┘
                       │ HTTPS
┌──────────────────────▼──────────────────────────────────┐
│           FRONTEND — Svelte + Vite + Nginx              │
│         https://alquilaperu-frontend.onrender.com       │
│                                                         │
│  ┌─────────┐ ┌────────────┐ ┌──────────┐ ┌─────────┐  │
│  │  Panel  │ │Propiedades │ │Contratos │ │  Pagos  │  │
│  └─────────┘ └────────────┘ └──────────┘ └─────────┘  │
└──────────────────────┬──────────────────────────────────┘
                       │ REST API (JSON)
┌──────────────────────▼──────────────────────────────────┐
│           BACKEND — Spring Boot 3 (Java 21)             │
│        https://alquilaperu-backend-latest.onrender.com  │
│                                                         │
│  /api/profiles  /api/properties  /api/contracts         │
│  /api/payments                                          │
└──────────────────────┬──────────────────────────────────┘
                       │ MongoDB Driver (TLS)
┌──────────────────────▼──────────────────────────────────┐
│              MONGODB ATLAS — cluster0                   │
│         db_alquilaperu                                  │
│  ┌──────────┐ ┌────────────┐ ┌───────────┐ ┌────────┐  │
│  │ profile  │ │ properties │ │ contracts │ │payments│  │
│  └──────────┘ └────────────┘ └───────────┘ └────────┘  │
└─────────────────────────────────────────────────────────┘
```

---

## Estructura del repositorio

```
AS241S6_09_AlquilaPeru/
│
├── Frontend/                          # Aplicación Svelte
│   ├── src/
│   │   ├── lib/
│   │   │   ├── dashboard/             # Componentes del dashboard
│   │   │   │   ├── DashboardPanel.svelte
│   │   │   │   ├── DashboardPerfil.svelte
│   │   │   │   ├── DashboardPropiedades.svelte
│   │   │   │   ├── DashboardContratos.svelte
│   │   │   │   ├── DashboardPagos.svelte
│   │   │   │   ├── DashboardTransacciones.svelte
│   │   │   │   ├── DashboardSaldo.svelte
│   │   │   │   └── DashboardRedes.svelte
│   │   │   ├── services/
│   │   │   │   └── backendApi.js      # Capa de llamadas HTTP al backend
│   │   │   └── stores/
│   │   │       ├── wallet.js          # Estado global de la wallet Web3
│   │   │       └── config.js          # URLs de exploradores por red
│   │   └── pages/
│   │       ├── Home.svelte            # Página de conexión de wallet
│   │       └── Dashboard.svelte       # Layout principal con sidebar
│   ├── .env                           # Variables para desarrollo local
│   ├── .env.production                # Variables para producción (Render)
│   ├── Dockerfile                     # Build multi-stage Node→Nginx
│   ├── docker-compose.yml             # Orquestación local (frontend + backend)
│   └── nginx.conf                     # Configuración Nginx para SPA
│
├── Backend/                           # API Spring Boot
│   ├── src/main/java/com/alquilaperu/backend/
│   │   ├── model/                     # Documentos MongoDB
│   │   │   ├── Profile.java
│   │   │   ├── Property.java
│   │   │   ├── Contract.java
│   │   │   └── Payment.java
│   │   ├── repository/                # Interfaces MongoRepository
│   │   ├── service/                   # Lógica de negocio
│   │   ├── controller/                # Endpoints REST
│   │   └── config/
│   │       └── CorsConfig.java        # Configuración CORS
│   ├── src/main/resources/
│   │   └── application.yaml           # Configuración Spring Boot
│   ├── Dockerfile                     # Build multi-stage Maven→JRE
│   ├── docker-compose.yml             # Orquestación solo backend
│   └── pom.xml
│
└── README.md
```

---

## Módulos del Frontend

### Panel (`DashboardPanel`)
Centro de control principal. Muestra:
- **KPIs en tiempo real** desde MongoDB: propiedades activas, contratos vigentes, ingresos cobrados en USDC y porcentaje de ocupabilidad.
- **Accesos rápidos** a las acciones principales (registrar propiedad, nuevo contrato, cobrar pago, nueva TX).
- **Actividad reciente**: pagos pendientes y contratos sin firmar.
- **Saldos multi-red** consultados en tiempo real por RPC público.
- **Historial de transacciones** locales.

### Perfil (`DashboardPerfil`)
- Datos personales vinculados a la wallet (nombre, rol, biografía, teléfono, ubicación, email).
- Avatar con preview por URL directa.
- Links a redes sociales (GitHub, LinkedIn, YouTube, Web).
- Toggles de preferencias de notificaciones (Email / On-Chain).
- Badge de cuenta verificada.
- Información de la wallet conectada y enlace al explorador de bloques.

### Propiedades (`DashboardPropiedades`)
- Registro de inmuebles con: título, distrito, tipo, modalidad (Alquiler/Compraventa), precio en USDC, depósito de garantía.
- **Características técnicas**: habitaciones, baños, estacionamientos, piso.
- **Amenidades** seleccionables (16 opciones: Amoblado, Piscina, Seguridad 24/7, etc.).
- **Galería de imágenes** por URLs (múltiples, con portada automática).
- **Modal de detalle completo** con galería navegable, todas las características, amenidades y datos económicos.
- Cambio de estado cíclico: Disponible → Alquilado → Vendido.
- Filtros por estado y contador de propiedades.

### Contratos (`DashboardContratos`)
- Registro de contratos con: propiedad, propietario, inquilino, wallet del inquilino, tipo (Alquiler/Compraventa), fechas, monto, depósito de garantía y URL del documento PDF/IPFS.
- **Cronograma de pagos autogenerado** por el backend (cuotas mensuales con fecha de vencimiento y estado PENDING/PAID).
- Barra de progreso de cuotas pagadas.
- **Estado del contrato**: PENDING_SIGNATURE → ACTIVE → TERMINATED / CANCELLED.
- **Estado de firma individual** por parte (Propietario firmado / Inquilino pendiente).
- Wallets de las partes con botón de copia.
- Hash on-chain con código QR para verificación.
- **Botón de firma digital** con MetaMask (`personal_sign`).

### Pagos (`DashboardPagos`)
- Lista de pagos generados automáticamente desde los contratos de alquiler.
- KPIs: total cobrado, por cobrar, vencido y comisión de plataforma.
- **Botón Cobrar**: ejecuta una transacción on-chain de registro (0 ETH con data del ID del pago) en la red conectada.
- Hash de TX enlazado al explorador de bloques tras el cobro.
- Filtros funcionales: Todos / Pendientes / Vencidos / Pagados.
- Nombre completo de la propiedad con tooltip.

### Transacciones (`DashboardTransacciones`)
- Envío de ETH/MATIC entre wallets con validación de dirección.
- Historial de transacciones consultado por RPC en tiempo real.
- Enlace a explorador de bloques por cada TX.

---

## Módulos del Backend

### API REST — Base URL: `/api`

| Endpoint | Método | Descripción |
|----------|--------|-------------|
| `/api/profiles/{wallet}` | GET | Obtiene el perfil de una wallet |
| `/api/profiles/{wallet}` | PUT | Crea o actualiza el perfil |
| `/api/properties?wallet=` | GET | Lista propiedades de una wallet |
| `/api/properties` | POST | Registra una nueva propiedad |
| `/api/properties/{id}/status` | PATCH | Cambia el estado de una propiedad |
| `/api/properties/{id}` | DELETE | Elimina una propiedad |
| `/api/contracts?wallet=` | GET | Lista contratos de una wallet |
| `/api/contracts` | POST | Registra un contrato y genera cronograma |
| `/api/payments?wallet=` | GET | Lista pagos de una wallet |
| `/api/payments` | POST | Crea un pago |
| `/api/payments/{id}/status` | PATCH | Actualiza estado del pago (paid/overdue) |

### Modelos MongoDB

**Profile** — colección `profile`
```
walletAddress, name, role, bio, location, email, phoneNumber,
avatarUrl, github, linkedin, youtube, website,
isVerified, notifications{ email, onChain }
```

**Property** — colección `properties`
```
propertyId, title, district, type, status, price, priceUsd,
owner, area, walletAddress, images[], image,
features{ bedrooms, bathrooms, parkingSpaces, floor },
amenities[], securityDeposit
```

**Contract** — colección `contracts`
```
contractId, property, propertyLabel, owner, walletAddress,
counterparty, tenantWallet, type, status,
start, end, due, amount, amountNum, depositAmount,
hash, network, contractFileUrl,
paymentSchedule[{ installment, dueDate, amount, status, paymentId }]
```

**Payment** — colección `payments`
```
paymentId, property, from, due, amount, status,
network, txHash, contractId, walletAddress
```

---

## Requisitos previos

### Para ejecutar sin Docker

#### Backend
- **Java 21** (LTS) — obligatorio, Spring Boot 3.3.5 requiere Java 17 mínimo, se recomienda 21.
  - Descarga: https://adoptium.net/temurin/releases/?version=21
  - Verificar: `java -version` → debe mostrar `openjdk 21`
- **Maven 3.9+** (o usar el wrapper `mvnw` incluido, no requiere instalación)
  - Verificar: `mvn -version`

#### Frontend
- **Node.js 18+** (se recomienda 20 LTS)
  - Descarga: https://nodejs.org
  - Verificar: `node --version` → debe mostrar `v18.x` o superior
- **npm 9+** (viene incluido con Node.js)

#### Base de datos
- Cuenta en **MongoDB Atlas** con un cluster activo.
- La cadena de conexión configurada en las variables de entorno del backend.

### Para ejecutar con Docker
- **Docker Desktop 24+**
  - Descarga: https://www.docker.com/products/docker-desktop
  - Verificar: `docker --version`
- **Docker Compose** (incluido en Docker Desktop)
  - Verificar: `docker compose version`

> No necesitas Java ni Node.js si usas Docker.

---

## Ejecución local — sin Docker

### 1. Clonar el repositorio

```bash
git clone https://github.com/vallegrande/AS241S6_09_AlquilaPeru.git
cd AS241S6_09_AlquilaPeru
```

### 2. Configurar y arrancar el Backend

```bash
cd Backend
```

Edita `src/main/resources/application.yaml` y reemplaza la contraseña de MongoDB:

```yaml
spring:
  data:
    mongodb:
      uri: mongodb+srv://canete_user:TU_PASSWORD@cluster0.os5gadq.mongodb.net/db_alquilaperu
```

Compila y arranca:

```bash
# En Windows (PowerShell)
.\mvnw.cmd spring-boot:run

# En Linux / macOS
./mvnw spring-boot:run
```

El backend estará disponible en: **http://localhost:8080**

Verifica que funciona:
```bash
curl http://localhost:8080/api/properties?wallet=0xtest
# Debe retornar: []
```

### 3. Configurar y arrancar el Frontend

Abre una **nueva terminal**:

```bash
cd Frontend
```

Crea el archivo `.env` (ya existe en el repo, verificar que tenga):
```env
VITE_API_URL=http://localhost:8080
```

Instala dependencias y arranca:
```bash
npm install
npm run dev
```

El frontend estará disponible en: **http://localhost:5173** (o 5174 si el puerto está ocupado)

---

## Ejecución local — con Docker

### Opción A — Solo el Backend

```bash
cd Backend
docker compose up
```

La API estará en: **http://localhost:8080/api**

### Opción B — Frontend + Backend juntos

```bash
cd Frontend
docker compose up
```

| Servicio | URL local |
|----------|-----------|
| Frontend | http://localhost:3000 |
| Backend  | http://localhost:8080/api |

### Reconstruir tras cambios en el código

```bash
# Backend
cd Backend
docker compose up --build

# Frontend (con la URL del backend local)
cd Frontend
docker build --build-arg VITE_API_URL=http://localhost:8080 -t carlosguerrero11/alquilaperu-frontend:latest .
docker compose up
```

### Detener los contenedores

```bash
docker compose down
```

---

## Despliegue en la nube (Render)

Las imágenes están publicadas en Docker Hub y listas para desplegar.

### URLs en producción

| Servicio | URL |
|----------|-----|
| **Backend** | https://alquilaperu-backend-latest.onrender.com |
| **Frontend** | https://alquilaperu-frontend.onrender.com *(pendiente de despliegue)* |

### Desplegar el Backend en Render

1. Render → **New → Web Service**
2. Seleccionar **"Deploy an existing image from a registry"**
3. Image URL: `carlosguerrero11/alquilaperu-backend:latest`
4. Name: `alquilaperu-backend`
5. Port: `8080`
6. Variables de entorno:

| Key | Value |
|-----|-------|
| `MONGODB_URI` | `mongodb+srv://canete_user:PASSWORD@cluster0.os5gadq.mongodb.net/db_alquilaperu?retryWrites=true&w=majority` |
| `PORT` | `8080` |
| `CORS_ALLOWED_ORIGINS` | `*` |

### Desplegar el Frontend en Render

1. Render → **New → Web Service**
2. Seleccionar **"Deploy an existing image from a registry"**
3. Image URL: `carlosguerrero11/alquilaperu-frontend:latest`
4. Name: `alquilaperu-frontend`
5. Port: `80`
6. No requiere variables de entorno adicionales (la URL del backend está compilada en la imagen)

> **Nota:** En el plan gratuito de Render los servicios se duermen tras 15 minutos de inactividad. La primera request después del sueño puede tardar hasta 50 segundos. Esto es normal en el tier gratuito.

---

## Variables de entorno

### Backend (`application.yaml` o variables de entorno del sistema)

| Variable | Descripción | Ejemplo |
|----------|-------------|---------|
| `MONGODB_URI` | URI de conexión a MongoDB Atlas | `mongodb+srv://user:pass@cluster...` |
| `PORT` | Puerto del servidor HTTP | `8080` |
| `CORS_ALLOWED_ORIGINS` | Orígenes permitidos para CORS | `*` o `https://tu-frontend.onrender.com` |

### Frontend (`.env` o build arg de Docker)

| Variable | Descripción | Ejemplo |
|----------|-------------|---------|
| `VITE_API_URL` | URL base del backend | `http://localhost:8080` |

---

## Imágenes Docker publicadas

| Imagen | Tag | Tamaño | Descripción |
|--------|-----|--------|-------------|
| `carlosguerrero11/alquilaperu-backend` | `latest` | ~339 MB | Spring Boot 3.3.5 + Java 21 JRE |
| `carlosguerrero11/alquilaperu-frontend` | `latest` | ~95 MB | Svelte compilado + Nginx Alpine |

```bash
# Descargar las imágenes
docker pull carlosguerrero11/alquilaperu-backend:latest
docker pull carlosguerrero11/alquilaperu-frontend:latest
```

---

## Equipo

Proyecto desarrollado para el curso **Sistemas Distribuidos** — Instituto Valle Grande  
Sección: AS241S6 · Grupo 09

---

*Content was rephrased for compliance with licensing restrictions*
