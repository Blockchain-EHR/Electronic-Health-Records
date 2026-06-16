
## Detected backend API (base URL `http://localhost:8081`)

All endpoints use `Authorization: Bearer <token>`. Roles are `PATIENT`, `DOCTOR`, `ADMIN`.

### Auth (`/api/auth`)
- `POST /api/auth/register` — body: `{ fullName, email, password, role: "PATIENT" | "DOCTOR", walletAddress? }` → `AuthResponse { token, tokenType, userId, fullName, email, role }`
- `POST /api/auth/login` — body: `{ email, password }` → `AuthResponse`

### Users (`/api/users`)
- `GET /api/users/me` → `{ id, fullName, email, role, walletAddress }`
- `GET /api/users/doctors` (PATIENT) → `[{ id, fullName, email, walletAddress, blockchainReady }]`

### Patients (`/api/patients`) — PATIENT
- `GET /api/patients/me`, `PUT /api/patients/me` (not required by spec)

### Access grants (`/api/access-grants`)
- `POST /api/access-grants/doctors/{doctorUserId}` (PATIENT) — grant
- `DELETE /api/access-grants/doctors/{doctorUserId}` (PATIENT) — revoke
- `GET /api/access-grants/me` (PATIENT) — granted doctors list
- `GET /api/access-grants/patients` (DOCTOR) — accessible patients list
- Response shape: `AccessGrantResponse { id, patientId, patientFullName, doctorUserId, doctorFullName, doctorWalletAddress, active, ... }`

### Medical records (`/api/medical-records`)
- `POST /api/medical-records` (DOCTOR, multipart) — params `patientId`, `recordType`, part `file`
- `GET /api/medical-records/me` (PATIENT) — own records
- `GET /api/medical-records/patient/{patientId}` (DOCTOR) — patient records
- `GET /api/medical-records/{recordId}` — record detail
- `GET /api/medical-records/{recordId}/download` — file blob
- `GET /api/medical-records/{recordId}/verify` → `MedicalRecordVerificationResponse`
- Record shape: `{ id, patientId, doctorId, doctorFullName, fileName, recordType, recordHash, transactionHash, blockchainStatus, createdAt }`
- `RecordType`: `LAB | PRESCRIPTION | IMAGING | PATHOLOGY | SURGERY | CONSULTATION | OTHER`
- `BlockchainStatus`: `NOT_SUBMITTED | PENDING | CONFIRMED | FAILED`

### Audit logs (`/api/audit-logs`)
- `GET /api/audit-logs/me` → `[{ action, actorFullName, actorEmail, actorRole, medicalRecordId, targetUserFullName, transactionHash, details, createdAt, ... }]`
- `AuditAction`: `RECORD_UPLOADED | RECORD_VIEWED | RECORD_DOWNLOADED | RECORD_VERIFIED | ACCESS_GRANTED | ACCESS_REVOKED`

Notes:
- The spec asks for an "upload description" field, but the backend `POST /api/medical-records` only accepts `patientId`, `recordType`, `file`. The description field will be omitted to stay aligned with the API (per "do not invent endpoints").
- The spec's audit log columns are mapped as: Action → `action`, User → `actorFullName`, Medical record → `medicalRecordId`, Date → `createdAt`.

## Stack decision

The starter template uses TanStack Start + TypeScript, but the request explicitly says **React + Vite + JavaScript + React Router + Axios**. I will replace the template scaffold with a plain Vite + React (JS) setup so the project matches the brief.

- Remove TanStack Start files (`src/routes/`, `src/router.tsx`, `src/start.ts`, `src/server.ts`, `src/routeTree.gen.ts`, `src/styles.css`, `src/lib/*`, `vite.config.ts`, TanStack deps).
- Replace `package.json` with a minimal Vite + React JS config: `react`, `react-dom`, `react-router-dom`, `axios`, `vite`, `@vitejs/plugin-react`.
- New `vite.config.js`, `index.html`, `src/main.jsx`, `src/App.jsx`.
- Plain CSS (`src/styles.css`) — white / light blue (#e8f3fb, #2c7bd1) / soft gray (#f4f6f8, #6b7280). No Tailwind, no shadcn.

## File layout

```text
index.html
vite.config.js
package.json
src/
  main.jsx
  App.jsx
  styles.css
  api/
    client.js            # axios instance, baseURL from VITE_API_BASE_URL, JWT interceptor, 401 handler
    auth.js              # login, register
    users.js             # getMe, getDoctors
    access.js            # grant, revoke, myGrants, accessiblePatients
    records.js           # listMine, listForPatient, get, downloadBlob, verify, upload
    audit.js             # listMine
  auth/
    AuthContext.jsx      # user + token in localStorage, login/logout/register
    ProtectedRoute.jsx   # redirects unauth -> /login, role mismatch -> own home
  components/
    Layout.jsx           # top nav + sidebar, user info, logout
    Loader.jsx
    ErrorMessage.jsx
    EmptyState.jsx
    RecordTable.jsx      # reused on patient + doctor record pages
    BlockchainBadge.jsx
  pages/
    LoginPage.jsx
    RegisterPage.jsx
    patient/
      MyRecordsPage.jsx
      DoctorAccessPage.jsx
      AuditLogsPage.jsx
    doctor/
      AccessiblePatientsPage.jsx
      PatientRecordsPage.jsx       # /doctor/patients/:patientId/records
      UploadRecordPage.jsx         # /doctor/records/new
      AuditLogsPage.jsx
    NotFoundPage.jsx
```

## Routes (React Router v6)

- `/login`, `/register` — public
- `/patient/records`, `/patient/access`, `/patient/audit-logs` — PATIENT only
- `/doctor/patients`, `/doctor/patients/:patientId/records`, `/doctor/records/new`, `/doctor/audit-logs` — DOCTOR only
- `/` redirects to role home; unknown routes → NotFound
- `ProtectedRoute` checks token + role, redirects to `/login` if missing, to own home if role mismatch.

## Behavior details

- `api/client.js`: `axios.create({ baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081' })`, request interceptor adds `Authorization: Bearer ${token}` from localStorage, response interceptor on 401 clears auth + redirects to `/login`.
- After login store `{ token, user: { userId, fullName, email, role } }` in localStorage.
- View button: opens `GET /api/medical-records/{id}/download` blob in new tab via `URL.createObjectURL`.
- Download button: same endpoint, saved with `a[download]` using `fileName`.
- Verify button: calls `/verify`, shows result in a small inline panel (hash match, on-chain, fully verified).
- Upload form: patient `<select>` populated from `/api/access-grants/patients`, record type `<select>` from the enum, file `<input type="file">`. Optional description input is rendered but, since the API does not accept it, it will be a no-op note (or omitted) — I'll omit it to keep behavior honest.
- Doctor audit logs reuse `/api/audit-logs/me` (server filters by the authenticated user).
- Loading states: simple `Loading…` text; errors surface `error.response?.data?.message || error.message`.
- Responsive: CSS flex/grid with one breakpoint (~720px) for stacking sidebar above content.

## Out of scope (per the brief)

Admin panel, appointments, messaging, notifications, charts, dark mode, profile photos, i18n, MetaMask, animations, dashboard stats.

## Implementation order

1. Wipe TanStack scaffold, write new `package.json` + Vite config + `index.html` + `main.jsx` + global CSS.
2. `api/client.js`, AuthContext, ProtectedRoute, Layout, shared components.
3. Login + Register pages.
4. Patient pages (records, access, audit).
5. Doctor pages (patients, patient records, upload, audit).
6. Run dev build to verify it compiles.
