# Resume Intelligence, JD Analysis, Matching & Semantic Search

## 1. Intelligent Resume Parsing (`/api/v1/ai/resumes/*`)

- **Supported Formats**: Validated PDF (`%PDF-` signature via Apache PDFBox 3.0.3 `Loader.loadPDF`) and DOCX (`PK` archive containing `word/document.xml` parsed with XML XXE protections enabled), plus structured text extraction.
- **Security Controls**:
  - Filename path-traversal rejection (`..`, `/`, `\`).
  - Maximum upload size limit of `5 MB`.
  - Actual file-signature validation before extraction.
  - Private organization-scoped disk storage under `uploads/resumes/org-<id>/`.
- **Extraction & Versioning**:
  - Computes SHA-256 content hashes to detect duplicate resumes within an organization (`duplicateOfJobId`) while incrementing version history (`version`).
  - Extracts identity/contact fields, technical & soft skills, experience years, education, projects, certifications, missing field flags, and confidence score.
  - Supports manual recruiter edits (`PUT /api/v1/ai/resumes/{jobId}/correction`), marking `recruiterCorrected = true` and recording audit/approval history.

## 2. AI Job Description Intelligence (`/api/v1/ai/jobs/*`)

- Generates role-specific job descriptions from structured requirements or analyzes existing drafts.
- **Bias & Inclusivity Scanner**: Flags potentially exclusionary phrasing (e.g., `rockstar`, `ninja`, `guru`, `young`, `energetic`, `manpower`, `native english`) and suggests neutral alternatives.
- **Human-in-the-Loop Approval**: Drafts require explicit human recruiter approval (`POST /api/v1/ai/jobs/approve`) before updating or publishing `job_postings`.

## 3. Transparent Candidate-Job Matching (`/api/v1/ai/matching/*`)

- Computes weighted candidate-to-job match scores (`0–100`) strictly using role-relevant skills and reported experience.
- Stores normalized `match_evidences` rows detailing each matched or missing requirement, missing information flags, and mandatory criteria indicators.
- Never reads or infers protected attributes and never automatically rejects or accepts applicants. Recruiters record explicit human review decisions via `PUT /api/v1/ai/matching/{matchId}/review`.

## 4. Tenant-Isolated Semantic Search (`/api/v1/ai/candidates/search`)

- Expands natural-language queries with engineering domain synonyms and filters (`skills`, `minExperienceYears`, `location`, `jobId`).
- Searches strictly within the caller's authorized organization (`organizationId`) and persists search query history (`semantic_search_histories`).
