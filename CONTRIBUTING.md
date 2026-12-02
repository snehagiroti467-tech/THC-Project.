# Contributing & Git Team Workflow (Epic J23-E01)

Tele Health Connect (J23) follows a structured Git branching and code-review workflow:

## Branch Model
- `main`: Production-ready, tagged releases (`v1.0.0`, etc.).
- `develop`: Integration branch where reviewed feature epics are merged.
- `feature/eXX-<topic>`: Short-lived feature branches created from `develop` for each functional epic (`feature/e01-project-setup`, `feature/e02-auth-profiles`, `feature/e03-appointments-webrtc`, `feature/e04-prescriptions-chat`, `feature/e05-billing-payments`, `feature/e06-testing-docs`).

## Pull Request & Release Rules
1. Open a Pull Request targeting `develop` using `.github/PULL_REQUEST_TEMPLATE.md`.
2. Ensure backend tests (`mvn -f backend/pom.xml test`) and frontend tests/build (`npm --prefix frontend test -- --run && npm --prefix frontend run build`) pass.
3. Merge `develop` to `main` and create an annotated semantic tag (`git tag -a v1.0.0 -m "Release v1.0.0"`).
