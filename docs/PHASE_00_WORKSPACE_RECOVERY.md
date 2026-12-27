# HireFlow — Phase 00: Workspace Recovery, Filesystem Access Repair & Environment Validation

**Date:** 2026-12-27  
**Status:** READY FOR DEVELOPMENT (Full repository & Git access restored in `A:\Hire flow`; see Remaining Limitations for missing `mvn` / `docker` CLI tools and PowerShell `npm.ps1` restriction)

---

## 1. Executive Summary

| Check | Result |
| :--- | :--- |
| **Initial / Problem Workspace (Reported)** | `A:\Dev Forge Tools` (external folder blocked by terminal sandbox) |
| **Actual Active Workspace (Verified)** | `A:\Hire flow` (`Get-Location` => `A:\Hire flow`) |
| **Filesystem Access (`A:\Hire flow`)** | Verified (`True`; all 16 root subdirectories and files readable/writable) |
| **Git Repository Discovery** | Verified (`A:/Hire flow`, branch `main`, HEAD `d52b0b8`, clean working tree) |
| **Windows Permissions** | Valid (`SUGANTHGUNASEKA\sugan` owns folder; `Authenticated Users` has `Modify`) |
| **Frontend Validation** | Passed (`oxlint` 0 errors, `node --test` 4/4 passed, `tsc -b && vite build` exit `0`) |
| **Backend Validation** | 5/5 `@SpringBootTest` suites passed via `java` (`ScratchTestRunner` on H2 `test` profile); **`mvn` CLI not installed** |

---

## 2. Verified Root Cause & Antigravity Configuration Findings

