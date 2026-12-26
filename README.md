# API Sentinel
Local single-operator MVP for project-scoped API monitoring. Java 25, Spring Boot, PostgreSQL, React.
Run PostgreSQL with docker compose up -d; set DB_PASSWORD to the same value used by compose. Run backend with mvn spring-boot:run from backend. Run npm install and npm run dev from frontend. Open localhost:5173.
Set MONITOR_HOSTS to a comma-separated list of trusted exact hostnames before starting backend. Only HTTPS GET checks are supported. Do not expose this prototype publicly; authentication, network egress isolation, credential management, incident deduplication and production hardening are required. Optional SMTP configuration uses standard Spring mail environment variables and ALERT_TO. No secrets are included.
Status: untested MVP source; not production ready.