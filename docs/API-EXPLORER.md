# API Explorer and API Lab

## Explorer catalogue

### GitHub
- `GET /user`
- `GET /rate_limit`
- `GET /user/repos`
- `GET /user/orgs`
- `GET /gists`
- `GET /users/{username}/events`
- `GET /repos/{owner}/{repo}`
- `GET /repos/{owner}/{repo}/branches`
- `GET /repos/{owner}/{repo}/commits`
- `GET /repos/{owner}/{repo}/issues`
- `GET /repos/{owner}/{repo}/pulls`
- `GET /repos/{owner}/{repo}/releases`
- `GET /repos/{owner}/{repo}/deployments`
- `GET /repos/{owner}/{repo}/actions/workflows`
- `GET /repos/{owner}/{repo}/actions/runs`
- `GET /repos/{owner}/{repo}/tags`
- `GET /repos/{owner}/{repo}/forks`
- `GET /repos/{owner}/{repo}/contributors`
- `GET /repos/{owner}/{repo}/languages`

### Render
- `GET /v1/owners`
- `GET /v1/services`
- `GET /v1/projects`
- `GET /v1/postgres`
- `GET /v1/key-value`
- `GET /v1/env-groups`
- `GET /v1/workflows`
- `GET /v1/services/{serviceId}`
- `GET /v1/services/{serviceId}/deploys`
- `GET /v1/services/{serviceId}/events`
- `GET /v1/services/{serviceId}/instances`
- `GET /v1/services/{serviceId}/custom-domains`
- `GET /v1/logs`
- `GET /v1/metrics/cpu`
- `GET /v1/metrics/memory`
- `GET /v1/metrics/disk-usage`
- `GET /v1/metrics/http-requests`
- `GET /v1/owners/{ownerId}/audit-logs`
- `GET /v1/maintenance`

The app asks for required owner/repository/service/resource IDs rather than guessing them.

## API Lab rules

- Only `GET` is available.
- The user enters a relative path such as `/user/repos?per_page=20` or `/services?limit=20`.
- The app fixes the host to `https://api.github.com` or `https://api.render.com/v1` based on the selected credential.
- Full URLs, protocol-relative paths, fragments, backslashes, newlines and path traversal text are rejected.
- Automatic redirects are disabled.
- Request timeouts are bounded; response bodies larger than 2 MB are rejected with a readable error.
- The request viewer never displays the Authorization header.

## Response viewer

- Displays HTTP status, response time, list item count and selected rate-limit / permission headers.
- Parses array responses, Render cursor wrappers and Render log collections.
- Supports item search and expandable redacted JSON details.
- Supports copying redacted JSON and a CSV summary of the filtered item list.
- Supports GitHub Link pagination and Render cursor / log timestamp pagination in Explorer.

## Sensitive data handling

- Common secret-like property names such as passwords, tokens, secrets, private keys, API keys and connection strings are redacted before display.
- Values inside environment-variable objects are redacted.
- The curated endpoint menu intentionally omits the Render service environment-variable endpoint.
- Custom API paths remain the user's responsibility; the response viewer masks known secret fields but cannot identify every proprietary or application-specific secret format.

## Official API reference links

- GitHub REST API overview and endpoint reference: https://docs.github.com/en/rest
- GitHub REST repositories: https://docs.github.com/en/rest/repos
- GitHub REST Actions: https://docs.github.com/en/rest/actions
- Render API reference: https://api-docs.render.com/
- Render service logs: https://api-docs.render.com/reference/get-logs
- Render metrics: https://api-docs.render.com/reference/get-metrics-cpu
- Render audit logs: https://api-docs.render.com/reference/get-audit-logs

Provider APIs evolve. If an endpoint changes, check its current provider documentation before using it in API Lab. An endpoint appearing in KEYDOCK means it is catalogued, not that every credential has permission to call it.

## Phase 4 response hardening

- Responses are limited to 2 MiB per request.
- More credential-shaped field names are redacted, including credential, access-key, signing-key and client-key fields.
- Non-JSON response bodies are hidden rather than displayed unfiltered.
- GitHub pagination links are validated against the HTTPS API host and default HTTPS port.
