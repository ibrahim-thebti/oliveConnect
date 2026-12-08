# OliveConnect 🌿
### Smart Olive Harvest Collection Management System

**Project Status:** Initial Planning – Development Not Started

## 1. Project Overview

OliveConnect is an academic project that aims to design and develop a smart management system for olive harvesting collections within an agricultural cooperative located in the Sfax region of Tunisia.

The system will provide a centralized platform to help farmers and cooperative staff manage olive groves, organize harvest collections, coordinate agricultural resources, and monitor harvesting activities.

The main goal is to improve communication, optimize resource allocation, and make olive collection management more efficient.

## 2. Project Objectives

The main objectives of OliveConnect are:

- Centralize information about olive groves and harvest collections.
- Allow farmers to register planned or urgent harvest requests.
- Report olive maturity and problems affecting groves.
- Organize collection tours according to available resources.
- Monitor harvesting progress and collected quantities.
- Manage agricultural resources such as workers, tractors, and containers.
- Facilitate communication between farmers and cooperative staff.
- Integrate XML data exchange and validation using XSD.

## 3. Planned Features

The project is expected to include the following features:

### 3.1 Harvest and Grove Management
- Register olive groves.
- Submit planned or urgent harvest requests.
- Track harvest status.
- View grove information.

### 3.2 Field Alerts Management
- Report olive maturity.
- Report weather-related problems or pests.
- Associate alerts with geographical locations.
- Track alert status.

### 3.3 Collection Planning
- Organize collection tours.
- Assign workers and agricultural equipment.
- Consider grove maturity and resource availability.
- Notify farmers about planned collections.

### 3.4 Interactive Grove Map
- Display registered olive groves.
- Show olive varieties and maturity levels.
- Display harvest statuses.

### 3.5 XML Integration
- Create and manage XML documents.
- Define XML Schema (XSD) files.
- Validate XML documents.
- Implement XML serialization and deserialization.
- Simulate XML data exchanges with external systems.

## 4. System Actors

The planned system will involve the following actors:

| Actor | Responsibility |
|---|---|
| Visitor | Browse public information and request registration |
| Farmer | Manage groves and submit harvest requests |
| Collection Manager | Validate requests and organize collection tours |
| Harvest Team Leader | Supervise harvesting operations |
| Logistics Manager | Manage workers and agricultural equipment |
| Oil Mill Manager | Receive olives and record weight and quality |
| Administrator | Manage accounts, permissions, and system settings |
| External Systems | Exchange weather, maturity, and oil mill information |

## 5. Technologies

The technology choices were made during the design phase (EA model, steps 3.1 and 3.2):

| Layer | Technology |
|---|---|
| Frontend (web app and intranet app) | **React 19**, built by **Vite** into HTML5 / CSS3 / JavaScript |
| Backend (REST services exchanging XML) | **Java 21**, **Jakarta EE 10** (Jakarta REST, CDI) on **Open Liberty** |
| XML binding | **JAXB** (classes generated from the XSD files by `xjc`) |
| XML validation | **XSD**, validated with `javax.xml.validation` |
| Database | **BaseX 13** (native XML database, XQuery, REST API) |
| Build | Maven (backend), npm (frontend) |
| UML modeling | Enterprise Architect (`docs/ea/OliveConnect.eapx`) |

See [docs/architecture.md](docs/architecture.md) for the mapping between the repository and the UML model.

## 6. Project Methodology

The project will follow the Unified Process (UP), with the following stages:

1. **Requirements Analysis:** Identify actors, use cases, requirements, and interfaces.
2. **System Analysis:** Identify analysis classes, interactions, and packages.
3. **System Design:** Create UML class diagrams, architecture, database models, and XML schemas.
4. **Implementation:** Develop the web application and XML functionalities.
5. **Testing:** Validate system functionality, XML documents, and UML/XML consistency.

## 7. Project Structure

The repository is expected to evolve into a structure similar to the following:

```text
OliveConnect/
│
├── README.md
│
├── docs/
│   ├── requirements/
│   ├── uml/
│   └── design/
│
├── frontend/
│
├── backend/
│
├── database/
│
├── xml/
│   ├── schemas/
│   └── documents/
│
└── tests/
```

This is a proposed structure and will be adjusted as development progresses.

## 8. Getting Started

Prerequisites: JDK 21, Node.js 22.12 or later (required by Vite 8), BaseX 13.

1. **Database:** follow [database/README.md](database/README.md). It covers setting the BaseX admin password, running `basex initialiser.bxs` and starting `basexhttp`.
2. **Frontend build** (the backend war serves `frontend/dist`, so build it first):
   ```powershell
   cd frontend
   npm install
   npm run build
   ```
3. **Backend** (http://localhost:9081, API under `/api`):
   ```powershell
   $env:OLIVECONNECT_BASEX_MOT_DE_PASSE = "<BaseX admin password>"
   cd backend
   .\mvnw install -DskipTests
   cd olivecollect-api
   ..\mvnw liberty:run
   ```
   Ports 9081 / 9444 avoid 9080, which some laptop audio services (Nahimic) already use.
4. **Simulated external systems** (weather service / sensors and press system, http://localhost:9090). Start them in a separate terminal; the status page lets you switch to an invalid weather document or a press outage:
   ```powershell
   java -jar backend\olivecollect-simulateurs\target\olivecollect-simulateurs.jar
   ```
   The backend reads them through `OLIVECONNECT_METEO_URL` and `OLIVECONNECT_PRESSOIR_URL` (defaults `http://localhost:9090/meteo` and `/pressoir`). They push documents back with the shared key `OLIVECONNECT_CLE_SYSTEMES`. Set `OLIVECONNECT_IMPORT_PERIODIQUE=false` to turn off the periodic import.
5. **Frontend in development** (http://localhost:5173 with hot reload, `/api` is proxied to the backend):
   ```powershell
   cd frontend
   npm run dev
   ```
6. **Applications:** web application at http://localhost:9081/, intranet at http://localhost:9081/intranet/ (local network only). Demo accounts, one per profile, are listed in [database/README.md](database/README.md).
7. **Tests:** see [tests/README.md](tests/README.md).

## Current Project Status

- Requirements, analysis and design are modeled in Enterprise Architect.
- Increment 1, the technical foundation, is done. It covers every layer, from the React login screen through the REST service and XSD validation to the BaseX database, with UC24 "S'authentifier".
- Increment 2 implements every use case: screens E01 to E25 for the six profiles, and the intranet data-entry application. The flows were checked end to end: declaration, validation, planning, resource assignment, field progress, press reception, dashboard, alerts, accounts, settings and XML exchanges, including an invalid document and a press outage. Implementation decisions and hypotheses are listed in [docs/architecture.md](docs/architecture.md).

## 9. Future Goals

The next steps will be to:

- Identify and document all use cases.
- Create the global UML use case diagram.
- Define the functional priorities and technical risks.
- Prepare textual use case descriptions.
- Design the initial user interface mockups.
- Develop the analysis and design models.
- Implement the application and XML functionalities.

---

**OliveConnect – Smart Management for Olive Harvesting**

*Academic Project – Advanced Design Methodology & XML*  
*Academic Year : 2026 – 2027*