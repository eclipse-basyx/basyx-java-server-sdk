# BaSyx V2 Apache Example

This folder contains an example configuration for setting up the BaSyx V2 infrastructure with Apache.

After executing 

```bash
docker compose up -d
```

the following components are started:
* AAS Environment (http://localhost/aas-env/)
* AAS Registry (http://localhost/aas-registry/)
* Submodel Registry (http://localhost/sm-registry/)
* AAS Discovery Service (http://localhost/aas-discovery/)
* AAS Web UI (http://localhost/aas-ui/)

## Configuration

### Apache

Apache listens on port 80 for `localhost` by default. To use a different address, set
`HOSTNAME` and `PORT` in your shell or a Compose `.env` file. For example, if
`proxy.example.test` resolves to the Docker host, run

```bash
HOSTNAME=proxy.example.test PORT=8088 docker compose up -d
```

Open `http://proxy.example.test:8088/aas-ui/`. Compose uses the same address for the
Web UI's API connections and the URLs registered by the AAS Environment.
Apache forwards the browser's Host header so Swagger UI sends requests through the proxy.

### Verify the proxy

Once the services have started, inspect the Apache virtual host and run the smoke
test with Bash, curl and jq. The test checks the four Swagger server URLs, the
trailing-slash redirects and the Web UI.

```bash
docker compose exec apache httpd -S
bash verify.sh
```

For the custom address above, run `bash verify.sh http://proxy.example.test:8088`.

### Context paths

If you change a context path, update the matching routes in `apache/httpd.conf` and
the service and Web UI settings in `docker-compose.yml`. For registry links to work, the AAS Environment's
`BASYX_EXTERNALURL` must match its public host, port and context path.
