# Support & Communication Channels

- **Last Updated:** `02/12/2026`

## Getting Help

| Need | Recommended Channel | Notes |
| :--- | :--- | :--- |
| **Bug Report** | GitHub Issues (`.github/ISSUE_TEMPLATE/bug_report.md`) | Include Android API level, build output, and sanitized reproduction steps (no PII). |
| **Feature Proposal** | GitHub Issues (`.github/ISSUE_TEMPLATE/feature_request.md`) | Describe borrower/underwriting impact and any Firestore schema implications. |
| **Security Vulnerability** | Private GitHub Security Advisory (see [SECURITY.md](SECURITY.md)) | **Never** post security flaws or exploit details in public issues. |
| **Production / Rules Incident** | Incident Report (`.github/ISSUE_TEMPLATE/incident_report.md`) | Follow severity SLAs in [docs/operations/RUNBOOKS_AND_INCIDENT_RESPONSE.md](docs/operations/RUNBOOKS_AND_INCIDENT_RESPONSE.md). |
| **Local Setup & Build Issues** | Check [LOCAL_DEVELOPMENT.md](LOCAL_DEVELOPMENT.md) first | Ensure Java 21, Gradle `9.3.1`, and Firestore emulator port `8085` are configured. |

## Data Safety Reminder

Never attach unredacted borrower profiles, government IDs, bank statements, `debug.keystore`, `.env`, or Firebase service account credentials to any support thread.
