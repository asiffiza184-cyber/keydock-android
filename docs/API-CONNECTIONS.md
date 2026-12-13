# Provider API connections

KEYDOCK connects directly from Android to the official GitHub and Render HTTPS APIs. There is no KEYDOCK server and no cloud token relay.

## GitHub

- Authenticated profile and account metadata
- Accessible repositories and organizations
- Repository details, branches, commits, issues and pull requests
- Releases, deployments, tags, forks, contributors and languages
- GitHub Actions workflows and recent runs
- Gists, user events and rate-limit information

The exact data depends on token type, resource visibility and token permissions. An endpoint returning 403 or 404 is shown as permission-limited or unavailable rather than represented as empty data.

## Render

- Authenticated user
- Accessible workspaces, services and projects
- PostgreSQL and Key Value resources
- Environment-group metadata (not secret values)
- Workflows, service details, deploys, events, instances and domains
- Logs and available CPU, memory, disk and HTTP metrics
- Workspace audit logs and maintenance information

Render API keys are scoped to workspace permissions. Some endpoints have additional feature, role, plan or resource prerequisites.

## Request policy

- API Explorer and API Lab use GET requests only.
- Requests are sent to `api.github.com` or `api.render.com` over HTTPS.
- Redirect following is disabled.
- Custom paths are relative paths; arbitrary external hosts are rejected.
- Response bodies are capped at 2 MiB.
- Known sensitive JSON fields and environment-variable values are masked. Non-JSON bodies are hidden in the viewer.
- Provider errors are summarized without showing raw error bodies or Authorization headers.

## Pagination

GitHub pagination follows provider Link headers only after validating the destination host and HTTPS port. Render uses its cursor-based pagination fields. Safety caps prevent unbounded fetch loops; reaching a cap is reported as incomplete data.
