# KEYDOCK security design

- Credentials are stored in an app-private encrypted file using AES-256-GCM.
- The encryption key is generated and held by Android Keystore.
- Network calls go directly from the app to the provider's official HTTPS API origin.
- GitHub requests target `api.github.com`; Render requests target `api.render.com`.
- API calls attach the selected credential in an Authorization header; secrets are never placed in URL query parameters.
- Explorer and API Lab perform GET requests only. Mutating API methods are not implemented.
- Automatic redirects are disabled to prevent forwarding Authorization headers to a redirect target.
- API Lab accepts relative endpoint paths only and applies a fixed provider host.
- Verification and Explorer response bodies are capped at 2 MiB per request; request timeouts are bounded.
- Authorization headers, credential strings and raw HTTP error bodies are not written to activity history.
- Known sensitive JSON fields, credential/access-key variants and environment-variable values are masked.
- Non-JSON response bodies are hidden in the response viewer.
- Render environment-variable retrieval is intentionally not part of the curated catalogue.
- CSV and JSON copy/export contain only the redacted response model.
- Screenshots and screen recording are blocked while KEYDOCK is open.
- Copied credentials are marked sensitive on Android 13+ and clipboard clearing is best-effort.

The app's local encryption does not protect against a fully compromised device, OS, accessibility service, root/debug tooling, or malicious clipboard consumers. Custom GET endpoint responses may include application-specific sensitive data that automated field-name redaction cannot recognize; inspect the API path and response contents carefully before copying or sharing them. Screenshot protection is app-wide and may prevent normal screenshots of non-sensitive screens too.
