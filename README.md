# device-service

Device registry: lifecycle, owning customer organization (`customer_org_id`) and technician assignments (`device_technician`). Enforces the device access model and publishes full device snapshots to `device.events.v1`.

* Port: `8081` · OpenAPI: `http://localhost:8081/swagger-ui.html`
* Depends on released libraries `com.devicemon:event-contracts` and `com.devicemon:common` (GitHub Packages; for local work run `mvn install` in those repos, or `infra/scripts/build-all.sh`).
* Run the platform locally: see the `infra` repository.

```bash
mvn verify                      # unit + Testcontainers tests (Docker required)
mvn spring-boot:run             # needs Postgres, Kafka, Keycloak from infra/docker-compose.yml
```