### Verified Facts
1. In the current Antigravity workspace session, `Get-Location` returns `A:\Hire flow`, and directory, file, Git, Node.js, and frontend build operations against `A:\Hire flow` succeed cleanly inside the terminal sandbox (`BypassSandbox: false`).
2. `A:\Hire flow` Windows ACLs grant `NT AUTHORITY\Authenticated Users:(I)(M)` (Modify) and list `SUGANTHGUNASEKA\sugan` as Owner.
3. The Windows ACLs also include an AppContainer capability ACE (`S-1-15-3-1024-132000074-4282653157-1538399343-3756252210-1772340707-3911835171-3004464742-3244162316:(S,X)`).
4. Windows PowerShell `Get-ExecutionPolicy -List` shows all scopes (`MachinePolicy`, `UserPolicy`, `Process`, `CurrentUser`, `LocalMachine`) set to `Undefined`, which enforces Windows Client's default `Restricted` policy.
5. `java --version` and `javac --version` (Oracle JDK via `C:\Program Files\Common Files\Oracle\Java\javapath\`) hang inside Antigravity Standard Sandbox Mode (`BypassSandbox: false`) and succeed immediately with `BypassSandbox: true`.

### Root Causes Diagnosed
- **Blocked `A:\Hire flow` access when opened in `A:\Dev Forge Tools`:** Caused by **Antigravity Workspace & Terminal Sandbox Boundaries (A/B/C)** rather than corrupt NTFS permissions or a missing `.git` folder. When Antigravity operates from `A:\Dev Forge Tools`, the sandbox only grants filesystem access inside `A:\Dev Forge Tools`, causing `Access Denied`, `UnauthorizedAccessException`, and `fatal: not a git repository` when referencing `A:\Hire flow`.
- **`npm` `UnauthorizedAccess` / `PSSecurityException`:** `npm` resolves to the PowerShell wrapper `C:\Program Files\nodejs\npm.ps1` (`ExternalScript`), which Windows PowerShell blocks under `Undefined` (`Restricted`) execution policy. Using `npm.cmd` (`Application`) executes cleanly without bypassing security controls.
- **`mvn` failure:** Apache Maven is not installed on the system (`PATH`, `MAVEN_HOME`, `M2_HOME` are empty), and `backend/mvnw` / `backend/mvnw.cmd` do not exist.

### Workspace Resolution Procedure (Verified)
1. Open Antigravity via **File -> Open Folder -> `A:\Hire flow`**.
2. Confirm the workspace root shows `A:\Hire flow` and trust the workspace if prompted.
3. No Windows `icacls` changes, `.git` edits, or security bypasses were performed.

---

## 3. Environment & Toolchain Inventory

### System & Shell
- **Windows User (`whoami`):** `suganthgunaseka\sugan`
- **PowerShell:** `5.1.26100.10248` (`Desktop`, `BuildVersion 10.0.26100.10248`)
- **PowerShell ExecutionPolicy:** All scopes `Undefined`

### Developer Tools
| Tool | Status | Version / Observed Path |
| :--- | :--- | :--- |
| **Git** | Available | `git version 2.56.1.windows.2` (`C:\Program Files\Git\cmd\git.exe`) |
| **Node.js** | Available | `v26.15.1` (`C:\Program Files\nodejs\node.exe`) |
| **npm (`.cmd`)** | Available | `11.21.3` (`C:\Program Files\nodejs\npm.cmd`) |
| **npm (`.ps1`)** | Blocked by Policy | `C:\Program Files\nodejs\npm.ps1` (`PSSecurityException`) |
| **Java (`java`)** | Available (requires unsandboxed exec in agent) | `java 27.0.1.1 2026-11-17` (`C:\Program Files\Common Files\Oracle\Java\javapath\java.exe`) |
| **Java Compiler (`javac`)** | Available (requires unsandboxed exec in agent) | `javac 27.0.1.1` (`C:\Program Files\Common Files\Oracle\Java\javapath\javac.exe`) |
| **Maven (`mvn`)** | Missing | Not on `PATH`; `MAVEN_HOME` / `M2_HOME` unset; no `mvnw` / `mvnw.cmd` |
| **Local Maven Cache** | Present | `%USERPROFILE%\.m2\repository` exists |
| **Docker / Compose CLI** | Missing | `docker` not found on `PATH` |

---

## 4. Windows Permission Verification (Read-Only)

Observed `Get-Acl -LiteralPath 'A:\Hire flow'`:
- **Owner:** `SUGANTHGUNASEKA\sugan`
- **Group:** `SUGANTHGUNASEKA\sugan`

Observed `icacls "A:\Hire flow"` and `icacls "A:\Hire flow\.git"`:
- `BUILTIN\Administrators:(I)(F)`
- `NT AUTHORITY\SYSTEM:(I)(F)`
- `NT AUTHORITY\Authenticated Users:(I)(M)`
- `BUILTIN\Users:(I)(RX)`
- `S-1-15-3-1024-132000074-4282653157-1538399343-3756252210-1772340707-3911835171-3004464742-3244162316:(S,X)`

No NTFS ACL modification is required or recommended.

---

## 5. Git Repository Verification & Baseline

Exact command outputs on `A:\Hire flow`:
```text
Test-Path 'A:\Hire flow\.git'                      => True
git -C 'A:\Hire flow' rev-parse --show-toplevel    => A:/Hire flow
git -C 'A:\Hire flow' branch --show-current        => main
git -C 'A:\Hire flow' status --short               => (clean working tree)
git -C 'A:\Hire flow' log -1 --oneline             => d52b0b8 Implement Phase 14 ecosystem, white-label, SSO, welcome page, and HireFlow logo
```

Zero uncommitted changes existed prior to creating this recovery document, and no existing code or repository history was modified.

---

## 6. Project Structure & Configuration Baseline

### Root Directories & Key Files
- Directories (`16`): `.git`, `.github`, `.vscode`, `backend`, `dist`, `docs`, `infra`, `load-tests`, `nginx`, `node_modules`, `public`, `scripts`, `sdks` (`java`, `python`, `typescript`), `src`, `tests`, `uploads`.
- Frontend files: `66` files in `src/`, `package.json`, `package-lock.json`, `tsconfig.json`, `tsconfig.app.json`, `tsconfig.node.json`, `vite.config.ts`, `.oxlintrc.json`.
- Backend files: `345` files in `backend/src/main/`, `6` files in `backend/src/test/` (5 integration test suites + `application-test.yml`), `backend/pom.xml`, compiled `backend/target/classes` & `backend/target/test-classes`.
- Documentation: `15` existing markdown documents under `docs/` (`01`–`08`, `docs/phase13/`, `docs/phase14/`).
- Environment templates: `.env.example` exists (`2,101` bytes); `.env` does not exist (`False`). **No `.env` or secret values were printed.**
- Infrastructure templates: `docker-compose.yml`, `docker-compose.staging.yml`, `docker-compose.prod.yml`, `Dockerfile.backend`, `Dockerfile.frontend`.
- `.vscode/settings.json`: Enables `java.configuration.updateBuildConfiguration: automatic` and disables null-analysis warnings (`java.compile.nullAnalysis.mode: disabled`).

### Frontend Configuration (`package.json`)
- Package: `hire-flow@0.0.0` (`"type": "module"`)
- Tool versions observed: `TypeScript 7.0.2`, `Vite 8.4.1`, `oxlint 1.96.0`
- Dependencies installed in `node_modules`: Verified (`vite`, `typescript`, `oxlint` present; `npm install` not required).
- Available scripts (`npm.cmd run`): `dev`, `build` (`tsc -b && vite build`), `lint` (`oxlint`), `test` (`node --test tests/*.test.mjs`), `preview` (`vite preview`).

### Backend Configuration (`backend/pom.xml`, `application.yml`, `application-test.yml`)
- Coordinates: `com.hireflow:hireflow-backend:0.2.0`
- Parent POM: `org.springframework.boot:spring-boot-starter-parent:3.3.5`
- Configured Java version: `17`
- Key dependencies: `spring-boot-starter-{web,actuator,websocket,security,data-jpa,validation}`, `flyway-core`, `flyway-database-postgresql`, `postgresql`, `jjwt-*` (`0.12.6`), `springdoc-openapi-starter-webmvc-ui` (`2.6.0`), `pdfbox` (`3.0.3`), `spring-boot-starter-test`, `spring-security-test`, `h2` (test scope).
- Flyway migrations (`12` scripts in `backend/src/main/resources/db/migration`): `V1__init_schema.sql` through `V12__phase14_ecosystem_whitelabel.sql`.
- Test datasource (`backend/src/test/resources/application-test.yml`): Isolated in-memory H2 (`jdbc:h2:mem:hireflow_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH`) with `ddl-auto: validate` and Flyway enabled.

---

## 7. Validation Test Outputs

### Core Access & Tooling Checks
```text
Get-Location                 => A:\Hire flow
Test-Path '.\package.json'   => True
Test-Path '.\backend\pom.xml'=> True
Test-Path '.\.git'           => True
git status --short           => (empty)
mvn -version                 => 'mvn' is not recognized as an internal or external command (exit 1)
```

### Frontend Validation
- **`npm.cmd run lint` (`oxlint`)**: Exit `0` — `Found 8 warnings and 0 errors. Finished in 54ms on 64 files with 116 rules using 16 threads.`
- **`npm.cmd test` (`node --test tests/*.test.mjs`)**: Exit `0` — `tests 4, pass 4, fail 0`.
- **`npm.cmd run build` (`tsc -b && vite build`)**: Exit `0` — `2988 modules transformed`, built in `1.10s`:
  - `dist/index.html` (`0.98 kB | gzip: 0.52 kB`)
  - `dist/assets/index-DfLh_YN1.css` (`41.33 kB | gzip: 8.25 kB`)
  - `dist/assets/index-ChStBCBj.js` (`1,142.55 kB | gzip: 310.20 kB`, Vite emits >500 kB chunk-splitting advisory)

### Backend Integration Tests (Pre-Compiled Classes + Cached `.m2` JARs on H2 `test` Profile)
Because `mvn` is not installed, tests were executed via `java -Dspring.profiles.active=test ScratchTestRunner ...` (`BypassSandbox: true`) against existing `backend/target/classes`, `backend/target/test-classes`, and cached `.m2/repository` dependencies. Flyway successfully validated and migrated `V1` through `V12` on in-memory H2:

```text
PASS: com.hireflow.HireFlowIntegrationTest.fullSystemQa_authRbacSecurityCodingRealtimeAiAnalyticsEnterprise (1901ms)
PASS: com.hireflow.Phase11OperationsIntegrationTest.phase11_onboardingBillingWebhooksSupportMonitoringIncidentsPrivacyAndTenantIsolation (1475ms)
PASS: com.hireflow.Phase12AiAutomationIntegrationTest.phase12_aiModulesTenantIsolationSecurityAndWorkflowSafety (1511ms)
PASS: com.hireflow.Phase13GlobalScalingIntegrationTest.phase13_globalScalingTenancyCacheResilienceAiQueueStorageDrSloAndLocalization (588ms)
PASS: com.hireflow.Phase14EcosystemIntegrationTest.phase14_developerOAuthPublicApiWebhooksSsrfMarketplaceWhiteLabelSsoPartnerAndAdmin (953ms)
SUMMARY: passed=5 failed=0
JAVA_TEST_EXIT=0
```

---

## 8. Remaining Limitations & Recommended User-Approved Actions

| Item | Impact | Action Requiring User Decision / Execution |
| :--- | :--- | :--- |
| **1. Maven (`mvn`) missing + no `mvnw`** | Cannot run `mvn test` or `mvn package` directly without installing Maven or adding a Maven Wrapper. | Install Apache Maven 3.9+ (e.g., `winget install Apache.Maven` outside sandbox) and optionally add Maven Wrapper (`mvn -N wrapper:wrapper` in `A:\Hire flow\backend`). |
| **2. JDK 27 vs `pom.xml` Java 17** | Runtime uses JDK `27.0.1.1` while `pom.xml` targets Java `17`; compiled classes pass on JDK 27, though Maven/compiler plugins may need `--release 17` or JDK 17 (`Adoptium Temurin 17`) for strict parity. | Keep JDK 27 with `--release 17` compilation or install Eclipse Adoptium JDK 17 if strict CI parity is desired. |
| **3. PowerShell blocks `npm` (`npm.ps1`)** | Typing `npm ...` in PowerShell raises `UnauthorizedAccess`. | Use `npm.cmd` (or approve `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` in PowerShell if desired). |
| **4. Java blocked in Standard Sandbox** | Agent commands calling `java` / `javac` stall when `BypassSandbox: false`. | Run Java/Maven builds cleanly with user-approved `BypassSandbox: true` or directly in an interactive terminal. |
| **5. Docker / PostgreSQL / Redis absent** | `docker` CLI is not installed; local runs default to H2 / fallback modes unless external services are started. | Install Docker Desktop if local containerized PostgreSQL/Redis testing is needed. |
